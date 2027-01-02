package fr.zenkaismputilities.item;

import fr.zenkaismputilities.core.Settings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.lwjgl.glfw.GLFW;

/** Escape in a vault goes back to the vault menu; Escape in the menu closes it, as usual. */
public final class VaultBack {
    private VaultBack() {}

    private static final long NEVER = -1;
    private static Screen vault;
    private static long clickedAt = NEVER;

    private static long now() {
        return System.nanoTime() / 1_000_000L;
    }

    private static boolean menu(Screen screen) {
        return screen instanceof AbstractContainerScreen && VaultLogic.isMenu(screen.getTitle().getString());
    }

    @SubscribeEvent
    public static void onClick(ScreenEvent.MouseButtonPressed.Pre event) {
        if (menu(event.getScreen())) clickedAt = now();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onOpen(ScreenEvent.Opening event) {
        Screen next = event.getNewScreen();
        if (!(next instanceof AbstractContainerScreen) || next instanceof InventoryScreen
                || next instanceof CreativeModeInventoryScreen) return;
        boolean fromVault = vault != null && event.getCurrentScreen() == vault;
        long since = clickedAt == NEVER ? NEVER : now() - clickedAt;
        vault = VaultLogic.isVault(next.getTitle().getString(), fromVault, since) ? next : null;
        if (!menu(next)) clickedAt = NEVER;
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onKey(ScreenEvent.KeyPressed.Pre event) {
        if (event.getKeyCode() != GLFW.GLFW_KEY_ESCAPE) return;
        Screen screen = event.getScreen();
        if (menu(screen)) {
            clickedAt = NEVER;
            return;
        }
        if (screen != vault || !Settings.get().item.vaultBack) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        vault = null;
        event.setCanceled(true);
        // Normal closing first: the server saves the chest, then opens the menu again.
        mc.player.closeContainer();
        mc.player.connection.sendCommand("vault");
    }
}
