package fr.zenkaismputilities;

import fr.zenkaismputilities.camera.PhotoMode;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.menu.Features;
import fr.zenkaismputilities.menu.NewsLogic;
import fr.zenkaismputilities.menu.NewsScreen;
import fr.zenkaismputilities.menu.WelcomeScreen;
import fr.zenkaismputilities.travel.AutoJoin;
import net.minecraft.client.Minecraft;

/** The setup of the first launch, then the news of a new version. */
public final class FirstLaunch {
    private FirstLaunch() {}

    private static int wait;

    static void offer(Minecraft mc) {
        setup(mc);
        news(mc);
    }

    /** First time with this version: the setup opens, in the main menu or in game. */
    private static void setup(Minecraft mc) {
        if (Settings.get().menu.setupDone || mc.getOverlay() != null) return;
        boolean menu = mc.level == null && mc.screen != null && AutoJoin.mainMenu(mc.screen);
        boolean game = mc.player != null && mc.screen == null;
        if (!menu && !game) return;
        if (++wait < 10) return;
        wait = 0;
        // The game language is the initial choice.
        String code = mc.options.languageCode;
        if ("en".equals(Settings.get().general.language)) {
            // Only when no other language was chosen before.
            for (String known : L.CODES) if (code.startsWith(known + "_")) Settings.get().general.language = known;
        }
        mc.setScreen(new WelcomeScreen(mc.screen, false));
    }

    /** First connection with a new official version: its news is shown once. */
    private static void news(Minecraft mc) {
        Settings s = Settings.get();
        String current = Features.current();
        boolean again = current.equals(s.menu.seenVersion) && !Features.edition().equals(current)
                && !Features.edition().equals(s.menu.seenNews);
        if (!s.menu.setupDone || current.equals(s.menu.seenVersion) && !again) return;
        // From the first frame of the world, before the player moves. If a loading screen, a lobby change or a server menu replaces it,
        // it comes back afterwards: only the player marks it as seen.
        if (mc.player == null || mc.screen != null || mc.getOverlay() != null || PhotoMode.active()) return;
        // The test build of 2.3.7 may have been seen: the final one is still announced.
        String seen = again ? "2.3.6" : s.menu.seenVersion == null ? NewsLogic.FIRST : NewsLogic.from(s.menu.seenVersion, current);
        // The screen records the version itself once closed by the player.
        if (Features.news(seen, current).isEmpty()) Features.markSeen();
        else mc.setScreen(new NewsScreen(null, current, seen));
    }
}
