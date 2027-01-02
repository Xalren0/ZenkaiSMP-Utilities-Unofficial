package fr.zenkaismputilities.session;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexSorting;
import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.combat.FarmFocus;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.item.VaultRun;
import fr.zenkaismputilities.menu.ConfigScreen;
import fr.zenkaismputilities.mixin.MouseAccess;
import fr.zenkaismputilities.ui.Ui;
import fr.zenkaismputilities.wheel.WheelScreen;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.ForgeHooksClient;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.joml.Matrix4f;

/**
 * Sleep mode, started by its button in the menu: the world is no longer drawn, only a black screen with what is going on, and the
 * processor and the memory go to the other programs. The ticks of the game do not change: connection, farm autoclick of the server,
 * vaults and alerts go on at the same speed. Escape ends it, whatever is open.
 */
public final class SleepMode {
    private SleepMode() {}

    /** Two frames per tick: with fewer, ticks would leave in groups and hits would be lost. */
    public static final int RATE = 40;
    private static final int TITLE = 0xFFFFC04D, MOST_KINDS = 6;

    private static boolean on, asleep;
    private static long started, drawnAt, cleanAt;
    private static double money, tp;

    public static boolean asleep() {
        return asleep;
    }

    public static void start() {
        on = true;
        Minecraft.getInstance().setScreen(null);
    }

    public static void stop() {
        on = false;
    }

