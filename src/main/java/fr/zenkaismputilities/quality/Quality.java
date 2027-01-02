package fr.zenkaismputilities.quality;

import com.mojang.blaze3d.platform.GlUtil;
import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.ui.Ui;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.GraphicsStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.ParticleStatus;

/**
 * Puts the whole game on Fluid or Pretty, only on a click of the player, and back. Distant Horizons, the keys and the limit of frames
 * are never touched.
 */
public final class Quality {
    private Quality() {}

    /** Time left to each step to load, then length of its measure. */
    private static final int SETTLE_TICKS = 80, MEASURE_TICKS = 100;
    private static final int NO_LIMIT = 260;

    private static final QualityLogic.Frames FRAMES = new QualityLogic.Frames();
    private static long last;
    private static boolean measuring;
    private static List<Integer> ladder;
    private static final List<Double> AVERAGES = new ArrayList<>();
    private static int rung, ticks, cap, kept;
    private static boolean vsync;
    private static int power = -1;

    private static QualitySettings settings() {
        return Settings.get().quality;
    }

    static String card() {
        return QualityLogic.brief(GlUtil.getRenderer());
    }

    static int power() {
        if (power < 0) power = QualityLogic.power(GlUtil.getRenderer(), Runtime.getRuntime().availableProcessors(),
                Runtime.getRuntime().maxMemory() >> 20);
        return power;
    }

    static boolean searching() {
        return ladder != null;
    }

    // ------------------------------------------------------------------ modes

    static void mode(Minecraft mc, String mode) {
        if (searching()) return;
        QualitySettings s = settings();
        if (s.qualityBefore == null) s.qualityBefore = remember(mc.options);
        s.qualityMode = mode;
        boolean pretty = QualityLogic.PRETTY.equals(mode);
        int power = power();
        Options options = mc.options;
        options.renderDistance().set(QualityLogic.chunks(mode, power));
        options.graphicsMode().set(!pretty ? GraphicsStatus.FAST : options.graphicsMode().get() == GraphicsStatus.FABULOUS
                ? GraphicsStatus.FABULOUS : GraphicsStatus.FANCY);
        options.cloudStatus().set(!pretty ? CloudStatus.OFF : power == QualityLogic.SMALL ? CloudStatus.FAST : CloudStatus.FANCY);
        options.particles().set(pretty || power == QualityLogic.STRONG ? ParticleStatus.ALL : ParticleStatus.DECREASED);
        options.entityShadows().set(pretty);
        options.biomeBlendRadius().set(!pretty ? 0 : power == QualityLogic.SMALL ? 1 : 2);
        options.entityDistanceScaling().set(pretty || power == QualityLogic.STRONG ? 1.0 : 0.75);
        // A shader on a small PC would undo everything: there, Pretty goes without it, and the button of the screen turns it on.
        show(mc, Shaders.set(pretty && (power == QualityLogic.STRONG || s.qualityBefore.shaders)));
    }

    /** Everything back to what the player had before the first choice. */
    static void restore(Minecraft mc) {
        QualitySettings s = settings();
        QualitySettings.Before before = s.qualityBefore;
        if (before == null || searching()) return;
        Options options = mc.options;
        options.renderDistance().set(before.chunks);
        options.biomeBlendRadius().set(before.blend);
        options.entityDistanceScaling().set(before.entities);
        options.entityShadows().set(before.entityShadows);
        try {
            options.cloudStatus().set(CloudStatus.valueOf(before.clouds));
            options.graphicsMode().set(GraphicsStatus.valueOf(before.graphics));
            options.particles().set(ParticleStatus.valueOf(before.particles));
        } catch (IllegalArgumentException e) {
            ZenkaiSMPUtilities.LOGGER.warn("Unknown quality in the saved settings", e);
        }
        s.qualityMode = "";
        s.qualityBefore = null;
        show(mc, Shaders.set(before.shaders));
    }

