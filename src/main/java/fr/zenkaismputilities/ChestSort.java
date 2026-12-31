package fr.zenkaismputilities;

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

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Range le coffre ou le vault ouvert, au bouton ou dès l'ouverture : des clics normaux, un stack après l'autre, et rien n'est jamais
 * laissé dans la main. Un clic du joueur dans le menu arrête le rangement. Les menus du serveur ne sont jamais touchés.
 */
public final class ChestSort {
    private ChestSort() {}

    private static final int INVENTORY = 36, MOST = 400;
    private static AbstractContainerMenu menu, seen;
    /** seen a déjà été rangé tout seul, ou n'est pas à ranger. */
    private static boolean offered;
    private static int steps, wait;

    static boolean running() {
        return menu != null;
    }

    /** Un vrai coffre, une shulker ou un vault : ailleurs, un clic pourrait acheter ou vendre. */
    static boolean sortable(AbstractContainerScreen<?> screen) {
        AbstractContainerMenu open = screen.getMenu();
        return (open instanceof ChestMenu || open instanceof ShulkerBoxMenu) && (ChestBook.real(open) || VaultLogic.numbered(screen.getTitle().getString()));
    }

    static void start(AbstractContainerMenu open) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (menu != null || player == null || player.containerMenu != open || !open.getCarried().isEmpty() || SellEngine.running()) return;
        menu = open;
        steps = 0;
        wait = 0;
    }

    static void stop() {
        menu = null;
    }

    static void tick(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (player == null || !(mc.screen instanceof AbstractContainerScreen<?> screen) || screen.getMenu() != player.containerMenu) {
            menu = seen = null;
            return;
        }
        if (screen.getMenu() != seen) {
            seen = screen.getMenu();
            offered = !Settings.get().chestSort || !sortable(screen);
        }
        // Le contenu arrive juste après l'ouverture : avant, le coffre paraît vide.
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
        // Environ 30 clics par seconde, bien en dessous de ce que le serveur accepte.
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
        // À égalité, les données décident : l'ordre ne dépend jamais de la place de départ, sinon le rangement ne finirait pas.
        order.sort(Comparator.comparing((Integer i) -> things.get(i), ChestLogic.ORDER).thenComparing(i -> things.get(i).id()).thenComparing(i -> String.valueOf(kinds.get(i).getTag())));
        int[] rank = new int[kinds.size()];
        for (int i = 0; i < rank.length; i++) rank[order.get(i)] = i;
        return rank;
    }

    /** Le joueur prend un objet : c'est lui qui range. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onClick(ScreenEvent.MouseButtonPressed.Pre event) {
        if (menu != null && event.getScreen() instanceof AbstractContainerScreen<?> screen && screen.getSlotUnderMouse() != null) stop();
    }

    /** À droite du coffre, là où il n'y a rien. */
    @SubscribeEvent
    public static void onInit(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof AbstractContainerScreen<?> screen) || !sortable(screen)) return;
        Settings s = Settings.get();
        AbstractContainerMenu open = screen.getMenu();
        int x = screen.getGuiLeft() + screen.getXSize() + 4, y = screen.getGuiTop() + 4, w = Math.min(96, screen.width - x - 3);
        if (w < 40) return;
        if (s.sortButton) {
            event.addListener(new Market.Button(x, y, w, 16, () -> running() ? L.t("STOP", "ARRÊTER") : L.t("Sort", "Ranger"), () -> {
                if (running()) stop();
                else start(open);
            }).lit(ChestSort::running).tip(L.t("Keys, tickets, orbs, dragon balls, charges and senzus first, then gear, ores, food and blocks. Added by %s.",
                    "D'abord les clés, tickets, orbes, dragon balls, charges et senzus, puis l'équipement, les minerais, la nourriture et les blocs. Ajouté par %s.")
                    .formatted(ZenkaiSMPUtilities.NAME)));
            y += 19;
        }
        if (s.vaultButton && ChestBook.real(open) && ChestBook.hit() != null) VaultRun.buttons(event, screen, x, y, w);
    }
}
