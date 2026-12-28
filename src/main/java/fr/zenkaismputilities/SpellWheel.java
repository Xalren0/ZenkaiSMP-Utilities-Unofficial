package fr.zenkaismputilities;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Roue des techniques : tenir une touche, un petit geste de souris, et la technique placée dans cet emplacement part. Ce n'est
 * pas un écran, donc le joueur continue de se battre et de bouger. Rien n'est envoyé d'ici : DragonMineZ croit seulement que la
 * touche de l'emplacement est tenue, et garde toutes ses vérifications.
 */
public final class SpellWheel {
    private SpellWheel() {}

    private static final String DMZ = "com.dragonminez.common.stats.";
    private static final int INNER = 27, OUTER = 84;
    /** Hors du geste rapide, le pointeur parcourt toute la roue : unités de dessin pour un geste complet. */
    private static final int TRAVEL = 60;

    /** Une technique équipée. lines : son nom, sur une ou deux lignes. */
    static final class Spell {
        final int slot, own;
        final String id;
        final String name;
        final List<String> lines;
        int synced;
        long syncedAt;

        Spell(int slot, String id, String name, int color) {
            this.slot = slot;
            this.id = id;
            own = color & 0xFFFFFF;
            this.name = name;
            lines = lines(name);
        }

        /** Couleur choisie pour ce sort, sinon celle de la roue, sinon la sienne. */
        int color(Settings s, Theme.Look look, double angle) {
            Integer mine = id.isEmpty() ? null : s.spellColors.get(id);
            return mine != null ? visible(mine) : look != null ? WheelSkin.bright(s.spellStyle, look, angle) : own;
        }

        /** Le serveur n'envoie le temps restant que par moments : entre deux, on compte ici. */
        double left(long now) {
            return synced <= 0 ? 0 : Math.max(0, synced / 20.0 - (now - syncedAt) / 1000.0);
        }
    }

    private enum Phase { IDLE, AIM, ARMED, CAST, DONE }

    private static boolean searched, broken, hooked;
    private static Method status, created, techniques, equipped, unlocked, name, cooldowns, cooldown, color;
    private static Class<?> ki, strike;
    private static Field charging;

    private static Phase phase = Phase.IDLE;
    private static List<Spell> spells = List.of();
    private static double x, y;
    private static int aimed = -1;
    private static long openedAt, castAt, movedAt;
    /** Emplacement dont la touche est tenue pour DragonMineZ, -1 si aucun. */
    private static int pressed = -1;
    private static int polls;
    private static String note = "";
    /** Touche tenue : la sienne, ou celle des raccourcis si le joueur vient de là avec la molette. */
    private static KeyMapping key = ClientEvents.SPELLS;
    /** Clic gauche encore tenu, quand la roue se joue au clic. */
    private static boolean clicking, muted;

    private static List<String> lines(String name) {
        int middle = name.length() / 2, cut = -1;
        for (int i = 0; i < name.length(); i++) {
            if (name.charAt(i) == ' ' && (cut < 0 || Math.abs(i - middle) < Math.abs(cut - middle))) cut = i;
        }
        return cut < 0 || name.length() < 9 ? List.of(name) : List.of(name.substring(0, cut), name.substring(cut + 1));
    }

    private static void search() {
        searched = true;
        try {
            Class<?> stats = Class.forName(DMZ + "StatsData"), data = Class.forName(DMZ + "techniques.TechniqueData");
            status = stats.getMethod("getStatus");
            created = status.getReturnType().getMethod("isHasCreatedCharacter");
            techniques = stats.getMethod("getTechniques");
            equipped = techniques.getReturnType().getMethod("getEquippedSlots");
            unlocked = techniques.getReturnType().getMethod("getUnlockedTechniques");
            name = data.getMethod("getName");
            cooldowns = stats.getMethod("getCooldowns");
            cooldown = cooldowns.getReturnType().getMethod("getCooldown", String.class);
            ki = Class.forName(DMZ + "techniques.KiAttackData");
            strike = Class.forName(DMZ + "techniques.StrikeAttackData");
            color = ki.getMethod("getColorExterior");
        } catch (ReflectiveOperationException | LinkageError e) {
            fail(e);
            return;
        }
        try {
            charging = Reflect.field(Class.forName("com.dragonminez.client.events.ClientStatsEvents"), "activeChargeSlot");
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            charging = null;
        }
    }

