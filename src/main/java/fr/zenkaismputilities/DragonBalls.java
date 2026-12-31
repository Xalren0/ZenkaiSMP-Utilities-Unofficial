package fr.zenkaismputilities;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Dragon balls du serveur, lues dans la réponse à /dragonballs. Le suivi vise la plus proche avec la flèche de ZenkaiExtra,
 * puis la suivante dès qu'elle est prise. Le repos des dragons vient du chat.
 */
public final class DragonBalls {
    private DragonBalls() {}

    /** place : le monde écrit par le serveur. */
    record Ball(int set, int star, int x, int y, int z, String dim, String place, String server) {
        boolean same(Ball o) {
            return o != null && star == o.star && x == o.x && y == o.y && z == o.z;
        }

        String icon() {
            return switch (set) {
                case DragonLogic.NAMEK -> "dragonminez:dball" + star + "_namek";
                case DragonLogic.BLACK -> "dragonminez:black_dball" + star;
                default -> "dragonminez:dball" + star;
            };
        }
    }

    private static final String EXTRA = "com.nonopichy.yggdrasilremake.client.zenkai.hud.DballsTrackHud";
    /** Rafraîchissement pendant le suivi, réponse attendue, et temps près d'une boule absente avant de passer à la suivante. */
    private static final long REFRESH_MS = 120_000, ANSWER_MS = 6_000, GONE_MS = 3_000;
    /** Ticks entre le message d'une téléportation et la bonne position. */
    private static final int LANDED = 20;

    private static final List<Ball> BALLS = new ArrayList<>();
    static boolean known, here;
    private static String server = "";
    /** Prochaine apparition, retour du vœu de Makai : heure, ou 0. */
    static long next, wish, read;
    private static long asked, near;
    private static Ball target;
    private static int ticks, landing = -1, version;
    /** Arrivée sur un autre serveur : la liste est à relire pour le suivi. */
    private static boolean joined;
    private static String home;
    private static boolean searched;
    private static Method track, clear, current;
    private static Constructor<?> aim;

    static int version() {
        return version;
    }

    static List<Ball> balls() {
        return BALLS;
    }

    static Ball target() {
        return target;
    }

    static boolean available() {
        search();
        return track != null;
    }

    private static void search() {
        if (searched) return;
        searched = true;
        try {
            Class<?> hud = Class.forName(EXTRA), type = Class.forName(EXTRA + "$Alvo");
            aim = type.getConstructor(int.class, int.class, int.class, int.class, String.class, String.class, String.class, boolean.class, String.class, ItemStack.class);
            clear = hud.getMethod("clear");
            current = hud.getMethod("alvo");
            track = hud.getMethod("track", type, String.class, boolean.class);
        } catch (ReflectiveOperationException | LinkageError e) {
            track = null;
            ZenkaiSMPUtilities.LOGGER.info("Dragon ball tracker of ZenkaiExtra not found");
        }
    }

    /** Demande la liste au serveur : son écran ne s'ouvre pas, la réponse vient dans le nôtre. */
    static void ask() {
        LocalPlayer player = Minecraft.getInstance().player;
        long now = System.currentTimeMillis();
        if (player == null || now - asked < ANSWER_MS) return;
        asked = now;
        player.connection.sendCommand("dragonballs");
    }

    static boolean asking() {
        return asked != 0 && System.currentTimeMillis() - asked < ANSWER_MS;
    }

    /** Réponse du serveur. Vrai si elle répond à notre demande, donc sans ouvrir son écran. */
    public static boolean answer(Object message) {
        boolean ours = asking();
        try {
            List<Ball> found = new ArrayList<>();
            for (Object each : (List<?>) Reflect.get(message, "entries")) add(found, each, "mundo", false);
            if ((boolean) Reflect.get(message, "shadowsAtivo")) {
                for (Object each : (List<?>) Reflect.get(message, "shadows")) if ((boolean) Reflect.call(each, "noMapa")) add(found, each, "zona", true);
            }
            long now = System.currentTimeMillis();
            int minutes = (int) Reflect.get(message, "proximaEmMin"), again = (int) Reflect.get(message, "desejoEmMin");
            BALLS.clear();
            BALLS.addAll(found);
            here = (boolean) Reflect.get(message, "mesmoEspaco");
            server = (String) Reflect.get(message, "esteServidor");
            next = minutes > 0 ? now + minutes * 60_000L : 0;
            wish = (boolean) Reflect.get(message, "makaiAtivo") && again > 0 ? now + again * 60_000L : 0;
            read = now;
            known = true;
            version++;
            if (target != null && BALLS.stream().noneMatch(target::same)) drop();
        } catch (ReflectiveOperationException | RuntimeException e) {
            // Réponse inconnue : l'écran du serveur s'ouvre normalement.
            ZenkaiSMPUtilities.LOGGER.warn("Dragon balls unreadable", e);
            ours = false;
        }
        asked = 0;
        return ours;
    }

