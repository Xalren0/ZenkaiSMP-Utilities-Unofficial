package fr.zenkaismputilities;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;
import java.util.Optional;

/** Le dessin de l'écran de vente : cartes, colonne de l'objet choisi et page d'ajout. */
abstract class SellView extends SellState {
    private long last = System.nanoTime();
    private SellRules.Rule hovered;
    private List<Component> tooltip = List.of();

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        // Infobulle de l'objet, par-dessus tout le reste ; relue seulement quand l'objet change.
        int i = cardAt(mouseX, mouseY), slot = slotAt(mouseX, mouseY);
        if (i >= 0 && stepAt(i, mouseX, mouseY) == 0) {
            SellRules.Rule rule = rule(items.get(i));
            if (rule != hovered) {
                hovered = rule;
                tooltip = rule.stack().isEmpty() ? List.of()
                        : rule.stack().getTooltipLines(minecraft.player, TooltipFlag.Default.NORMAL);
            }
            if (!tooltip.isEmpty()) g.renderComponentTooltip(Ui.font(), tooltip, mouseX, mouseY);
        } else if (slot >= 0 && !inventory(slot).isEmpty()) {
            g.renderTooltip(Ui.font(), inventory(slot), mouseX, mouseY);
        }
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - last) / 1.0e9f);
        last = now;
        scroll += (target - scroll) * Math.min(1f, dt * 18f);
        if (Math.abs(target - scroll) < 0.5f) scroll = target;

        g.fill(0, 0, width, height, 0x78000000);
        Market.frame(g, x, y, w, h, L.t("Sell", "Vente"));
        g.fill(x + 8, y + HEAD, x + w - 8, y + HEAD + 1, Market.LINE);
        g.fill(x + 8, y + h - FOOT, x + w - 8, y + h - FOOT + 1, Market.LINE);
        header(g);
        if (adding) addPage(g, mouseX, mouseY);
        else list(g, mouseX, mouseY);
    }

    final void header(GuiGraphics g) {
        String status = SellEngine.status(), text = message;
        int color = good ? Market.GREEN : Market.RED;
        if (SellEngine.running() || text.isEmpty() && !status.isEmpty()) {
            text = status;
            color = Market.GOLD;
        }
        if (text.isEmpty()) {
            text = adding ? L.t("Add an item", "Ajouter un objet") : L.t("My saved items", "Mes objets consignés");
            color = Market.SOFT;
        }
        String total = SellLogic.format(chosenSum) + " $";
        int right = x + w - 30 - (adding ? 0 : 2 * (ListingScreen.TAB + 2)), totalW = adding || chosenSum == 0 ? 0 : Ui.width(total) + 8, room = right - x - 10 - totalW;
        Market.center(g, text, x + 10 + Math.min(room, Ui.width(text)) / 2, y + 8, room, color);
        if (totalW > 0) Market.draw(g, total, right + 8 - totalW, y + 8, Market.GOLD);
    }

    final void list(GuiGraphics g, int mouseX, int mouseY) {
        int countRoom = countRight - x - 10;
        String count = L.t("Items: %s", "Objets : %s").formatted(items.size());
        int countW = Math.min(countRoom, Ui.width(count));
        if (countRoom > 30) Market.center(g, count, x + 10 + countW / 2, y + h - FOOT + 8, countRoom, Market.DIM);
        Market.field(g, searchBox);
        if (items.isEmpty()) {
            boolean none = all.isEmpty();
            int cx = gridX + gridW / 2, cy = gridY + gridH / 2;
            Market.center(g, none ? L.t("Nothing saved yet", "Rien de consigné pour l'instant")
                    : L.t("No item found", "Aucun objet trouvé"), cx, cy - 10, gridW - 10, Market.TEXT);
            Market.center(g, none ? L.t("Click + Add an item to start.", "Clique + Ajouter un objet pour commencer.")
                    : L.t("Try another search or filter.", "Essaie une autre recherche ou un autre filtre."),
                    cx, cy + 4, gridW - 10, Market.DIM);
        } else {
            int hover = cardAt(mouseX, mouseY);
            g.enableScissor(gridX, gridY, gridX + gridW, gridY + gridH);
            for (int i = 0; i < items.size(); i++) {
                int cy = cardY(i);
                if (cy + CARD_H > gridY && cy < gridY + gridH) card(g, i, cardX(i), cy, i == hover, mouseX, mouseY);
            }
            g.disableScissor();
            int max = maxScroll();
            if (max > 0) {
                int thumb = Math.max(12, gridH * gridH / (gridH + max)), bx = gridX + gridW - 6;
                int ty = gridY + Math.round((gridH - thumb) * Math.min(1f, scroll / max));
                g.fill(bx, gridY, bx + 6, gridY + gridH, 0x78000000 | Market.LINE & 0xFFFFFF);
                g.fill(bx, ty, bx + 6, ty + thumb, Market.THUMB);
            }
        }
        if (selected != null) side(g, x + w - 8 - SIDE, y + HEAD + 4);
    }

    final void card(GuiGraphics g, int i, int cx, int cy, boolean hover, int mouseX, int mouseY) {
        SellSort.Item item = items.get(i);
        SellRules.Rule rule = rule(item);
        boolean stocked = item.available() > 0, on = rule == selected;
        int fill = on ? Market.PICKED : hover ? Market.HOVER : Market.CARD;
        // Pas de bordure au repos, comme au marché : elle signale la carte ouverte, survolée ou choisie.
        Market.box(g, cx, cy, cardW, CARD_H, fill,
                on ? Market.GOLD : hover ? Market.DIM : rule.chosen > 0 ? Market.GOLD_DARK : fill);
        int middle = cx + cardW / 2;
        g.renderItem(rule.stack(), middle - 8, cy + 4);
        if (rule.lot > 1) g.renderItemDecorations(Ui.font(), rule.stack(), middle - 8, cy + 4, "" + rule.lot);
        name(g, rule.stack(), middle, cy + 23, cardW - 6, 1f);
        g.fill(cx + 3, cy + 34, cx + cardW - 3, cy + 35, Market.LINE);
        Market.center(g, SellSort.brief(rule.price) + " $", middle, cy + 39, cardW - 6, Market.GOLD);
        if (!stocked) {
            // Voile sombre : consigné, mais rien à vendre pour l'instant.
            g.pose().pushPose();
            g.pose().translate(0, 0, 200);
            g.fill(cx + 1, cy + 1, cx + cardW - 1, cy + 48, 0x90000000 | Market.PANEL & 0xFFFFFF);
            g.pose().popPose();
            Market.center(g, L.t("Out of stock", "Pas en stock"), middle, cy + 55, cardW - 6, Market.DIM);
            return;
        }
        int step = hover ? stepAt(i, mouseX, mouseY) : 0;
        step(g, "-", cx + 3, cy + CARD_H - 17, step < 0, rule.chosen > 0);
        step(g, "+", cx + cardW - 17, cy + CARD_H - 17, step > 0, rule.chosen < item.available());
        Market.center(g, rule.chosen + "/" + item.available(), middle, cy + CARD_H - 14, cardW - 38,
                rule.chosen > 0 ? Market.TEXT : Market.DIM);
    }

    static void step(GuiGraphics g, String sign, int bx, int by, boolean hover, boolean usable) {
        boolean lit = usable && hover && idle();
        Market.box(g, bx, by, 14, 14, lit ? Market.GOLD : Market.PANEL, lit ? Market.GOLD_DARK : Market.LINE);
        Market.center(g, sign, bx + 7, by + 3, 14, usable && idle() ? Market.TEXT : 0xFF6E6658);
    }

    /** Nom de l'objet avec ses couleurs, dans la police du serveur : réduit jusqu'à "smallest", puis coupé par "..". */
    static void name(GuiGraphics g, ItemStack stack, int cx, int cy, int room, float smallest) {
        Component name = stack.getHoverName();
        int full = Math.max(1, Ui.font().width(name));
        float scale = Math.max(smallest, Math.min(1f, room / (float) full));
        int most = (int) (room / scale);
        FormattedText shown = name;
        if (full > most) {
            FormattedText start = Ui.font().substrByWidth(name, most - Ui.font().width(".."));
            Style[] end = {Style.EMPTY};
            start.visit((style, part) -> {
                end[0] = style;
                return Optional.empty();
            }, Style.EMPTY);
            shown = FormattedText.composite(start, FormattedText.of("..", end[0]));
        }
        g.pose().pushPose();
        g.pose().translate(cx, cy + 4, 0);
        g.pose().scale(scale, scale, 1f);
        g.drawString(Ui.font(), Language.getInstance().getVisualOrder(shown), -Ui.font().width(shown) / 2, -4, Market.TEXT, true);
        g.pose().popPose();
    }

    final void side(GuiGraphics g, int sx, int top) {
        SellRules.Rule r = selected;
        int sh = y + h - FOOT - 4 - top, middle = sx + SIDE / 2, bx = sx + 6, bw = SIDE - 12;
        Market.box(g, sx, top, SIDE, sh, Market.PANEL, Market.LINE);
        g.fill(sx + 1, top, sx + SIDE - 1, top + 2, Market.GOLD);
        int line;
        if (tall()) {
            g.pose().pushPose();
            g.pose().translate(middle - 16, top + 6, 0);
            g.pose().scale(2f, 2f, 1f);
            g.renderItem(r.stack(), 0, 0);
            g.pose().popPose();
            name(g, r.stack(), middle, top + 41, bw, 0.7f);
            Market.pair(g, L.t("Lot of %s", "Lot de %s").formatted(r.lot), SellLogic.format(r.price) + " $", bx, top + 52, bw, Market.GOLD);
            Market.pair(g, L.t("Each", "L'unité"), unit(r), bx, top + 63, bw, Market.SOFT);
            line = top + 74;
        } else {
            g.renderItem(r.stack(), bx, top + 3);
            name(g, r.stack(), bx + 19 + (bw - 19) / 2, top + 7, bw - 19, 0.7f);
            Market.pair(g, L.t("Lot of %s", "Lot de %s").formatted(r.lot), SellLogic.format(r.price) + " $", bx, top + 21, bw, Market.GOLD);
            line = top + 32;
        }
        Market.field(g, priceBox);
        Market.pair(g, L.t("Lots to sell", "Lots à vendre"), r.chosen + " / " + available(r), bx, line + 21, bw,
                r.chosen > 0 ? Market.TEXT : Market.DIM);
    }

    final int available(SellRules.Rule rule) {
        for (SellSort.Item item : all) if (rule(item) == rule) return item.available();
        return 0;
    }

    /** Prix d'un seul objet, avec "~" s'il ne tombe pas juste. */
    static String unit(SellRules.Rule r) {
        return (r.price % r.lot == 0 ? "" : "~") + SellLogic.format(r.price / r.lot) + " $";
    }

    final void addPage(GuiGraphics g, int mouseX, int mouseY) {
        int top = y + HEAD + 4;
        Market.draw(g, L.t("1. Pick an item", "1. Choisis un objet"), slotsX, top + 1, Market.SOFT);
        int over = slotAt(mouseX, mouseY);
        for (int i = 0; i < 36; i++) {
            ItemStack stack = inventory(i);
            int sx = slotX(i), sy = slotY(i);
            Market.box(g, sx, sy, SLOT - 1, SLOT - 1, i == picked ? Market.GOLD_DARK : i == over ? Market.HOVER : Market.CARD,
                    i == picked ? Market.GOLD : Market.LINE);
            if (stack.isEmpty()) continue;
            g.pose().pushPose();
            g.pose().translate(sx + 0.5f, sy + 0.5f, 0);
            g.renderItem(stack, 0, 0);
            g.renderItemDecorations(Ui.font(), stack, 0, 0);
            g.pose().popPose();
            // Point vert : déjà consigné.
            if (known[i]) g.fill(sx + 1, sy + 1, sx + 4, sy + 4, Market.GREEN);
        }
        int legend = slotsY + 4 * SLOT + 9;
        g.fill(slotsX, legend + 2, slotsX + 3, legend + 5, Market.GREEN);
        Market.draw(g, L.t("Already saved", "Déjà consigné"), slotsX + 7, legend, Market.DIM);

        ItemStack stack = inventory(picked);
        Market.box(g, formX, top, formW, 28, Market.CARD, Market.LINE);
        if (stack.isEmpty()) {
            Market.center(g, L.t("Click an item on the left", "Clique un objet à gauche"), formX + formW / 2,
                    top + 10, formW - 8, Market.DIM);
        } else {
            g.renderItem(stack, formX + 6, top + 6);
            name(g, stack, formX + 26 + (formW - 32) / 2, top + 10, formW - 32, 0.7f);
        }
        Market.draw(g, L.t("2. Items per lot: %s", "2. Objets par lot : %s").formatted(lot), formX, top + 36, Market.SOFT);
        int under = top + 48 + 38;
        Market.draw(g, L.t("3. Price of one lot", "3. Prix d'un lot"), formX, under, Market.SOFT);
        Market.field(g, priceBox);
        if (price.isBlank()) return;
        long value = SellLogic.parsePrice(price);
        Market.center(g, value < 0 ? L.t("Invalid price", "Prix invalide") : "= " + SellLogic.format(value) + " $",
                formX + formW / 2, top + 48 + 70, formW, value < 0 ? Market.RED : Market.GOLD);
    }
}
