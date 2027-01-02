package fr.zenkaismputilities.travel;

import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.chat.ChatLogic;
import fr.zenkaismputilities.core.Busy;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Popup;
import fr.zenkaismputilities.core.Quick;
import fr.zenkaismputilities.core.Settings;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.world.entity.player.Inventory;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * Dungeons: /exit as soon as the reward is given, and automatic entry behind a member of the party or clan. The server only announces the
 * opening of a dungeon, not who enters: the list of /dungeon is read again without being shown, and only while a dungeon whose key the
 * player owns is open. Entering goes through the same message as the JOIN button.
 */
public final class Dungeons {
    private Dungeons() {}

    /** Between two reads, for an answer, and when the money of the victory is never announced. */
    private static final long EVERY_MS = 10_000, ANSWER_MS = 5_000, UNPAID_MS = 3_000;
    private static final int MAX_SILENT = 3;

    private static long exitAt = -1;

    private static DungeonApi api;
    private static boolean broken;

    /** Party members announced in the chat: those of another lobby are not in the tab list. */
    private static final Set<String> TOLD = new HashSet<>();
    private static final Map<UUID, String> NAMES = new HashMap<>();
    private static Set<String> friends = Set.of(), keys = Set.of(), near = Set.of();
    private static final Set<String> DONE = new HashSet<>();
    /** Private dungeons tried with the current password. */
    private static final Set<String> CODED = new HashSet<>();
    private static Screen filled;
    private static boolean wanted, asked, sending, clanAsked;
    private static long askedAt, nextAt;
    private static int silent, ticks;

    /** At the slightest doubt, nothing more is sent until the next launch. */
    private static void fail(Throwable why) {
        broken = true;
        asked = wanted = false;
        ZenkaiSMPUtilities.LOGGER.warn("Dungeons of ZenkaiExtra changed, automatic join is off", why);
    }

    private static boolean joins() {
        Settings s = Settings.get();
        return (s.travel.dungeonParty || s.travel.dungeonClan) && !broken;
    }

