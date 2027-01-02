package fr.zenkaismputilities.item;

import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.chat.ChatLogic;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.market.Market;
import fr.zenkaismputilities.market.SellEngine;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ShulkerBoxMenu;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * Sorts the open chest or vault, with the button or on opening: normal clicks, one stack after another, and nothing is ever left in hand.
 * A click from the player in the menu stops the sorting. Server menus are never touched.
 */
public final class ChestSort {
    private ChestSort() {}

    private static final int INVENTORY = 36, MOST = 400;
    private static AbstractContainerMenu menu, seen;
    /** seen was already sorted automatically, or must not be sorted. */
    private static boolean offered;
    private static int steps, wait;

    static boolean running() {
        return menu != null;
    }

    /** A real chest, a shulker or a vault: elsewhere, a click could buy or sell. */
    public static boolean sortable(AbstractContainerScreen<?> screen) {
        AbstractContainerMenu open = screen.getMenu();
        return (open instanceof ChestMenu || open instanceof ShulkerBoxMenu)
                && (ChestBook.real(open) || VaultLogic.numbered(screen.getTitle().getString()));
    }

    public static void start(AbstractContainerMenu open) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (menu != null || player == null || player.containerMenu != open || !open.getCarried().isEmpty() || SellEngine.running()) return;
        menu = open;
        steps = 0;
        wait = 0;
    }

    static void stop() {
        menu = null;
    }

    public static void tick(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (player == null || !(mc.screen instanceof AbstractContainerScreen<?> screen) || screen.getMenu() != player.containerMenu) {
            menu = seen = null;
            return;
        }
        if (screen.getMenu() != seen) {
            seen = screen.getMenu();
            offered = !Settings.get().item.chestSort || !sortable(screen);
        }
        // The content arrives right after the opening: before that, the chest looks empty.
        if (!offered && seen.getStateId() != 0) {
            offered = true;
            start(seen);
        }
        if (menu == null) return;
        if (menu != seen || mc.gameMode == null || !menu.getCarried().isEmpty() || ++steps > MOST) {
            stop();
            return;
        }
        if (wait > 0) {
            wait--;
            return;
        }
        int[] clicks = plan(menu);
        if (clicks.length == 0) {
            stop();
            return;
        }
        for (int slot : clicks) mc.gameMode.handleInventoryMouseClick(menu.containerId, slot, 0, ClickType.PICKUP, player);
        // About 30 clicks per second, well below what the server accepts.
        wait = clicks.length > 2 ? 1 : 0;
    }

    private static int[] plan(AbstractContainerMenu open) {
        int size = open.slots.size() - INVENTORY;
        ChestLogic.Cell[] cells = new ChestLogic.Cell[size];
        List<ItemStack> kinds = new ArrayList<>();
        for (int i = 0; i < size; i++) {
            ItemStack stack = open.getSlot(i).getItem();
            if (stack.isEmpty()) {
                cells[i] = ChestLogic.Cell.EMPTY;
                continue;
            }
            int kind = 0;
            while (kind < kinds.size() && !ItemStack.isSameItemSameTags(kinds.get(kind), stack)) kind++;
            if (kind == kinds.size()) kinds.add(stack);
            cells[i] = new ChestLogic.Cell(kind, stack.getCount(), stack.getMaxStackSize());
        }
        return ChestLogic.next(cells, rank(kinds));
    }


    private static int[] rank(List<ItemStack> kinds) {
        List<ChestLogic.Thing> things = new ArrayList<>();
        for (ItemStack stack : kinds) things.add(new ChestLogic.Thing(String.valueOf(BuiltInRegistries.ITEM.getKey(stack.getItem())),
                ChatLogic.plain(stack.getHoverName().getString()).trim(), stack.getItem() instanceof BlockItem, stack.isEdible()));
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < kinds.size(); i++) order.add(i);
        // When equal, the data decides: the order never depends on the starting place, otherwise the sorting would not end.
        order.sort(Comparator.comparing((Integer i) -> things.get(i), ChestLogic.ORDER).thenComparing(i -> things.get(i).id())
                .thenComparing(i -> String.valueOf(kinds.get(i).getTag())));
        int[] rank = new int[kinds.size()];
        for (int i = 0; i < rank.length; i++) rank[order.get(i)] = i;
        return rank;
    }

    /** The player takes an item: they are the one sorting. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onClick(ScreenEvent.MouseButtonPressed.Pre event) {
        if (menu != null && event.getScreen() instanceof AbstractContainerScreen<?> screen && screen.getSlotUnderMouse() != null) stop();
    }

    /** To the right of the chest, where there is nothing. */
    @SubscribeEvent
    public static void onInit(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof AbstractContainerScreen<?> screen) || !sortable(screen)) return;
        Settings s = Settings.get();
        AbstractContainerMenu open = screen.getMenu();
        int x = screen.getGuiLeft() + screen.getXSize() + 4, y = screen.getGuiTop() + 4, w = Math.min(96, screen.width - x - 3);
        if (w < 40) return;
        if (s.item.sortButton) {
            event.addListener(new Market.Button(x, y, w, 16, () -> running() ? L.t("STOP") : L.t("Sort"), () -> {
                if (running()) stop();
                else start(open);
            }).lit(ChestSort::running).tip(L.t("Keys, tickets, orbs, dragon balls, charges and senzus first, then gear, ores, food and blocks. Added by %s.")
                    .formatted(ZenkaiSMPUtilities.NAME)));
            y += 19;
        }
        if (s.item.vaultButton && ChestBook.real(open) && ChestBook.hit() != null) VaultRun.buttons(event, screen, x, y, w);
    }
}