    private static QualitySettings.Before remember(Options options) {
        QualitySettings.Before before = new QualitySettings.Before();
        before.chunks = options.renderDistance().get();
        before.blend = options.biomeBlendRadius().get();
        before.entities = options.entityDistanceScaling().get();
        before.entityShadows = options.entityShadows().get();
        before.clouds = options.cloudStatus().get().name();
        before.graphics = options.graphicsMode().get().name();
        before.particles = options.particles().get().name();
        before.shaders = Shaders.on();
        return before;
    }

    static void show(Minecraft mc, boolean reloaded) {
        if (!reloaded && mc.level != null) mc.levelRenderer.allChanged();
        mc.options.save();
        Settings.get().save();
    }

    // ------------------------------------------------------------------ search

    /** Tries several view distances on the spot, and keeps the farthest one that stays smooth. */
    static void search(Minecraft mc) {
        if (searching() || settings().qualityMode.isEmpty() || mc.level == null) return;
        ladder = QualityLogic.steps(settings().qualityMode);
        AVERAGES.clear();
        rung = ticks = 0;
        kept = mc.options.renderDistance().get();
        cap = mc.options.framerateLimit().get();
        vsync = mc.options.enableVsync().get();
        // Without a limit: what matters is what is left in reserve.
        mc.options.framerateLimit().set(NO_LIMIT);
        mc.options.enableVsync().set(false);
        mc.options.renderDistance().set(ladder.get(0));
    }

    static void halt(Minecraft mc) {
        if (searching()) finish(mc, kept);
    }

    private static void finish(Minecraft mc, int chunks) {
        ladder = null;
        measuring = false;
        mc.options.framerateLimit().set(cap);
        mc.options.enableVsync().set(vsync);
        mc.options.renderDistance().set(chunks);
        mc.options.save();
    }

    public static void frame() {
        long now = System.nanoTime();
        if (measuring && last != 0) FRAMES.add(now - last);
        last = now;
    }

    public static void tick(Minecraft mc) {
        if (next != null && --delay <= 0) {
            Runnable now = next;
            next = null;
            now.run();
        }
        if (!searching()) return;
        if (mc.level == null || mc.player == null) {
            finish(mc, kept);
            return;
        }
        // A menu or another window would measure something else.
        if (mc.screen != null || !mc.isWindowActive()) {
            measuring = false;
            ticks = Math.min(ticks, SETTLE_TICKS - 20);
            return;
        }
        if (++ticks == SETTLE_TICKS) {
            FRAMES.clear();
            last = 0;
            measuring = true;
        }
        mc.gui.setOverlayMessage(Ui.text(L.t("Searching your settings: %s/%s. Stay where you are, about a minute.")
                .formatted(rung + 1, ladder.size())), false);
        if (ticks < SETTLE_TICKS + MEASURE_TICKS) return;
        measuring = false;
        ticks = 0;
        int aim = QualityLogic.aim(settings().qualityMode);
        double average = FRAMES.average();
        AVERAGES.add(average);
        ZenkaiSMPUtilities.LOGGER.info("Quality: {} chunks, {} FPS, slowest {}", ladder.get(rung), Math.round(average), Math.round(FRAMES.low()));
        if (average >= aim && rung + 1 < ladder.size()) {
            mc.options.renderDistance().set(ladder.get(++rung));
            return;
        }
        int best = QualityLogic.best(AVERAGES, aim), chunks = ladder.get(best);
        long fps = Math.round(AVERAGES.get(best));
        finish(mc, chunks);
        mc.player.displayClientMessage(Ui.text("[Zenkai] " + L.t("Settings found: %s chunks of view distance, %s FPS here.").formatted(chunks, fps)), false);
        if (fps >= aim) return;
        mc.player.displayClientMessage(Ui.text("[Zenkai] " + (Shaders.on() ? L.t("It is the lightest, with your shader. Without it, you would have many more FPS.")
                : QualityLogic.PRETTY.equals(settings().qualityMode) ? L.t("It is the lightest one. Fluid will be faster.")
                : L.t("It is the lightest one already."))), false);
    }

    /** Two frames later: a shader freezes the image while it loads, and the message must be on the screen before. */
    static void soon(Runnable work) {
        next = work;
        delay = 3;
    }

    private static Runnable next;
    private static int delay;
}
