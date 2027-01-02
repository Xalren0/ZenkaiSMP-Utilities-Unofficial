package fr.zenkaismputilities.menu;

import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.market.Market;
import fr.zenkaismputilities.ui.Ui;
import fr.zenkaismputilities.ui.ZScreen;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;
import java.util.function.Predicate;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.util.FormattedCharSequence;

/** The settings, one by one: button, switch, slider, key... ConfigTabs lists them, ConfigScreen displays them. */
public abstract class ConfigRows extends ZScreen {
    interface Row {
        void add(int x, int y, int w);
    }

    /** A line of the author's note. */
    record Words(FormattedCharSequence text, int color) {}

    /**
     * A setting. id: "tab:English name", the same in every language.
     *
     * @param place function that shows it when MenuMap does not know its name (a preset of the player), null otherwise
     * @param on    state of a switch, null for the rest
     * @param act   what a click does, null for a slider or a text
     * @param key   key it changes, null for the rest
     */
    record Entry(int tab, String id, String label, String tip, String place, String value, Boolean on, Runnable act,
            KeyMapping key, Row row) {
        Entry named(String id) {
            return new Entry(tab, id, label, tip, place, value, on, act, key, row);
        }
    }

    private List<Entry> found = new ArrayList<>();
    private int building;
    /** Function of the settings being listed, for those without a fixed name. */
    String place;

    /** Key waiting to be reassigned, null otherwise. */
    KeyMapping binding;
    /** Reset button waiting for a second click. */
    String confirming;
    final List<Row> rows = new ArrayList<>();
    final List<Words> words = new ArrayList<>();
    /** Width of the rows. */
    int rowW;

    ConfigRows() {
        super(ZenkaiSMPUtilities.NAME);
    }

    abstract void build(int tab);

    /** The settings of these tabs, in order. */
    final List<Entry> list(int... tabs) {
        found = new ArrayList<>();
        for (int tab : tabs) {
            building = tab;
            build(tab);
        }
        return found;
    }

    public static String onOff(boolean value) {
        return value ? L.t("ON") : L.t("OFF");
    }

    private void add(String label, String tip, String value, Boolean on, Runnable act, KeyMapping key, Row row) {
        found.add(new Entry(building, building + ":" + label, label, tip, place, value, on, act, key, row));
    }

    /** The setting, with its star in front. */
    final Row starred(String id, Row row) {
        return (x, y, w) -> {
            List<String> list = Settings.get().menu.favorites;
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

    private Runnable done(Runnable action) {
        return () -> {
            confirming = null;
            action.run();
            rebuildWidgets();
        };
    }

    final void button(String label, String value, String tip, Runnable action) {
        button(label, value, tip, null, action);
    }

    private void button(String label, String value, String tip, KeyMapping key, Runnable action) {
        Runnable act = done(action);
        add(label, tip, value, null, act, key, (x, y, w) -> {
            Ui.Btn button = new Ui.Btn(x, y, w, label, value, act).tip(tip);
            addRenderableWidget(value.isEmpty() ? button : button.flat());
        });
    }

    /** Yes/no setting, with a small switch. */
    final void toggle(String label, boolean on, String tip, Runnable action) {
        Runnable act = done(action);
        add(label, tip, "", on, act, null, (x, y, w) -> addRenderableWidget(new Ui.Toggle(x, y, w, label, on, act).tip(tip)));
    }

    /** Reset in two clicks, to avoid accidents. */
    final void reset(String label, String tip, Runnable action) {
        boolean asked = label.equals(confirming);
        Runnable act = () -> {
            if (asked) action.run();
            confirming = asked ? null : label;
            rebuildWidgets();
        };
        // Without its description: it mentions every setting, and would come up in each search.
        add(label, "", "", null, act, null, (x, y, w) -> addRenderableWidget(
                new Ui.Btn(x, y, w, asked ? L.t("Click again to confirm") : label, "", act).tip(tip)));
    }

    final void slider(String label, double value, double min, double max, String tip, DoubleConsumer set,
                        DoubleFunction<String> text) {
        add(label, tip, text.apply(value), null, null, null,
                (x, y, w) -> addRenderableWidget(new Ui.Slider(x, y, w, label, value, min, max, set, text).tip(tip)));
    }

    /** Text to keep private: stars as long as the player is not writing it. */
    final void secret(String label, String value, String tip, int max, Predicate<String> allowed, Consumer<String> set) {
        add(label, tip, "", null, null, null, (x, y, w) -> {
            int part = w / 2;
            EditBox box = Market.input(x + w - part, y, part, label, L.t("None"), max);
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
        toggle(name, !s.hud.isHidden(id),
                L.t("Show or hide: %s").formatted(name),
                () -> s.hud.setHidden(id, !s.hud.isHidden(id)));
    }

    final void keyRow(String label, String tip, KeyMapping key) {
        button(label, binding == key ? L.t("Press a key...")
                : key.getTranslatedKeyMessage().getString(), tip, key, () -> binding = key);
    }

    final void paragraph(String text, int color) {
        for (FormattedCharSequence part : font.split(Ui.text(text), rowW - 4)) words.add(new Words(part, color));
        words.add(new Words(FormattedCharSequence.EMPTY, color));
    }
}
