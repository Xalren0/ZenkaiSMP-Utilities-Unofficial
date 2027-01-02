package fr.zenkaismputilities.item;

import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.market.Market;
import fr.zenkaismputilities.menu.ConfigScreen;
import fr.zenkaismputilities.menu.ToolsScreen;
import fr.zenkaismputilities.ui.Sfx;
import fr.zenkaismputilities.ui.Theme;
import fr.zenkaismputilities.ui.Ui;
import fr.zenkaismputilities.ui.ZScreen;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;

/**
 * Items thrown away automatically, or favourites that cannot be thrown: the inventory on the left, the chosen list on the right. A click
 * adds or removes.
 */
public final class DropScreen extends ZScreen {
    private static final int HEAD = 22, FOOT = 24, SLOT = 18, ROW = 20;
    /** Throw, keep or store in the vaults. */
    public static final int DROP = 0, KEEP = 1, VAULT = 2;
    private final int kind;
    private final boolean keep;
    private final ItemList list;
    private final VaultGrid vaults = new VaultGrid();
    /** Vaults page: the numbers in place of the list. */
    private boolean numbers;
    private int x, y, w, h, slotsX, slotsY, listX, listY, listW, rows, scroll;

    public DropScreen() {
        this(DROP);
    }

    public DropScreen(int kind) {
        super(kind == KEEP ? L.t("Favorite items") : kind == VAULT ? L.t("Auto vault") : L.t("Auto drop"));
        this.kind = kind;
        keep = kind == KEEP;
        list = keep ? Favorites.LIST : kind == VAULT ? VaultRun.LIST : DropRules.LIST;
    }

    @Override
    protected void init() {
        Settings s = Settings.get();
        w = Math.min(400, width - 16);
        h = Math.min(196, height - Market.ABOVE - Market.BELOW - 2);
        x = (width - w) / 2;
        y = Market.ABOVE + (height - Market.ABOVE - Market.BELOW - h) / 2;
        slotsX = x + 8;
        slotsY = y + HEAD + 18;
        listX = slotsX + 9 * SLOT + 10;
        listW = x + w - 8 - listX;
        listY = slotsY;
        rows = Math.max(1, (y + h - FOOT - 2 - listY) / ROW);
        vaults.place(listX, listY, listW);
        int by = slotsY + 4 * SLOT + 9, bw = 9 * SLOT - 1;
        if (keep) {
            addRenderableWidget(new Market.Button(slotsX, by, bw, 16,
                    () -> L.t("Protect them") + " : " + ConfigScreen.onOff(s.item.favoriteItems),
                    () -> s.item.favoriteItems = !s.item.favoriteItems).lit(() -> s.item.favoriteItems).check().tip(L.t(
                    "Your favorites can no longer be thrown away: not with the drop key, not with Ctrl, not by clicking outside a menu. Auto drop leaves them too.")));
        } else if (kind == VAULT) {
            addRenderableWidget(new Market.Button(slotsX, by, bw, 16,
                    () -> L.t("Store by itself") + " : " + ConfigScreen.onOff(s.item.vaultOn),
                    () -> s.item.vaultOn = !s.item.vaultOn).lit(() -> s.item.vaultOn).check().tip(L.t(
                    "The items of your list go into your vaults by themselves, from the first to the last one you have. In the background, whatever you are doing.")));
            int room = Math.min(130, w - 8 - 110 - 8 - 54 - 8);
            addRenderableWidget(new Market.Button(x + 8 + 54 + 4, y + h - FOOT + 4, room, 16, () -> numbers ? L.t("Items")
                    : s.item.vaultSkip.isEmpty() ? L.t("Vaults used: all") : L.t("Vaults left out: %s").formatted(s.item.vaultSkip.size()),
                    () -> numbers = !numbers).lit(() -> numbers).tip(L.t("Choose the vaults this storage may fill.")));
            addRenderableWidget(new Market.Button(slotsX, by + 19, bw / 2 - 1, 16,
                    () -> s.item.vaultStacks == 0 ? L.t("From 1 item") : s.item.vaultStacks == 1 ? L.t("From 1 full stack")
                    : L.t("From %s full stacks").formatted(s.item.vaultStacks), () -> {
                int at = 0;
                while (at < VaultRun.STACKS.length && VaultRun.STACKS[at] <= s.item.vaultStacks) at++;
                s.item.vaultStacks = VaultRun.STACKS[at % VaultRun.STACKS.length];
            }).tip(L.t(
                    "What your inventory must hold before it goes. A full stack: 64 of the same item, or 16 or 1 when it stacks less. It also goes when your inventory is full.")));
            addRenderableWidget(new Market.Button(slotsX + bw / 2 + 1, by + 19, bw - bw / 2 - 1, 16, () -> L.t("Hotbar too"),
                    () -> s.item.vaultBar = !s.item.vaultBar).lit(() -> s.item.vaultBar).check().tip(L.t(
                    "OFF: nothing leaves your hotbar. The item you hold never moves.")));
        } else {
        addRenderableWidget(new Market.Button(slotsX, by, bw, 16, () -> L.t("Drop by itself") + " : " + ConfigScreen.onOff(s.item.dropOn),
                () -> s.item.dropOn = !s.item.dropOn).lit(() -> s.item.dropOn).check().tip(L.t(
                "When no menu is open, the items of your list are thrown on the ground, one stack every half second. Anyone can pick them up.")));
        addRenderableWidget(new Market.Button(slotsX, by + 19, bw, 16, () -> L.t("Hotbar too (1-9)"),
                () -> s.item.dropBar = !s.item.dropBar).lit(() -> s.item.dropBar).check().tip(L.t(
                "OFF: nothing leaves your hotbar. The item you hold is never dropped.")));
        }
        addRenderableWidget(new Market.Button(x + w - 8 - 16, y + 3, 16, 16, () -> L.t("Close"), this::onClose).cross());
        addRenderableWidget(new Market.Button(x + 8, y + h - FOOT + 4, 54, 16, () -> L.t("Back"), () -> open(ToolsScreen.back())));
        if (kind == VAULT) addRenderableWidget(new Market.Button(x + w - 8 - 110, y + h - FOOT + 4, 110, 16,
                () -> VaultRun.running() ? L.t("STOP") : L.t("Store now"), () -> {
            if (VaultRun.running()) VaultRun.halt();
            else VaultRun.now();
        }).usable(() -> VaultRun.running() || VaultRun.waiting() > 0));
        else addRenderableWidget(new Market.Button(x + w - 8 - 110, y + h - FOOT + 4, 110, 16,
                () -> keep ? L.t("Auto drop") : L.t("Favorite items"),
                () -> open(new DropScreen(keep ? DROP : KEEP))));
    }

