package fr.zenkaismputilities.menu;

import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.core.KeyBind;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.ui.Ui;
import fr.zenkaismputilities.wheel.WheelSkin;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraftforge.fml.ModList;

/**
 * The functions to be discovered. A single line here is enough for a new feature to appear: in the news screen (depending on its
 * version), in the tutorial (when it has tips) and in the first setup (when it has a choice).
 */
public final class Features {
    private Features() {}

    /** Animated drawing of a slide, in a 296 x 110 area. */
    interface Picture {
        void draw(GuiGraphics g, int x, int y, double t, double since);
    }

    /** A tip: the gesture to make (in yellow), then what it does. */
    record Tip(String action, String text) {}

    /** Value set with a slider, from min to max, rounded to step. */
    record Range(String label, int min, int max, int step, String unit, IntSupplier get, IntConsumer set) {
        int round(double value) {
            return (int) Math.round(value / step) * step;
        }
    }

    /** Several answers: a click goes to the next one. */
    record Cycle(Supplier<String> name, Runnable next) {}

    /**
     * Yes/no choice; on and off describe the effect of each answer in a few words. Without a drawing, the switch is in the news but not
     * in the first setup. key: the choice is a key. screen: the choice has its own screen. range: it is a value. cycle: several answers.
     * Otherwise, a switch.
     */
    record Choice(BooleanSupplier get, Consumer<Boolean> set, String on, String off, Picture picture,
                  KeyMapping key, UnaryOperator<Screen> screen, Range range, Cycle cycle) {
        Choice(Range range) {
            this(() -> false, v -> { }, null, null, null, null, null, range, null);
        }

        Choice(Cycle cycle) {
            this(() -> false, v -> { }, null, null, null, null, null, null, cycle);
        }

        Choice(BooleanSupplier get, Consumer<Boolean> set, String on, String off, Picture picture,
               KeyMapping key, UnaryOperator<Screen> screen) {
            this(get, set, on, off, picture, key, screen, null, null);
        }

        Choice(BooleanSupplier get, Consumer<Boolean> set, String on, String off, Picture picture) {
            this(get, set, on, off, picture, null, null);
        }

        Choice(BooleanSupplier get, Consumer<Boolean> set) {
            this(get, set, null, null, null);
        }
    }

    /**
     * @param since  official version in which the feature arrives; "0": there since forever, absent from the history
     * @param page   tutorial page: features with the same page are grouped there
     * @param choice null when there is nothing to choose at first launch
     */
    public record Feature(String since, String icon, String title, String text, String page, Choice choice, Tip... tips) {}

    /** Button of a choice that is not a plain yes/no, or null. */
    static AbstractWidget button(Choice choice, int x, int y, int w, Screen from, Runnable refresh) {
        if (choice.range() != null) {
            Range range = choice.range();
            return new Ui.Slider(x, y, w, range.label(), range.get().getAsInt(), range.min(), range.max(),
                    v -> range.set().accept(range.round(v)), v -> range.round(v) + range.unit());
        }
        if (choice.cycle() != null) {
            return new Ui.Btn(x, y, w, choice.cycle().name().get(), "", () -> {
                choice.cycle().next().run();
                refresh.run();
            });
        }
        if (choice.key() != null) return KeyBind.button(x, y, w, choice.key(), refresh);
        if (choice.screen() == null) return null;
        return new Ui.Btn(x, y, w, L.t("Choose"), "",
                () -> Minecraft.getInstance().setScreen(choice.screen().apply(from)));
    }

    /** Created again on each call, as the language may change: to be kept while a screen is displayed. */
    static List<Feature> all() {
        return FeatureList.all();
    }

    /** Wheel style, also in the first setup. */
    static Cycle wheelStyle() {
        Settings s = Settings.get();
        return new Cycle(() -> WheelSkin.name(s.wheel.wheelStyle), () -> s.wheel.wheelStyle = (s.wheel.wheelStyle + 1) % WheelSkin.COUNT);
    }

    /** Features with a drawn choice, for the first setup. */
    public static List<Feature> choices() {
        List<Feature> list = all();
        list.removeIf(f -> f.choice() == null || f.choice().picture() == null);
        return list;
    }

    /** Tutorial tips, grouped by page. */
    static Map<String, List<Feature>> pages() {
        Map<String, List<Feature>> pages = new LinkedHashMap<>();
        for (Feature f : all()) {
            if (f.page() != null && f.tips().length > 0) pages.computeIfAbsent(f.page(), k -> new ArrayList<>()).add(f);
        }
        return pages;
    }

    /** News that arrived after version "seen", up to and including "upTo". */
    public static List<Feature> news(String seen, String upTo) {
        List<Feature> list = all();
        list.removeIf(f -> !NewsLogic.isNew(f.since(), seen, upTo));
        return list;
    }

    /** Most recent version of the list, even when it is not out yet. */
    static String newest() {
        String newest = NewsLogic.FIRST;
        for (Feature f : all()) if (NewsLogic.compare(f.since(), newest) > 0) newest = f.since();
        return newest;
    }

    /** All the news up to and including "upTo", from the most recent version to the oldest. */
    static List<Feature> history(String upTo) {
        List<Feature> list = news("0", upTo);
        list.sort((a, b) -> NewsLogic.compare(b.since(), a.since()));
        return list;
    }

    /** Like current(), except for 2.3.7: some players already saw the news of its test build, under the same number. */
    public static String edition() {
        return current().equals("2.3.7") ? "2.3.7 final" : current();
    }

    public static void markSeen() {
        Settings.get().menu.seenVersion = current();
        Settings.get().menu.seenNews = edition();
    }

    private static String current;

    /** Installed version of the mod. */
    public static String current() {
        if (current == null) {
            String found = ModList.get().getModContainerById(ZenkaiSMPUtilities.ID)
                    .map(mod -> mod.getModInfo().getVersion().toString()).orElse("");
            current = NewsLogic.valid(found) ? found : NewsLogic.FIRST;
        }
        return current;
    }
}
