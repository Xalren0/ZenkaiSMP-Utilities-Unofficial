package fr.zenkaismputilities;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.multiplayer.resolver.ServerAddress;

import java.util.Locale;

/** Rejoint ZenkaiSMP à l'arrivée sur le menu principal, une seule fois par lancement. */
public final class AutoJoin {
    private AutoJoin() {}

    public static final String ADDRESS = "play.zenkaismp.net";

    private static boolean done;
    private static Screen menu;

    public static void tick() {
        // La première configuration passe avant : elle propose justement ce réglage.
        if (done || !Settings.get().setupDone) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) {
            done = true;
            return;
        }
        Screen screen = mc.screen;
        if (screen == null || mc.getOverlay() != null || !mainMenu(screen)) return;
        // Dès que le même menu tient deux ticks : ZenkaiExtra remplace celui du jeu juste après son ouverture.
        if (screen != menu) {
            menu = screen;
            return;
        }
        done = true;
        menu = null;
        // MAJ enfoncée au lancement : on reste sur le menu.
        if (!Settings.get().autoJoin || Screen.hasShiftDown()) return;

        // Entrée déjà enregistrée : elle garde l'accord pour le pack de ressources.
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

    static boolean mainMenu(Screen screen) {
        String name = screen.getClass().getSimpleName().toLowerCase(Locale.ROOT);
        return screen instanceof TitleScreen || name.contains("titlescreen") || name.contains("mainmenu");
    }
}
