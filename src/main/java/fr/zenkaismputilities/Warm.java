package fr.zenkaismputilities;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.metadata.animation.AnimationMetadataSection;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * Images des présets du joueur (auras, halos, accessoires), lues d'avance. Le jeu les lit au moment où elles s'affichent :
 * un changement de forme et de tenue arrêtait alors l'image jusqu'à 60 ms. Ici un autre cœur les lit, puis elles entrent une par une.
 */
public final class Warm {
    private Warm() {}

    /** Images retenues au plus, images lues en attente au plus, et durée d'un changement de préset. */
    private static final int MAX = 64, AHEAD = 3, WINDOW = 6000;
    private static final Map<ResourceLocation, NativeImage> READY = new ConcurrentHashMap<>();
    private static final ConcurrentLinkedQueue<ResourceLocation> ARRIVED = new ConcurrentLinkedQueue<>();
    /** Images vues pendant un changement de préset, les plus récentes à la fin. */
    private static Set<String> learned;
    private static boolean changed, done;
    private static long until;
    private static int wait;
    /** Change à chaque rechargement des packs : une lecture commencée avant ne sert plus. */
    private static volatile int turn;

    private static Path file() {
        return Forms.folder().resolve("preset-textures.txt");
    }

    private static Set<String> learned() {
        if (learned != null) return learned;
        learned = new LinkedHashSet<>();
        try {
            if (Files.exists(file())) for (String line : Files.readAllLines(file())) if (learned.size() < MAX && ResourceLocation.tryParse(line) != null) learned.add(line);
        } catch (Exception e) {
            ZenkaiSMPUtilities.LOGGER.warn("Preset textures unreadable", e);
        }
        return learned;
    }

    /** Un préset commence : les images qui arrivent maintenant sont les siennes. */
    static void watch() {
        until = System.currentTimeMillis() + WINDOW;
    }

    /** Appelé quand le jeu va lire cette image. Null : pas lue d'avance. */
    public static NativeImage take(ResourceLocation at) {
        if (until != 0 && RenderSystem.isOnRenderThread()) {
            Set<String> all = learned();
            String name = at.toString();
            if (!all.remove(name)) changed = true;
            all.add(name);
            if (all.size() > MAX) all.remove(all.iterator().next());
        }
        return READY.remove(at);
    }

    static void tick(Minecraft mc) {
        if (until != 0 && System.currentTimeMillis() > until) {
            until = 0;
            if (changed) keep();
        }
        if (mc.player == null) return;
        // Pas pendant l'arrivée, déjà chargée.
        if (!done && ++wait == 1 && !Forms.all().isEmpty()) prepare();
        if (!done && wait > 60) start(mc);
        if (mc.player.tickCount % 2 == 0) enter(mc);
    }

    /** La création d'un tampon le laisse choisi : celui du jeu reprend sa place. */
    private static void prepare() {
        GlowHoles.prepare();
        Minecraft.getInstance().getMainRenderTarget().bindWrite(true);
    }

    private static void keep() {
        changed = false;
        List<String> lines = new ArrayList<>(learned());
        Path to = file();
        Disk.later("preset-textures", () -> Settings.write(to, String.join("\n", lines)));
    }

    private static void start(Minecraft mc) {
        done = true;
        Set<ResourceLocation> all = new LinkedHashSet<>();
        for (Settings.SkinPreset preset : Wardrobe.presets()) {
            String aura = preset.slots.get(PresetLogic.AURA), halo = preset.slots.get(PresetLogic.HALO);
            if (aura != null && !aura.isEmpty() && !aura.startsWith(PresetLogic.FREE_3D)) all.add(Wardrobe.flames(aura));
            ResourceLocation ring = halo == null || halo.isEmpty() ? null : ResourceLocation.tryParse("zenkaismp:textures/entity/halloween/" + halo + ".png");
            if (ring != null) all.add(ring);
        }
        // Sans préset, rien à préparer.
        if (all.isEmpty() && Forms.all().isEmpty() && Wardrobe.presets().isEmpty()) return;
        for (String name : learned()) all.add(new ResourceLocation(name));
        all.removeIf(at -> mc.getTextureManager().getTexture(at, null) != null);
        if (all.isEmpty()) return;
        ResourceManager manager = mc.getResourceManager();
        int mine = turn;
        Thread reader = new Thread(() -> read(all, manager, mine), "zenkaismp-presets");
        reader.setDaemon(true);
        reader.setPriority(Thread.MIN_PRIORITY);
        reader.start();
    }

    private static void read(Set<ResourceLocation> all, ResourceManager manager, int mine) {
        for (ResourceLocation at : all) {
            try {
                while (mine == turn && READY.size() >= AHEAD) Thread.sleep(20);
                if (mine != turn) return;
                Optional<Resource> found = manager.getResource(at);
                if (found.isEmpty() || found.get().metadata().getSection(AnimationMetadataSection.SERIALIZER).isPresent()) continue;
                NativeImage image;
                try (InputStream in = found.get().open()) {
                    image = NativeImage.read(in);
                }
                if (!arrive(at, image, mine)) return;
            } catch (InterruptedException e) {
                return;
            } catch (Exception e) {
                ZenkaiSMPUtilities.LOGGER.warn("Preset texture {} not read", at);
            }
        }
    }

    /** Faux : les packs ont été rechargés pendant la lecture. */
    private static synchronized boolean arrive(ResourceLocation at, NativeImage image, int mine) {
        if (mine != turn) {
            image.close();
            return false;
        }
        NativeImage old = READY.put(at, image);
        if (old != null) old.close();
        ARRIVED.add(at);
        return true;
    }

    /** Une image à la fois : son envoi à la carte graphique prend aussi un peu de temps. */
    private static void enter(Minecraft mc) {
        ResourceLocation at = ARRIVED.poll();
        if (at == null) return;
        mc.getTextureManager().getTexture(at);
        // Déjà entrée entre-temps : la nôtre ne sert plus.
        NativeImage left = READY.remove(at);
        if (left != null) left.close();
    }

    /** Packs rechargés : les images lues avant sont peut-être anciennes. */
    static synchronized void forget() {
        turn++;
        ARRIVED.clear();
        for (ResourceLocation at : new ArrayList<>(READY.keySet())) {
            NativeImage image = READY.remove(at);
            if (image != null) image.close();
        }
        done = false;
        wait = 0;
    }
}
