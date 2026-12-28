package fr.zenkaismputilities;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Objets jetés tout seuls : à gauche l'inventaire, à droite la liste choisie. Un clic ajoute ou enlève. */
public final class DropScreen extends ZScreen {
    private static final int HEAD = 22, FOOT = 24, SLOT = 18, ROW = 20;
    private int x, y, w, h, slotsX, slotsY, listX, listY, listW, rows, scroll;

    public DropScreen() {
        super(L.t("Auto drop", "Jeter tout seul"));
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
        addRenderableWidget(new Market.Button(slotsX, by, bw, 16, () -> L.t("Drop by itself", "Jeter tout seul") + " : " + ConfigScreen.onOff(s.dropOn),
                () -> s.dropOn = !s.dropOn).lit(() -> s.dropOn).check().tip(L.t(
                "When no menu is open, the items of your list are thrown on the ground, one stack every half second. Anyone can pick them up.",
                "Quand aucun menu n'est ouvert, les objets de ta liste sont jetés au sol, un stack toutes les demi-secondes. N'importe qui peut les ramasser.")));
        addRenderableWidget(new Market.Button(slotsX, by + 19, bw, 16, () -> L.t("Hotbar too (1-9)", "Barre 1-9 aussi"),
                () -> s.dropBar = !s.dropBar).lit(() -> s.dropBar).check().tip(L.t(
                "OFF: nothing leaves your hotbar. The item you hold is never dropped.",
                "NON : rien ne quitte ta barre 1-9. L'objet que tu tiens n'est jamais jeté.")));
        addRenderableWidget(new Market.Button(x + w - 8 - 16, y + 3, 16, 16, () -> L.t("Close", "Fermer"), this::onClose).cross());
        addRenderableWidget(new Market.Button(x + 8, y + h - FOOT + 4, 54, 16, () -> L.t("Back", "Retour"), () -> open(new ToolsScreen())));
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
        return row < rows && row + scroll < DropRules.get().size() ? row + scroll : -1;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) return true;
        if (button != 0) return false;
        int slot = slotAt(mouseX, mouseY), row = rowAt(mouseX, mouseY);
        if (slot >= 0 && !inventory(slot).isEmpty()) DropRules.toggle(inventory(slot));
        else if (row >= 0) DropRules.remove(DropRules.get().get(row));
        else return false;
        Sfx.click();
        scroll = Math.max(0, Math.min(scroll, DropRules.get().size() - rows));
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        scroll = Math.max(0, Math.min(scroll - (int) Math.signum(scrollY), DropRules.get().size() - rows));
        return true;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, width, height, 0x78000000);
        Market.frame(g, x, y, w, h, getTitle().getString());
        g.fill(x + 8, y + HEAD, x + w - 8, y + HEAD + 1, Market.LINE);
        g.fill(x + 8, y + h - FOOT, x + w - 8, y + h - FOOT + 1, Market.LINE);
        Market.draw(g, L.t("Click what you want to throw away", "Clique ce que tu veux jeter"), slotsX, slotsY - 12, Market.SOFT);

        int over = slotAt(mouseX, mouseY);
        for (int i = 0; i < 36; i++) {
            ItemStack stack = inventory(i);
            int sx = slotX(i), sy = slotY(i);
            boolean listed = DropRules.find(stack) != null;
            Market.box(g, sx, sy, SLOT - 1, SLOT - 1, listed ? Market.GOLD_DARK : i == over ? Market.HOVER : Market.CARD, listed ? Market.RED : Market.LINE);
            if (stack.isEmpty()) continue;
            g.pose().pushPose();
            g.pose().translate(sx + 0.5f, sy + 0.5f, 0);
            g.renderItem(stack, 0, 0);
            g.renderItemDecorations(Ui.font(), stack, 0, 0);
            g.pose().popPose();
        }

        List<DropRules.Rule> list = DropRules.get();
        Market.draw(g, L.t("Thrown away", "Jetés") + " (" + list.size() + ")", listX, listY - 12, Market.SOFT);
        if (list.isEmpty()) Market.center(g, L.t("Nothing for now", "Rien pour l'instant"), listX + listW / 2, listY + 6, listW - 8, Market.DIM);
        int hover = rowAt(mouseX, mouseY);
        for (int i = 0; i < rows && i + scroll < list.size(); i++) {
            ItemStack stack = list.get(i + scroll).stack();
            int top = listY + i * ROW;
            boolean on = i + scroll == hover;
            Market.box(g, listX, top, listW - 6, ROW - 2, on ? Market.HOVER : Market.CARD, on ? Market.RED : Market.LINE);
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
        ItemStack stack = slot >= 0 ? inventory(slot) : row >= 0 ? DropRules.get().get(row).stack() : ItemStack.EMPTY;
        if (!stack.isEmpty()) g.renderTooltip(Ui.font(), stack, mouseX, mouseY);
    }
}
