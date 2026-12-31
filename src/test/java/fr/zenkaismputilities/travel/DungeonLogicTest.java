package fr.zenkaismputilities.travel;

import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.travel.DungeonLogic.Run;
import java.util.List;
import java.util.Set;
import org.junit.Test;
import static org.junit.Assert.*;

public class DungeonLogicTest {
    private static Run run(int room, int status, String difficulty, String... members) {
        return new Run("lobby-1", false, "namek", room, "Namek", status, difficulty, "Goku", List.of(members));
    }

    @Test
    public void readsTheChat() {
        assertEquals("Goku", DungeonLogic.opener("\u00a7e[Dungeon] \u00a7fGoku opened the Namek Dungeon"));
        assertNull(DungeonLogic.opener("<Goku> [Dungeon] Goku opened the Namek Dungeon"));
        assertEquals(DungeonLogic.End.PAID, DungeonLogic.end("[Dungeon] You received $1,234.50 for completing the dungeon!"));
        assertEquals(DungeonLogic.End.WON, DungeonLogic.end("[Dungeon] Teleporting out in 30 seconds"));
        assertEquals(DungeonLogic.End.NONE, DungeonLogic.end("[Dungeon] The Boss will spawn in 5 seconds!"));
        assertEquals(new DungeonLogic.Party("Goku", true), DungeonLogic.party("[DMZ-Party] Goku joined the party!"));
        assertEquals(new DungeonLogic.Party(null, false), DungeonLogic.party("[DMZ-Party] You left the party"));
        assertTrue(DungeonLogic.clanChanged("[Clan] Goku joined the clan!"));
        assertFalse(DungeonLogic.clanChanged("[CC] Goku: joined the clan!"));
    }

    @Test
    public void joinsOnlyFriendsWithTheKey() {
        Set<String> friends = Set.of("goku"), keys = Set.of("namek");
        Run mine = run(1, 0, "NORMAL", "Vegeta", "Goku");
        assertSame(mine, DungeonLogic.pick(List.of(run(0, 0, "NORMAL", "Vegeta"), mine), friends, keys, Set.of(), false));
        assertNull("without the key", DungeonLogic.pick(List.of(mine), friends, Set.of("saiyan"), Set.of(), false));
        assertNull("already tried", DungeonLogic.pick(List.of(mine), friends, keys, Set.of(mine.id()), false));
        assertNull("started", DungeonLogic.pick(List.of(run(1, 1, "NORMAL", "Goku")), friends, keys, Set.of(), false));
        Run closed = run(2, 0, "PRIVATE", "Goku");
        assertNull("private, without a password", DungeonLogic.pick(List.of(closed), friends, keys, Set.of(), false));
        assertSame(closed, DungeonLogic.pick(List.of(closed), friends, keys, Set.of(), true));
        assertEquals("Goku", run(3, 0, "NORMAL").friend(friends));
    }

    @Test
    public void codes() {
        assertEquals("AB12", DungeonLogic.code("ab12"));
        assertEquals("", DungeonLogic.code("a b"));
        assertEquals("", DungeonLogic.code(null));
        assertEquals("", DungeonLogic.code("a".repeat(Settings.MAX_CODE + 1)));
    }
}
