package fr.zenkaismputilities.travel;

import fr.zenkaismputilities.core.Reflect;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * Dungeons and clan of ZenkaiExtra, party of DragonMineZ, read by their names: the only class to look at when they change. When something
 * is missing, the constructor throws.
 */
final class DungeonApi {
    private static final String EXTRA = "com.nonopichy.yggdrasilremake.", DMZ = "com.dragonminez.common.";
    static final String MENU = EXTRA + "client.zenkai.gui.DungeonMenuScreen", CODE = EXTRA + "client.zenkai.gui.DungeonCodeScreen",
            VICTORY = EXTRA + "client.zenkai.gui.DungeonVictoryScreen";
    private static final byte JOIN = 1;

    private final Method quests, inParty, partyIds, keyOf, send, clanSync;
    private final Field clanHas, clanMembers;
    private final Constructor<?> action;

    DungeonApi() throws ReflectiveOperationException {
        String net = EXTRA + "common.zenkai.net.";
        keyOf = Reflect.any(Class.forName(EXTRA + "common.zenkai.items.DungeonKeyItem"), "dungeonId", 1);
        send = Reflect.any(Class.forName(net + "ZenkaiNet"), "sendToServer", 1);
        action = Class.forName(net + "DungeonActionC2S").getConstructor(byte.class, String.class, int.class, boolean.class, String.class);
        quests = Reflect.any(Class.forName(DMZ + "stats.StatsData"), "getPlayerQuestData", 0);
        inParty = Reflect.any(quests.getReturnType(), "isInParty", 0);
        partyIds = Reflect.any(quests.getReturnType(), "getPartyMemberIds", 0);
        clanSync = Reflect.any(Class.forName(EXTRA + "client.clan.ClanClient"), "requestDataSync", 0);
        Class<?> clan = Class.forName(EXTRA + "client.clan.ClanClientData");
        clanHas = clan.getField("hasClan");
        clanMembers = clan.getField("members");
    }

    static boolean is(Screen screen, String name) {
        return screen != null && screen.getClass().getName().equals(name);
    }

    /** Dungeon this key opens, null for any other item. */
    String key(ItemStack stack) throws ReflectiveOperationException {
        return stack.isEmpty() ? null : (String) keyOf.invoke(null, stack);
    }

    /** Members of the DragonMineZ party, empty without one. */
    List<UUID> party(LocalPlayer player) throws ReflectiveOperationException {
        List<UUID> ids = new ArrayList<>();
        Object data = Reflect.stats(player), mine = data == null ? null : quests.invoke(data);
        if (mine == null || !(boolean) inParty.invoke(mine)) return ids;
        for (Object id : (List<?>) partyIds.invoke(mine)) ids.add((UUID) id);
        return ids;
    }

    /** Asks the server for the members of the clan; they arrive a moment later. */
    void askClan() throws ReflectiveOperationException {
        clanSync.invoke(null);
    }

    List<String> clan() throws ReflectiveOperationException {
        List<String> names = new ArrayList<>();
        if (!clanHas.getBoolean(null)) return names;
        for (Object member : (List<?>) clanMembers.get(null)) names.add((String) Reflect.call(member, "name"));
        return names;
    }

    /** server: empty for this lobby; followed by the password for a private dungeon, like DungeonCodeScreen. */
    void join(DungeonLogic.Run run, String server) throws ReflectiveOperationException {
        send.invoke(null, action.newInstance(JOIN, run.dungeon(), run.room(), false, server));
    }

    /** Dungeons listed by the server's page. */
    static List<DungeonLogic.Run> read(Screen screen) throws ReflectiveOperationException {
        List<DungeonLogic.Run> runs = new ArrayList<>();
        for (Object entry : (List<?>) Reflect.get(screen, "entries")) {
            List<String> members = new ArrayList<>();
            Object inside = Reflect.call(entry, "members");
            if (inside != null) for (Object name : (List<?>) inside) members.add(String.valueOf(name));
            runs.add(new DungeonLogic.Run((String) Reflect.call(entry, "server"), (boolean) Reflect.call(entry, "local"),
                    (String) Reflect.call(entry, "dungeonId"), (int) Reflect.call(entry, "sala"), (String) Reflect.call(entry, "name"),
                    (byte) Reflect.call(entry, "status"), (String) Reflect.call(entry, "difficulty"),
                    String.valueOf(Reflect.call(entry, "opener")), members));
        }
        return runs;
    }
}
