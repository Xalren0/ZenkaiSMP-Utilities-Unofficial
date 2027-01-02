package fr.zenkaismputilities.world;

import fr.zenkaismputilities.core.Reflect;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

/**
 * The quests of DragonMineZ, read by their names: the only class of the saga chain to look at when the modpack changes. Created once; when
 * something is missing, the constructor throws and no saga is chained.
 */
final class QuestApi {
    private static final String DMZ = "com.dragonminez.common.";

    private final Method quests, status, created, questStatus, tracked, accepted, completed, claimed, difficulty, party, leader, sagas,
            sagaQuests, sagaName, sagaNeeds, sagaBefore, id, title, rewards, claimMode, unlocked, available, allowed, blocker, send;
    private final Constructor<?> claim, action;
    private final Object start;
    /** Null: the server never closes the saga menu. */
    private final Method locked;
    /** Null: a duration condition cannot be told apart from the others. */
    private Timing timing;

    /** Conditions of a quest, evaluated without their duration: it only starts on the server after a first request. */
    private record Timing(Method needs, Method evaluate, Constructor<?> context, Object untimed) {}

    QuestApi() throws ReflectiveOperationException {
        Class<?> data = Class.forName(DMZ + "stats.StatsData"), mine = Class.forName(DMZ + "quest.PlayerQuestData"),
                registry = Class.forName(DMZ + "quest.QuestRegistry"), saga = Class.forName(DMZ + "quest.Saga"),
                quest = Class.forName(DMZ + "quest.Quest"), reward = Class.forName(DMZ + "quest.QuestReward"),
                checker = Class.forName(DMZ + "quest.QuestAvailabilityChecker"),
                packet = Class.forName(DMZ + "network.C2S.QuestActionC2S"),
                type = Class.forName(DMZ + "network.C2S.QuestActionC2S$ActionType");
        quests = Reflect.any(data, "getPlayerQuestData", 0);
        status = Reflect.any(data, "getStatus", 0);
        created = Reflect.any(status.getReturnType(), "isHasCreatedCharacter", 0);
        questStatus = Reflect.any(mine, "getQuestStatus", 1);
        tracked = Reflect.any(mine, "getTrackedQuestId", 0);
        accepted = Reflect.any(mine, "getAcceptedQuestIds", 0);
        completed = Reflect.any(mine, "isQuestCompleted", 1);
        claimed = Reflect.any(mine, "isRewardClaimed", 2);
        difficulty = Reflect.any(mine, "getDifficulty", 0);
        party = Reflect.any(mine, "isInParty", 0);
        leader = Reflect.any(mine, "isPartyLeader", 1);
        sagas = Reflect.any(registry, "getClientSagas", 0);
        sagaQuests = Reflect.any(saga, "getQuests", 0);
        sagaName = Reflect.any(saga, "getName", 0);
        sagaNeeds = Reflect.any(saga, "getRequirements", 0);
        sagaBefore = Reflect.any(sagaNeeds.getReturnType(), "previousSagaId", 0);
        id = Reflect.any(quest, "getId", 0);
        title = Reflect.any(quest, "getTitle", 0);
        rewards = Reflect.any(quest, "getRewards", 0);
        claimMode = Reflect.any(quest, "getClaimMode", 0);
        unlocked = Reflect.any(reward, "isUnlockedFor", 1);
        available = Reflect.any(checker, "isSagaQuestAvailable", 4);
        allowed = Reflect.any(checker, "areStartRequirementsMet", 4);
        blocker = Reflect.any(checker, "describeQuestStartBlocker", 4);
        send = Reflect.any(Class.forName(DMZ + "network.NetworkHandler"), "sendToServer", 1);
        claim = Class.forName(DMZ + "network.C2S.ClaimQuestRewardC2S").getConstructor(String.class);
        action = packet.getConstructor(type, String.class, String.class);
        start = type.getField("START").get(null);
        locked = lock();
        timing = timing();
    }

    private static Method lock() {
        try {
            return Reflect.any(Class.forName("com.nonopichy.yggdrasilremake.client.zenkai.ClientSagaLock"), "locked", 0);
        } catch (ReflectiveOperationException | LinkageError e) {
            return null;
        }
    }

    private static Timing timing() {
        try {
            Class<?> checker = Class.forName(DMZ + "quest.QuestAvailabilityChecker"), before = Class.forName(DMZ + "quest.QuestPrerequisites"),
                    where = Class.forName(DMZ + "quest.QuestAvailabilityChecker$EvaluationContext"),
                    options = Class.forName(DMZ + "quest.QuestAvailabilityChecker$EvalOptions");
            Constructor<?> context = where.getDeclaredConstructors()[0];
            context.setAccessible(true);
            Field prime = options.getDeclaredField("PRIME_TIMING");
            prime.setAccessible(true);
            Method evaluate = checker.getDeclaredMethod("evaluate", before, where, options);
            evaluate.setAccessible(true);
            return new Timing(Reflect.any(Class.forName(DMZ + "quest.Quest"), "getStartRequirements", 0), evaluate, context, prime.get(null));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            return null;
        }
    }

