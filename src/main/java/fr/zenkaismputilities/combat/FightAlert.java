package fr.zenkaismputilities.combat;

import com.mojang.blaze3d.systems.RenderSystem;
import fr.zenkaismputilities.camera.PhotoMode;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.hud.Announce;
import fr.zenkaismputilities.hud.HudAlpha;
import fr.zenkaismputilities.hud.HudEraser;
import fr.zenkaismputilities.market.Market;
import fr.zenkaismputilities.travel.MoneyTrip;
import fr.zenkaismputilities.ui.Sfx;
import fr.zenkaismputilities.ui.Theme;
import fr.zenkaismputilities.ui.Ui;
import java.util.ArrayDeque;
import java.util.Deque;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.lwjgl.glfw.GLFW;

/** Large banner and sound when a fight (Money Tournament, Christmas) becomes available again. */
public final class FightAlert {
    private FightAlert() {}

    private static final double SHOWN = 9;
    private static final FightLogic LOGIC = new FightLogic();
    /** Pending banners: the first one is on screen. */
    private static final Deque<String> QUEUE = new ArrayDeque<>();
    private static double elapsed;
    private static long last;

    /** Titles of the modpack: without them, a banner of the mod. */
    private static final ResourceLocation MONEY = new ResourceLocation("zenkaiextra", "textures/gui/torneiomoney/title-money-tournament.png"),
            CHRISTMAS = new ResourceLocation("zenkaiextra", "textures/gui/natal/title-christmas.png");
    private static Boolean moneyArt, christmasArt;

    /** Before any filter: the line is read as the server sent it. */
    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void onChat(ClientChatReceivedEvent event) {
        String started = LOGIC.read(event.getMessage().getString(), System.currentTimeMillis(), Settings.get().combat.fightReady);
        if (started == null) return;
        // Already back in the fight: its banner is useless.
        if (started.equals(QUEUE.peek())) elapsed = 0;
        QUEUE.remove(started);
        MoneyTrip.stop();
    }

    public static boolean fighting() {
        return LOGIC.fighting(System.currentTimeMillis());
    }

    private static boolean wanted(Settings s, String key) {
        return FightLogic.MENTAL.equals(key) ? s.combat.mentalAlert : s.combat.fightAlert;
    }

    /** Already gone: its banner is useless. */
    static void forget(String key) {
        if (key.equals(QUEUE.peek())) elapsed = 0;
        QUEUE.remove(key);
    }