    private ItemStack inventory(int slot) {
        return minecraft.player == null ? ItemStack.EMPTY : minecraft.player.getInventory().items.get(slot);
    }

    /** As in the inventory: the hotbar is the last row, slightly lower. */
    private int slotX(int slot) {
        return slotsX + slot % 9 * SLOT;
    }

    private int slotY(int slot) {
        return slot < 9 ? slotsY + 3 * SLOT + 4 : slotsY + (slot / 9 - 1) * SLOT;
    }

    private int slotAt(double mx, double my) {
        for (int i = 0; i < 36; i++) if (mx >= slotX(i) && mx < slotX(i) + SLOT && my >= slotY(i) && my < slotY(i) + SLOT) return i;
        return -1;
    }

    private int rowAt(double mx, double my) {
        if (numbers || mx < listX || mx >= listX + listW - 6 || my < listY) return -1;
        int row = (int) (my - listY) / ROW;
        return row < rows && row + scroll < list.get().size() ? row + scroll : -1;
    }

    /** Is the mouse on the vault number of this row? */
    private boolean onChip(int row, double mx) {
        return kind == VAULT && row >= 0 && mx >= listX + listW - 6 - VaultGrid.CHIP;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) return true;
        if (button != 0) return false;
        int slot = slotAt(mouseX, mouseY), row = rowAt(mouseX, mouseY);
        if (numbers && vaults.click(mouseX, mouseY)) {
            Sfx.click();
            return true;
        }
        if (onChip(row, mouseX)) VaultGrid.turn(list.get().get(row), mouseX < listX + listW - 6 - VaultGrid.CHIP / 2 ? -1 : 1);
        else if (slot >= 0 && !inventory(slot).isEmpty()) list.toggle(inventory(slot));
        else if (row >= 0) list.remove(list.get().get(row));
        else return false;
        Sfx.click();
        scroll = Math.max(0, Math.min(scroll, list.get().size() - rows));
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int row = rowAt(mouseX, mouseY);
        if (onChip(row, mouseX)) {
            VaultGrid.turn(list.get().get(row), (int) Math.signum(scrollY));
            return true;
        }
        scroll = Math.max(0, Math.min(scroll - (int) Math.signum(scrollY), list.get().size() - rows));
        return true;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, width, height, Theme.veil(0x78000000));
        Market.frame(g, x, y, w, h, getTitle().getString());
        g.fill(x + 8, y + HEAD, x + w - 8, y + HEAD + 1, Market.LINE);
        g.fill(x + 8, y + h - FOOT, x + w - 8, y + h - FOOT + 1, Market.LINE);
        Market.draw(g, keep ? L.t("Click what you never want to drop") : kind == VAULT ? L.t("Click what goes to your vaults")
                : L.t("Click what you want to throw away"), slotsX, slotsY - 12, Market.SOFT);

        int mark = kind != DROP ? Market.GOLD : Market.RED;
        int over = slotAt(mouseX, mouseY);
        for (int i = 0; i < 36; i++) {
            ItemStack stack = inventory(i);
            int sx = slotX(i), sy = slotY(i);
            boolean listed = list.find(stack) != null;
            Market.box(g, sx, sy, SLOT - 1, SLOT - 1,
                    listed ? Market.GOLD_DARK : i == over ? Market.HOVER : Market.CARD, listed ? mark : Market.LINE);
            if (stack.isEmpty()) continue;
            g.pose().pushPose();
            g.pose().translate(sx + 0.5f, sy + 0.5f, 0);
            g.renderItem(stack, 0, 0);
            g.renderItemDecorations(Ui.font(), stack, 0, 0);
            if (Favorites.has(stack)) Favorites.star(g, 0, 0);
            g.pose().popPose();
        }

        if (numbers) numbers(g, mouseX, mouseY);
        else rows(g, mouseX, mouseY, mark);
    }

    private void numbers(GuiGraphics g, int mouseX, int mouseY) {
        Market.draw(g, L.t("Click a vault to leave it out"), listX, listY - 12, Market.SOFT);
        vaults.draw(g, mouseX, mouseY);
    }

    private void rows(GuiGraphics g, int mouseX, int mouseY, int mark) {
        List<ItemList.Rule> list = this.list.get();
        Market.draw(g, (keep ? L.t("Favorites") : kind == VAULT ? L.t("To the vaults") : L.t("Thrown away")) + " (" + list.size() + ")",
                listX, listY - 12, Market.SOFT);
        if (list.isEmpty()) Market.center(g, L.t("Nothing for now"), listX + listW / 2, listY + 6, listW - 8, Market.DIM);
        int hover = rowAt(mouseX, mouseY);
        for (int i = 0; i < rows && i + scroll < list.size(); i++) {
            ItemStack stack = list.get(i + scroll).stack();
            int top = listY + i * ROW;
            boolean on = i + scroll == hover;
            Market.box(g, listX, top, listW - 6, ROW - 2, on ? Market.HOVER : Market.CARD, on ? mark : Market.LINE);
            g.renderItem(stack, listX + 2, top + 1);
            int end = listX + listW - 9 - (kind == VAULT ? VaultGrid.CHIP : 0);
            g.enableScissor(listX + 21, top, end, top + ROW - 2);
            g.drawString(Ui.font(), stack.getHoverName(), listX + 22, top + 5, Market.TEXT, true);
            g.disableScissor();
            if (kind == VAULT) VaultGrid.chip(g, list.get(i + scroll), listX + listW - 6, top, on);
        }
        Ui.scrollbar(g, listX + listW - 4, listY, rows * ROW, scroll * ROW, (list.size() - rows) * ROW);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        int slot = slotAt(mouseX, mouseY), row = rowAt(mouseX, mouseY);
        ItemStack stack = slot >= 0 ? inventory(slot) : row >= 0 ? list.get().get(row).stack() : ItemStack.EMPTY;
        if (onChip(row, mouseX)) g.renderTooltip(Ui.font(), Ui.font().split(Ui.text(
                L.t("Vault of this item. Any: the first one with room. Otherwise it goes only there. Click the arrows or use the wheel.")), 200),
                mouseX, mouseY);
        else if (!stack.isEmpty()) g.renderTooltip(Ui.font(), stack, mouseX, mouseY);
    }
}
