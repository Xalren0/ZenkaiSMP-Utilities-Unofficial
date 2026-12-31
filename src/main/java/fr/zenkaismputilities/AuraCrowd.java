package fr.zenkaismputilities;

import com.mojang.blaze3d.systems.RenderSystem;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.Entity;
import org.lwjgl.opengl.GL11;

/**
 * DragonMineZ dessine tout ce qui attend avant et après chaque joueur qui a une aura, pour noter la place de son corps (stencil) :
 * trente joueurs, soixante dessins, et autant d'attentes. Leurs corps vont ici dans un tampon à part, dessiné en une fois après
 * le dernier joueur, avec le même stencil. Demande les tampons d'Oculus ; sans lui, rien ne change.
 */
public final class AuraCrowd {
    private AuraCrowd() {}

    static boolean off;
    private static final Class<?> KIND;
    private static final MethodHandle NEW, START, END;
    private static MultiBufferSource.BufferSource bodies, world;
    /** Entités du monde en cours de dessin, joueur mis de côté en cours, et corps qui attendent. */
    private static boolean loop, aside, waiting;

    static {
        Class<?> kind = null;
        MethodHandle make = null, start = null, end = null;
        try {
            kind = Class.forName("net.irisshaders.batchedentityrendering.impl.FullyBufferedMultiBufferSource");
            MethodHandles.Lookup look = MethodHandles.publicLookup();
            make = look.findConstructor(kind, MethodType.methodType(void.class));
            start = look.findVirtual(kind, "startGroup", MethodType.methodType(void.class));
            end = look.findVirtual(kind, "endGroup", MethodType.methodType(void.class));
        } catch (ReflectiveOperationException | LinkageError e) {
            kind = null;
        }
        KIND = kind;
        NEW = make;
        START = start;
        END = end;
    }

    /** Avant chaque entité du monde. Une autre entité peut dessiner tout de suite : les corps doivent déjà être là. */
    public static void entity(Entity entity) {
        if (KIND == null || ShaderView.shadows()) return;
        loop = true;
        if (waiting && !(entity instanceof AbstractClientPlayer)) draw();
    }

    /** Après la dernière entité. */
    public static void over() {
        if (waiting) draw();
        loop = false;
    }

    /** À la place du dessin d'avant le joueur. */
    public static void before(MultiBufferSource.BufferSource source) {
        if (off || KIND == null || !KIND.isInstance(source)) {
            source.endBatch();
            return;
        }
        // Les ombres du shader se dessinent toutes ensemble à la fin, et n'ont pas de stencil.
        if (ShaderView.shadows()) return;
        if (!loop || aside) {
            source.endBatch();
            return;
        }
        try {
            if (bodies == null) bodies = (MultiBufferSource.BufferSource) NEW.invoke();
            START.invoke(bodies);
            world = source;
            aside = true;
        } catch (Throwable e) {
            off = true;
            source.endBatch();
        }
    }

    /** Où va le corps du joueur. */
    public static MultiBufferSource source(MultiBufferSource source) {
        return aside && source == world ? bodies : source;
    }

    /** À la place du dessin d'après le joueur. */
    public static void after(MultiBufferSource.BufferSource source) {
        if (source != bodies || !aside) {
            if (off || KIND == null || !KIND.isInstance(source) || !ShaderView.shadows()) source.endBatch();
            return;
        }
        close();
        waiting = true;
    }

    private static void close() {
        aside = false;
        try {
            END.invoke(bodies);
        } catch (Throwable e) {
            off = true;
        }
    }

    private static void draw() {
        waiting = false;
        if (aside) close();
        world.endBatch();
        GL11.glEnable(GL11.GL_STENCIL_TEST);
        RenderSystem.stencilMask(255);
        RenderSystem.stencilFunc(GL11.GL_ALWAYS, 1, 255);
        RenderSystem.stencilOp(GL11.GL_KEEP, GL11.GL_KEEP, GL11.GL_REPLACE);
        bodies.endBatch();
        GL11.glDisable(GL11.GL_STENCIL_TEST);
        RenderSystem.stencilMask(0);
        world = null;
    }
}
