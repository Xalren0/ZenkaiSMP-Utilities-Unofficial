package fr.zenkaismputilities.travel;

import fr.zenkaismputilities.core.Settings;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.multiplayer.resolver.ServerAddress;

/** Joins ZenkaiSMP on arriving at the main menu, only once per launch. */
public final class AutoJoin {
    private AutoJoin() {}

    public static final String ADDRESS = "play.zenkaismp.net";

    private static boolean done;
    private static Screen menu;

    public static void tick() {
        // The first setup goes first: it offers this very setting.
        if (done || !Settings.get().menu.setupDone) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) {
            done = true;
            return;
        }
        Screen screen = mc.screen;
        if (screen == null || mc.getOverlay() != null || !mainMenu(screen)) return;
        // As soon as the same menu holds for two ticks: ZenkaiExtra replaces the game's right after it opens.
        if (screen != menu) {
            menu = screen;
            return;
        }
        done = true;
        menu = null;
        // SHIFT held at launch: stay on the menu.
        if (!Settings.get().general.autoJoin || Screen.hasShiftDown()) return;

        // Entry already saved: it keeps the consent for the resource pack.
        ServerData server = null;
        ServerList list = new ServerList(mc);
        list.load();
        for (int i = 0; i < list.size(); i++) {
            String ip = list.get(i).ip.toLowerCase(Locale.ROOT);
            if (ip.equals(ADDRESS) || ip.startsWith(ADDRESS + ":")) server = list.get(i);
        }
        if (server == null) server = new ServerData("ZenkaiSMP", ADDRESS, ServerData.Type.OTHER);
        ConnectScreen.startConnecting(screen, mc, ServerAddress.parseString(server.ip), server, false);
    }

    public static boolean mainMenu(Screen screen) {
        String name = screen.getClass().getSimpleName().toLowerCase(Locale.ROOT);
        return screen instanceof TitleScreen || name.contains("titlescreen") || name.contains("mainmenu");
    }
}
