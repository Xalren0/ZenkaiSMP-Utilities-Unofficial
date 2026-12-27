package fr.zenkaismputilities;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;

/**
 * Les nouveautés, montrées une fois après une mise à jour : la dernière version, puis les précédentes en descendant.
 * Celles qui ont un choix se règlent ici.
 * Même présentation que le menu UPDATE du serveur, avec UTILITIES dans le logo pour ne pas les confondre.
 */
public final class NewsScreen extends ZScreen {
    private static final int CHOICE = 84, HEAD = 18, GAP = 5, STEP = 30, VERSION = 18;

    /** version : titre au-dessus de la carte si elle ouvre une version, sinon null. y : haut de la carte, sous ce titre. */
    private record Card(String version, Features.Feature feature, List<FormattedCharSequence> lines, int y, int height, AbstractWidget toggle) {}

    /** Écran à rouvrir en quittant, ou null pour revenir au jeu. */
    private final Screen parent;
    private final String upTo;
    private final List<Card> cards = new ArrayList<>();
    private int left, top, w, h, art, foot, listTop, room, content, scroll;
    private boolean dragging;

    public NewsScreen(Screen parent, String upTo) {
        super(L.t("What's new", "Nouveautés"));
        this.parent = parent;
        this.upTo = upTo;
    }

    @Override
    protected void init() {
        w = Math.min(380, width - 36);
        cards.clear();
        content = 0;
        String above = null;
        for (Features.Feature f : Features.history(upTo)) {
            String version = f.since().equals(above) ? null : f.since();
            above = f.since();
            if (version != null) content += VERSION;
            List<FormattedCharSequence> lines = font.split(Ui.text(f.text()), w - 54);
            Features.Choice choice = f.choice();
            AbstractWidget toggle = null;
            if (choice != null) {
                boolean on = choice.get().getAsBoolean();
                // Pas dessiné par l'écran : il doit être coupé au bord de la liste, comme sa carte.
                int x = (width + w) / 2 - 20 - CHOICE;
                toggle = Features.button(choice, x, 0, CHOICE, this, this::rebuildWidgets);
                if (toggle == null) toggle = new Ui.Toggle(x, 0, CHOICE, L.t("Enabled", "Activé"), on, () -> {
                    choice.set().accept(!on);
                    rebuildWidgets();
                });
                addWidget(toggle);
            }
            Card card = new Card(version, f, lines, content, HEAD + 10 + lines.size() * 10, toggle);
            cards.add(card);
            content += card.height() + GAP;
        }
        content = Math.max(0, content - GAP);

        int free = Math.min(310, height - Market.ABOVE - Market.BELOW - 2);
        boolean small = free < 210;
        art = small ? 34 : 48;
        foot = small ? 26 : 40;
        int header = art + 10;
        room = NewsLogic.view(cards.stream().mapToInt(c -> c.height() + (c.version() == null ? 0 : VERSION)).toArray(), GAP, Math.max(40, free - header - foot));
        h = header + room + foot;
        left = (width - w) / 2;
        top = Market.ABOVE + Math.max(0, (height - Market.ABOVE - Market.BELOW - h) / 2);
        listTop = top + header;

        int y = top + h - 23;
        addRenderableWidget(new Market.Button(left + 10, y, 100, 18, () -> L.t("Tutorial", "Tutoriel"), () -> {
            markSeen();
            open(new TutorialScreen(parent));
        }));
        addRenderableWidget(new Market.Button(left + w - 110, y, 100, 18, () -> L.t("Let's go!", "C'est parti !"),
                this::onClose).look(Market.Look.GOLD));
        scrollTo(scroll);
    }

    /** Les interrupteurs suivent leur carte ; hors de la liste, ils ne se cliquent plus. */
    private void scrollTo(int wanted) {
        scroll = Math.max(0, Math.min(content - room, wanted));
        for (Card card : cards) {
            if (card.toggle() == null) continue;
            int y = listTop + card.y() - scroll + 1;
            card.toggle().setY(y);
            card.toggle().visible = y + 16 > listTop && y < listTop + room;
        }
    }

    private boolean inList(double mouseY) {
        return mouseY >= listTop && mouseY < listTop + room;
    }

    /**
     * Seulement quand le joueur ferme lui-même l'écran : si un changement de serveur ou un autre menu
     * le remplace, il sera montré à nouveau. Ouvert depuis le menu du mod (parent), il ne compte pas.
     */
    private void markSeen() {
        if (parent == null) Settings.get().seenVersion = upTo;
    }

    @Override
    public void onClose() {
        markSeen();
        minecraft.setScreen(parent);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (!KeyBind.key(keyCode, scanCode)) return super.keyPressed(keyCode, scanCode, modifiers);
        rebuildWidgets();
        return true;
    }

