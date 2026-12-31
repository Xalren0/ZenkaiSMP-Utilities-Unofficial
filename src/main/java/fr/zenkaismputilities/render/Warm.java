package fr.zenkaismputilities.render;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.core.Disk;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.form.Forms;
import fr.zenkaismputilities.wardrobe.PresetLogic;
import fr.zenkaismputilities.wardrobe.Wardrobe;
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
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.metadata.animation.AnimationMetadataSection;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

/**
 * Images of the player's presets (auras, halos, accessories), read ahead. The game reads them when they are first displayed: a change of
 * form and outfit then stopped the frame for up to 60 ms. Here another core reads them, then they go in one by one.
 */
public final class Warm {
    private Warm() {}

    /** Most images remembered, most images read and waiting, and duration of a preset change. */
    private static final int MAX = 64, AHEAD = 3, WINDOW = 6000;
    private static final Map<ResourceLocation, NativeImage> READY = new ConcurrentHashMap<>();
    private static final ConcurrentLinkedQueue<ResourceLocation> ARRIVED = new ConcurrentLinkedQueue<>();
    /** Images seen during a preset change, the most recent ones at the end. */
    private static Set<String> learned;
    private static boolean changed, done;
    private static long until;
    private static int wait;
    /** Changes on each pack reload: a read started before is no longer used. */
    private static volatile int turn;

    private static Path file() {
        return Forms.folder().resolve("preset-textures.txt");
    }

    private static Set<String> learned() {
        if (learned != null) return learned;
        learned = new LinkedHashSet<>();
        try {
            if (Files.exists(file())) for (String line : Files.readAllLines(file())) if (learned.size() < MAX
                    && ResourceLocation.tryParse(line) != null) learned.add(line);
        } catch (Exception e) {
            ZenkaiSMPUtilities.LOGGER.warn("Preset textures unreadable", e);
        }
        return learned;
    }

    /** A preset starts: the images arriving now are its own. */
    public static void watch() {
        until = System.currentTimeMillis() + WINDOW;
    }

    /** Called when the game is about to read this image. Null: not read ahead. */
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

    public static void tick(Minecraft mc) {
        if (until != 0 && System.currentTimeMillis() > until) {
            until = 0;
            if (changed) keep();
        }
        if (mc.player == null) return;
        // Not during the arrival, already loaded.
        if (!done && ++wait == 1 && !Forms.all().isEmpty()) prepare();
        if (!done && wait > 60) start(mc);
        if (mc.player.tickCount % 2 == 0) enter(mc);
    }

    /** Creating a buffer leaves it selected: the game's own takes its place back. */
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
            ResourceLocation ring = halo == null || halo.isEmpty() ? null
                    : ResourceLocation.tryParse("zenkaismp:textures/entity/halloween/" + halo + ".png");
            if (ring != null) all.add(ring);
        }
        // Without a preset, nothing to prepare.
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

    /** False: the packs were reloaded during the read. */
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

    /** One image at a time: sending it to the graphics card also takes a little time. */
    private static void enter(Minecraft mc) {
        ResourceLocation at = ARRIVED.poll();
        if (at == null) return;
        mc.getTextureManager().getTexture(at);
        // Already loaded in the meantime: ours is no longer needed.
        NativeImage left = READY.remove(at);
        if (left != null) left.close();
    }

    /** Packs reloaded: images read before may be old ones. */
    public static synchronized void forget() {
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
