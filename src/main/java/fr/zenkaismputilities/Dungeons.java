package fr.zenkaismputilities;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Donjons : /exit dès que la récompense est donnée, et entrée automatique derrière un membre du groupe ou du clan.
 * Le serveur n'annonce que l'ouverture d'un donjon, pas qui y entre : la liste de /dungeon est relue sans s'afficher, et
 * seulement tant qu'un donjon dont le joueur a la clé est ouvert. L'entrée passe par le même message que le bouton JOIN.
 */
public final class Dungeons {
    private Dungeons() {}

    private static final String EXTRA = "com.nonopichy.yggdrasilremake.", DMZ = "com.dragonminez.common.";
    private static final String MENU = EXTRA + "client.zenkai.gui.DungeonMenuScreen", VICTORY = EXTRA + "client.zenkai.gui.DungeonVictoryScreen";
    /** Entre deux lectures, pour une réponse, et si l'argent de la victoire n'est jamais annoncé. */
    private static final long EVERY_MS = 10_000, ANSWER_MS = 5_000, UNPAID_MS = 3_000;
    private static final int MAX_SILENT = 3;

    private static long exitAt = -1;

    private static boolean searched, broken;
    private static Method quests, inParty, partyIds, keyOf, send, clanSync;
    private static Field clanHas, clanMembers;
    private static Constructor<?> action;

    /** Membres du groupe annoncés dans le chat : ceux d'un autre lobby ne sont pas dans le tab. */
    private static final Set<String> TOLD = new HashSet<>();
    private static final Map<UUID, String> NAMES = new HashMap<>();
    private static Set<String> friends = Set.of(), keys = Set.of(), near = Set.of();
    private static final Set<String> DONE = new HashSet<>();
    /** Donjons privés tentés avec le mot de passe actuel. */
    private static final Set<String> CODED = new HashSet<>();
    private static final String CODE = EXTRA + "client.zenkai.gui.DungeonCodeScreen";
    private static Screen filled;
    private static boolean wanted, asked, sending, clanAsked;
    private static long askedAt, nextAt;
    private static int silent, ticks;

    private static Method method(Class<?> type, String name, int count) throws NoSuchMethodException {
        for (Method m : type.getMethods()) if (m.getName().equals(name) && m.getParameterCount() == count) return m;
        throw new NoSuchMethodException(type.getName() + "." + name);
    }

    private static void search() {
        searched = true;
        try {
            String net = EXTRA + "common.zenkai.net.";
            keyOf = method(Class.forName(EXTRA + "common.zenkai.items.DungeonKeyItem"), "dungeonId", 1);
            send = method(Class.forName(net + "ZenkaiNet"), "sendToServer", 1);
            action = Class.forName(net + "DungeonActionC2S").getConstructor(byte.class, String.class, int.class, boolean.class, String.class);
            quests = method(Class.forName(DMZ + "stats.StatsData"), "getPlayerQuestData", 0);
            inParty = method(quests.getReturnType(), "isInParty", 0);
            partyIds = method(quests.getReturnType(), "getPartyMemberIds", 0);
            clanSync = method(Class.forName(EXTRA + "client.clan.ClanClient"), "requestDataSync", 0);
            Class<?> clan = Class.forName(EXTRA + "client.clan.ClanClientData");
            clanHas = clan.getField("hasClan");
            clanMembers = clan.getField("members");
        } catch (ReflectiveOperationException | LinkageError e) {
            fail(e);
        }
    }

    /** Au moindre doute, plus rien n'est envoyé jusqu'au prochain lancement. */
    private static void fail(Throwable why) {
        broken = true;
        asked = wanted = false;
        ZenkaiSMPUtilities.LOGGER.warn("Dungeons of ZenkaiExtra changed, automatic join is off", why);
    }

    private static boolean joins() {
        Settings s = Settings.get();
        return (s.dungeonParty || s.dungeonClan) && !broken;
    }

