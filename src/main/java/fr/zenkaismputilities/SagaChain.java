package fr.zenkaismputilities;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraftforge.common.capabilities.Capability;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Enchaîne les quêtes d'une saga commencée par le joueur : récompense, chapitre suivant, démarrage. Envoie seulement
 * ce qu'enverraient les boutons du Quest Tree de DragonMineZ, une action à la fois, et attend que le serveur la confirme.
 */
final class SagaChain {
    private SagaChain() {}

    private static final String DMZ = "com.dragonminez.common.";
    private static final int EVERY = 10, CLAIM_MS = 1000, ANSWER_MS = 10_000, LOST_MS = 10_000;

    private static boolean searched, broken;
    private static Capability<?> capability;
    private static Method quests, status, created, questStatus, tracked, accepted, claimed, difficulty, party, leader,
            sagas, sagaQuests, id, title, rewards, claimMode, unlocked, available, allowed, blocker, send, locked;
    private static Constructor<?> claim, action;
    private static Object start;

    /** Quête suivie, ou null si rien n'est enchaîné. */
    private static String key;
    /** Quête sur laquelle le joueur a arrêté : elle ne relance pas l'enchaînement. */
    private static String skipped;
    private static SagaLogic.Step seen, sent;
    private static long since, sentAt;
    private static boolean told;
    private static int ticks;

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
            capability = (Capability<?>) Class.forName(DMZ + "stats.StatsCapability").getField("INSTANCE").get(null);
            quests = method(data, "getPlayerQuestData", 0);
            status = method(data, "getStatus", 0);
            created = method(status.getReturnType(), "isHasCreatedCharacter", 0);
            questStatus = method(mine, "getQuestStatus", 1);
            tracked = method(mine, "getTrackedQuestId", 0);
            accepted = method(mine, "getAcceptedQuestIds", 0);
            claimed = method(mine, "isRewardClaimed", 2);
            difficulty = method(mine, "getDifficulty", 0);
            party = method(mine, "isInParty", 0);
            leader = method(mine, "isPartyLeader", 1);
            sagas = method(registry, "getClientSagas", 0);
            sagaQuests = method(saga, "getQuests", 0);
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
            // Le serveur ferme parfois le menu des sagas : dans ce cas, on n'envoie rien.
            locked = method(Class.forName("com.nonopichy.yggdrasilremake.client.zenkai.ClientSagaLock"), "locked", 0);
        } catch (ReflectiveOperationException | LinkageError e) {
            locked = null;
        }
    }

    static void tick(Minecraft mc) {
        if (ticks++ % EVERY != 0) return;
        if (!Settings.get().sagaChain) {
            key = skipped = null;
            return;
        }
        if (mc.player == null || mc.level == null) return;
        if (!searched) search();
        if (broken) return;
        try {
            poll(mc, mc.player);
        } catch (ReflectiveOperationException | RuntimeException e) {
            // Au moindre doute, plus rien n'est envoyé jusqu'au prochain lancement.
            broken = true;
            key = null;
            ZenkaiSMPUtilities.LOGGER.warn("DragonMineZ quests unreadable, sagas are no longer chained", e);
        }
    }

    private static void poll(Minecraft mc, LocalPlayer player) throws ReflectiveOperationException {
        Object data = player.getCapability(capability).resolve().orElse(null);
        // Après une connexion ou un changement de lobby, les quêtes arrivent un peu plus tard.
        if (data == null || !(boolean) created.invoke(status.invoke(data))) return;
        Object mine = quests.invoke(data);
        Map<?, ?> all = (Map<?, ?>) sagas.invoke(null);
        // Dans un groupe, c'est le chef qui mène les quêtes.
        if (all.isEmpty() || (boolean) party.invoke(mine) && !(boolean) leader.invoke(mine, player.getUUID())) return;
        follow(mine, all);
        if (key == null) return;

        String name = SagaLogic.saga(key);
        Object saga = all.get(name);
        List<?> list = saga == null ? List.of() : (List<?>) sagaQuests.invoke(saga);
        int index = -1;
        for (int i = 0; i < list.size(); i++) if (key.equals(name + ":" + id.invoke(list.get(i)))) index = i;
        if (index < 0) return;
        Object next = index + 1 < list.size() ? list.get(index + 1) : null;
        String nextKey = next == null ? null : name + ":" + id.invoke(next);
        SagaLogic.Status nextStatus = next == null ? null : status(mine, nextKey);
        boolean ready = next != null && (nextStatus == SagaLogic.Status.FAILED || (boolean) available.invoke(null, next, saga, index + 1, data))
                && (boolean) allowed.invoke(null, next, nextKey, player, data);
        SagaLogic.Step step = SagaLogic.step(status(mine, key), reward(mine, list.get(index)), nextStatus, ready);

        long now = System.currentTimeMillis();
        if (step != seen) {
            seen = step;
            since = now;
        }
        if (sent != null) {
            if (step == sent) {
                if (now - sentAt > ANSWER_MS) end(L.t("Saga stopped: the server did not answer. Continue from the quest menu.",
                        "Saga arrêtée : le serveur n'a pas répondu. Continue depuis le menu des quêtes."));
                return;
            }
            if (sent == SagaLogic.Step.CLAIM) hint(L.t("Rewards claimed: %s", "Récompenses réclamées : %s").formatted(title(list.get(index))));
            sent = null;
        }
        switch (step) {
            case CLAIM -> {
                if (now - since < CLAIM_MS || locked()) return;
                send(step, claim.newInstance(key), now);
            }
            case START -> {
                // Le combat commence aussitôt : jamais dans un menu, en mode photo ou à terre.
                if (mc.screen != null || PhotoMode.active() || player.isDeadOrDying() || player.isSpectator() || locked()) since = now;
                if (now - since < Settings.get().sagaDelay * 1000L) return;
                send(step, action.newInstance(start, nextKey, ""), now);
            }
            case WAIT -> {
                if (told || now - since < 2000) return;
                told = true;
                Component why = (Component) blocker.invoke(null, next, nextKey, player, data);
                say(L.t("Next quest: %s. It starts by itself as soon as you can do it.",
                        "Quête suivante : %s. Elle démarre toute seule dès que tu peux la faire.").formatted(title(next))
                        + (why == null ? "" : " (" + why.getString() + ")"));
            }
            case NEXT -> {
                key = nextKey;
                seen = null;
                told = false;
            }
            case END -> end(L.t("Saga finished, well done!", "Saga terminée, bravo !"));
            case FAILED -> end(L.t("Quest failed: the saga stops here. Start the quest again to resume.",
                    "Quête ratée : la saga s'arrête ici. Relance la quête pour reprendre."));
            case LOST -> {
                if (now - since > LOST_MS) end(L.t("Quest cancelled: the saga stops here.", "Quête annulée : la saga s'arrête ici."));
            }
            default -> { }
        }
    }

    /** Suit la quête de saga en cours : la première ouvre l'enchaînement, les suivantes le font avancer. */
    private static void follow(Object mine, Map<?, ?> all) throws ReflectiveOperationException {
        String found = (String) tracked.invoke(mine);
        if (!active(mine, all, found)) {
            found = null;
            if (key == null) {
                for (Object other : (Collection<?>) accepted.invoke(mine)) {
                    if (found == null && active(mine, all, (String) other)) found = (String) other;
                }
            }
        }
        if (found == null || found.equals(key) || found.equals(skipped)) return;
        boolean same = key != null && SagaLogic.saga(found).equals(SagaLogic.saga(key));
        Object quest = null;
        for (Object q : (List<?>) sagaQuests.invoke(all.get(SagaLogic.saga(found)))) {
            if (found.endsWith(":" + id.invoke(q))) quest = q;
        }
        if (quest == null) return;
        key = found;
        skipped = null;
        seen = sent = null;
        told = false;
        if (same) hint(L.t("Quest started: %s", "Quête démarrée : %s").formatted(title(quest)));
        else say(L.t("Saga in a row from: %s. Type /%s to stop.", "Saga enchaînée à partir de : %s. Tape /%s pour arrêter.")
                .formatted(title(quest), ClientEvents.SAGA));
    }

    private static boolean active(Object mine, Map<?, ?> all, String quest) throws ReflectiveOperationException {
        String saga = SagaLogic.saga(quest);
        return saga != null && all.containsKey(saga) && status(mine, quest) == SagaLogic.Status.ACTIVE;
    }

    private static SagaLogic.Status status(Object mine, String quest) throws ReflectiveOperationException {
        return SagaLogic.Status.of(((Enum<?>) questStatus.invoke(mine, quest)).name());
    }

    /** Même condition que le bouton « Claim rewards ». */
    private static boolean reward(Object mine, Object quest) throws ReflectiveOperationException {
        if (((Enum<?>) claimMode.invoke(quest)).name().equals("NPC_ONLY")) return false;
        List<?> list = (List<?>) rewards.invoke(quest);
        for (int i = 0; i < list.size(); i++) {
            if ((boolean) unlocked.invoke(list.get(i), difficulty.invoke(mine)) && !(boolean) claimed.invoke(mine, key, i)) return true;
        }
        return false;
    }

    private static boolean locked() throws ReflectiveOperationException {
        return locked != null && (boolean) locked.invoke(null);
    }

    private static void send(SagaLogic.Step step, Object packet, long now) throws ReflectiveOperationException {
        send.invoke(null, packet);
        sent = step;
        sentAt = now;
    }

    private static String title(Object quest) throws ReflectiveOperationException {
        return SagaLogic.title(Component.translatable((String) title.invoke(quest)).getString());
    }

    private static void end(String why) {
        key = null;
        seen = sent = null;
        say(why);
    }

    /** Commande du joueur : arrête, ou reprend la quête de saga en cours. */
    static void toggle() {
        if (key != null) {
            skipped = key;
            end(L.t("Saga stopped. Type /%s to resume.", "Saga arrêtée. Tape /%s pour reprendre.").formatted(ClientEvents.SAGA));
            return;
        }
        // Reprise : on repart de la quête arrêtée, même si elle vient d'être finie.
        key = skipped;
        skipped = null;
        seen = sent = null;
        told = false;
        Settings.get().sagaChain = true;
        say(broken ? L.t("Saga quests cannot be read with this modpack.", "Les quêtes de saga sont illisibles avec ce modpack.")
                : L.t("Ready: the quests of the saga you play follow one another.",
                "C'est prêt : les quêtes de la saga que tu joues s'enchaînent."));
    }

    private static void say(String text) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) player.displayClientMessage(Ui.text("[Zenkai] " + text), false);
    }

    private static void hint(String text) {
        Minecraft.getInstance().gui.setOverlayMessage(Ui.text(text), false);
    }
}
