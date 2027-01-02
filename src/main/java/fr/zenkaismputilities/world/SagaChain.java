package fr.zenkaismputilities.world;

import fr.zenkaismputilities.ModCommands;
import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.camera.PhotoMode;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Popup;
import fr.zenkaismputilities.core.Reflect;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.ui.Ui;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/**
 * Chains the quests of the chosen saga: reward, then next quest as soon as its conditions are met. Only sends what the buttons of the
 * DragonMineZ Quest Tree would send. A server refusal stops nothing: we try again.
 */
public final class SagaChain {
    private SagaChain() {}

    /** After a lobby change, the quests arrive a little later, sometimes in several parts. */
    private static final int SETTLE_MS = 10_000, CLAIMS = 3, CLAIM_MS = 2000, TIMED_MS = 3000, SAY_AFTER = 4, TELL_MS = 1500;

    /** Quests of a saga in order, with their full identifiers. Only made again when the server sends another list. */
    private record Quests(String saga, List<?> list, String[] keys) {
        static final Quests NONE = new Quests("", List.of(), new String[0]);
    }

    /** Quest to finish or start, and what has already been done with it. Another quest is another object: nothing of the last one stays. */
    private static final class Goal {
        final String key;
        final int index;
        final long since;
        SagaLogic.Status before = SagaLogic.Status.NONE;
        /** held: abandoned or failed. */
        boolean held, told, ready, toldClosed, waiting;
        long readySince, sentAt, nextTry;
        int refusals, silent;
        BlockPos tried = BlockPos.ZERO;
        String reason;

        Goal(String key, int index, long now) {
            this.key = key;
            this.index = index;
            since = now;
        }

        /** New quest, or conditions that change: the next attempt goes right away. */
        void fresh() {
            refusals = silent = 0;
            nextTry = 0;
            waiting = false;
            reason = null;
        }
    }

    /** Reward asked from the server: a few times, never for ever. */
    private static final class Claim {
        final String key;
        int times;
        long at;

        Claim(String key) {
            this.key = key;
        }
    }

    private static QuestApi api;
    private static boolean broken;
    private static Quests quests = Quests.NONE;
    private static Goal goal;
    private static Claim claim;
    /** The player has just pressed the button. */
    private static boolean asked;

    private static LocalPlayer player;
    private static long playerSince;
    /** The quests of this player are already known: there is nothing to wait for. */
    private static boolean seen;
    private static UUID account;
    /** Quests in progress at the last reading: a new one tells which saga the player has just chosen. */
    private static Set<String> known;

    /** On every tick: the quest starts from the first step in the right place. */
    public static void tick(Minecraft mc) {
        if (!Settings.get().world.sagaChain) {
            goal = null;
            known = null;
            return;
        }
        if (mc.player == null || mc.level == null || broken) return;
        try {
            if (api == null) api = new QuestApi();
            poll(mc, mc.player, System.currentTimeMillis());
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            // At the slightest doubt, nothing more is sent until the next launch.
            broken = true;
            ZenkaiSMPUtilities.LOGGER.warn("DragonMineZ quests unreadable, sagas are not chained", e);
        }
    }

    private static void poll(Minecraft mc, LocalPlayer me, long now) throws ReflectiveOperationException {
        if (me != player) arrive(me, now);
        seen = false;
        Object data = Reflect.stats(me), mine = api.mine(data);
        if (mine == null) return;
        Map<?, ?> all = api.sagas();
        if (all.isEmpty() || api.follower(mine, me.getUUID())) return;
        boolean settled = now - playerSince > SETTLE_MS;
        String name = follow(mine, all, settled);
        if (name == null) return;
        Object saga = all.get(name);
        read(name, saga);

        SagaLogic.Status[] states = states(mine);
        int front = SagaLogic.front(states);
        if (!settled && !received(mine, all, states, front)) return;
        if (front < 0) {
            finish(mine, now);
            return;
        }
        if (goal == null || !quests.keys[front].equals(goal.key)) goal = new Goal(quests.keys[front], front, now);
        if (advance(mine, states[front], now)) return;

        Object next = quests.list.get(front);
        boolean open = (front > 0 || previousDone(mine, saga, all))
                && (states[front] == SagaLogic.Status.FAILED || api.available(next, saga, front, data));
        boolean can = open && api.allowed(next, goal.key, me, data);
        boolean timed = !can && open && api.onlyTime(next, goal.key, me, data);
        if (can != goal.ready) {
            goal.ready = can;
            goal.readySince = now;
            goal.fresh();
        }
        if (can || timed) start(mc, me, now, can, timed);
        else if (!goal.told && now - goal.since > TELL_MS) {
            goal.told = true;
            waits(next, api.blocker(next, goal.key, me, data));
        }
    }

    private static SagaLogic.Status[] states(Object mine) throws ReflectiveOperationException {
        SagaLogic.Status[] states = new SagaLogic.Status[quests.keys.length];
        for (int i = 0; i < states.length; i++) states[i] = api.status(mine, quests.keys[i]);
        return states;
    }