    private static void fail(Throwable why) {
        broken = true;
        phase = Phase.IDLE;
        pressed = -1;
        ZenkaiSMPUtilities.LOGGER.warn("DragonMineZ techniques unreadable, the spell wheel stays closed", why);
    }

    private static Object data(LocalPlayer player) throws ReflectiveOperationException {
        Object data = Reflect.stats(player);
        return data == null || !(boolean) created.invoke(status.invoke(data)) ? null : data;
    }

    private static List<Spell> read(LocalPlayer player) throws ReflectiveOperationException {
        return read(player, null);
    }

    /** Les sorts équipés, ou ceux d'un préset. */
    private static List<Spell> read(LocalPlayer player, String[] preset) throws ReflectiveOperationException {
        List<Spell> list = new ArrayList<>();
        Object data = data(player);
        if (data == null) return list;
        Object mine = techniques.invoke(data);
        String[] ids = preset != null ? preset : (String[]) equipped.invoke(mine);
        Map<?, ?> known = (Map<?, ?>) unlocked.invoke(mine);
        for (int i = 0; i < ids.length && i < 8; i++) {
            Object technique = ids[i] == null || ids[i].isEmpty() ? null : known.get(ids[i]);
            if (technique == null) continue;
            String raw = (String) name.invoke(technique);
            String shown = raw.contains(".") ? Component.translatable(raw).getString() : raw;
            int tint = ki.isInstance(technique) ? visible((int) color.invoke(technique)) : strike.isInstance(technique) ? 0xFF7A3C : 0x45D6B8;
            list.add(new Spell(i, ids[i], shown, tint));
        }
        wait(data, list);
        return list;
    }

    /** Un ki noir serait invisible sur la roue. */
    private static int visible(int color) {
        int most = Math.max(color >> 16 & 255, Math.max(color >> 8 & 255, color & 255));
        return most >= 110 ? color : Theme.mix(color, 0xFFFFFF, 0.45);
    }

    private static void wait(Object data, List<Spell> list) throws ReflectiveOperationException {
        Object all = cooldowns.invoke(data);
        long now = System.currentTimeMillis();
        for (Spell spell : list) {
            int left = (int) cooldown.invoke(all, "TechniqueCooldown_" + spell.id);
            if (left == spell.synced) continue;
            spell.synced = left;
            spell.syncedAt = now;
        }
    }

    /** À chaque image : la roue s'ouvre et se ferme avec la touche, sans attendre un tick. */
    static void frame(Minecraft mc) {
        if (broken || phase == Phase.IDLE && ClientEvents.SPELLS.isUnbound()) return;
        LocalPlayer player = mc.player;
        if (phase == Phase.IDLE) key = ClientEvents.SPELLS;
        boolean held = ClientEvents.held(key), charging = keeps();
        long now = System.currentTimeMillis();
        if (player == null || mc.screen != null || !mc.isWindowActive() || player.isDeadOrDying() || player.isSpectator() || PhotoMode.active()) {
            // Une touche encore tenue à la fermeture d'un menu n'ouvre pas la roue.
            phase = held ? Phase.DONE : Phase.IDLE;
            pressed = -1;
            return;
        }
        switch (phase) {
            case IDLE -> {
                if (held) open(player, now);
            }
            case AIM, ARMED -> {
                if (held) {
                    // Choix fait : le joueur vise et bouge librement, la technique attend le relâchement ou le clic.
                    if (phase == Phase.AIM && !flick() && aimed >= 0 && now - movedAt > SpellLogic.REST_MS) phase = Phase.ARMED;
                    return;
                }
                if (!Settings.get().spellInstant && !Settings.get().spellClick && aimed >= 0) cast(aimed, now);
                else phase = Phase.IDLE;
            }
            case CAST -> {
                boolean late = polls == 0 && now - castAt > SpellLogic.WAIT_MS;
                if (late && !hooked) hint(L.t("DragonMineZ changed: the spell wheel cannot cast.", "DragonMineZ a changé : la roue des techniques ne peut plus lancer."));
                if (late || !charging && polls >= SpellLogic.POLLS) {
                    pressed = -1;
                    phase = held ? Phase.DONE : Phase.IDLE;
                }
            }
            case DONE -> {
                if (!held) phase = Phase.IDLE;
            }
        }
    }

