package fr.zenkaismputilities.emote;

import fr.zenkaismputilities.camera.FreeLook;
import fr.zenkaismputilities.camera.PhotoMode;
import fr.zenkaismputilities.camera.PhotoScene;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.hud.Announce;
import fr.zenkaismputilities.hud.MenuTwin;
import fr.zenkaismputilities.ui.Ui;
import fr.zenkaismputilities.wardrobe.Looks;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * Who does which emote, and since when. An emote is only a picture, drawn on the PC of those who have the mod: the server receives no
 * action, and the character stays free to walk, fly or fight, which ends the emote.
 */
public final class EmotePlay {
    private EmotePlay() {}

    /** An emote in progress. */
    static final class Act {
        final Emote emote;
        double time, weight;
        boolean ending;
        Stunts.Scene scene;

        Act(Emote emote) {
            this.emote = emote;
        }
    }

    /** After a hit, no emote for this long: it must never hide a fight. */
    private static final long CALM = 3000;
    /** Speed from which the player walks. */
    private static final float WALK = 0.12f;
    private static final Map<UUID, Act> ACTS = new HashMap<>();
    private static long last = System.nanoTime();
    /** View to give back at the end of the emote, when the mod went to third person. */
    private static CameraType before;

    static Act of(Player player) {
        return ACTS.isEmpty() ? null : ACTS.get(MenuTwin.real(player).getUUID());
    }

    /** The emote of the player, or null. */
    static Act mine() {
        LocalPlayer me = Minecraft.getInstance().player;
        return me == null ? null : ACTS.get(me.getUUID());
    }

    static Map<UUID, Act> all() {
        return ACTS;
    }

    /** Resource packs changed: the animations are read again. */
    public static void forget() {
        Clips.forget();
    }

    // ------------------------------------------------------------------ the player

    /** Asked by the command: done on the next tick, because the chat closes after it and would close photo mode too. */
    private static String asked;

    /** From the command: a name, or "stop". */
    public static void launch(String name) {
        asked = name;
    }

    private static void obey(String name) {
        if (name.strip().equalsIgnoreCase("stop")) {
            stop();
            return;
        }
        Emote emote = EmoteList.of(name);
        if (emote == null) say(L.t("No emote with this name."));
        else launch(emote);
    }