    /** False while the quests are not received yet, or half received: a saga does not go backwards. */
    private static boolean received(Object mine, Map<?, ?> all, SagaLogic.Status[] states, int front) throws ReflectiveOperationException {
        if (goal != null && quests.saga.equals(SagaLogic.saga(goal.key)) && front >= 0 && front < goal.index) return false;
        for (SagaLogic.Status state : states) if (state != SagaLogic.Status.NONE) return true;
        // A first quest finished in any saga: the server has already sent the player's quests.
        for (Map.Entry<?, ?> saga : all.entrySet()) {
            List<?> list = api.quests(saga.getValue());
            if (!list.isEmpty() && api.completed(mine, saga.getKey() + ":" + api.id(list.get(0)))) return true;
        }
        return false;
    }

    /** Every quest is done: the last reward, then the saga is put away. */
    private static void finish(Object mine, long now) throws ReflectiveOperationException {
        if (claim(mine, quests.keys.length - 1, now)) return;
        // Empty and not absent: an old quest left elsewhere must not take over.
        Settings.get().world.sagaFollow.put(account.toString(), "");
        goal = null;
        say(L.t("Saga finished, well done!"));
    }

    /** Follows the state of the goal and claims the reward before it. True when there is nothing to start. */
    private static boolean advance(Object mine, SagaLogic.Status state, long now) throws ReflectiveOperationException {
        boolean was = goal.held;
        goal.held = SagaLogic.holds(goal.held, asked, goal.before, state);
        if (goal.held && !was) say(L.t("Quest stopped or failed: %s. Start it again from the quest menu, or press the saga button, to go on.")
                .formatted(api.title(quests.list.get(goal.index))));
        goal.before = state;
        if (goal.index > 0) claim(mine, goal.index - 1, now);
        if (state != SagaLogic.Status.ACTIVE) return goal.held;
        asked = false;
        goal.fresh();
        return true;
    }

    /** Another body: arrival in a lobby, or another account. */
    private static void arrive(LocalPlayer me, long now) {
        player = me;
        playerSince = seen ? 0 : now;
        if (goal != null) goal.waiting = false;
        if (me.getUUID().equals(account)) return;
        account = me.getUUID();
        goal = null;
        known = null;
    }

    /** Asks the server for the next quest, when nothing prevents it any more. */
    private static void start(Minecraft mc, LocalPlayer me, long now, boolean can, boolean timed) throws ReflectiveOperationException {
        // The fight starts at once: never in a menu, in photo mode or while down.
        if (!Popup.room(mc) || PhotoMode.active() || me.isDeadOrDying() || me.isSpectator()) return;
        if (api.closed()) {
            if (goal.toldClosed) return;
            goal.toldClosed = true;
            hint(L.t("The server has closed the saga menu for now."));
            return;
        }
        if (now - goal.readySince < Settings.get().world.sagaPause * 1000L) return;
        if (goal.waiting) {
            if (now - goal.sentAt < SagaLogic.ANSWER_MS) return;
            // Three requests without any answer: no use insisting.
            refuse(now, null);
            if (++goal.silent >= 3) goal.nextTry = now + 30_000;
        }
        boolean moved = goal.refusals > 0 && goal.silent == 0 && now - goal.sentAt >= SagaLogic.MOVED_MS
                && goal.tried.distManhattan(me.blockPosition()) >= SagaLogic.MOVED_BLOCKS;
        if (now < goal.nextTry && !(moved && can)) return;
        api.start(goal.key);
        goal.waiting = true;
        goal.sentAt = now;
        goal.tried = me.blockPosition();
        goal.nextTry = now + (timed ? TIMED_MS : 0);
    }

    private static void refuse(long now, String why) {
        goal.waiting = false;
        goal.refusals++;
        goal.nextTry = Math.max(goal.nextTry, now + SagaLogic.retry(goal.refusals));
        if (why != null) goal.reason = why;
        if (goal.told || goal.refusals < SAY_AFTER) return;
        goal.told = true;
        waits(quests.list.get(goal.index), goal.reason);
    }

    /** Server refusal. True when it answers our attempt: its message must not fill the chat. */
    public static boolean refused(Component why) {
        if (goal == null || !goal.waiting || player == null) return false;
        goal.silent = 0;
        refuse(System.currentTimeMillis(), why.getString());
        return true;
    }

    private static void waits(Object quest, String why) {
        try {
            say(L.t("Next quest: %s. It starts by itself as soon as you can do it.").formatted(api.title(quest))
                    + (why == null || why.isBlank() ? "" : " (" + why + ")"));
        } catch (ReflectiveOperationException e) {
            ZenkaiSMPUtilities.LOGGER.debug("Unreadable quest title", e);
        }
    }