    // ------------------------------------------------------------------ chat

    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void onChat(ClientChatReceivedEvent event) {
        if (!event.isSystem()) return;
        String line = event.getMessage().getString();
        Busy.line(line);
        long now = System.currentTimeMillis();
        DungeonLogic.End end = Settings.get().dungeonExit ? DungeonLogic.end(line) : DungeonLogic.End.NONE;
        // L'argent est annoncé juste après la victoire : on part à ce moment-là, le reste n'est qu'un secours.
        if (end == DungeonLogic.End.PAID) exitAt = now + Settings.get().dungeonExitDelayMs;
        else if (end == DungeonLogic.End.WON) exitAt = now + UNPAID_MS + Settings.get().dungeonExitDelayMs;
        else if (DungeonLogic.left(line)) exitAt = -1;

        DungeonLogic.Party party = DungeonLogic.party(PartyKeep.english(event.getMessage()));
        if (party != null) {
            if (party.name() == null) TOLD.clear();
            else if (party.exists()) TOLD.add(party.name());
            else TOLD.remove(party.name());
        }
        if (!joins()) return;
        if (DungeonLogic.clanChanged(line)) clanAsked = false;
        String opener = DungeonLogic.opener(line);
        if (opener == null) return;
        wanted = true;
        if (!friends.contains(DungeonLogic.key(opener))) return;
        // Un nouveau donjon d'un ami peut reprendre la salle du précédent.
        DONE.clear();
        nextAt = 0;
    }

    @SubscribeEvent
    public static void onJoin(ClientPlayerNetworkEvent.LoggingIn event) {
        asked = clanAsked = false;
        exitAt = -1;
        silent = 0;
        wanted = true;
    }

    /** Le joueur ouvre lui-même la liste : elle doit s'afficher. */
    public static void sent(String command) {
        if (!sending && command.startsWith("dungeon")) asked = false;
    }

    // ------------------------------------------------------------------ à chaque tick

    static void tick(Minecraft mc) {
        long now = System.currentTimeMillis();
        if (exitAt >= 0 && now >= exitAt && mc.player != null && Busy.settled()) {
            exitAt = -1;
            if (Settings.get().dungeonExit) {
                mc.player.connection.sendCommand("exit");
                Quick.say(L.t("Dungeon finished: /exit sent.", "Donjon terminé : /exit envoyé."), Quick.EXIT);
            }
        }
        if (++ticks % 10 != 0) return;
        if (!joins()) {
            friends = keys = near = Set.of();
            asked = false;
            return;
        }
        if (mc.player == null || mc.level == null) return;
        if (!searched) search();
        if (broken) return;
        try {
            if (ticks % 20 == 0) look(mc, now);
            ask(mc, now);
        } catch (ReflectiveOperationException | RuntimeException e) {
            fail(e);
        }
    }