    /** At the very bottom right of the menu of the mod. */
    @SubscribeEvent
    public static void onMenu(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof ConfigScreen menu) || Minecraft.getInstance().player == null
                || !Settings.get().general.sleepButton) return;
        String name = L.t("Sleep mode");
        int w = Ui.width(name) + 16;
        event.addListener(new Ui.Btn(menu.width - w - 4, menu.height - 20, w, name, "", SleepMode::start));
    }

    public static void tick(Minecraft mc) {
        if (asleep && mc.player != null) SleepOrbs.tick(mc.player);
    }

    /** Before each frame. True: nothing but our screen is to be drawn. */
    public static boolean frame(Minecraft mc) {
        try {
            return step(mc);
        } catch (RuntimeException | LinkageError e) {
            fail(e);
            return false;
        }
    }

    /** Nobody is to stay in front of a black screen: at the first error, the game comes back. */
    private static void fail(Throwable e) {
        ZenkaiSMPUtilities.LOGGER.error("Sleep mode stopped", e);
        on = false;
        asleep = false;
        started = 0;
        mouse(Minecraft.getInstance());
        SleepCores.back();
    }

    /** Pointer free during the sleep, given back to the game after it. */
    private static void mouse(Minecraft mc) {
        if (mc.screen != null) return;
        if (asleep) {
            mc.mouseHandler.releaseMouse();
            mc.mouseHandler.grabMouse();
        } else if (mc.isWindowActive()) {
            ((MouseAccess) mc.mouseHandler).zenkaismp$grabbed(false);
            mc.mouseHandler.grabMouse();
        } else FarmFocus.left(mc);
    }

    /** A press of the mouse. True: it is not for the game. */
    public static boolean click() {
        if (!asleep) return false;
        Minecraft mc = Minecraft.getInstance();
        if (over(mc, mouseX(mc), mouseY(mc))) {
            stop();
            return true;
        }
        return mc.screen == null;
    }

    private static int mouseX(Minecraft mc) {
        return (int) (mc.mouseHandler.xpos() * mc.getWindow().getGuiScaledWidth() / Math.max(1, mc.getWindow().getScreenWidth()));
    }

    private static int mouseY(Minecraft mc) {
        return (int) (mc.mouseHandler.ypos() * mc.getWindow().getGuiScaledHeight() / Math.max(1, mc.getWindow().getScreenHeight()));
    }

    private static int buttonWidth() {
        return L.game(() -> Ui.width(L.t("Stop the sleep mode")) + 16);
    }

    /** Stop button, at the top right. */
    private static boolean over(Minecraft mc, int x, int y) {
        int right = mc.getWindow().getGuiScaledWidth() - 6;
        return x >= right - buttonWidth() && x < right && y >= 6 && y < 24;
    }

    private static boolean step(Minecraft mc) {
        long now = System.currentTimeMillis();
        if (mc.player == null) on = false;
        // Left open by the Alt of an Alt+Tab: nobody sees them.
        if (asleep && (mc.screen instanceof WheelScreen || mc.screen instanceof ConfigScreen || mc.screen instanceof PauseScreen)) mc.setScreen(null);
        boolean sleep = on && mc.player != null && mc.level != null && mc.getOverlay() == null && !mc.player.isDeadOrDying()
                && !(mc.screen instanceof ReceivingLevelScreen);
        if (sleep != asleep) {
            asleep = sleep;
            if (sleep) {
                // A change of lobby only interrupts it: the totals go on.
                if (started == 0) begin(mc.player, now);
                drawnAt = now;
                cleanAt = now + SleepLogic.SETTLE;
                SleepCores.leave();
            } else SleepCores.back();
            mouse(mc);
        }
        if (!on && started != 0) {
            ZenkaiSMPUtilities.LOGGER.info("Sleep mode: over after {}", SleepLogic.time(now - started));
            started = 0;
        }
        if (!asleep) return false;
        if (now >= cleanAt) {
            cleanAt = now + SleepLogic.CLEAN;
            // The garbage collector of the modpack works beside the game, without a pause, and then gives the free memory back.
            System.gc();
        }
        if (now - drawnAt < SleepLogic.REAL) return true;
        drawnAt = now;
        return false;
    }

    private static void begin(LocalPlayer player, long now) {
        started = now;
        money = Session.money.gained;
        tp = Session.tp.gained;
        SleepOrbs.start(player);
        ZenkaiSMPUtilities.LOGGER.info("Sleep mode: on");
    }

    // ------------------------------------------------------------------ screen

    /** Same preparation as the game for its interface, at the very end of its drawing. */
    public static void draw(Minecraft mc, float partialTick) {
        Window window = mc.getWindow();
        if (!asleep || mc.player == null || window.getWidth() <= 0 || window.getHeight() <= 0) return;
        RenderSystem.viewport(0, 0, window.getWidth(), window.getHeight());
        RenderSystem.clear(256, Minecraft.ON_OSX);
        float scale = (float) window.getGuiScale(), far = ForgeHooksClient.getGuiFarPlane();
        RenderSystem.setProjectionMatrix(new Matrix4f().setOrtho(0, window.getWidth() / scale, window.getHeight() / scale, 0, 1000, far),
                VertexSorting.ORTHOGRAPHIC_Z);
        PoseStack view = RenderSystem.getModelViewStack();
        view.pushPose();
        view.setIdentity();
        view.translate(0, 0, 1000 - far);
        RenderSystem.applyModelViewMatrix();
        Lighting.setupFor3DItems();
        GuiGraphics g = new GuiGraphics(mc, mc.renderBuffers().bufferSource());
        try {
            int w = window.getGuiScaledWidth(), h = window.getGuiScaledHeight();
            int mx = mouseX(mc), my = mouseY(mc);
            g.fill(0, 0, w, h, 0xFF000000);
            L.game(() -> {
                lines(mc, mc.player, g, w);
                return null;
            });
            int bw = buttonWidth();
            g.fill(w - 6 - bw, 6, w - 6, 24, over(mc, mx, my) ? 0xFF6B4A12 : 0xFF2A2A34);
            Ui.center(g, L.game(() -> L.t("Stop the sleep mode")), w - 6 - bw / 2, 11, bw - 4, TITLE);
            mc.gui.getChat().render(g, mc.gui.getGuiTicks(), mx, my);
            g.flush();
            if (mc.screen instanceof ChatScreen chat) chat.render(g, mx, my, partialTick);
        } catch (RuntimeException | LinkageError e) {
            fail(e);
        } finally {
            g.flush();
            view.popPose();
            RenderSystem.applyModelViewMatrix();
        }
    }

    private static void lines(Minecraft mc, LocalPlayer player, GuiGraphics g, int w) {
        int x = w / 2, y = 30, room = w - 16;
        Ui.center(g, L.t("SLEEP MODE"), x, y, room, TITLE);
        Ui.center(g, L.t("The game goes on without its picture. Escape: stop. The chat still works."), x, y += 14, room, Ui.MUTED);
        long now = System.currentTimeMillis();
        Ui.center(g, (FarmFocus.clicking() ? L.t("Farming for %s") : L.t("Asleep for %s, farm autoclick off"))
                .formatted(SleepLogic.time(now - started)), x, y += 18, room, Ui.TEXT);
        Ui.center(g, L.t("Earned: $%s and %s TP").formatted(SessionLogic.amount(Math.max(0, Session.money.gained - money)),
                SessionLogic.amount(Math.max(0, Session.tp.gained - tp))), x, y += 12, room, Ui.TEXT);
        y = orbs(g, x, y, room);
        int life = Math.min(100, (int) Math.ceil(100 * player.getHealth() / Math.max(1, player.getMaxHealth()))), free = 0;
        for (ItemStack stack : player.getInventory().items) if (stack.isEmpty()) free++;
        Ui.center(g, L.t("Health: %s%%, free slots: %s").formatted(life, free), x, y += 12, room, Ui.TEXT);
        Ui.center(g, VaultRun.running() ? L.t("Auto vault: storing") : Settings.get().item.vaultOn ? L.t("Auto vault: on")
                : L.t("Auto vault: off"), x, y += 12, room, Ui.TEXT);
        if (mc.screen != null && !(mc.screen instanceof ChatScreen)) Ui.center(g, L.t("A window is open in the game."), x, y + 14, room, TITLE);
    }

    private static int orbs(GuiGraphics g, int x, int y, int room) {
        List<SleepOrbs.Kind> kinds = SleepOrbs.KINDS.values().stream().filter(k -> k.gained > 0)
                .sorted((a, b) -> Integer.compare(b.gained, a.gained)).toList();
        int count = 0;
        double worth = 0;
        for (SleepOrbs.Kind kind : kinds) {
            count += kind.gained;
            worth += kind.gained * kind.worth;
        }
        Ui.center(g, worth > 0 ? L.t("Orbs: %s, worth %s TP").formatted(count, SessionLogic.amount(worth)) : L.t("Orbs: %s").formatted(count),
                x, y += 12, room, TITLE);
        for (SleepOrbs.Kind kind : kinds.subList(0, Math.min(MOST_KINDS, kinds.size()))) {
            Ui.center(g, kind.gained + "x " + kind.name, x, y += 11, room, Ui.TEXT);
        }
        return y;
    }
}
