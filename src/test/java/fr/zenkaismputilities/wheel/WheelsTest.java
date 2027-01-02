package fr.zenkaismputilities.wheel;

import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** The wheels come from the player's file: nothing must be lost there or added twice. */
public class WheelsTest {
    private static List<WheelSettings.Shortcut> wheel(int count) {
        List<WheelSettings.Shortcut> wheel = new ArrayList<>();
        for (int i = 0; i < count; i++) wheel.add(new WheelSettings.Shortcut("R" + i, "/r" + i, "minecraft:stone"));
        return wheel;
    }

    private static WheelSettings with(int... sizes) {
        WheelSettings s = new WheelSettings();
        s.wheels = new ArrayList<>();
        for (int size : sizes) s.wheels.add(wheel(size));
        s.firstWheel = true;
        s.menuShortcut = s.smeltShortcut = s.lobbyShortcut = s.toolShortcuts = false;
        return s;
    }

    private static int count(WheelSettings s, String command) {
        int count = 0;
        for (var wheel : s.wheels) for (var shortcut : wheel) if (command.equals(shortcut.command)) count++;
        return count;
    }

    @Test
    public void addsEachNewShortcutOnce() {
        WheelSettings s = with(3, 2);
        Wheels.sanitize(s);
        int size = s.wheels.get(0).size() + s.wheels.get(1).size();
        assertEquals(1, count(s, "/zmputils"));
        assertEquals(1, count(s, "/lobbymap"));
        Wheels.sanitize(s);
        assertEquals("nothing more on the second pass", size, s.wheels.get(0).size() + s.wheels.get(1).size());
    }

    @Test
    public void neverReplacesAShortcut() {
        WheelSettings s = with(WheelSettings.MAX_SHORTCUTS, WheelSettings.MAX_SHORTCUTS);
        Wheels.sanitize(s);
        for (int w = 0; w < 2; w++) for (int i = 0; i < WheelSettings.MAX_SHORTCUTS; i++)
            assertEquals("/r" + i, s.wheels.get(w).get(i).command);
        for (var wheel : s.wheels) assertTrue(wheel.size() <= WheelSettings.MAX_SHORTCUTS);
    }

    private static List<String> commands(WheelSettings s, int wheel) {
        return s.wheels.get(wheel).stream().map(shortcut -> shortcut.command).toList();
    }

    private static final List<String> NEW = List.of("/vault", "/home", "/spawn", "/zmpuauto", "/ah", "/zmpuemote", "/zmputils", "/zmpuform");

    @Test
    public void theNewFirstWheelPushesTheOthersOnce() {
        WheelSettings s = with(5, 8, 3);
        s.firstWheel = false;
        s.menuShortcut = s.smeltShortcut = s.lobbyShortcut = s.toolShortcuts = s.autoShortcut = true;
        Wheels.sanitize(s);
        Wheels.sanitize(s);
        assertEquals(4, s.wheels.size());
        assertEquals(NEW, commands(s, 0));
        assertEquals(5, s.wheels.get(1).size());
        assertEquals(8, s.wheels.get(2).size());
        assertEquals(3, s.wheels.get(3).size());
        Wheels.swap(s);
        Wheels.sanitize(s);
        assertEquals("everything is back", 3, s.wheels.size());
        assertEquals(List.of("/r0", "/r1", "/r2", "/r3", "/r4"), commands(s, 0));
        Wheels.swap(s);
        assertEquals(NEW, commands(s, 0));
    }

    @Test
    public void theNewFirstWheelLosesNothing() {
        int[] all = new int[WheelSettings.MAX_WHEELS];
        java.util.Arrays.fill(all, 8);
        WheelSettings full = with(all);
        full.firstWheel = false;
        Wheels.sanitize(full);
        Wheels.sanitize(full);
        assertEquals("all twenty, and the new one", WheelSettings.MAX_WHEELS + 1, full.wheels.size());
        WheelSettings home = with(0);
        home.wheels.get(0).add(new WheelSettings.Shortcut("Base", "/home base", "minecraft:red_bed"));
        home.firstWheel = false;
        Wheels.sanitize(home);
        assertEquals("the home of the player", "/home base", commands(home, 0).get(1));
    }

    @Test
    public void aFirstWheelNeverChangedIsReplaced() {
        WheelSettings s = with(0);
        for (String[] one : new String[][]{{"Vault", "/vault"}, {"Home", "/home"}, {"Spawn", "/spawn"}, {"Dungeon", "/dungeon"}, {"Auction", "/ah"},
                {"Warps", "/warps"}, {"ZMP Utils", "/zmputils"}, {"Lobby map", "/lobbymap"}})
            s.wheels.get(0).add(new WheelSettings.Shortcut(one[0], one[1], "minecraft:stone"));
        s.wheels.add(wheel(8));
        s.firstWheel = false;
        s.smeltShortcut = s.toolShortcuts = true;
        Wheels.sanitize(s);
        assertEquals(NEW, commands(s, 0));
        assertEquals("what left it is still at hand", List.of("/dungeon", "/warps", "/lobbymap"), commands(s, 2));
    }

    @Test
    public void aWheelThatAlreadyHasItAllStays() {
        WheelSettings s = with(0);
        for (String command : NEW) s.wheels.get(0).add(new WheelSettings.Shortcut("x", command.equals("/home") ? "/home base" : command, "y"));
        s.firstWheel = false;
        s.smeltShortcut = s.lobbyShortcut = s.toolShortcuts = true;
        Wheels.sanitize(s);
        assertEquals(1, s.wheels.size());
        assertEquals(null, s.wheelsBefore);
    }

    /** Automated menus: in a free place, never in a new wheel; already there for a new player. */
    @Test
    public void autoMenusOnlyTakeAFreePlace() {
        WheelSettings full = with(WheelSettings.MAX_SHORTCUTS), room = with(WheelSettings.MAX_SHORTCUTS, 7), fresh = new WheelSettings();
        for (WheelSettings s : List.of(full, room)) {
            s.menuShortcut = s.smeltShortcut = s.lobbyShortcut = s.toolShortcuts = true;
            Wheels.sanitize(s);
        }
        assertEquals(1, full.wheels.size());
        assertEquals(0, count(full, "/zmpuauto"));
        assertEquals("/zmpuauto", room.wheels.get(1).get(7).command);
        Wheels.sanitize(fresh);
        assertEquals(2, fresh.wheels.size());
        assertEquals(1, count(fresh, "/zmpuauto"));
    }

    @Test
    public void repairsADamagedFile() {
        WheelSettings s = with(2);
        s.wheels.add(null);
        s.wheels.get(0).add(null);
        s.wheels.get(0).add(new WheelSettings.Shortcut(null, "/x", "y"));
        Wheels.sanitize(s);
        for (var wheel : s.wheels) for (var shortcut : wheel) assertTrue(shortcut.label != null && shortcut.command != null);
    }

    @Test
    public void keepsRemovedShortcutsRemoved() {
        WheelSettings s = with(1);
        Wheels.sanitize(s);
        s.wheels.get(0).removeIf(shortcut -> "/lobbymap".equals(shortcut.command));
        Wheels.sanitize(s);
        assertEquals(0, count(s, "/lobbymap"));
    }
}
