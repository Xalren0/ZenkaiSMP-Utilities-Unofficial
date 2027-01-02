package fr.zenkaismputilities.travel;

import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.core.Busy;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Quick;
import fr.zenkaismputilities.core.Reflect;
import fr.zenkaismputilities.core.Settings;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * DMZ party kept from one lobby to another and after a dungeon: reads the party in DragonMineZ, decides with PartyLogic, sends
 * /dmzparty.
 */
public final class PartyKeep {
    private PartyKeep() {}

    private static final String DMZ = "com.dragonminez.common.";
    private static boolean searched, broken;
    private static Method quests, partyId, leaderId, memberIds;

    private static PartyLogic logic;
    private static final Map<UUID, String> NAMES = new HashMap<>();
    private static String accept;
    private static long acceptAt;
    private static int ticks;

    /** Messages translated by the player's game: their key gives the sentence PartyLogic knows, whatever the language. */
    private static final String KEY = "quest.dmz.party.";
    private static final Map<String, String> LINES = Map.ofEntries(Map.entry("invite.received", "You have been invited to join %s's party"),
            Map.entry("joined", "You joined the party!"), Map.entry("player.joined", "%s joined the party!"), Map.entry("left", "You left the party"),
            Map.entry("player.left", "%s left the party"), Map.entry("disbanded.self", "You disbanded the party"),
            Map.entry("disbanded.other", "%s disbanded the party"),
            Map.entry("invite.rejected", "You rejected the party invitation"), Map.entry("player.rejected", "%s rejected the party invitation"),
            Map.entry("kick.success", "You kicked %s from the party"), Map.entry("kick.kicked", "You have been kicked from the party"),
            Map.entry("player.kicked", "%s has been kicked from the party"));

    static String english(Component message) {
        if (!(message.getContents() instanceof TranslatableContents told) || !told.getKey().startsWith(KEY)) return message.getString();
        String line = LINES.get(told.getKey().substring(KEY.length()));
        if (line == null) return "";
        Object who = told.getArgs().length == 0 ? "" : told.getArgs()[0];
        return "[DMZ-Party] " + line.replace("%s", who instanceof Component name ? name.getString() : String.valueOf(who));
    }

    private static void search() {
        searched = true;
        try {
            quests = Class.forName(DMZ + "stats.StatsData").getMethod("getPlayerQuestData");
            Class<?> data = quests.getReturnType();
            partyId = data.getMethod("getActivePartyId");
            leaderId = data.getMethod("getPartyLeaderId");
            memberIds = data.getMethod("getPartyMemberIds");
        } catch (ReflectiveOperationException | LinkageError e) {
            fail(e);
        }
    }

    private static void fail(Throwable why) {
        broken = true;
        ZenkaiSMPUtilities.LOGGER.warn("DragonMineZ parties unreadable, they are not restored", why);
    }

    private static PartyLogic logic() {
        if (logic == null) logic = new PartyLogic(Minecraft.getInstance().getUser().getName());
        return logic;
    }

    /** A real companion, not a stranger from an old party left on this lobby. */
    static boolean knows(String name) {
        return logic().knows(name);
    }

    @SubscribeEvent
    public static void onJoin(ClientPlayerNetworkEvent.LoggingIn event) {
        accept = null;
        logic().arrive(System.currentTimeMillis());
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void onChat(ClientChatReceivedEvent event) {
        if (!event.isSystem()) return;
        long now = System.currentTimeMillis();
        String from = logic().line(english(event.getMessage()), now);
        if (from == null || !Settings.get().travel.partyKeep) return;
        accept = from;
        // The server sends the invitation right before the message: a short delay is enough.
        acceptAt = now + 500;
    }

    public static void tick(Minecraft mc) {
        if (++ticks % 10 != 0 || broken || mc.player == null || mc.level == null) return;
        if (!searched) search();
        if (broken) return;
        long now = System.currentTimeMillis();
        boolean on = Settings.get().travel.partyKeep;
        if (accept != null && now >= acceptAt && Busy.settled()) {
            if (on) {
                mc.player.connection.sendCommand("dmzparty accept");
                Quick.say(L.t("Your party is back together: invitation of %s accepted.").formatted(accept), Quick.PARTY);
            }
            accept = null;
            return;
        }
        try {
            PartyLogic.View view = view(mc);
            if (view == null) return;
            PartyLogic.Act act = logic().update(now, view,
                    on && accept == null && !mc.player.isDeadOrDying() && !Busy.dungeon() && !Busy.rift() && Busy.settled());
            if (act == null) return;
            switch (act.kind()) {
                case LEAVE -> mc.player.connection.sendCommand("dmzparty leave");
                case INVITE -> {
                    mc.player.connection.sendCommand("dmzparty invite " + act.name());
                    Quick.say(L.t("Party lost in the change: %s is invited again.").formatted(act.name()), Quick.PARTY);
                }
                case STUCK -> Quick.say(
                        L.t("%s did not come back to your party: an old party of this lobby may hold them. They can type /dmzparty leave.").formatted(act.name()), Quick.PARTY);
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            fail(e);
        }
    }

    private static PartyLogic.View view(Minecraft mc) throws ReflectiveOperationException {
        Object data = Reflect.stats(mc.player);
        if (data == null) return null;
        Object mine = quests.invoke(data);
        UUID self = mc.player.getUUID();
        List<String> here = new ArrayList<>(), members = new ArrayList<>();
        for (PlayerInfo info : mc.player.connection.getOnlinePlayers())
            if (!info.getProfile().getId().equals(self)) here.add(info.getProfile().getName());
        Object id = partyId.invoke(mine), chief = leaderId.invoke(mine);
        for (Object member : (List<?>) memberIds.invoke(mine)) {
            if (member.equals(self)) continue;
            String name = name(mc, (UUID) member);
            // An absent player whose name is unknown still counts as a member.
            members.add(name == null ? member.toString() : name);
        }
        String leader = self.equals(chief) ? mc.getUser().getName() : chief == null ? null : name(mc, (UUID) chief);
        return new PartyLogic.View(id == null ? null : id.toString(), leader == null ? "" : leader, members, here);
    }

    private static String name(Minecraft mc, UUID id) {
        PlayerInfo info = mc.player.connection.getPlayerInfo(id);
        if (info != null) NAMES.put(id, info.getProfile().getName());
        return NAMES.get(id);
    }
}
