package fr.zenkaismputilities.menu;

import com.google.gson.Gson;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Settings;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.Test;
import static org.junit.Assert.*;

public class MenuMapTest {
    private static final Pattern SETTING = Pattern.compile("(?:button|toggle|slider|secret|keyRow|element|reset|limb)\\((?:s, LimbLogic\\.\\w+, )?(?:L\\.t\\()?\"([^\"]+)\"");

    private static List<MenuMap.Fn> functions() {
        List<MenuMap.Fn> all = new ArrayList<>();
        for (MenuMap.Ball ball : L.english(MenuMap::balls)) all.addAll(ball.functions());
        return all;
    }

    @Test
    public void everySettingHasOnePlace() throws Exception {
        assertEquals(MenuMap.BALLS, L.english(MenuMap::balls).size());
        Set<String> ids = new HashSet<>(), names = new HashSet<>();
        for (MenuMap.Fn fn : functions()) {
            assertTrue(fn.id(), ids.add("#" + fn.id()));
            for (String id : fn.settings()) {
                assertTrue(id, ids.add(id));
                names.add(id.substring(id.indexOf(':') + 1));
            }
        }
        Set<String> written = new HashSet<>(List.of("Themes", "Sounds", "Icons", "Copied! See you on Discord", "Copy my Discord name"));
        Matcher found = SETTING.matcher(Files.readString(Path.of(System.getProperty("sources"), "fr/zenkaismputilities/menu/ConfigTabs.java")));
        while (found.find()) written.add(found.group(1));
        // The name of the version changes: this one says its place itself.
        written.remove("Version %s is out");
        assertEquals(written, names);
    }

    @Test
    public void aResetOnlyTouchesItsFunction() {
        Gson gson = new Gson();
        for (MenuMap.Fn fn : functions()) MenuReset.apply(new Settings(), new Settings(), fn, true);
        Settings s = Settings.fresh();
        s.dungeonExit = true;
        s.dungeonCode = "abc";
        s.riftReturn = !s.riftReturn;
        s.element("minecraft:food_level").hidden = true;
        s.element("minecraft:food_level").dx = 0.2;
        boolean rift = s.riftReturn;
        MenuMap.Fn dungeons = named("dungeons");
        MenuReset.apply(s, Settings.fresh(), dungeons, false);
        assertFalse(s.dungeonExit);
        assertEquals("the reset of the ball keeps it", "abc", s.dungeonCode);
        MenuReset.apply(s, Settings.fresh(), dungeons, true);
        assertEquals("", s.dungeonCode);
        assertEquals(rift, s.riftReturn);
        MenuReset.apply(s, Settings.fresh(), named("elements"), false);
        assertFalse(s.isHidden("minecraft:food_level"));
        assertEquals(0.2, s.element("minecraft:food_level").dx, 0);
        s.wheels.get(0).clear();
        String before = gson.toJson(s.wheels);
        MenuReset.apply(s, Settings.fresh(), named("wheel"), false);
        assertEquals(before, gson.toJson(s.wheels));
    }

    private static MenuMap.Fn named(String id) {
        return functions().stream().filter(fn -> fn.id().equals(id)).findFirst().orElseThrow();
    }
}
