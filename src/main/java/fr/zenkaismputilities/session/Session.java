package fr.zenkaismputilities.session;

import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.combat.FightLogic;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Reflect;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.hud.MasteryBar;
import fr.zenkaismputilities.world.DragonBalls;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;

/**
 * Follows the money, the TP and the masteries of the player from the start of the game, whatever the lobby. Only reads what the game
 * already shows: nothing is asked from the server.
 */
public final class Session {
    private Session() {}

    /** A wait. key: what it is, its command when a click can start it, or null. at: when it ends, 0 or past: ready. */
    record Wait(String key, String icon, String name, long at) {
        boolean clickable() {
            return key != null && !WATCHED.contains(key);
        }

        boolean ready(long now) {
            return at <= now;
        }
    }

    /** A form worn during the session, with its limit. */
    record Mastery(SessionLogic.Meter meter, double cap) {}

    static final String RIFT = "rift", BALLS = "balls";
    /** Waits that no command can start. */
    private static final Set<String> WATCHED = Set.of(BALLS, FightLogic.CHRISTMAS);
    private static final String HUD = "com.nonopichy.yggdrasilremake.client.zenkai.hud.ZenkaiHud";
    private static final int EVERY = 20;

    static SessionLogic.Meter money = new SessionLogic.Meter(), tp = new SessionLogic.Meter();
    /** Most recently worn last. */
    static Map<String, Mastery> forms = new LinkedHashMap<>();
    private static long played, before;
    private static Class<?> hud;
    private static boolean searched;
    private static int ticks;
    private static UUID account;

    /** The player starts counting again from here. */
    static void restart() {
        money = new SessionLogic.Meter();
        tp = new SessionLogic.Meter();
        forms = new LinkedHashMap<>();
        played = 0;
    }

    /** Time spent on the server, without the menus between two connections. */
    static long played() {
        return played;
    }

    /** The game closes. */
    public static void save() {
        DayBook.save();
    }

    public static void tick(Minecraft mc) {
        if (++ticks % EVERY != 0) return;
        long now = System.currentTimeMillis();
        if (mc.player == null) {
            if (before > 0) DayBook.save();
            before = 0;
            SessionPanel.forget();
            TimerPanels.forget();
            return;
        }
        if (!mc.player.getUUID().equals(account)) {
            // Another account: its money is not a gain.
            account = mc.player.getUUID();
            restart();
        }
        long spent = before == 0 ? 0 : Math.min(now - before, 5_000);
        before = now;
        played += spent;
        double earned = money.gained, trained = tp.gained;
        readPurse(now);
        DayBook.add(mc.player.getUUID(), money.gained - earned, tp.gained - trained, spent);
        for (MasteryBar.Form form : MasteryBar.current(mc.player)) {
            Mastery known = forms.remove(form.name());
            Mastery fresh = new Mastery(known == null ? new SessionLogic.Meter() : known.meter, form.cap());
            fresh.meter.read(form.mastery(), now);
            forms.put(form.name(), fresh);
            if (forms.size() > 6) forms.remove(forms.keySet().iterator().next());
        }
        SessionPanel.refresh(mc, now);
        TimerPanels.refresh(now);
    }

    /** Money and TP of the server's top bar. */
    private static void readPurse(long now) {
        if (!searched) {
            searched = true;
            try {
                hud = Class.forName(HUD);
            } catch (ReflectiveOperationException | LinkageError e) {
                ZenkaiSMPUtilities.LOGGER.info("Top bar of ZenkaiExtra not found, no session totals");
            }
        }
        if (hud == null) return;
        try {
            money.read(((Number) Reflect.field(hud, "money").get(null)).doubleValue(), now);
            tp.read(((Number) Reflect.field(hud, "tp").get(null)).doubleValue(), now);
        } catch (ReflectiveOperationException | RuntimeException e) {
            hud = null;
            ZenkaiSMPUtilities.LOGGER.warn("Top bar of ZenkaiExtra changed, no session totals", e);
        }
    }

    /** What the player is waiting for, the soonest first. */
    static List<Wait> waits(long now) {
        Map<String, Long> ready = Settings.get().combat.fightReady;
        List<Wait> list = new ArrayList<>();
        list.add(new Wait(FightLogic.MONEY, "minecraft:gold_ingot", "Money Tournament", ready.getOrDefault(FightLogic.MONEY, 0L)));
        list.add(new Wait(FightLogic.MENTAL, "minecraft:ender_eye", "Mental Training", ready.getOrDefault(FightLogic.MENTAL, 0L)));
        ready.forEach((key, at) -> {
            if (key.equals(FightLogic.MONEY) || key.equals(FightLogic.MENTAL)) return;
            boolean christmas = key.equals(FightLogic.CHRISTMAS);
            list.add(new Wait(christmas ? key : null, christmas ? "minecraft:snowball" : "minecraft:iron_sword",
                    christmas ? L.t("Christmas") : L.t("Event fight"), at));
        });
        list.add(new Wait(RIFT, "minecraft:clock", L.t("Next time rift"), SessionLogic.nextHour(now)));
        long balls = DragonBalls.newBalls();
        if (balls > now) list.add(new Wait(BALLS, "minecraft:honeycomb", "Dragon Balls", balls));
        list.sort((a, b) -> Long.compare(Math.max(now, a.at), Math.max(now, b.at)));
        return list;
    }
}