    private static void look(Minecraft mc, long now) throws ReflectiveOperationException {
        Set<String> names = new HashSet<>(), held = new HashSet<>(), seen = new HashSet<>();
        if (Settings.get().dungeonParty) party(mc, names);
        if (Settings.get().dungeonClan) {
            if (!clanAsked) {
                clanAsked = true;
                clanSync.invoke(null);
            }
            if (clanHas.getBoolean(null)) {
                for (Object member : (List<?>) clanMembers.get(null)) names.add(DungeonLogic.key((String) method(member.getClass(), "name", 0).invoke(member)));
            }
        }
        names.remove(DungeonLogic.key(mc.getUser().getName()));
        Inventory inventory = mc.player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            String id = stack.isEmpty() ? null : (String) keyOf.invoke(null, stack);
            if (id != null) held.add(id);
        }
        for (String name : names) if (mc.player.connection.getPlayerInfo(name) != null || listed(mc, name)) seen.add(name);
        // Un ami quitte ce lobby : il vient peut-être d'entrer dans un donjon.
        for (String name : near) {
            if (!names.contains(name) || seen.contains(name)) continue;
            wanted = true;
            nextAt = Math.min(nextAt, now);
        }
        if (!names.equals(friends) || !held.equals(keys)) wanted = true;
        friends = names;
        keys = held;
        near = seen;
    }

    /** Le tab garde les majuscules du pseudo. */
    private static boolean listed(Minecraft mc, String name) {
        for (PlayerInfo info : mc.player.connection.getOnlinePlayers()) if (info.getProfile().getName().equalsIgnoreCase(name)) return true;
        return false;
    }

    private static void party(Minecraft mc, Set<String> names) throws ReflectiveOperationException {
        Object data = Reflect.stats(mc.player);
        if (data == null) return;
        Object mine = quests.invoke(data);
        if (!(boolean) inParty.invoke(mine)) return;
        for (Object id : (List<?>) partyIds.invoke(mine)) {
            PlayerInfo info = mc.player.connection.getPlayerInfo((UUID) id);
            if (info != null) NAMES.put((UUID) id, info.getProfile().getName());
            String name = NAMES.get(id);
            if (name != null) names.add(DungeonLogic.key(name));
        }
        for (String name : TOLD) names.add(DungeonLogic.key(name));
        // Chaque lobby garde ses vieux groupes : sans ce tri, le joueur suivait dans un donjon quelqu'un qu'il avait quitté depuis longtemps.
        names.removeIf(name -> !PartyKeep.knows(name));
    }

    /** Aucun menu ouvert, sauf le chat ou le résultat du donjon que le joueur vient de finir. */
    private static boolean free(Minecraft mc) {
        return (Popup.room(mc) || mc.screen.getClass().getName().equals(VICTORY)) && !Busy.now(mc) && Busy.settled();
    }

    private static void ask(Minecraft mc, long now) {
        if (asked && now - askedAt > ANSWER_MS) {
            asked = false;
            silent++;
        }
        if (!wanted || asked || now < nextAt || silent >= MAX_SILENT || friends.isEmpty() || keys.isEmpty() || !free(mc)) return;
        asked = sending = true;
        askedAt = now;
        nextAt = now + EVERY_MS;
        mc.player.connection.sendCommand("dungeon");
        sending = false;
    }

    // ------------------------------------------------------------------ réponse

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onOpen(ScreenEvent.Opening event) {
        Screen screen = event.getNewScreen();
        if (!asked || screen == null || !screen.getClass().getName().equals(MENU)) return;
        asked = false;
        silent = 0;
        event.setCanceled(true);
        // Options coupées pendant que la liste arrivait : on ne rejoint plus rien.
        if (!joins()) return;
        try {
            List<DungeonLogic.Run> runs = read(screen);
            // Une partie finie n'est plus dans la liste : sa salle pourra resservir.
            DONE.removeIf(id -> runs.stream().noneMatch(run -> run.id().equals(id)));
            Minecraft mc = Minecraft.getInstance();
            String code = Settings.get().dungeonCode;
            DungeonLogic.Run run = free(mc) ? DungeonLogic.pick(runs, friends, keys, DONE, !code.isEmpty()) : null;
            wanted = DungeonLogic.worth(runs, keys, DONE, !code.isEmpty());
            if (run == null) return;
            // Un seul essai : un mauvais mot de passe n'est jamais renvoyé en boucle.
            DONE.add(run.id());
            String server = run.local() ? "" : run.server();
            if (run.closed()) {
                CODED.add(run.id());
                // Comme DungeonCodeScreen : le mot de passe suit le nom du serveur.
                server += "|" + code;
            }
            send.invoke(null, action.newInstance((byte) 1, run.dungeon(), run.room(), false, server));
            Quick.say((run.closed() ? L.t("%s is in %s: joining with your key and your password.", "%s est dans %s : tu y vas avec ta clé et ton mot de passe.")
                    : L.t("%s is in %s: joining with your key.", "%s est dans %s : tu y vas avec ta clé."))
                    .formatted(run.friend(friends), ChatLogic.plain(run.name())), Quick.JOIN);
        } catch (ReflectiveOperationException | RuntimeException e) {
            fail(e);
        }
    }

    /** Mot de passe changé dans les réglages : les donjons privés refusés avec l'ancien peuvent être retentés. */
    static void codeChanged() {
        DONE.removeAll(CODED);
        CODED.clear();
        wanted = true;
    }

    /** Fenêtre du mot de passe ouverte par le joueur, pour entrer ou pour créer : déjà remplie, il n'a plus qu'à valider. */
    @SubscribeEvent
    public static void onCode(ScreenEvent.Init.Post event) {
        Screen screen = event.getScreen();
        String code = Settings.get().dungeonCode;
        // Une fois par ouverture : redimensionner la fenêtre ne doit pas effacer ce que le joueur a écrit.
        if (code.isEmpty() || screen == filled || !screen.getClass().getName().equals(CODE)) return;
        filled = screen;
        for (var child : screen.children()) if (child instanceof EditBox box) box.setValue(code);
    }

    private static List<DungeonLogic.Run> read(Screen screen) throws ReflectiveOperationException {
        List<DungeonLogic.Run> runs = new ArrayList<>();
        for (Object entry : (List<?>) Reflect.get(screen, "entries")) {
            List<String> members = new ArrayList<>();
            Object inside = Reflect.call(entry, "members");
            if (inside != null) for (Object name : (List<?>) inside) members.add(String.valueOf(name));
            runs.add(new DungeonLogic.Run((String) Reflect.call(entry, "server"), (boolean) Reflect.call(entry, "local"), (String) Reflect.call(entry, "dungeonId"),
                    (int) Reflect.call(entry, "sala"), (String) Reflect.call(entry, "name"), (byte) Reflect.call(entry, "status"), (String) Reflect.call(entry, "difficulty"),
                    String.valueOf(Reflect.call(entry, "opener")), members));
        }
        return runs;
    }
}
