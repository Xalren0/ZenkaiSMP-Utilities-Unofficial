package fr.zenkaismputilities;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;
import java.util.function.Predicate;

/** Les lignes du menu de réglages : bouton, interrupteur, curseur, touche, sous-catégorie... ConfigTabs les remplit, ConfigScreen les affiche. */
abstract class ConfigRows extends ZScreen {
    interface Row {
        void add(int x, int y, int w);
    }

    /** Une ligne du mot de l'auteur. */
    record Words(FormattedCharSequence text, int color) {}

    /** Un réglage de n'importe quel onglet. id : « onglet:nom anglais », le même dans toutes les langues. */
    record Entry(int tab, String id, String label, String tip, Row row) {}

    /** Pas null : build() range les réglages ici au lieu de les afficher, sous-catégories fermées comprises. */
    List<Entry> collecting;
    int building;
    /** Nom affiché, précédé de son onglet, vers l'identifiant. */
    final Map<String, String> ids = new HashMap<>();

    /** Sous-catégories dépliées, et celle qui vient de l'être. */
    private static final Set<String> OPEN = new HashSet<>();
    private String opened;

    static int tab = -1, scroll;
    /** Touche en attente de réaffectation, sinon null. */
    KeyMapping binding;
    /** Bouton de réinitialisation qui attend un second clic. */
    String confirming;
    final List<Row> rows = new ArrayList<>();
    final List<Words> words = new ArrayList<>();
    int rightW, visible;

    ConfigRows() {
        super(ZenkaiSMPUtilities.NAME);
    }

    static String onOff(boolean value) {
        return value ? L.t("ON", "OUI") : L.t("OFF", "NON");
    }

    final void add(String label, String tip, Row row) {
        if (collecting != null) {
            collecting.add(new Entry(building, building + ":" + label, label, tip, row));
            return;
        }
        String id = ids.get(tab + ":" + label);
        rows.add(id == null ? row : starred(id, row));
    }

    /** Le réglage, avec son étoile devant. */
    final Row starred(String id, Row row) {
        return (x, y, w) -> {
            List<String> list = Settings.get().favorites;
            addRenderableWidget(new Ui.Star(x, y, list.contains(id), () -> {
                if (!list.remove(id)) list.add(id);
                rebuildWidgets();
            }));
            row.add(x + 10, y, w - 10);
        };
    }

    final void note(String text) {
        rows.add((x, y, w) -> addRenderableOnly((g, mouseX, mouseY, partialTick) -> Ui.center(g, text, x + w / 2, y + 4, w, Ui.MUTED)));
    }

    /** Titre d'un groupe de réglages. */
    final void section(String title) {
        if (collecting == null) rows.add((x, y, w) -> addRenderableOnly((g, mouseX, mouseY, partialTick) -> Ui.section(g, title, x, y, w)));
    }

    /** Sous-catégorie dépliable, pour les réglages plus poussés. Son état est gardé jusqu'à la fermeture du jeu. */
    final void fold(String id, String title, Runnable content) {
        if (collecting != null) {
            content.run();
            return;
        }
        boolean open = OPEN.contains(id);
        rows.add((x, y, w) -> addRenderableWidget(new Ui.Fold(x, y, w, title, open, () -> {
            confirming = null;
            binding = null;
            if (!OPEN.remove(id)) {
                OPEN.add(id);
                opened = id;
            }
            rebuildWidgets();
        })));
        if (!open) return;
        int start = rows.size();
        content.run();
        // Décalés sous leur titre, avec un trait qui montre où le groupe finit.
        for (int i = start; i < rows.size(); i++) {
            Row row = rows.get(i);
            rows.set(i, (x, y, w) -> {
                addRenderableOnly((g, mouseX, mouseY, partialTick) -> g.fill(x + 3, y - 1, x + 4, y + 17, Ui.ORANGE_DARK));
                row.add(x + 7, y, w - 7);
            });
        }
        if (id.equals(opened)) {
            opened = null;
            // Le contenu vient d'apparaître : on descend juste assez pour le voir.
            if (rows.size() > scroll + visible) scroll = Math.min(start - 1, rows.size() - visible);
        }
    }

    final void button(String label, String value, String tip, Runnable action) {
        add(label, tip, (x, y, w) -> {
            Ui.Btn button = new Ui.Btn(x, y, w, label, value, () -> {
                confirming = null;
                action.run();
                rebuildWidgets();
            }).tip(tip);
            addRenderableWidget(value.isEmpty() ? button : button.flat());
        });
    }

    /** Réglage oui/non, avec un petit interrupteur. */
    final void toggle(String label, boolean on, String tip, Runnable action) {
        add(label, tip, (x, y, w) -> addRenderableWidget(new Ui.Toggle(x, y, w, label, on, () -> {
            confirming = null;
            action.run();
            rebuildWidgets();
        }).tip(tip)));
    }

    /** Réinitialisation en deux clics, pour éviter les accidents. */
    final void reset(String label, String tip, Runnable action) {
        boolean asked = label.equals(confirming);
        // Sans sa description : elle cite tous les réglages, et sortirait à chaque recherche.
        add(label, "", (x, y, w) -> addRenderableWidget(new Ui.Btn(x, y, w,
                asked ? L.t("Click again to confirm", "Reclique pour confirmer") : label, "", () -> {
            if (asked) action.run();
            confirming = asked ? null : label;
            rebuildWidgets();
        }).tip(tip)));
    }

    final void slider(String label, double value, double min, double max, String tip, DoubleConsumer set,
                        DoubleFunction<String> text) {
        add(label, tip, (x, y, w) -> addRenderableWidget(new Ui.Slider(x, y, w, label, value, min, max, set, text)
                .tip(tip)));
    }

    /** Texte à garder pour soi : des étoiles tant que le joueur n'est pas en train de l'écrire. */
    final void secret(String label, String value, String tip, int max, Predicate<String> allowed, Consumer<String> set) {
        add(label, tip, (x, y, w) -> {
            int part = w / 2;
            EditBox box = Market.input(x + w - part, y, part, label, L.t("None", "Aucun"), max);
            box.setFilter(allowed);
            box.setValue(value);
            box.setResponder(set);
            box.setFormatter((text, at) -> Ui.text(box.isFocused() ? text : "*".repeat(text.length())).getVisualOrderText());
            box.setTooltip(Tooltip.create(Ui.text(tip)));
            addRenderableOnly((g, mouseX, mouseY, partialTick) -> {
                Ui.draw(g, label, x + 4, y + 4, Ui.TEXT);
                Market.field(g, box);
            });
            addRenderableWidget(box);
        });
    }

    final void element(String name, String id) {
        Settings s = Settings.get();
        toggle(name, !s.isHidden(id),
                L.t("Show or hide: %s", "Afficher ou masquer : %s").formatted(name),
                () -> s.setHidden(id, !s.isHidden(id)));
    }

    final void keyRow(String label, String tip, KeyMapping key) {
        button(label, binding == key ? L.t("Press a key...", "Appuie...")
                : key.getTranslatedKeyMessage().getString(), tip, () -> binding = key);
    }

    final void paragraph(String text, int color) {
        for (FormattedCharSequence part : font.split(Ui.text(text), rightW - 18)) words.add(new Words(part, color));
        words.add(new Words(FormattedCharSequence.EMPTY, color));
    }
}
