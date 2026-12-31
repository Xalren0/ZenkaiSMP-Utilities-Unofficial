package fr.zenkaismputilities;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Objets jetés tout seuls, ou favoris impossibles à jeter : à gauche l'inventaire, à droite la liste choisie. Un clic ajoute ou enlève. */
public final class DropScreen extends ZScreen {
    private static final int HEAD = 22, FOOT = 24, SLOT = 18, ROW = 20;
    /** Jeter, garder ou ranger dans les vaults. */
    static final int DROP = 0, KEEP = 1, VAULT = 2;
    private final int kind;
    private final boolean keep;
    private final ItemList list;
    private int x, y, w, h, slotsX, slotsY, listX, listY, listW, rows, scroll;

    public DropScreen() {
        this(DROP);
    }

    DropScreen(int kind) {
        super(kind == KEEP ? L.t("Favorite items", "Objets favoris") : kind == VAULT ? L.t("Auto vault", "Vaults auto") : L.t("Auto drop", "Jeter tout seul"));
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
        int by = slotsY + 4 * SLOT + 9, bw = 9 * SLOT - 1;
        if (keep) {
            addRenderableWidget(new Market.Button(slotsX, by, bw, 16, () -> L.t("Protect them", "Les protéger") + " : " + ConfigScreen.onOff(s.favoriteItems),
                    () -> s.favoriteItems = !s.favoriteItems).lit(() -> s.favoriteItems).check().tip(L.t(
                    "Your favorites can no longer be thrown away: not with the drop key, not with Ctrl, not by clicking outside a menu. Auto drop leaves them too.",
                    "Tes favoris ne peuvent plus être jetés : ni avec la touche Jeter, ni avec Ctrl, ni en cliquant hors d'un menu. Jeter tout seul les laisse aussi.")));
        } else if (kind == VAULT) {
            addRenderableWidget(new Market.Button(slotsX, by, bw, 16, () -> L.t("Store by itself", "Ranger tout seul") + " : " + ConfigScreen.onOff(s.vaultOn),
                    () -> s.vaultOn = !s.vaultOn).lit(() -> s.vaultOn).check().tip(L.t(
                    "The items of your list go into your vaults by themselves, from the first to the last one you have. In the background, whatever you are doing.",
                    "Les objets de ta liste vont tout seuls dans tes vaults, du premier au dernier que tu as. En arrière-plan, quoi que tu fasses.")));
            addRenderableWidget(new Market.Button(slotsX, by + 19, bw / 2 - 1, 16, () -> L.t("From %s stacks", "Dès %s stacks").formatted(s.vaultStacks), () -> {
                int at = 0;
                while (at < VaultRun.STACKS.length && VaultRun.STACKS[at] <= s.vaultStacks) at++;
                s.vaultStacks = VaultRun.STACKS[at % VaultRun.STACKS.length];
            }).tip(L.t("How many stacks of your list must be in your inventory before it goes.", "Combien de stacks de ta liste il faut dans ton inventaire avant qu'il parte.")));
            addRenderableWidget(new Market.Button(slotsX + bw / 2 + 1, by + 19, bw - bw / 2 - 1, 16, () -> L.t("Hotbar too", "Barre aussi"),
                    () -> s.vaultBar = !s.vaultBar).lit(() -> s.vaultBar).check().tip(L.t(
                    "OFF: nothing leaves your hotbar. The item you hold never moves.", "NON : rien ne quitte ta barre 1-9. L'objet que tu tiens ne bouge jamais.")));
        } else {
        addRenderableWidget(new Market.Button(slotsX, by, bw, 16, () -> L.t("Drop by itself", "Jeter tout seul") + " : " + ConfigScreen.onOff(s.dropOn),
                () -> s.dropOn = !s.dropOn).lit(() -> s.dropOn).check().tip(L.t(
                "When no menu is open, the items of your list are thrown on the ground, one stack every half second. Anyone can pick them up.",
                "Quand aucun menu n'est ouvert, les objets de ta liste sont jetés au sol, un stack toutes les demi-secondes. N'importe qui peut les ramasser.")));
        addRenderableWidget(new Market.Button(slotsX, by + 19, bw, 16, () -> L.t("Hotbar too (1-9)", "Barre 1-9 aussi"),
                () -> s.dropBar = !s.dropBar).lit(() -> s.dropBar).check().tip(L.t(
                "OFF: nothing leaves your hotbar. The item you hold is never dropped.",
                "NON : rien ne quitte ta barre 1-9. L'objet que tu tiens n'est jamais jeté.")));
        }
        addRenderableWidget(new Market.Button(x + w - 8 - 16, y + 3, 16, 16, () -> L.t("Close", "Fermer"), this::onClose).cross());
        addRenderableWidget(new Market.Button(x + 8, y + h - FOOT + 4, 54, 16, () -> L.t("Back", "Retour"), () -> open(new ToolsScreen())));
        if (kind == VAULT) addRenderableWidget(new Market.Button(x + w - 8 - 110, y + h - FOOT + 4, 110, 16,
                () -> VaultRun.running() ? L.t("STOP", "ARRÊTER") : L.t("Store now", "Ranger maintenant"), () -> {
            if (VaultRun.running()) VaultRun.halt();
            else VaultRun.now();
        }).usable(() -> VaultRun.running() || VaultRun.waiting() > 0));
        else addRenderableWidget(new Market.Button(x + w - 8 - 110, y + h - FOOT + 4, 110, 16, () -> keep ? L.t("Auto drop", "Jeter tout seul") : L.t("Favorite items", "Objets favoris"),
                () -> open(new DropScreen(keep ? DROP : KEEP))));
    }