    @Override
    public void removed() {
        KeyBind.cancel();
        super.removed();
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        scrollTo(scroll - (int) Math.round(scrollY * STEP));
        return true;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (KeyBind.mouse(button)) {
            rebuildWidgets();
            return true;
        }
        if (button == 0 && content > room && inList(mouseY) && mouseX >= left + w - 13 && mouseX < left + w - 3) {
            dragging = true;
            drag(mouseY);
            return true;
        }
        if (inList(mouseY)) return super.mouseClicked(mouseX, mouseY, button);
        // La partie coupée d'un interrupteur passe sous les boutons du bas : elle ne doit pas répondre à leur place.
        for (Card card : cards) if (card.toggle() != null) card.toggle().visible = false;
        boolean used = super.mouseClicked(mouseX, mouseY, button);
        scrollTo(scroll);
        return used;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (!dragging) return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
        drag(mouseY);
        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        dragging = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    private int thumb() {
        return Math.max(12, room * room / Math.max(1, content));
    }

    private void drag(double mouseY) {
        scrollTo((int) Math.round((mouseY - listTop - thumb() / 2.0) * (content - room) / Math.max(1, room - thumb())));
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, width, height, 0xB4000000);
        Market.frame(g, left, top, w, h, L.t("What's new", "Nouveautés"));
        Ui.brand(g, width / 2, top + 5, art, w - 24, L.t("Version %s, made by a player", "Version %s, mod créé par un joueur").formatted(upTo));
        g.fill(left + 10, listTop - 3, left + w - 10, listTop - 2, Market.LINE);
        g.fill(left + 10, listTop + room + 2, left + w - 10, listTop + room + 3, Market.LINE);
        if (foot > 30) {
            Market.center(g, L.t("Scroll for the previous updates. Again: Info > What's new.", "Descends pour les mises à jour précédentes. À revoir : Infos > Nouveautés."),
                    width / 2, listTop + room + 6, w - 24, Market.DIM);
        }
    }

    /** Le numéro de version au milieu d'un trait. */
    private static void version(GuiGraphics g, String version, int x, int right, int y) {
        String text = L.t("Version %s", "Version %s").formatted(version);
        int middle = (x + right) / 2, half = Ui.width(text) / 2 + 7;
        g.fill(x, y + 7, middle - half, y + 8, Market.EDGE);
        g.fill(middle + half, y + 7, right, y + 8, Market.EDGE);
        Market.center(g, text, middle, y + 4, right - x, Market.GOLD);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        int bottom = listTop + room, right = left + w - 16;
        g.enableScissor(left + 10, listTop, right, bottom);
        for (Card card : cards) {
            int y = listTop + card.y() - scroll;
            if (card.version() != null && y > listTop && y - VERSION < bottom) version(g, card.version(), left + 10, right, y - VERSION);
            if (y + card.height() <= listTop || y >= bottom) continue;
            g.fill(left + 10, y, right, y + card.height(), Market.CARD);
            g.fill(left + 10, y, right, y + HEAD, Market.HEAD);
            g.fill(left + 10, y + HEAD - 1, right, y + HEAD, Market.EDGE);
            g.renderItem(Ui.icon(card.feature().icon()), left + 13, y);
            int free = right - left - 38 - (card.toggle() == null ? 0 : CHOICE), need = Ui.width(card.feature().title());
            Market.center(g, card.feature().title(), left + 34 + Math.min(free, need) / 2, y + 5, free, Ui.VALUE);
            int line = y + HEAD + 5;
            for (FormattedCharSequence part : card.lines()) {
                g.drawString(font, part, left + 34, line, Market.SOFT, true);
                line += 10;
            }
            // Survol ignoré sous le bord de la liste.
            if (card.toggle() != null) card.toggle().render(g, mouseX, inList(mouseY) ? mouseY : -1, partialTick);
        }
        g.pose().pushPose();
        // Par-dessus les icônes d'objets.
        g.pose().translate(0, 0, 200);
        if (scroll < content - room) g.fillGradient(left + 10, bottom - 12, right, bottom, Market.PANEL & 0xFFFFFF, 0xD0000000 | Market.PANEL & 0xFFFFFF);
        g.pose().popPose();
        g.disableScissor();
        if (content > room) {
            int x = left + w - 11, y = listTop + (room - thumb()) * scroll / (content - room);
            g.fill(x, listTop, x + 4, bottom, Market.HEAD);
            g.fill(x, y, x + 4, y + thumb(), dragging ? Market.GOLD : Market.EDGE);
            g.fill(x, y, x + 4, y + 1, Market.GOLD);
        }
    }
}