    /** Vrai si la technique part pendant le geste, sans attendre un relâchement ni un clic. */
    private static boolean flick() {
        Settings s = Settings.get();
        return s.spellInstant && !s.spellClick;
    }

    /** Techniques équipées en ce moment, pour l'écran de leurs couleurs. */
    static List<Spell> mine() {
        if (!searched) search();
        LocalPlayer player = Minecraft.getInstance().player;
        if (broken || player == null) return List.of();
        try {
            return read(player);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return List.of();
        }
    }

    /** Les 8 emplacements du menu DragonMineZ, vides compris ; null s'ils sont illisibles. */
    static String[] slots() {
        if (!searched) search();
        LocalPlayer player = Minecraft.getInstance().player;
        if (broken || player == null) return null;
        try {
            Object data = data(player);
            if (data == null) return null;
            String[] ids = ((String[]) equipped.invoke(techniques.invoke(data))).clone();
            for (int i = 0; i < ids.length; i++) if (ids[i] == null) ids[i] = "";
            return ids.length < 8 ? null : ids;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    /** Les sorts d'un préset que le joueur possède, pour les dessiner. */
    static List<Spell> preview(List<String> ids) {
        if (!searched) search();
        LocalPlayer player = Minecraft.getInstance().player;
        if (broken || player == null) return List.of();
        try {
            return read(player, ids.toArray(new String[0]));
        } catch (ReflectiveOperationException | RuntimeException e) {
            return List.of();
        }
    }

    /** Nom d'un sort que le joueur possède, sinon null. */
    static String title(String id) {
        List<Spell> found = preview(List.of(id));
        return found.isEmpty() ? null : found.get(0).name;
    }

    static boolean casting() {
        return phase == Phase.CAST || pressed >= 0;
    }

    /** Ce qui charge la technique : le clic si la roue se joue au clic, sinon la touche de la roue. */
    private static boolean keeps() {
        return Settings.get().spellClick ? clicking : ClientEvents.held(key);
    }

    /** Pour la molette d'une autre roue : celle-ci n'existe que si le joueur lui a donné une touche. */
    static boolean available() {
        return !broken && !ClientEvents.SPELLS.isUnbound();
    }

    /** Ouverte à la molette depuis les raccourcis, dont la touche reste tenue. */
    static void take(KeyMapping from) {
        key = from;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) open(mc.player, System.currentTimeMillis());
    }

    /** Molette pendant que la roue est ouverte : vers les raccourcis. */
    static boolean scrolled(double delta) {
        if (phase != Phase.AIM) return false;
        phase = Phase.DONE;
        Minecraft.getInstance().setScreen(new WheelScreen(key, delta < 0 ? 0 : Settings.get().wheels.size() - 1));
        return true;
    }

    /** Clic gauche : il choisit la part au lieu de frapper. */
    @SubscribeEvent
    public static void onClick(InputEvent.MouseButton.Pre event) {
        // Clic droit : le choix est repris depuis le centre.
        if (event.getButton() == GLFW.GLFW_MOUSE_BUTTON_RIGHT && event.getAction() == GLFW.GLFW_PRESS && phase == Phase.ARMED) {
            event.setCanceled(true);
            x = y = 0;
            aimed = -1;
            phase = Phase.AIM;
            return;
        }
        if (event.getButton() != GLFW.GLFW_MOUSE_BUTTON_LEFT) return;
        if (event.getAction() == GLFW.GLFW_RELEASE) clicking = muted = false;
        else if ((phase == Phase.AIM || phase == Phase.ARMED) && Settings.get().spellClick && Minecraft.getInstance().screen == null) {
            event.setCanceled(true);
            muted = true;
            if (aimed < 0) return;
            clicking = true;
            cast(aimed, System.currentTimeMillis());
        }
    }

    private static void open(LocalPlayer player, long now) {
        if (!searched) search();
        if (broken) return;
        try {
            spells = read(player);
        } catch (ReflectiveOperationException | RuntimeException e) {
            fail(e);
            return;
        }
        x = y = 0;
        aimed = -1;
        openedAt = movedAt = now;
        phase = Phase.AIM;
        note = spells.isEmpty() ? L.t("No technique in your slots", "Aucune technique dans tes emplacements")
                : !player.getMainHandItem().isEmpty() ? L.t("Empty your main hand", "Vide ta main principale") : "";
    }

    static void tick(Minecraft mc) {
        if (phase != Phase.AIM && phase != Phase.ARMED || mc.player == null) return;
        try {
            Object data = data(mc.player);
            if (data != null) wait(data, spells);
        } catch (ReflectiveOperationException | RuntimeException e) {
            fail(e);
        }
    }

    /** Mouvement de souris : vrai si la roue le garde. La caméra est rendue au joueur dès que la technique est partie. */
    public static boolean capture(Entity entity, double dx, double dy) {
        if (phase == Phase.CAST) return entity == Minecraft.getInstance().player && System.currentTimeMillis() - castAt < SpellLogic.AFTER_MS;
        if (phase != Phase.AIM || entity != Minecraft.getInstance().player) return false;
        Settings s = Settings.get();
        // Un frémissement de la main n'empêche pas le choix.
        if (dx * dx + dy * dy > 0.25) movedAt = System.currentTimeMillis();
        x += dx;
        y += dy;
        // Sans borne, revenir en arrière demanderait un long geste.
        double length = Math.sqrt(x * x + y * y), most = s.spellFlick * 1.4;
        if (length > most) {
            x *= most / length;
            y *= most / length;
        }
        boolean flick = flick();
        aimed = SpellLogic.far(x, y, s.spellFlick * (flick ? 0.35 : (double) inner(s.spellStyle) / TRAVEL)) ? SpellLogic.pick(x, y, spells.size()) : -1;
        if (flick && aimed >= 0 && SpellLogic.far(x, y, s.spellFlick)) cast(aimed, System.currentTimeMillis());
        return true;
    }

    private static void cast(int index, long now) {
        Spell spell = spells.get(index);
        if (spell.left(now) > 0.05) {
            // Pas encore prête : la roue reste ouverte, le geste recommence du centre.
            x = y = 0;
            aimed = -1;
            if (!Settings.get().spellInstant && !Settings.get().spellClick) phase = Phase.IDLE;
            hint(L.t("%s: %s s left", "%s : encore %s s").formatted(String.join(" ", spell.lines), seconds(spell.left(now))));
            return;
        }
        aimed = index;
        pressed = spell.slot;
        polls = 0;
        castAt = now;
        phase = Phase.CAST;
    }

    /** Demandé par DragonMineZ à chaque tick : vrai si la roue tient la touche de cet emplacement. */
    public static boolean presses(KeyMapping key) {
        hooked = true;
        if (!holds(key)) return false;
        // Attaque précédente pas finie : DragonMineZ ignorerait cet appui, il attend son tour.
        if (polls == 0 && busy()) return false;
        polls++;
        return SpellLogic.down(polls - 1, keeps());
    }

    /**
     * Vrai pour une technique réglée sur le clic gauche, tant que le clic donné à une roue n'est pas relâché : DragonMineZ lit
     * la souris directement, et la lancerait en plus.
     */
    public static boolean mutes(KeyMapping key) {
        return muted && SpellLogic.slot(key.getName()) >= 0 && key.matchesMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
    }

    static void muteClick() {
        muted = true;
    }

    /** Vrai si la roue lance cet emplacement en ce moment, quelle que soit sa vraie touche. */
    public static boolean holds(KeyMapping key) {
        return pressed >= 0 && SpellLogic.slot(key.getName()) == pressed;
    }

    /** Les emplacements 1 à 4 sont coupés quand la touche de la deuxième barre (Ctrl) est tenue : pas pendant un geste de la roue. */
    public static boolean ignoresBars() {
        return pressed >= 0 && pressed < 4;
    }

    private static boolean busy() {
        if (charging == null) return false;
        try {
            return charging.getInt(null) >= 0;
        } catch (ReflectiveOperationException e) {
            charging = null;
            return false;
        }
    }

    private static String seconds(double left) {
        return String.format(Locale.ROOT, "%.1f", left);
    }

    private static void hint(String text) {
        Minecraft.getInstance().gui.setOverlayMessage(Ui.text(text), false);
    }

    @SubscribeEvent
    public static void onHud(RenderGuiEvent.Post event) {
        long now = System.currentTimeMillis();
        // Après le geste, la part choisie s'efface en un éclair.
        double fade = phase == Phase.AIM || phase == Phase.ARMED ? 1 : phase == Phase.CAST || now - castAt < 220 ? 1 - (now - castAt) / 220.0 : 0;
        Minecraft mc = Minecraft.getInstance();
        if (fade <= 0 || mc.screen != null || mc.player == null) return;
        Settings s = Settings.get();
        GuiGraphics g = event.getGuiGraphics();
        int w = g.guiWidth(), h = g.guiHeight();
        float unit = (float) (Math.max(0.7, Math.min(w / 480.0, h / 270.0)) * s.spellSize);
        HudEraser.drawingOwn = true;
        HudAlpha.begin(g, s.spellOpacity * fade);
        g.pose().pushPose();
        g.pose().translate(w / 2f, h / 2f, 500);
        g.pose().scale(unit, unit, 1f);
        double open = phase == Phase.AIM ? Math.min(1, (now - openedAt) / 90.0) : 1;
        if (phase == Phase.ARMED) Ui.center(g, Settings.get().spellClick ? L.t("Aim, then click", "Vise, puis clique") : L.t("Aim, then let go", "Vise, puis relâche"), 0, OUTER + 8, 160, 0xFFFFFFFF);
        draw(g, spells, aimed, open, x / s.spellFlick, y / s.spellFlick, phase != Phase.AIM, now);
        if (!note.isEmpty() && phase != Phase.ARMED) Ui.center(g, note, 0, OUTER + 8, 160, 0xFFFFB070);
        g.pose().popPose();
        HudAlpha.end(g);
        g.flush();
        HudEraser.drawingOwn = false;
    }

    /** Rayon du centre, où rien n'est choisi. */
    private static int inner(int style) {
        return style == WheelSkin.CLASSIC ? INNER : WheelSkin.inner(style);
    }

    /** Autour de l'origine. only : la part choisie seule. dx, dy : le geste, 1 quand il est complet. */
    static void draw(GuiGraphics g, List<Spell> list, int aimed, double open, double dx, double dy, boolean only, long now) {
        int count = list.size();
        float grow = (float) (0.8 + 0.2 * open);
        VertexConsumer buffer = g.bufferSource().getBuffer(RenderType.gui());
        Matrix4f matrix = g.pose().last().pose();
        Settings s = Settings.get();
        int style = s.spellStyle, inner = inner(style);
        boolean balls = style == WheelSkin.BALLS;
        Theme.Look look = WheelSkin.look(s.spellPaint);
        double slice = count == 0 ? 360 : 360.0 / count, gap = count < 2 ? 0 : style == WheelSkin.SERVER ? 2.5 : 1.3;
        if (!only) WheelSkin.disc(buffer, matrix, 0, 0, (inner - 3) * grow, 0x90101012, 0x50101012);
        for (int i = 0; i < count; i++) {
            if (only && i != aimed) continue;
            Spell spell = list.get(i);
            boolean ready = spell.left(now) <= 0.05, lit = i == aimed;
            double angle = Math.toRadians(i * slice);
            int own = spell.color(s, look, angle), color = ready ? own : 0x55555A;
            double from = i * slice - 90 - slice / 2 + gap, to = from + slice - 2 * gap;
            if (balls) {
                float bx = (float) Math.sin(angle) * WheelSkin.RING * grow, by = (float) -Math.cos(angle) * WheelSkin.RING * grow;
                float r = (WheelSkin.BALL + (lit ? 4 : 0)) * grow;
                if (!only) WheelSkin.sector(buffer, matrix, (inner - 1) * grow, (inner + 0.5f) * grow, from - gap, to + gap, 0xE0000000 | color);
                if (lit) WheelSkin.disc(buffer, matrix, bx, by, r + 11, 0xC0000000 | Theme.mix(color, 0xFFFFFF, 0.4) & 0xFFFFFF, color);
                WheelSkin.disc(buffer, matrix, bx, by, r + 1.5f, 0xFF161412, 0xFF161412);
                WheelSkin.disc(buffer, matrix, bx, by, r, 0xFF000000 | Theme.mix(color, 0, lit ? 0 : 0.25), 0xFF000000 | Theme.mix(color, 0, lit ? 0.28 : 0.6));
                WheelSkin.disc(buffer, matrix, bx - r * 0.42f, by - r * 0.48f, r * 0.30f, 0xB0FFFFFF, 0x10FFFFFF);
                continue;
            }
            boolean server = style == WheelSkin.SERVER;
            float edge = (OUTER + (lit ? 5 : 0)) * grow;
            int base = ready ? Theme.mix(server ? 0x1C1C21 : 0x14120F, color, lit ? (server ? 0.9 : 0.75) : 0.22) : 0x1B1B1D;
            WheelSkin.sector(buffer, matrix, (inner - (server && lit ? 2 : 0)) * grow, edge, from, to, (lit ? 0xF0 : server ? 0xA0 : 0xB8) << 24 | base & 0xFFFFFF);
            WheelSkin.sector(buffer, matrix, edge, edge + (server ? 1.5f : 3), from, to, 0xFF000000 | color);
        }
        if (!only) {
            // Le point suit la souris : au bord du disque, la technique part. Sans geste rapide, il va jusque sur les parts.
            boolean flick = flick();
            double length = Math.sqrt(dx * dx + dy * dy), k = flick ? (inner - 6) * (length > 1 ? 1 / length : 1) : TRAVEL;
            WheelSkin.disc(buffer, matrix, (float) (dx * k), (float) (dy * k), 3.2f, 0xFFFFFFFF, 0xB0FFFFFF);
        }
        g.flush();
        if (balls) {
            for (int i = 0; i < count; i++) {
                if (only && i != aimed) continue;
                Spell spell = list.get(i);
                double angle = Math.toRadians(i * slice), left = spell.left(now);
                int bx = (int) Math.round(Math.sin(angle) * WheelSkin.RING * grow), by = (int) Math.round(-Math.cos(angle) * WheelSkin.RING * grow);
                if (left > 0.05) Ui.center(g, seconds(left), bx, by - 4, 30, 0xFFFFD200);
                Ui.center(g, spell.name, bx, by + WheelSkin.BALL + (i == aimed ? 5 : 1), 56, left > 0.05 ? 0xFF9A9A9E : 0xFFFFFFFF);
            }
            return;
        }
        int room = count > 6 ? 46 : 54;
        for (int i = 0; i < count; i++) {
            if (only && i != aimed) continue;
            Spell spell = list.get(i);
            double angle = Math.toRadians(i * slice - 90), left = spell.left(now), far = (inner + OUTER + 4) / 2.0 * grow;
            int cx = (int) Math.round(Math.cos(angle) * far), rows = spell.lines.size() + (left > 0.05 ? 1 : 0);
            int cy = (int) Math.round(Math.sin(angle) * far) - rows * 5 + 1;
            for (String line : spell.lines) {
                Ui.center(g, line, cx, cy, room, left > 0.05 ? 0xFF9A9A9E : 0xFFFFFFFF);
                cy += 10;
            }
            if (left > 0.05) Ui.center(g, seconds(left) + " s", cx, cy, room, 0xFFFFD200);
        }
    }
}