    // ------------------------------------------------------------------ sagas

    /** Sagas of the server, by identifier. */
    Map<?, ?> sagas() throws ReflectiveOperationException {
        return (Map<?, ?>) sagas.invoke(null);
    }

    List<?> quests(Object saga) throws ReflectiveOperationException {
        return (List<?>) sagaQuests.invoke(saga);
    }

    /** Name of a saga in the language of the game. */
    String name(Object saga) throws ReflectiveOperationException {
        return Component.translatable((String) sagaName.invoke(saga)).getString();
    }

    /** Saga to finish before this one, or null. */
    String previous(Object saga) throws ReflectiveOperationException {
        Object wanted = sagaNeeds.invoke(saga);
        return wanted == null ? null : (String) sagaBefore.invoke(wanted);
    }

    /** The server sometimes closes the saga menu: in that case, nothing is sent. */
    boolean closed() throws ReflectiveOperationException {
        return locked != null && (boolean) locked.invoke(null);
    }

    // ------------------------------------------------------------------ quests

    Object id(Object quest) throws ReflectiveOperationException {
        return id.invoke(quest);
    }

    String title(Object quest) throws ReflectiveOperationException {
        return SagaLogic.title(Component.translatable((String) title.invoke(quest)).getString());
    }

    boolean available(Object quest, Object saga, int index, Object data) throws ReflectiveOperationException {
        return (boolean) available.invoke(null, quest, saga, index, data);
    }

    boolean allowed(Object quest, String key, LocalPlayer player, Object data) throws ReflectiveOperationException {
        return (boolean) allowed.invoke(null, quest, key, player, data);
    }

    /** What prevents the quest from starting, in the words of DragonMineZ, or null. */
    String blocker(Object quest, String key, LocalPlayer player, Object data) throws ReflectiveOperationException {
        Component why = (Component) blocker.invoke(null, quest, key, player, data);
        return why == null ? null : why.getString();
    }

    /** True when only a duration is missing. */
    boolean onlyTime(Object quest, String key, LocalPlayer player, Object data) {
        if (timing == null) return false;
        try {
            Object wanted = timing.needs.invoke(quest);
            return wanted != null && (boolean) timing.evaluate.invoke(null, wanted, timing.context.newInstance(data, player, key),
                    timing.untimed);
        } catch (ReflectiveOperationException | RuntimeException e) {
            timing = null;
            return false;
        }
    }

    // ------------------------------------------------------------------ player

    /** Quests of the player, or null before their character is created. data: their DragonMineZ sheet. */
    Object mine(Object data) throws ReflectiveOperationException {
        return data == null || !(boolean) created.invoke(status.invoke(data)) ? null : quests.invoke(data);
    }

    /** In a party, the leader is the one who runs the quests. */
    boolean follower(Object mine, UUID player) throws ReflectiveOperationException {
        return (boolean) party.invoke(mine) && !(boolean) leader.invoke(mine, player);
    }

    SagaLogic.Status status(Object mine, String key) throws ReflectiveOperationException {
        return SagaLogic.Status.of(((Enum<?>) questStatus.invoke(mine, key)).name());
    }

    boolean completed(Object mine, String key) throws ReflectiveOperationException {
        return (boolean) completed.invoke(mine, key);
    }

    /** Quest shown on the screen of the player. */
    String tracked(Object mine) throws ReflectiveOperationException {
        return (String) tracked.invoke(mine);
    }

    Collection<?> accepted(Object mine) throws ReflectiveOperationException {
        return (Collection<?>) accepted.invoke(mine);
    }

    /** Same condition as the "Claim rewards" button. */
    boolean reward(Object mine, Object quest, String key) throws ReflectiveOperationException {
        if (((Enum<?>) claimMode.invoke(quest)).name().equals("NPC_ONLY")) return false;
        List<?> all = (List<?>) rewards.invoke(quest);
        for (int i = 0; i < all.size(); i++) {
            if ((boolean) unlocked.invoke(all.get(i), difficulty.invoke(mine)) && !(boolean) claimed.invoke(mine, key, i)) return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ requests, those of the buttons of the quest menu

    void start(String key) throws ReflectiveOperationException {
        send.invoke(null, action.newInstance(start, key, ""));
    }

    void claim(String key) throws ReflectiveOperationException {
        send.invoke(null, claim.newInstance(key));
    }
}