    /** The menu refuses a saga as long as the previous one is not finished, but the server does not: we respect the menu. */
    private static boolean previousDone(Object mine, Object saga, Map<?, ?> all) throws ReflectiveOperationException {
        String name = api.previous(saga);
        Object previous = name == null ? null : all.get(name);
        if (previous == null) return true;
        for (Object quest : api.quests(previous)) if (!api.completed(mine, name + ":" + api.id(quest))) return false;
        return true;
    }

    private static void read(String name, Object saga) throws ReflectiveOperationException {
        List<?> now = api.quests(saga);
        if (now == quests.list && name.equals(quests.saga) && now.size() == quests.keys.length) return;
        String[] made = new String[now.size()];
        for (int i = 0; i < made.length; i++) made[i] = name + ":" + api.id(now.get(i));
        quests = new Quests(name, now, made);
    }

    /** Followed saga: that of the button, or that of the last quest the player started. */
    private static String follow(Object mine, Map<?, ?> all, boolean settled) throws ReflectiveOperationException {
        Map<String, String> chosen = Settings.get().world.sagaFollow;
        Set<String> current = new HashSet<>();
        for (Object quest : api.accepted(mine)) current.add((String) quest);
        String name = chosen.get(account.toString()), fresh = null;
        if (known != null && (settled || !known.isEmpty())) {
            for (String quest : current) if (!known.contains(quest) && active(mine, all, quest)) fresh = SagaLogic.saga(quest);
        }
        // Empty list right after a lobby change: keep the former one, otherwise everything would look new.
        if (known == null || !current.isEmpty()) known = current;
        if (fresh == null && (name == null || !name.isEmpty() && !all.containsKey(name))) {
            String shown = api.tracked(mine);
            if (active(mine, all, shown)) fresh = SagaLogic.saga(shown);
            for (String quest : current) if (fresh == null && active(mine, all, quest)) fresh = SagaLogic.saga(quest);
        }
        if (fresh == null) return name != null && all.containsKey(name) ? name : null;
        if (!fresh.equals(name)) {
            chosen.put(account.toString(), fresh);
            say(L.t("Saga in a row: %s. Type /%s to stop.").formatted(api.name(all.get(fresh)), ModCommands.SAGA));
        }
        return fresh;
    }

    private static boolean active(Object mine, Map<?, ?> all, String quest) throws ReflectiveOperationException {
        String saga = SagaLogic.saga(quest);
        return saga != null && all.containsKey(saga) && api.status(mine, quest) == SagaLogic.Status.ACTIVE;
    }

    /** Claims the reward of this quest, without ever holding back the next one. True as long as there is something left to wait for. */
    private static boolean claim(Object mine, int at, long now) throws ReflectiveOperationException {
        if (at < 0) return false;
        String key = quests.keys[at];
        if (!api.reward(mine, quests.list.get(at), key)) {
            if (claim == null || !claim.key.equals(key)) return false;
            claim = null;
            hint(L.t("Rewards claimed: %s").formatted(api.title(quests.list.get(at))));
            return false;
        }
        if (claim == null || !claim.key.equals(key)) claim = new Claim(key);
        if (api.closed() || now - claim.at < CLAIM_MS) return true;
        if (claim.times >= CLAIMS) return false;
        claim.times++;
        claim.at = now;
        api.claim(key);
        return true;
    }

    /** Button of the quest menu: on only for the followed saga. */
    static boolean on(String saga) {
        LocalPlayer me = Minecraft.getInstance().player;
        return me != null && Settings.get().world.sagaChain && saga.equals(Settings.get().world.sagaFollow.get(me.getUUID().toString()));
    }

    public static void press(String saga) {
        LocalPlayer me = Minecraft.getInstance().player;
        if (me == null) return;
        Settings s = Settings.get();
        boolean on = !on(saga);
        s.world.sagaChain = on;
        if (on) {
            s.world.sagaFollow.put(me.getUUID().toString(), saga);
            restart();
        }
        s.save();
    }

    private static void restart() {
        goal = null;
        asked = true;
        // The player has just seen their quests in the menu: they are received, nothing to wait for.
        playerSince = 0;
        seen = true;
    }

    /** Player command: stops, or resumes the same saga. */
    public static void toggle() {
        Settings s = Settings.get();
        s.world.sagaChain = !s.world.sagaChain;
        s.save();
        if (!s.world.sagaChain) {
            say(L.t("Saga stopped. Type /%s to resume.").formatted(ModCommands.SAGA));
            return;
        }
        restart();
        say(broken ? L.t("Saga quests cannot be read with this modpack.")
                : L.t("Ready: the quests of the saga you play follow one another."));
    }

    private static void say(String text) {
        LocalPlayer me = Minecraft.getInstance().player;
        if (me != null) me.displayClientMessage(Ui.text("[Zenkai] " + text), false);
    }

    private static void hint(String text) {
        Minecraft.getInstance().gui.setOverlayMessage(Ui.text(text), false);
    }
}
