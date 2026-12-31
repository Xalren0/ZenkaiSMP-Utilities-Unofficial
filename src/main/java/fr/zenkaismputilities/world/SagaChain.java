package fr.zenkaismputilities.world;

import fr.zenkaismputilities.ClientEvents;
import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.camera.PhotoMode;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Popup;
import fr.zenkaismputilities.core.Reflect;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.ui.Ui;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collection;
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

    private static final String DMZ = "com.dragonminez.common.";
    /** After a lobby change, the quests arrive a little later, sometimes in several parts. */
    private static final int SETTLE_MS = 10_000, CLAIMS = 3, CLAIM_MS = 2000, TIMED_MS = 3000, SAY_AFTER = 4;

    private static boolean searched, broken;
    private static Method quests, status, created, questStatus, tracked, accepted, completed, claimed, difficulty, party, leader,
            sagas, sagaQuests, sagaName, sagaNeeds, sagaBefore, id, title, rewards, claimMode, unlocked, available, allowed, blocker, send,
            needs, evaluate, locked;
    private static Constructor<?> claim, action, context;
    private static Object start, untimed;

    /** Quests of the followed saga, only read again when the server sends another list. */
    private static List<?> list = List.of();
    private static String[] keys = {};
    private static String listOf;

    private static LocalPlayer player;
    private static long playerSince;
    private static boolean seen;
    private static UUID account;
    /** Quests in progress at the last reading: a new one tells which saga the player has just chosen. */
    private static Set<String> known;

    /** Quest to finish or start, and what has already been done with it. */
    private static String key;
    private static int index;
    private static SagaLogic.Status before = SagaLogic.Status.NONE;
    /** held: abandoned or failed. asked: the player has just pressed the button. */
    private static boolean held, asked, told, ready, toldLocked;
    private static long since, readySince, sentAt, nextTry;
    private static int refusals, silent;
    private static boolean waiting;
    private static BlockPos tried = BlockPos.ZERO;
    private static String reason;

    private static String claimKey;
    private static int claims;
    private static long claimAt;

    private static Method method(Class<?> type, String name, int count) throws NoSuchMethodException {
        for (Method m : type.getMethods()) if (m.getName().equals(name) && m.getParameterCount() == count) return m;
        throw new NoSuchMethodException(type.getName() + "." + name);
    }

    private static void search() {
        searched = true;
        try {
            Class<?> data = Class.forName(DMZ + "stats.StatsData"), mine = Class.forName(DMZ + "quest.PlayerQuestData"),
                    registry = Class.forName(DMZ + "quest.QuestRegistry"), saga = Class.forName(DMZ + "quest.Saga"),
                    quest = Class.forName(DMZ + "quest.Quest"), reward = Class.forName(DMZ + "quest.QuestReward"),
                    checker = Class.forName(DMZ + "quest.QuestAvailabilityChecker"),
                    packet = Class.forName(DMZ + "network.C2S.QuestActionC2S"),
                    type = Class.forName(DMZ + "network.C2S.QuestActionC2S$ActionType");
            quests = method(data, "getPlayerQuestData", 0);
            status = method(data, "getStatus", 0);
            created = method(status.getReturnType(), "isHasCreatedCharacter", 0);
            questStatus = method(mine, "getQuestStatus", 1);
            tracked = method(mine, "getTrackedQuestId", 0);
            accepted = method(mine, "getAcceptedQuestIds", 0);
            completed = method(mine, "isQuestCompleted", 1);
            claimed = method(mine, "isRewardClaimed", 2);
            difficulty = method(mine, "getDifficulty", 0);
            party = method(mine, "isInParty", 0);
            leader = method(mine, "isPartyLeader", 1);
            sagas = method(registry, "getClientSagas", 0);
            sagaQuests = method(saga, "getQuests", 0);
            sagaName = method(saga, "getName", 0);
            sagaNeeds = method(saga, "getRequirements", 0);
            sagaBefore = method(sagaNeeds.getReturnType(), "previousSagaId", 0);
            id = method(quest, "getId", 0);
            title = method(quest, "getTitle", 0);
            rewards = method(quest, "getRewards", 0);
            claimMode = method(quest, "getClaimMode", 0);
            unlocked = method(reward, "isUnlockedFor", 1);
            available = method(checker, "isSagaQuestAvailable", 4);
            allowed = method(checker, "areStartRequirementsMet", 4);
            blocker = method(checker, "describeQuestStartBlocker", 4);
            send = method(Class.forName(DMZ + "network.NetworkHandler"), "sendToServer", 1);
            claim = Class.forName(DMZ + "network.C2S.ClaimQuestRewardC2S").getConstructor(String.class);
            action = packet.getConstructor(type, String.class, String.class);
            start = type.getField("START").get(null);
        } catch (ReflectiveOperationException | LinkageError e) {
            broken = true;
            ZenkaiSMPUtilities.LOGGER.info("DragonMineZ quests not found, sagas are not chained", e);
            return;
        }
        try {
            // The server sometimes closes the saga menu: in that case, nothing is sent.
            locked = method(Class.forName("com.nonopichy.yggdrasilremake.client.zenkai.ClientSagaLock"), "locked", 0);
        } catch (ReflectiveOperationException | LinkageError e) {
            locked = null;
        }
        try {
            // A duration condition only starts on the server after a first request: know whether it is the only one missing.
            Class<?> checker = Class.forName(DMZ + "quest.QuestAvailabilityChecker"), before = Class.forName(DMZ + "quest.QuestPrerequisites"),
                    where = Class.forName(DMZ + "quest.QuestAvailabilityChecker$EvaluationContext"),
                    options = Class.forName(DMZ + "quest.QuestAvailabilityChecker$EvalOptions");
            needs = method(Class.forName(DMZ + "quest.Quest"), "getStartRequirements", 0);
            context = where.getDeclaredConstructors()[0];
            context.setAccessible(true);
            Field prime = options.getDeclaredField("PRIME_TIMING");
            prime.setAccessible(true);
            untimed = prime.get(null);
            evaluate = checker.getDeclaredMethod("evaluate", before, where, options);
            evaluate.setAccessible(true);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            evaluate = null;
        }
    }

    /** On every tick: the quest starts from the first step in the right place. */
    public static void tick(Minecraft mc) {
        if (!Settings.get().sagaChain) {
            key = null;
            known = null;
            waiting = false;
            return;
        }
        if (mc.player == null || mc.level == null) return;
        if (!searched) search();
        if (broken) return;
        try {
            poll(mc, mc.player, System.currentTimeMillis());
        } catch (ReflectiveOperationException | RuntimeException e) {
            // At the slightest doubt, nothing more is sent until the next launch.
            broken = true;
            ZenkaiSMPUtilities.LOGGER.warn("DragonMineZ quests unreadable, sagas are no longer chained", e);
        }
    }


    private static void poll(Minecraft mc, LocalPlayer me, long now) throws ReflectiveOperationException {
        if (me != player) {
            player = me;
            playerSince = seen ? 0 : now;
            waiting = false;
            if (!me.getUUID().equals(account)) {
                account = me.getUUID();
                key = null;
                known = null;
            }
        }
        seen = false;
        Object data = Reflect.stats(me);
        if (data == null || !(boolean) created.invoke(status.invoke(data))) return;
        Object mine = quests.invoke(data);
        Map<?, ?> all = (Map<?, ?>) sagas.invoke(null);
        // In a party, the leader is the one who runs the quests.
        if (all.isEmpty() || (boolean) party.invoke(mine) && !(boolean) leader.invoke(mine, me.getUUID())) return;
        boolean settled = now - playerSince > SETTLE_MS;
        String name = follow(mine, all, settled);
        if (name == null) return;
        Object saga = all.get(name);
        read(name, saga);

        SagaLogic.Status[] states = new SagaLogic.Status[keys.length];
        boolean any = false;
        for (int i = 0; i < keys.length; i++) {
            states[i] = status(mine, keys[i]);
            any |= states[i] != SagaLogic.Status.NONE;
        }
        int front = SagaLogic.front(states);
        // Not received yet, or half received: a saga does not go backwards.
        if (!settled && (!any && !arrived(mine, all) || key != null && name.equals(SagaLogic.saga(key)) && front >= 0 && front < index)) return;
        if (front < 0) {
            if (claim(mine, keys.length - 1, now)) return;
            // Empty and not absent: an old quest left elsewhere must not take over.
            Settings.get().sagaFollow.put(account.toString(), "");
            key = null;
            say(L.t("Saga finished, well done!"));
            return;
        }
        if (!keys[front].equals(key)) {
            key = keys[front];
            index = front;
            before = SagaLogic.Status.NONE;
            held = told = toldLocked = ready = false;
            since = now;
            fresh();
        }
        SagaLogic.Status state = states[front];
        boolean was = held;
        held = SagaLogic.holds(held, asked, before, state);
        if (held && !was) say(L.t("Quest stopped or failed: %s. Start it again from the quest menu, or press the saga button, to go on.")
                .formatted(title(list.get(front))));
        before = state;
        if (front > 0) claim(mine, front - 1, now);
        if (state == SagaLogic.Status.ACTIVE) {
            asked = false;
            fresh();
            return;
        }
        if (held) return;

        Object next = list.get(front);
        boolean open = (front > 0 || previousDone(mine, saga, all))
                && (state == SagaLogic.Status.FAILED || (boolean) available.invoke(null, next, saga, front, data));
        boolean can = open && (boolean) allowed.invoke(null, next, key, me, data);
        boolean timed = !can && open && onlyTime(next, me, data);
        if (can != ready) {
            ready = can;
            readySince = now;
            fresh();
        }
        if (!can && !timed) {
            if (!told && now - since > 1500) {
                told = true;
                Component why = (Component) blocker.invoke(null, next, key, me, data);
                waits(next, why == null ? null : why.getString());
            }
            return;
        }
        // The fight starts at once: never in a menu, in photo mode or while down.
        if (!Popup.room(mc) || PhotoMode.active() || me.isDeadOrDying() || me.isSpectator()) return;
        if (locked()) {
            if (!toldLocked) {
                toldLocked = true;
                hint(L.t("The server has closed the saga menu for now."));
            }
            return;
        }
        if (now - readySince < Settings.get().sagaPause * 1000L) return;
        if (waiting) {
            if (now - sentAt < SagaLogic.ANSWER_MS) return;
            // Three requests without any answer: no use insisting.
            refuse(now, null);
            if (++silent >= 3) nextTry = now + 30_000;
        }
        boolean moved = refusals > 0 && silent == 0 && now - sentAt >= SagaLogic.MOVED_MS
                && tried.distManhattan(me.blockPosition()) >= SagaLogic.MOVED_BLOCKS;
        if (now < nextTry && !(moved && can)) return;
        send.invoke(null, action.newInstance(start, key, ""));
        waiting = true;
        sentAt = now;
        tried = me.blockPosition();
        nextTry = now + (timed ? TIMED_MS : 0);
    }

    /** A first quest finished in any saga: the server has already sent the player's quests. */
    private static boolean arrived(Object mine, Map<?, ?> all) throws ReflectiveOperationException {
        for (Map.Entry<?, ?> saga : all.entrySet()) {
            List<?> list = (List<?>) sagaQuests.invoke(saga.getValue());
            if (!list.isEmpty() && (boolean) completed.invoke(mine, saga.getKey() + ":" + id.invoke(list.get(0)))) return true;
        }
        return false;
    }

    /** New quest, or conditions that change: the next attempt goes right away. */
    private static void fresh() {
        refusals = silent = 0;
        nextTry = 0;
        waiting = false;
        reason = null;
    }

    private static void refuse(long now, String why) {
        waiting = false;
        refusals++;
        nextTry = Math.max(nextTry, now + SagaLogic.retry(refusals));
        if (why != null) reason = why;
        if (told || refusals < SAY_AFTER) return;
        told = true;
        waits(list.get(index), reason);
    }

    /** Server refusal. True when it answers our attempt: its message must not fill the chat. */
    public static boolean refused(Component why) {
        if (!waiting || key == null || player == null) return false;
        silent = 0;
        refuse(System.currentTimeMillis(), why.getString());
        return true;
    }

    private static void waits(Object quest, String why) {
        try {
            say(L.t("Next quest: %s. It starts by itself as soon as you can do it.").formatted(title(quest))
                    + (why == null || why.isBlank() ? "" : " (" + why + ")"));
        } catch (ReflectiveOperationException e) {
            ZenkaiSMPUtilities.LOGGER.debug("Unreadable quest title", e);
        }
    }

    private static boolean onlyTime(Object quest, LocalPlayer me, Object data) {
        if (evaluate == null) return false;
        try {
            Object wanted = needs.invoke(quest);
            return wanted != null && (boolean) evaluate.invoke(null, wanted, context.newInstance(data, me, key), untimed);
        } catch (ReflectiveOperationException | RuntimeException e) {
            evaluate = null;
            return false;
        }
    }

    /** The menu refuses a saga as long as the previous one is not finished, but the server does not: we respect the menu. */
    private static boolean previousDone(Object mine, Object saga, Map<?, ?> all) throws ReflectiveOperationException {
        Object wanted = sagaNeeds.invoke(saga);
        String name = wanted == null ? null : (String) sagaBefore.invoke(wanted);
        Object previous = name == null ? null : all.get(name);
        if (previous == null) return true;
        for (Object quest : (List<?>) sagaQuests.invoke(previous)) {
            if (!(boolean) completed.invoke(mine, name + ":" + id.invoke(quest))) return false;
        }
        return true;
    }

    private static void read(String name, Object saga) throws ReflectiveOperationException {
        List<?> now = (List<?>) sagaQuests.invoke(saga);
        if (now == list && name.equals(listOf) && now.size() == keys.length) return;
        String[] made = new String[now.size()];
        for (int i = 0; i < made.length; i++) made[i] = name + ":" + id.invoke(now.get(i));
        list = now;
        keys = made;
        listOf = name;
    }

    /** Followed saga: that of the button, or that of the last quest the player started. */
    private static String follow(Object mine, Map<?, ?> all, boolean settled) throws ReflectiveOperationException {
        Map<String, String> chosen = Settings.get().sagaFollow;
        Set<String> current = new HashSet<>();
        for (Object quest : (Collection<?>) accepted.invoke(mine)) current.add((String) quest);
        String name = chosen.get(account.toString()), fresh = null;
        if (known != null && (settled || !known.isEmpty())) {
            for (String quest : current) if (!known.contains(quest) && active(mine, all, quest)) fresh = SagaLogic.saga(quest);
        }
        // Empty list right after a lobby change: keep the former one, otherwise everything would look new.
        if (known == null || !current.isEmpty()) known = current;
        if (fresh == null && (name == null || !name.isEmpty() && !all.containsKey(name))) {
            String shown = (String) tracked.invoke(mine);
            if (active(mine, all, shown)) fresh = SagaLogic.saga(shown);
            for (String quest : current) if (fresh == null && active(mine, all, quest)) fresh = SagaLogic.saga(quest);
        }
        if (fresh == null) return name != null && all.containsKey(name) ? name : null;
        if (!fresh.equals(name)) {
            chosen.put(account.toString(), fresh);
            say(L.t("Saga in a row: %s. Type /%s to stop.")
                    .formatted(name(all.get(fresh)), ClientEvents.SAGA));
        }
        return fresh;
    }

    private static boolean active(Object mine, Map<?, ?> all, String quest) throws ReflectiveOperationException {
        String saga = SagaLogic.saga(quest);
        return saga != null && all.containsKey(saga) && status(mine, quest) == SagaLogic.Status.ACTIVE;
    }

    private static SagaLogic.Status status(Object mine, String quest) throws ReflectiveOperationException {
        return SagaLogic.Status.of(((Enum<?>) questStatus.invoke(mine, quest)).name());
    }

    /** Claims the reward of this quest, without ever holding back the next one. True as long as there is something left to wait for. */
    private static boolean claim(Object mine, int at, long now) throws ReflectiveOperationException {
        if (at < 0 || !reward(mine, list.get(at), keys[at])) {
            if (at >= 0 && keys[at].equals(claimKey)) {
                claimKey = null;
                hint(L.t("Rewards claimed: %s").formatted(title(list.get(at))));
            }
            return false;
        }
        if (!keys[at].equals(claimKey)) {
            claimKey = keys[at];
            claims = 0;
            claimAt = 0;
        }
        if (locked()) return true;
        if (now - claimAt < CLAIM_MS) return true;
        if (claims >= CLAIMS) return false;
        claims++;
        claimAt = now;
        send.invoke(null, claim.newInstance(claimKey));
        return true;
    }

    /** Same condition as the "Claim rewards" button. */
    private static boolean reward(Object mine, Object quest, String of) throws ReflectiveOperationException {
        if (((Enum<?>) claimMode.invoke(quest)).name().equals("NPC_ONLY")) return false;
        List<?> all = (List<?>) rewards.invoke(quest);
        for (int i = 0; i < all.size(); i++) {
            if ((boolean) unlocked.invoke(all.get(i), difficulty.invoke(mine)) && !(boolean) claimed.invoke(mine, of, i)) return true;
        }
        return false;
    }

    private static boolean locked() throws ReflectiveOperationException {
        return locked != null && (boolean) locked.invoke(null);
    }

    private static String title(Object quest) throws ReflectiveOperationException {
        return SagaLogic.title(Component.translatable((String) title.invoke(quest)).getString());
    }

    static String name(Object saga) throws ReflectiveOperationException {
        return Component.translatable((String) sagaName.invoke(saga)).getString();
    }

    /** Button of the quest menu: on only for the followed saga. */
    static boolean on(String saga) {
        LocalPlayer me = Minecraft.getInstance().player;
        return me != null && Settings.get().sagaChain && saga.equals(Settings.get().sagaFollow.get(me.getUUID().toString()));
    }

    public static void press(String saga) {
        LocalPlayer me = Minecraft.getInstance().player;
        if (me == null) return;
        Settings s = Settings.get();
        boolean on = !on(saga);
        s.sagaChain = on;
        if (on) {
            s.sagaFollow.put(me.getUUID().toString(), saga);
            restart();
        }
        s.save();
    }

    private static void restart() {
        key = null;
        asked = true;
        // The player has just seen their quests in the menu: they are received, nothing to wait for.
        playerSince = 0;
        seen = true;
    }

    /** Player command: stops, or resumes the same saga. */
    public static void toggle() {
        Settings s = Settings.get();
        s.sagaChain = !s.sagaChain;
        s.save();
        if (!s.sagaChain) {
            say(L.t("Saga stopped. Type /%s to resume.").formatted(ClientEvents.SAGA));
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
