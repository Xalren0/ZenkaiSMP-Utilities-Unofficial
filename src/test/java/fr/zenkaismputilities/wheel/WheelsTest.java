package fr.zenkaismputilities.wheel;

import fr.zenkaismputilities.core.Settings;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** The wheels come from the player's file: nothing must be lost there or added twice. */
public class WheelsTest {
    private static List<Settings.Shortcut> wheel(int count) {
        List<Settings.Shortcut> wheel = new ArrayList<>();
        for (int i = 0; i < count; i++) wheel.add(new Settings.Shortcut("R" + i, "/r" + i, "minecraft:stone"));
        return wheel;
    }

    private static Settings with(int... sizes) {
        Settings s = new Settings();
        s.wheels = new ArrayList<>();
        for (int size : sizes) s.wheels.add(wheel(size));
        s.menuShortcut = s.smeltShortcut = s.lobbyShortcut = s.toolShortcuts = false;
        return s;
    }

    private static int count(Settings s, String command) {
        int count = 0;
        for (var wheel : s.wheels) for (var shortcut : wheel) if (command.equals(shortcut.command)) count++;
        return count;
    }

    @Test
    public void addsEachNewShortcutOnce() {
        Settings s = with(3, 2);
        Wheels.sanitize(s);
        int size = s.wheels.get(0).size() + s.wheels.get(1).size();
        assertEquals(1, count(s, "/zmputils"));
        assertEquals(1, count(s, "/lobbymap"));
        Wheels.sanitize(s);
        assertEquals("nothing more on the second pass", size, s.wheels.get(0).size() + s.wheels.get(1).size());
    }

    @Test
    public void neverReplacesAShortcut() {
        Settings s = with(Settings.MAX_SHORTCUTS, Settings.MAX_SHORTCUTS);
        Wheels.sanitize(s);
        for (int w = 0; w < 2; w++) for (int i = 0; i < Settings.MAX_SHORTCUTS; i++) assertEquals("/r" + i, s.wheels.get(w).get(i).command);
        for (var wheel : s.wheels) assertTrue(wheel.size() <= Settings.MAX_SHORTCUTS);
    }

    /** Automated menus: in a free place, never in a new wheel; already there for a new player. */
    @Test
    public void autoMenusOnlyTakeAFreePlace() {
        Settings full = with(Settings.MAX_SHORTCUTS), room = with(Settings.MAX_SHORTCUTS, 7), fresh = new Settings();
        for (Settings s : List.of(full, room)) {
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
        Settings s = with(2);
        s.wheels.add(null);
        s.wheels.get(0).add(null);
        s.wheels.get(0).add(new Settings.Shortcut(null, "/x", "y"));
        Wheels.sanitize(s);
        for (var wheel : s.wheels) for (var shortcut : wheel) assertTrue(shortcut.label != null && shortcut.command != null);
    }

    @Test
    public void keepsRemovedShortcutsRemoved() {
        Settings s = with(1);
        Wheels.sanitize(s);
        s.wheels.get(0).removeIf(shortcut -> "/lobbymap".equals(shortcut.command));
        Wheels.sanitize(s);
        assertEquals(0, count(s, "/lobbymap"));
    }
}
