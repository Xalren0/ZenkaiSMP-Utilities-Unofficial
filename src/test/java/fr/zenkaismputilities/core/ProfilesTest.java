package fr.zenkaismputilities.core;

import com.google.gson.Gson;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

public class ProfilesTest {
    private static final Gson GSON = new Gson();

    @Test
    public void completeIsTheNormalInstall() {
        Settings s = Settings.fresh();
        Profiles.apply(s, Profiles.Kind.COMPLETE);
        assertEquals(List.of("none"), BugReport.changes(s, Settings.fresh()));
        Profiles.undo(s);
    }

    /** Someone who set everything up keeps it: only the switches of the profile move, and they come back. */
    @Test
    public void undoGivesEverythingBack() {
        Settings s = Settings.fresh();
        s.chatTabs = false;
        s.dungeonExit = true;
        s.dungeonCode = "secret";
        String start = GSON.toJson(s);
        Profiles.apply(s, Profiles.Kind.SIMPLE);
        assertEquals(Profiles.Kind.SIMPLE, Profiles.current(s));
        assertTrue("not in the profiles", s.dungeonExit);
        assertFalse(s.cameraModule);
        Profiles.apply(s, Profiles.Kind.COMBAT);
        assertTrue(s.cameraModule && !s.chatTabs);
        s.cameraModule = false;
        assertNull("changed by hand", Profiles.current(s));
        Profiles.undo(s);
        assertEquals(start, GSON.toJson(s));
        assertFalse(Profiles.canUndo());
    }

    @Test
    public void aReportHoldsNothingPrivate() {
        Settings s = Settings.fresh();
        s.dungeonCode = "secret";
        s.riftCommand = "/msg someone";
        s.hideOwnName = true;
        String text = String.join(" ", BugReport.changes(s, Settings.fresh()));
        assertEquals("hideOwnName=true", text);
        String error = String.join("\n", BugReport.error("Rift", new IllegalStateException("C:\\Users\\someone", new RuntimeException("secret"))));
        assertTrue(error, error.contains("java.lang.IllegalStateException") && error.contains("java.lang.RuntimeException"));
        assertFalse(error, error.contains("someone") || error.contains("secret"));
        List<String> many = new ArrayList<>();
        for (int i = 0; i < 500; i++) many.add("line ``` " + i);
        String fit = BugReport.fit(many);
        assertTrue(fit.length() < 2_000 && fit.endsWith("\n```") && fit.indexOf("```", 4) == fit.length() - 3);
    }
}
