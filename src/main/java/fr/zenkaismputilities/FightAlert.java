package fr.zenkaismputilities;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayDeque;
import java.util.Deque;

/** Grande annonce et son quand un combat (Money Tournament, Noël) redevient disponible. */
public final class FightAlert {
    private FightAlert() {}

    private static final double SHOWN = 9;
    private static final FightLogic LOGIC = new FightLogic();
    /** Annonces en attente : la première est à l'écran. */
    private static final Deque<String> QUEUE = new ArrayDeque<>();
    private static double elapsed;
    private static long last;

    /** Titres du modpack : sans eux, un bandeau du mod. */
    private static final ResourceLocation MONEY = new ResourceLocation("zenkaiextra", "textures/gui/torneiomoney/title-money-tournament.png"),
            CHRISTMAS = new ResourceLocation("zenkaiextra", "textures/gui/natal/title-christmas.png");
    private static Boolean moneyArt, christmasArt;

    /** Avant tout filtre : la ligne est lue telle que le serveur l'envoie. */
    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void onChat(ClientChatReceivedEvent event) {
        String started = LOGIC.read(event.getMessage().getString(), System.currentTimeMillis(), Settings.get().fightReady);
        if (started == null) return;
        // Déjà reparti au combat : son annonce ne sert plus.
        if (started.equals(QUEUE.peek())) elapsed = 0;
        QUEUE.remove(started);
        MoneyTrip.stop();
    }

    static boolean fighting() {
        return LOGIC.fighting(System.currentTimeMillis());
    }

    private static boolean wanted(Settings s, String key) {
        return FightLogic.MENTAL.equals(key) ? s.mentalAlert : s.fightAlert;
    }

    /** Déjà reparti : son annonce ne sert plus. */
    static void forget(String key) {
        if (key.equals(QUEUE.peek())) elapsed = 0;
        QUEUE.remove(key);
    }

    static void tick(Minecraft mc) {
        // Hors du jeu, l'annonce attend le retour.
        if (mc.player == null) return;
        Settings s = Settings.get();
        String first = QUEUE.peek();
        QUEUE.removeIf(k -> !wanted(s, k));
        if (first != null && !first.equals(QUEUE.peek())) elapsed = 0;
        if (s.fightReady.isEmpty()) return;
        long now = System.currentTimeMillis();
        Long mental = s.fightReady.get(FightLogic.MENTAL);
        // Le délai peut finir pendant l'entraînement : l'annonce attend la sortie.
        if (mental != null && mental <= now && now - mental <= FightLogic.LATE_MS && MentalTimer.inside()) s.fightReady.put(FightLogic.MENTAL, now + 1000);
        String key = FightLogic.due(s.fightReady, now);
        if (FightLogic.MONEY.equals(key)) MoneyTrip.due();
        if (FightLogic.MENTAL.equals(key)) MentalTimer.due();
        if (key == null || !wanted(s, key)) return;
        QUEUE.remove(key);
        if (QUEUE.isEmpty()) elapsed = 0;
        QUEUE.add(key);
        Sfx.play(Sfx.Slot.ALERT);
        // Jeu en arrière-plan : son icône clignote dans la barre des tâches.
        if (!mc.isWindowActive()) GLFW.glfwRequestWindowAttention(mc.getWindow().getWindow());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onHud(RenderGuiEvent.Post event) {
        if (Minecraft.getInstance().screen == null) show(event.getGuiGraphics());
    }

    /** Aussi par-dessus les menus, sauf le mode photo : l'annonce attend sa fin. */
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
        // Fenêtre en arrière-plan : l'annonce reste affichée jusqu'au retour du joueur.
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
        HudEraser.drawingOwn = true;
        g.pose().pushPose();
        g.pose().translate(0, 0, 1000);
        HudAlpha.begin(g, Announce.alpha());
        if (elapsed < 4.5) glow(g, w, h, color(key), 0.5 + 0.5 * Math.sin(elapsed * 7));
        banner(g, key, w / 2, (int) (-80 + (80 + h / 8.0) * slide), (float) Announce.scale() * Math.min(1.5f, (w - 24) / 240f), elapsed);
        HudAlpha.end(g);
        g.pose().popPose();
        g.flush();
        HudEraser.drawingOwn = false;
    }

    private static int color(String key) {
        return FightLogic.CHRISTMAS.equals(key) && !Theme.on() ? 0xE8402E : Ui.ORANGE & 0xFFFFFF;
    }

    /** Bords de l'écran qui pulsent : visibles du coin de l'œil, sans gêner le jeu. */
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
        return L.t("Event fight", "Combat d'événement");
    }

    /** Titre du serveur au-dessus d'un panneau ; sert aussi au dessin de la première configuration. */
    static void banner(GuiGraphics g, String key, int cx, int y, float scale, double time) {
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
        // Le texte respire doucement pour attirer l'œil.
        float beat = 1.25f + 0.05f * (float) Math.sin(time * 7);
        g.pose().pushPose();
        g.pose().translate(0, 45, 0);
        g.pose().scale(beat, beat, 1f);
        Ui.center(g, mental ? L.t("You can train again!", "Tu peux t'y remettre !") : L.t("You can fight again!", "Tu peux recombattre !"), 0, -4, 130, Ui.VALUE);
        g.pose().popPose();
        String icon = christmas ? "minecraft:snowball" : money ? "minecraft:gold_ingot" : mental ? "minecraft:ender_eye" : "minecraft:iron_sword";
        g.renderItem(Ui.icon(icon), -106, 37);
        g.renderItem(Ui.icon(icon), 90, 37);
        g.pose().popPose();
    }
}