    private static void add(List<Ball> found, Object each, String place, boolean black) throws ReflectiveOperationException {
        int star = (int) Reflect.call(each, "star");
        String dim = (String) Reflect.call(each, "dim");
        if (star < 1 || star > 7) return;
        found.add(new Ball(DragonLogic.set(dim, black), star, (int) Reflect.call(each, "x"), (int) Reflect.call(each, "y"), (int) Reflect.call(each, "z"),
                dim, (String) Reflect.call(each, place), (String) Reflect.call(each, "servidor")));
    }

    /** Distance en marchant, infinie si la boule est dans un autre monde ou sur un autre serveur. */
    static double far(Ball ball) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || !here || !mc.level.dimension().location().toString().equals(ball.dim())
                || ball.set() == DragonLogic.BLACK && !ball.server().isEmpty() && !server.isEmpty() && !ball.server().equalsIgnoreCase(server)) return Double.POSITIVE_INFINITY;
        return DragonLogic.far(mc.player.getX(), mc.player.getZ(), ball.x(), ball.z());
    }

    /** Vise cette boule. L'affichage est celui du serveur : nom, distance et flèche en haut de l'écran. */
    static void follow(Ball ball) {
        if (!available()) return;
        try {
            track.invoke(null, aim.newInstance(ball.star(), ball.x(), ball.y(), ball.z(), ball.dim(), ball.place(), ball.server(), ball.set() == DragonLogic.BLACK,
                    name(ball), Ui.icon(ball.icon())), server, here);
            target = ball;
            near = 0;
            Settings.get().dragonTrack = true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            track = null;
            ZenkaiSMPUtilities.LOGGER.warn("Dragon ball tracker failed", e);
        }
    }

    static String name(Ball ball) {
        String kind = switch (ball.set()) {
            case DragonLogic.NAMEK -> "Namek";
            case DragonLogic.BLACK -> L.t("Black star", "Étoile noire");
            default -> L.t("Earth", "Terre");
        };
        if (ball.star() == 1) return L.t("%s, 1 star", "%s, 1 étoile").formatted(kind);
        return L.t("%s, %s stars", "%s, %s étoiles").formatted(kind, ball.star());
    }

    private static void drop() {
        target = null;
        near = 0;
        if (clear == null) return;
        try {
            clear.invoke(null);
        } catch (ReflectiveOperationException e) {
            track = null;
        }
    }

    static void stop() {
        Settings.get().dragonTrack = false;
        drop();
    }

    static void start() {
        Settings.get().dragonTrack = true;
        if (!known || System.currentTimeMillis() - read > REFRESH_MS) ask();
        else closest();
    }

    private static void closest() {
        BALLS.stream().filter(ball -> far(ball) < Double.POSITIVE_INFINITY).min(Comparator.comparingDouble(DragonBalls::far)).ifPresent(DragonBalls::follow);
    }

    /** Boule prise, par le joueur ou par un autre : elle quitte la liste. */
    private static void taken() {
        Ball gone = target;
        BALLS.removeIf(ball -> ball.same(gone));
        version++;
        drop();
    }

    static void tick(Minecraft mc) {
        if (mc.player == null || mc.level == null) return;
        if (landing > 0 && --landing == 0) spot(mc);
        if (++ticks % 20 != 0) return;
        long now = System.currentTimeMillis();
        Settings s = Settings.get();
        if (!s.dragonRest.isEmpty()) rested(mc, s, now);
        if (!s.dragonTrack || !available() || Busy.dungeon() || !Busy.settled()) return;
        if (joined && mc.screen == null) {
            joined = false;
            ask();
            return;
        }
        if (known && here && now - read > REFRESH_MS && now - asked > REFRESH_MS && mc.screen == null) ask();
        if (target == null) {
            if (known && mc.screen == null) closest();
            return;
        }
        double far = far(target);
        Object shown;
        try {
            shown = current.invoke(null);
        } catch (ReflectiveOperationException e) {
            track = null;
            return;
        }
        if (shown == null) {
            // Le serveur retire la flèche quand la boule est dans l'inventaire ; plus loin, c'est le joueur qui l'a coupée.
            if (far < 40) taken();
            else stop();
            return;
        }
        BlockPos at = new BlockPos(target.x(), target.y(), target.z());
        if (far < 24 && Math.abs(mc.player.getY() - target.y()) < 48 && mc.level.isLoaded(at) && mc.level.getBlockState(at).isAir()) {
            if (near == 0) near = now;
            else if (now - near > GONE_MS) taken();
        } else near = 0;
    }

    // ------------------------------------------------------------------ repos des dragons

    private static void rested(Minecraft mc, Settings s, long now) {
        s.dragonRest.entrySet().removeIf(rest -> {
            if (rest.getValue() > now) return false;
            if (s.dragonAlert && now - rest.getValue() < 60_000) {
                mc.player.displayClientMessage(Ui.text("[Zenkai] " + L.t("%s has rested: the Dragon Balls can be used again.",
                        "%s s'est reposé : les Dragon Balls peuvent resservir.").formatted(dragon(rest.getKey()))), false);
                Sfx.play(Sfx.Slot.ALERT);
            }
            version++;
            return true;
        });
    }

    static String dragon(String key) {
        return key.isEmpty() ? key : Character.toUpperCase(key.charAt(0)) + key.substring(1);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void onChat(ClientChatReceivedEvent event) {
        if (!event.isSystem() || event instanceof ClientChatReceivedEvent.System system && system.isOverlay()) return;
        String line = ChatLogic.plain(event.getMessage().getString());
        DragonLogic.Rest rest = DragonLogic.read(line);
        if (rest != null) {
            Settings.get().dragonRest.put(rest.dragon(), System.currentTimeMillis() + rest.minutes() * 60_000L);
            version++;
        } else if (target != null && DragonLogic.taken(line)) taken();
        String name = arrived(line);
        if (name == null) return;
        home = name;
        landing = LANDED;
    }

    // ------------------------------------------------------------------ homes : les points connus

    /** Home où le joueur vient d'arriver ou qu'il vient de poser, sinon null. */
    private static String arrived(String line) {
        String text = line.trim();
        if (!text.startsWith("Teleported to home '") && !text.startsWith("Home '")) return null;
        HomeLogic.Change change = HomeLogic.read(text);
        if (change == null) return null;
        if (change.exists()) return change.name();
        spots().remove(change.name());
        return null;
    }

    static Map<String, DragonLogic.Spot> spots() {
        return Settings.get().homeSpots.computeIfAbsent(Minecraft.getInstance().getUser().getProfileId().toString(), k -> new HashMap<>());
    }

    private static void spot(Minecraft mc) {
        spots().put(home, new DragonLogic.Spot(mc.level.dimension().location().toString(), mc.player.getBlockX(), mc.player.getBlockZ()));
    }

    @SubscribeEvent
    public static void onJoin(ClientPlayerNetworkEvent.LoggingIn event) {
        // Un autre serveur : la distance et la flèche dépendent de lui.
        landing = -1;
        near = asked = 0;
        here = false;
        joined = true;
    }

    /** Meilleur trajet vers cette boule : /home le plus proche, /rtp hors du monde des boules, ou null si marcher suffit. */
    static String trip(Ball ball) {
        double now = far(ball);
        String near = DragonLogic.nearest(spots(), ball.dim(), ball.x(), ball.z(), now);
        if (near != null) return "home " + near;
        return now == Double.POSITIVE_INFINITY ? "rtp" : null;
    }

    static void go(Ball ball) {
        LocalPlayer player = Minecraft.getInstance().player;
        String command = trip(ball);
        if (player == null || command == null) return;
        follow(ball);
        player.connection.sendCommand(command);
    }
}