    private ItemStack inventory(int slot) {
        return minecraft.player == null ? ItemStack.EMPTY : minecraft.player.getInventory().items.get(slot);
    }

    /** Comme dans l'inventaire : la barre 1-9 est la dernière ligne, un peu plus bas. */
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
        if (mx < listX || mx >= listX + listW - 6 || my < listY) return -1;
        int row = (int) (my - listY) / ROW;
        return row < rows && row + scroll < list.get().size() ? row + scroll : -1;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) return true;
        if (button != 0) return false;
        int slot = slotAt(mouseX, mouseY), row = rowAt(mouseX, mouseY);
        if (slot >= 0 && !inventory(slot).isEmpty()) list.toggle(inventory(slot));
        else if (row >= 0) list.remove(list.get().get(row));
        else return false;
        Sfx.click();
        scroll = Math.max(0, Math.min(scroll, list.get().size() - rows));
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        scroll = Math.max(0, Math.min(scroll - (int) Math.signum(scrollY), list.get().size() - rows));
        return true;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, width, height, 0x78000000);
        Market.frame(g, x, y, w, h, getTitle().getString());
        g.fill(x + 8, y + HEAD, x + w - 8, y + HEAD + 1, Market.LINE);
        g.fill(x + 8, y + h - FOOT, x + w - 8, y + h - FOOT + 1, Market.LINE);
        Market.draw(g, keep ? L.t("Click what you never want to drop", "Clique ce que tu ne veux jamais jeter") : kind == VAULT ? L.t("Click what goes to your vaults", "Clique ce qui va dans tes vaults") : L.t("Click what you want to throw away", "Clique ce que tu veux jeter"), slotsX, slotsY - 12, Market.SOFT);

        int mark = kind != DROP ? Market.GOLD : Market.RED;
        int over = slotAt(mouseX, mouseY);
        for (int i = 0; i < 36; i++) {
            ItemStack stack = inventory(i);
            int sx = slotX(i), sy = slotY(i);
            boolean listed = list.find(stack) != null;
            Market.box(g, sx, sy, SLOT - 1, SLOT - 1, listed ? Market.GOLD_DARK : i == over ? Market.HOVER : Market.CARD, listed ? mark : Market.LINE);
            if (stack.isEmpty()) continue;
            g.pose().pushPose();
            g.pose().translate(sx + 0.5f, sy + 0.5f, 0);
            g.renderItem(stack, 0, 0);
            g.renderItemDecorations(Ui.font(), stack, 0, 0);
            if (Favorites.has(stack)) Favorites.star(g, 0, 0);
            g.pose().popPose();
        }

        List<ItemList.Rule> list = this.list.get();
        Market.draw(g, (keep ? L.t("Favorites", "Favoris") : kind == VAULT ? L.t("To the vaults", "Vers les vaults") : L.t("Thrown away", "Jetés")) + " (" + list.size() + ")", listX, listY - 12, Market.SOFT);
        if (list.isEmpty()) Market.center(g, L.t("Nothing for now", "Rien pour l'instant"), listX + listW / 2, listY + 6, listW - 8, Market.DIM);
        int hover = rowAt(mouseX, mouseY);
        for (int i = 0; i < rows && i + scroll < list.size(); i++) {
            ItemStack stack = list.get(i + scroll).stack();
            int top = listY + i * ROW;
            boolean on = i + scroll == hover;
            Market.box(g, listX, top, listW - 6, ROW - 2, on ? Market.HOVER : Market.CARD, on ? mark : Market.LINE);
            g.renderItem(stack, listX + 2, top + 1);
            g.enableScissor(listX + 21, top, listX + listW - 9, top + ROW - 2);
            g.drawString(Ui.font(), stack.getHoverName(), listX + 22, top + 5, Market.TEXT, true);
            g.disableScissor();
        }
        Ui.scrollbar(g, listX + listW - 4, listY, rows * ROW, scroll * ROW, (list.size() - rows) * ROW);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        int slot = slotAt(mouseX, mouseY), row = rowAt(mouseX, mouseY);
        ItemStack stack = slot >= 0 ? inventory(slot) : row >= 0 ? list.get().get(row).stack() : ItemStack.EMPTY;
        if (!stack.isEmpty()) g.renderTooltip(Ui.font(), stack, mouseX, mouseY);
    }
}
