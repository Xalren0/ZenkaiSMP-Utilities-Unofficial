package fr.zenkaismputilities.hud;

import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.core.Reflect;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.market.Market;
import fr.zenkaismputilities.ui.Ui;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.locale.Language;

/**
 * Experience bar replaced by the current form and its mastery. DragonMineZ sends these values to the player twice per second: everything
 * is read there. Without an active form, the game bar stays.
 */
public final class MasteryBar {
    private MasteryBar() {}

    private static final String DMZ = "com.dragonminez.common.";
    private static final int EVERY = 5;

    /** An active form: the transformation, or the one added to it (Kaioken...). */
    public record Form(String name, double mastery, double cap, String label) {
        /** The text is prepared here: the bar is drawn on every frame, the mastery only changes from time to time. */
        public Form(String name, double mastery, double cap) {
            this(name, mastery, cap, name + "  " + (part(mastery, cap) >= 1 ? "MAX"
                    : String.format(Locale.ROOT, "%.2f / %.0f", mastery, cap)));
        }

        static double part(double mastery, double cap) {
            return cap <= 0 ? 0 : Math.max(0, Math.min(1, mastery / cap));
        }
    }

    private static boolean searched, broken;
    private static Method character, race, group, form, data, masteries, stackGroup, stack, stackData, stackMasteries, mastery, max,
            limit, fullLimit;
    private static List<Form> forms = List.of();
    private static int ticks;

    private static void search() {
        searched = true;
        try {
            Class<?> stats = Class.forName(DMZ + "stats.StatsData");
            character = stats.getMethod("getCharacter");
            Class<?> mine = character.getReturnType();
            race = mine.getMethod("getRaceName");
            group = mine.getMethod("getActiveFormGroup");
            form = mine.getMethod("getActiveForm");
            data = mine.getMethod("getActiveFormData");
            masteries = mine.getMethod("getFormMasteries");
            stackGroup = mine.getMethod("getActiveStackFormGroup");
            stack = mine.getMethod("getActiveStackForm");
            stackData = mine.getMethod("getActiveStackFormData");
            stackMasteries = mine.getMethod("getStackFormMasteries");
            mastery = masteries.getReturnType().getMethod("getMastery", String.class, String.class);
            max = data.getReturnType().getMethod("getMaxMastery");
            try {
                // The server raises the limit (mastery break, boss, rebirth): its rule goes before DragonMineZ's.
                Class<?> cap = Class.forName("com.nonopichy.yggdrasilremake.common.zenkai.masterybreak.MasteryCap");
                limit = cap.getMethod("tetoForaDaCamara", stats, String.class, double.class);
                fullLimit = cap.getMethod("tetoAcumulo", stats, String.class, double.class);
            } catch (ReflectiveOperationException | LinkageError e) {
                limit = fullLimit = null;
            }
        } catch (ReflectiveOperationException | LinkageError e) {
            broken = true;
            ZenkaiSMPUtilities.LOGGER.info("DragonMineZ forms not found, the experience bar stays", e);
        }
    }

    public static void tick(Minecraft mc) {
        if (ticks++ % EVERY != 0) return;
        if (!Settings.get().hud.masteryBar || mc.player == null) {
            forms = List.of();
            return;
        }
        if (!searched) search();
        if (broken) return;
        try {
            forms = read(mc.player);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            broken = true;
            forms = List.of();
            ZenkaiSMPUtilities.LOGGER.warn("DragonMineZ forms unreadable, the experience bar is back", e);
        }
    }

    /** Forms worn by the player, even when the bar is off. Empty when DragonMineZ cannot be read. */
    public static List<Form> current(LocalPlayer player) {
        if (Settings.get().hud.masteryBar) return forms;
        if (!searched) search();
        if (broken) return List.of();
        try {
            return read(player);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            broken = true;
            ZenkaiSMPUtilities.LOGGER.warn("DragonMineZ forms unreadable, no mastery in the dashboard", e);
            return List.of();
        }
    }

    private static List<Form> read(LocalPlayer player) throws ReflectiveOperationException {
        Object stats = Reflect.stats(player);
        if (stats == null) return List.of();
        Object mine = character.invoke(stats);
        List<Form> list = new ArrayList<>(2);
        String g = (String) group.invoke(mine), f = (String) form.invoke(mine);
        add(list, stats, g, f, data.invoke(mine), masteries.invoke(mine), "race.dragonminez." + race.invoke(mine) + ".form." + g + "." + f);
        int before = list.size();
        g = (String) stackGroup.invoke(mine);
        f = (String) stack.invoke(mine);
        add(list, stats, g, f, stackData.invoke(mine), stackMasteries.invoke(mine), "race.dragonminez.stack.form." + g + "." + f);
        // "x2" alone says nothing: the name of the group (Kaioken) goes in front, as on the DragonMineZ page.
        String family = Language.getInstance().getOrDefault("race.dragonminez.stack.group." + g, "");
        if (list.size() > before && !family.isEmpty()) list.add(named(list.remove(before), family));
        return list;
    }

    private static Form named(Form form, String family) {
        return form.name.contains(family) ? form : new Form(family + " " + form.name, form.mastery, form.cap);
    }

    private static void add(List<Form> list, Object stats, String g, String f, Object info, Object from,
            String key) throws ReflectiveOperationException {
        if (g == null || f == null || g.isEmpty() || f.isEmpty() || f.equals("base") || info == null) return;
        double has = (double) mastery.invoke(from, g, f), cap = ((Number) max.invoke(info)).doubleValue();
        if (limit != null) {
            double base = cap;
            cap = (double) limit.invoke(null, stats, g, base);
            // Beyond: earned in the time chamber, whose limit is higher.
            if (has > cap) cap = (double) fullLimit.invoke(null, stats, g, base);
        }
        list.add(new Form(Language.getInstance().getOrDefault(key, f.replace('_', ' ')), has, cap));
    }

    /** Draws in place of the game bar; false when there is no form. Called by GuiMixin. */
    public static boolean draw(GuiGraphics g, int x) {
        if (forms.isEmpty() || !Settings.get().hud.masteryBar) return false;
        bars(g, x, g.guiHeight() - 31, forms);
        return true;
    }

    /** One bar 182 wide, or two halves when two forms are active. */
    public static void bars(GuiGraphics g, int x, int y, List<Form> list) {
        int w = (182 - (list.size() - 1) * 4) / list.size();
        for (int i = 0; i < list.size(); i++) bar(g, x + i * (w + 4), y, w, list.get(i));
    }

    private static void bar(GuiGraphics g, int x, int y, int w, Form form) {
        double part = Form.part(form.mastery, form.cap);
        g.fill(x, y, x + w, y + 8, 0xFF12110F);
        g.fill(x + 1, y + 1, x + w - 1, y + 7, 0xFF322D25);
        int end = x + 1 + (int) Math.round((w - 2) * part);
        g.fill(x + 1, y + 1, end, y + 7, Market.GOLD);
        g.fill(x + 1, y + 1, end, y + 2, Market.GOLD_LIGHT);
        float scale = Math.min(0.75f, (w - 4) / (float) Math.max(1, Ui.width(form.label)));
        g.pose().pushPose();
        g.pose().translate(x + w / 2f, y + 4, 0);
        g.pose().scale(scale, scale, 1f);
        Ui.center(g, form.label, 0, -4, 1000, Ui.TEXT);
        g.pose().popPose();
    }
}
