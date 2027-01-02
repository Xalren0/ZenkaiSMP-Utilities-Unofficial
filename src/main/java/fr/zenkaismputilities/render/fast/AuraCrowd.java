package fr.zenkaismputilities.render.fast;

import com.mojang.blaze3d.systems.RenderSystem;
import fr.zenkaismputilities.render.ShaderView;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.Entity;
import org.lwjgl.opengl.GL11;

/**
 * DragonMineZ draws everything pending before and after each player with an aura, to record the place of their body (stencil): thirty
 * players, sixty draws, and as many waits. Their bodies go here into a separate buffer, drawn in one go after the last player, with the
 * same stencil. Requires the Oculus buffers; without it, nothing changes.
 */
public final class AuraCrowd {
    private AuraCrowd() {}

    private static boolean off;
    private static final Class<?> KIND;
    private static final MethodHandle NEW, START, END;
    private static MultiBufferSource.BufferSource bodies, world;
    /** World entities being drawn, player being set aside, and bodies waiting. */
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

    /** Before each world entity. Another entity may draw right away: the bodies must already be there. */
    public static void entity(Entity entity) {
        if (KIND == null || ShaderView.shadows()) return;
        loop = true;
        if (waiting && !(entity instanceof AbstractClientPlayer)) draw();
    }

    /** After the last entity. */
    public static void over() {
        if (waiting) draw();
        loop = false;
    }

    /** In place of the draw before the player. */
    public static void before(MultiBufferSource.BufferSource source) {
        if (off || KIND == null || !KIND.isInstance(source)) {
            source.endBatch();
            return;
        }
        // The shader shadows are all drawn together at the end, and have no stencil.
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

    /** Where the player's body goes. */
    public static MultiBufferSource source(MultiBufferSource source) {
        return aside && source == world ? bodies : source;
    }

    /** In place of the draw after the player. */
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

    /** Only for the comparison of the pictures with and without it. */
    static void off(boolean value) {
        off = value;
    }
}