    // ------------------------------------------------------------------ chat

    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void onChat(ClientChatReceivedEvent event) {
        if (!event.isSystem()) return;
        String line = event.getMessage().getString();
        Busy.line(line);
        long now = System.currentTimeMillis();
        DungeonLogic.End end = Settings.get().travel.dungeonExit ? DungeonLogic.end(line) : DungeonLogic.End.NONE;
        // The money is announced right after the victory: we leave at that moment, the rest is only a fallback.
        if (end == DungeonLogic.End.PAID) exitAt = now + Settings.get().travel.dungeonExitDelayMs;
        else if (end == DungeonLogic.End.WON) exitAt = now + UNPAID_MS + Settings.get().travel.dungeonExitDelayMs;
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
        // A new dungeon from a friend may take over the room of the previous one.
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

    /** The player opens the list themselves: it must be shown. */
    public static void sent(String command) {
        if (!sending && command.startsWith("dungeon")) asked = false;
    }

    // ------------------------------------------------------------------ on every tick

    public static void tick(Minecraft mc) {
        long now = System.currentTimeMillis();
        if (exitAt >= 0 && now >= exitAt && mc.player != null && Busy.settled()) {
            exitAt = -1;
            if (Settings.get().travel.dungeonExit) {
                mc.player.connection.sendCommand("exit");
                Quick.say(L.t("Dungeon finished: /exit sent."), Quick.EXIT);
            }
        }
        if (++ticks % 10 != 0) return;
        if (!joins()) {
            friends = keys = near = Set.of();
            asked = false;
            return;
        }
        if (mc.player == null || mc.level == null || broken) return;
        try {
            if (api == null) api = new DungeonApi();
            if (ticks % 20 == 0) look(mc, now);
            ask(mc, now);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            fail(e);
        }
    }

    private static void look(Minecraft mc, long now) throws ReflectiveOperationException {
        Set<String> names = new HashSet<>(), held = new HashSet<>(), seen = new HashSet<>();
        if (Settings.get().travel.dungeonParty) party(mc, names);
        if (Settings.get().travel.dungeonClan) {
            if (!clanAsked) {
                clanAsked = true;
                api.askClan();
            }
            for (String member : api.clan()) names.add(DungeonLogic.key(member));
        }
        names.remove(DungeonLogic.key(mc.getUser().getName()));
        Inventory inventory = mc.player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            String id = api.key(inventory.getItem(i));
            if (id != null) held.add(id);
        }
        for (String name : names) if (mc.player.connection.getPlayerInfo(name) != null || listed(mc, name)) seen.add(name);
        // A friend leaves this lobby: they may have just entered a dungeon.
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

    /** The tab list keeps the capitals of the name. */
    private static boolean listed(Minecraft mc, String name) {
        for (PlayerInfo info : mc.player.connection.getOnlinePlayers()) if (info.getProfile().getName().equalsIgnoreCase(name)) return true;
        return false;
    }

    private static void party(Minecraft mc, Set<String> names) throws ReflectiveOperationException {
        List<UUID> party = api.party(mc.player);
        if (party.isEmpty()) return;
        for (UUID id : party) {
            PlayerInfo info = mc.player.connection.getPlayerInfo(id);
            if (info != null) NAMES.put(id, info.getProfile().getName());
            String name = NAMES.get(id);
            if (name != null) names.add(DungeonLogic.key(name));
        }
        for (String name : TOLD) names.add(DungeonLogic.key(name));
        // Each lobby keeps its old parties: without this check, the player followed into a dungeon someone they had left long ago.
        names.removeIf(name -> !PartyKeep.knows(name));
    }

    /** No menu open, except the chat or the result of the dungeon the player has just finished. */
    private static boolean free(Minecraft mc) {
        return (Popup.room(mc) || DungeonApi.is(mc.screen, DungeonApi.VICTORY)) && !Busy.now(mc) && Busy.settled();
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

    // ------------------------------------------------------------------ answer

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onOpen(ScreenEvent.Opening event) {
        Screen screen = event.getNewScreen();
        if (!asked || !DungeonApi.is(screen, DungeonApi.MENU)) return;
        asked = false;
        silent = 0;
        event.setCanceled(true);
        // Options turned off while the list was arriving: nothing is joined any more.
        if (!joins()) return;
        try {
            List<DungeonLogic.Run> runs = DungeonApi.read(screen);
            // A finished game is no longer in the list: its room may be used again.
            DONE.removeIf(id -> runs.stream().noneMatch(run -> run.id().equals(id)));
            Minecraft mc = Minecraft.getInstance();
            String code = Settings.get().travel.dungeonCode;
            DungeonLogic.Run run = free(mc) ? DungeonLogic.pick(runs, friends, keys, DONE, !code.isEmpty()) : null;
            wanted = DungeonLogic.worth(runs, keys, DONE, !code.isEmpty());
            if (run == null) return;
            // A single try: a wrong password is never sent again in a loop.
            DONE.add(run.id());
            if (run.closed()) CODED.add(run.id());
            // Like DungeonCodeScreen: the password follows the name of the server.
            api.join(run, (run.local() ? "" : run.server()) + (run.closed() ? "|" + code : ""));
            Quick.say((run.closed() ? L.t("%s is in %s: joining with your key and your password.")
                    : L.t("%s is in %s: joining with your key."))
                    .formatted(run.friend(friends), ChatLogic.plain(run.name())), Quick.JOIN);
        } catch (ReflectiveOperationException | RuntimeException e) {
            fail(e);
        }
    }

    /** Password changed in the settings: private dungeons refused with the former one may be tried again. */
    public static void codeChanged() {
        DONE.removeAll(CODED);
        CODED.clear();
        wanted = true;
    }

    /** Password window opened by the player, to enter or to create: already filled, they only have to confirm. */
    @SubscribeEvent
    public static void onCode(ScreenEvent.Init.Post event) {
        Screen screen = event.getScreen();
        String code = Settings.get().travel.dungeonCode;
        // Once per opening: resizing the window must not erase what the player wrote.
        if (code.isEmpty() || screen == filled || !DungeonApi.is(screen, DungeonApi.CODE)) return;
        filled = screen;
        for (var child : screen.children()) if (child instanceof EditBox box) box.setValue(code);
    }
}
