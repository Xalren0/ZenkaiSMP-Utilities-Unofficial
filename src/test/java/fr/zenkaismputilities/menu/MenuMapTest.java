package fr.zenkaismputilities.menu;

import com.google.gson.Gson;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.session.TimerPanels;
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
        // One line for all the timers.
        assertTrue(written.remove("Timer: %s"));
        for (TimerPanels.Kind timer : TimerPanels.ALL) written.add("Timer: " + L.english(timer.name()));
        assertEquals(written, names);
    }

    /** A subject built twice, or never, gives doubled rows or a missing function: the text of its settings alone does not show it. */
    @Test
    public void everySubjectIsBuiltOnce() throws Exception {
        String source = Files.readString(Path.of(System.getProperty("sources"), "fr/zenkaismputilities/menu/ConfigTabs.java"));
        String build = source.substring(source.indexOf("void build("), source.indexOf("private static String stableName"));
        Matcher subject = Pattern.compile("private void (\\w+)\\(").matcher(source);
        while (subject.find()) {
            String call = "\\b" + subject.group(1) + "\\(";
            assertTrue(call + " is built twice", build.split(call, -1).length <= 2);
            assertTrue(call + " is never called", source.split("\\b" + subject.group(1) + "\\b", -1).length >= 3);
        }
    }

    @Test
    public void aResetOnlyTouchesItsFunction() {
        Gson gson = new Gson();
        for (MenuMap.Fn fn : functions()) MenuReset.apply(new Settings(), new Settings(), fn, true);
        Settings s = Settings.fresh();
        s.travel.dungeonExit = true;
        s.travel.dungeonCode = "abc";
        s.travel.riftReturn = !s.travel.riftReturn;
        s.hud.element("minecraft:food_level").hidden = true;
        s.hud.element("minecraft:food_level").dx = 0.2;
        boolean rift = s.travel.riftReturn;
        MenuMap.Fn dungeons = named("dungeons");
        MenuReset.apply(s, Settings.fresh(), dungeons, false);
        assertFalse(s.travel.dungeonExit);
        assertEquals("the reset of the ball keeps it", "abc", s.travel.dungeonCode);
        MenuReset.apply(s, Settings.fresh(), dungeons, true);
        assertEquals("", s.travel.dungeonCode);
        assertEquals(rift, s.travel.riftReturn);
        MenuReset.apply(s, Settings.fresh(), named("elements"), false);
        assertFalse(s.hud.isHidden("minecraft:food_level"));
        assertEquals(0.2, s.hud.element("minecraft:food_level").dx, 0);
        s.wheel.wheels.get(0).clear();
        String before = gson.toJson(s.wheel.wheels);
        MenuReset.apply(s, Settings.fresh(), named("wheel"), false);
        assertEquals(before, gson.toJson(s.wheel.wheels));
    }

    private static MenuMap.Fn named(String id) {
        return functions().stream().filter(fn -> fn.id().equals(id)).findFirst().orElseThrow();
    }
}