    public static void tick(Minecraft mc) {
        // Outside the game, the banner waits for the return.
        if (mc.player == null) return;
        Settings s = Settings.get();
        String first = QUEUE.peek();
        QUEUE.removeIf(k -> !wanted(s, k));
        if (first != null && !first.equals(QUEUE.peek())) elapsed = 0;
        if (s.combat.fightReady.isEmpty()) return;
        long now = System.currentTimeMillis();
        Long mental = s.combat.fightReady.get(FightLogic.MENTAL);
        // The cooldown may end during the training: the banner waits for the exit.
        if (mental != null && mental <= now && now - mental <= FightLogic.LATE_MS && MentalTimer.inside())
            s.combat.fightReady.put(FightLogic.MENTAL, now + 1000);
        String key = FightLogic.due(s.combat.fightReady, now);
        if (FightLogic.MONEY.equals(key)) MoneyTrip.due();
        if (FightLogic.MENTAL.equals(key)) MentalTimer.due();
        if (key == null || !wanted(s, key)) return;
        QUEUE.remove(key);
        if (QUEUE.isEmpty()) elapsed = 0;
        QUEUE.add(key);
        Sfx.play(Sfx.Slot.ALERT);
        // Game in the background: its icon flashes in the taskbar.
        if (!mc.isWindowActive()) GLFW.glfwRequestWindowAttention(mc.getWindow().getWindow());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onHud(RenderGuiEvent.Post event) {
        if (Minecraft.getInstance().screen == null) show(event.getGuiGraphics());
    }

    /** Over menus as well, except photo mode: the banner waits for its end. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onScreen(ScreenEvent.Render.Post event) {
        show(event.getGuiGraphics());
    }

    private static void show(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        String key = QUEUE.peek();
        if (key == null || mc.player == null || PhotoMode.active()) return;
        long now = System.nanoTime();
        double dt = Math.min(0.1, (now - last) / 1.0e9);
        last = now;
        elapsed += dt;
        // Window in the background: the banner stays until the player returns.
        if (!mc.isWindowActive()) elapsed = Math.min(elapsed, 1);
        if (elapsed >= SHOWN) {
            elapsed = 0;
            QUEUE.poll();
            return;
        }
        if (Announce.invisible()) return;
        int w = g.guiWidth(), h = g.guiHeight();
        double in = Math.min(1, elapsed / 0.35), out = Math.min(1, (SHOWN - elapsed) / 0.35);
        double k = 1 - Math.pow(1 - in, 3), slide = k * out;
        boolean ours = HudEraser.beginOwn();
        g.pose().pushPose();
        g.pose().translate(0, 0, 1000);
        HudAlpha.begin(g, Announce.alpha());
        if (elapsed < 4.5) glow(g, w, h, color(key), 0.5 + 0.5 * Math.sin(elapsed * 7));
        banner(g, key, w / 2, (int) (-80 + (80 + h / 8.0) * slide), (float) Announce.scale() * Math.min(1.5f, (w - 24) / 240f), elapsed);
        HudAlpha.end(g);
        g.pose().popPose();
        g.flush();
        HudEraser.endOwn(ours);
    }

    private static int color(String key) {
        return FightLogic.CHRISTMAS.equals(key) && !Theme.on() ? 0xE8402E : Ui.ORANGE & 0xFFFFFF;
    }

    /** Pulsing screen edges: visible from the corner of the eye, without getting in the way. */
    private static void glow(GuiGraphics g, int w, int h, int color, double pulse) {
        int alpha = (int) (0xB0 * pulse), size = 26;
        if (alpha < 4) return;
        g.fillGradient(0, 0, w, size, alpha << 24 | color, color);
        g.fillGradient(0, h - size, w, h, color, alpha << 24 | color);
        for (int i = 0; i < size; i++) {
            int c = alpha * (size - i) / size << 24 | color;
            g.fill(i, 0, i + 1, h, c);
            g.fill(w - i - 1, 0, w - i, h, c);
        }
    }

    private static boolean art(ResourceLocation id) {
        return Minecraft.getInstance().getResourceManager().getResource(id).isPresent();
    }

    private static String title(String key) {
        if (FightLogic.MONEY.equals(key)) return "Money Tournament";
        if (FightLogic.CHRISTMAS.equals(key)) return "Christmas";
        if (FightLogic.MENTAL.equals(key)) return "Mental Training";
        return L.t("Event fight");
    }

    /** Server title above a panel; also used by the drawing of the first setup. */
    public static void banner(GuiGraphics g, String key, int cx, int y, float scale, double time) {
        if (moneyArt == null) {
            moneyArt = art(MONEY);
            christmasArt = art(CHRISTMAS);
        }
        boolean money = FightLogic.MONEY.equals(key), christmas = FightLogic.CHRISTMAS.equals(key), mental = FightLogic.MENTAL.equals(key);
        int accent = 0xFF000000 | color(key);
        g.pose().pushPose();
        g.pose().translate(cx, y, 0);
        g.pose().scale(scale, scale, 1f);
        g.fill(-113, 23, 113, 58, 0xFF000000);
        Market.box(g, -112, 24, 224, 33, Market.PANEL, accent);
        g.fill(-111, 25, 111, 26, 0x40FFFFFF);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        if (money && moneyArt) g.blit(MONEY, -115, 0, 0f, 0f, 230, 34, 230, 34);
        else if (christmas && christmasArt) g.blit(CHRISTMAS, -67, 0, 0f, 0f, 134, 34, 134, 34);
        else Ui.banner(g, 0, 11, 200, title(key));
        // The text breathes gently to catch the eye.
        float beat = 1.25f + 0.05f * (float) Math.sin(time * 7);
        g.pose().pushPose();
        g.pose().translate(0, 45, 0);
        g.pose().scale(beat, beat, 1f);
        Ui.center(g, mental ? L.t("You can train again!") : L.t("You can fight again!"), 0, -4, 130, Ui.VALUE);
        g.pose().popPose();
        String icon = christmas ? "minecraft:snowball" : money ? "minecraft:gold_ingot" : mental ? "minecraft:ender_eye" : "minecraft:iron_sword";
        g.renderItem(Ui.icon(icon), -106, 37);
        g.renderItem(Ui.icon(icon), 90, 37);
        g.pose().popPose();
    }
}
