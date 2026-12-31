package fr.zenkaismputilities;

import net.minecraft.Util;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.lwjgl.glfw.GLFW;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Téléportation derrière l'ennemi projeté (« FOLLOW », deux clics droits de ZenkaiExtra). Les techniques qui demandent de marteler
 * le clic droit la déclenchent sans le vouloir. La demande reste celle de ZenkaiExtra : on choisit seulement quand elle part.
 */
public final class Follow {
    private Follow() {}

    /** Réglage followMode. */
    static final int GAME = 0, SAFE = 1, KEY = 2, OFF = 3;
    private static final String DMZ = "com.dragonminez.", ZENKAI = "com.nonopichy.yggdrasilremake.client.zenkai.";
    /** Derniers clics d'une technique : ils arrivent souvent juste après sa fin. */
    private static final long AFTER = 700;

    private static boolean searched, ready, clicking, swallowed;
    private static KeyMapping instant;
    private static Method target, ask, clash, strike, firing, techniques, charging, active;
    private static Field volley;
    private static long spamUntil;

    private static void search() {
        searched = true;
        try {
            Class<?> follow = Class.forName(ZENKAI + "reacoes.FinalizadorClient");
            target = Reflect.method(follow, "alvoDoSeguir", Minecraft.class);
            ask = Reflect.method(follow, "pedirSeguir");
            instant = (KeyMapping) Class.forName(DMZ + "client.util.KeyBinds").getField("INSTANT_TRANSMISSION").get(null);
            volley = Reflect.field(Class.forName(ZENKAI + "tecnicas.NeoTriBeamCliente"), "fim");
            clash = Class.forName(DMZ + "client.clash.ClientBeamClashState").getMethod("isActive");
            strike = Class.forName(DMZ + "client.events.FlySkillEvent").getMethod("isStrikeClashHeld");
            for (Method m : Class.forName(DMZ + "common.stats.techniques.TechniqueDispatcher").getMethods()) {
                if (m.getName().equals("isFiringKiAttack") && m.getParameterCount() == 1) firing = m;
            }
            techniques = Class.forName(DMZ + "common.stats.StatsData").getMethod("getTechniques");
            charging = techniques.getReturnType().getMethod("isTechniqueCharging");
            active = techniques.getReturnType().getMethod("isTechniqueChargeActive");
            ready = firing != null;
        } catch (ReflectiveOperationException | LinkageError e) {
            fail(e);
        }
    }

    private static void fail(Throwable why) {
        ready = false;
        ZenkaiSMPUtilities.LOGGER.warn("Follow-up teleport changed, it works as on the server", why);
    }

    private static int mode() {
        return ready ? Settings.get().followMode : GAME;
    }

    /** Entrée et sortie de la lecture d'un clic par ZenkaiExtra. */
    public static void click(int button, boolean begins) {
        clicking = begins && button == GLFW.GLFW_MOUSE_BUTTON_RIGHT;
    }

    /** Vrai si ce clic droit ne doit pas téléporter. La touche dédiée de ZenkaiExtra n'est pas concernée. */
    public static boolean refuses() {
        if (!clicking) return false;
        return switch (mode()) {
            case SAFE -> Util.getMillis() < spamUntil;
            case KEY, OFF -> true;
            default -> false;
        };
    }

    /** Vrai si l'annonce « FOLLOW » n'a plus lieu d'être. */
    public static boolean hidden() {
        return mode() == OFF;
    }

    /** Touche écrite dans l'annonce, ou null pour celle de ZenkaiExtra. */
    public static String key() {
        return mode() == KEY ? instant.getTranslatedKeyMessage().getString().toUpperCase(java.util.Locale.ROOT) : null;
    }

    static void tick(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            swallowed = false;
            return;
        }
        if (!searched) search();
        if (mode() != SAFE) return;
        try {
            Object stats = Reflect.stats(player);
            Object own = stats == null ? null : techniques.invoke(stats);
            if (volley.getLong(null) >= mc.level.getGameTime() || (boolean) clash.invoke(null) || (boolean) strike.invoke(null)
                    || (boolean) firing.invoke(null, player) || own != null && ((boolean) charging.invoke(own) || (boolean) active.invoke(own)))
                spamUntil = Util.getMillis() + AFTER;
        } catch (ReflectiveOperationException e) {
            fail(e);
        }
    }

    @SubscribeEvent
    public static void onKey(InputEvent.Key event) {
        if (mode() == KEY && instant.matches(event.getKey(), event.getScanCode())) press(event.getAction());
    }

    @SubscribeEvent
    public static void onMouse(InputEvent.MouseButton.Post event) {
        if (mode() == KEY && instant.matchesMouse(event.getButton())) press(event.getAction());
    }

    /** Ennemi à suivre : la touche de l'Instant Transmission l'y emmène, puis reprend son rôle dès qu'elle est relâchée. */
    private static void press(int action) {
        if (action == GLFW.GLFW_RELEASE) {
            swallowed = false;
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (action == GLFW.GLFW_PRESS && mc.screen == null && mc.player != null && !mc.player.isSpectator()) {
            try {
                if (target.invoke(null, mc) != null) {
                    ask.invoke(null);
                    swallowed = true;
                }
            } catch (ReflectiveOperationException e) {
                fail(e);
            }
        }
        if (swallowed) instant.setDown(false);
    }

    /** DragonMineZ lit la touche pendant le tick : elle doit déjà paraître relâchée. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (swallowed && event.phase == TickEvent.Phase.START && instant != null) instant.setDown(false);
    }
}