    public static boolean launch(Emote emote) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer me = mc.player;
        if (me == null || !me.isAlive()) return false;
        if (!emote.known()) {
            say(L.t("DragonMineZ is not ready yet."));
            return false;
        }
        if (Announce.sinceHit() < CALM || me.hurtTime > 0 || DmzPlayer.acting(me) || me.isSleeping()) {
            say(L.t("No emote during a fight."));
            return false;
        }
        // The attacks are only for pictures.
        if (emote.attack() && !PhotoMode.active()) {
            mc.setScreen(null);
            PhotoMode.startAside();
            if (!PhotoMode.active()) return false;
        }
        begin(me, emote);
        Looks.emote(emote.id(), emote.loop());
        if (before == null && !PhotoMode.active() && !FreeLook.active() && Settings.get().emote.emoteView
                && mc.options.getCameraType().isFirstPerson()) {
            before = mc.options.getCameraType();
            FreeLook.switchTo(CameraType.THIRD_PERSON_BACK);
        }
        return true;
    }

    public static void stop() {
        Act act = mine();
        if (act == null || act.ending) return;
        // With the time stopped, it would never fade.
        if (PhotoScene.frozen()) ACTS.values().remove(act);
        act.ending = true;
        Looks.emote(0, false);
    }

    private static void say(String text) {
        LocalPlayer me = Minecraft.getInstance().player;
        if (me != null) me.displayClientMessage(Ui.text(text), true);
    }

    private static void begin(Player player, Emote emote) {
        Act act = new Act(emote), old = ACTS.put(player.getUUID(), act);
        // From one emote to the next without going back to rest.
        if (old != null) act.weight = old.weight;
        if (PhotoScene.frozen()) act.weight = 1;
    }

    // ------------------------------------------------------------------ the others

    /** Said by another player of the mod. */
    public static void heard(Player player, int said) {
        Emote emote = EmoteList.of(EmoteLogic.emote(said));
        Act act = ACTS.get(player.getUUID());
        if (emote == null) {
            if (act != null) act.ending = true;
        } else if (Settings.get().emote.emoteOthers && emote.known()) begin(player, emote);
    }

    // ------------------------------------------------------------------ in the game

    /** On every frame: the clock of the emotes, which stops with the time of photo mode. */
    public static void frame() {
        long now = System.nanoTime();
        double step = Math.max(0, Math.min(0.25, (now - last) / 1e9));
        last = now;
        if (PhotoScene.frozen() || Minecraft.getInstance().isPaused()) return;
        Stance.frame(step);
        if (ACTS.isEmpty()) return;
        ACTS.values().removeIf(act -> {
            act.time += step;
            if (!act.emote.loop() && act.time >= act.emote.length()) act.ending = true;
            act.weight = EmoteLogic.weight(act.weight, step, act.ending);
            return act.ending && act.weight <= 0;
        });
    }

    public static void tick(Minecraft mc) {
        if (mc.player == null || mc.level == null) {
            ACTS.clear();
            Stance.clear();
            before = null;
            return;
        }
        if (asked != null) {
            String name = asked;
            asked = null;
            obey(name);
        }
        if (!ACTS.isEmpty()) {
            Act mine = mine();
            if (mine != null && !mine.ending && (mine.emote.attack() && !PhotoMode.active()
                    || mine.emote.loop() && mc.screen == null && mc.options.keyShift.isDown() && mc.player.onGround())) stop();
            for (UUID id : ACTS.keySet().toArray(new UUID[0])) {
                Player player = mc.level.getPlayerByUUID(id);
                if (player == null) ACTS.remove(id);
                else if (!ACTS.get(id).ending && over(player, ACTS.get(id).emote)) {
                    if (player == mc.player) stop();
                    else ACTS.get(id).ending = true;
                }
            }
        }
        Stance.tick(mc);
        if (before == null || mine() != null) return;
        if (!PhotoMode.active() && !FreeLook.active() && mc.options.getCameraType() == CameraType.THIRD_PERSON_BACK) FreeLook.switchTo(before);
        before = null;
    }

    /** What the player really does always wins over the emote. */
    private static boolean over(Player player, Emote emote) {
        return over(player, emote.floor(), emote.attack() || EmoteList.stances().contains(emote));
    }

    /** floor: the whole body takes the pose, so walking ends it too. air: it may be done in flight. */
    static boolean over(Player player, boolean floor, boolean air) {
        return !player.isAlive() || player.isSleeping() || player.hurtTime > 0 || DmzPlayer.acting(player)
                || floor && (player.walkAnimation.speed() > WALK || player.isPassenger() || DmzPlayer.flying(player) && !air);
    }

    // ------------------------------------------------------------------ photo mode

    /** Where the emote is, from 0 to 1. */
    public static double moment() {
        Act act = mine();
        double length = act == null ? 0 : act.emote.length();
        return length <= 0 ? 0 : EmoteLogic.within(act.time, length, act.emote.loop()) / length;
    }

    /** The slider: the time of the emote is chosen, so it no longer runs. */
    public static void moment(double part) {
        Act act = mine();
        if (act == null) return;
        PhotoScene.freeze(true);
        act.ending = false;
        act.weight = 1;
        // The very end of a loop is its beginning.
        act.time = act.emote.length() * Math.min(part, act.emote.loop() ? 0.9999 : 1);
    }

    public static boolean playing() {
        return mine() != null;
    }

    /** Name of the emote in progress, or nothing. */
    public static String name() {
        Act act = mine();
        return act == null ? "" : act.emote.name().get();
    }

    public static double seconds() {
        return moment() * (mine() == null ? 0 : mine().emote.length());
    }
}
