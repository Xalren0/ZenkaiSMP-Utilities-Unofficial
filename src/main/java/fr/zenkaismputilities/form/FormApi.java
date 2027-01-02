package fr.zenkaismputilities.form;

import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.chat.ChatLogic;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Reflect;
import fr.zenkaismputilities.form.FormLogic.Form;
import fr.zenkaismputilities.form.FormLogic.Group;
import fr.zenkaismputilities.form.FormLogic.State;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

/**
 * Forms of DragonMineZ, read and requested by their names: the only class of the presets to look at when they change. Reading never
 * throws: it gives nothing, and says why once.
 */
public final class FormApi {
    private FormApi() {}

    private static final String DMZ = "com.dragonminez.", C2S = DMZ + "common.network.C2S.";

    /** A row of the form lists. */
    record Choice(Form form, String label, boolean ready, String group) {}

    private static boolean warned;

    private static void failed(Throwable why) {
        if (!warned) ZenkaiSMPUtilities.LOGGER.warn("DragonMineZ forms unreadable", why);
        warned = true;
    }

    static Object data() {
        LocalPlayer me = Minecraft.getInstance().player;
        if (me == null) return null;
        try {
            Object data = Reflect.stats(me);
            return data != null && (boolean) Reflect.call(Reflect.call(data, "getStatus"), "isHasCreatedCharacter") ? data : null;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            failed(e);
            return null;
        }
    }

    private static Form form(Object sheet, String group, String name) throws ReflectiveOperationException {
        String g = (String) Reflect.call(sheet, group), n = (String) Reflect.call(sheet, name);
        // The base form of androids counts as none: leaving it would reset the Ki to zero.
        return g == null || g.isEmpty() || n == null || n.isEmpty() || n.equalsIgnoreCase("base") || n.equalsIgnoreCase("androidbase")
                ? Form.NONE : new Form(g, n);
    }

    static State state() {
        Object data = data();
        if (data == null) return null;
        try {
            Object sheet = Reflect.call(data, "getCharacter"), resources = Reflect.call(data, "getResources");
            return new State((int) Reflect.call(resources, "getPowerRelease"), (int) Reflect.call(resources, "getReleaseLimit"),
                    (int) Reflect.call(data, "getMaxPowerRelease"), form(sheet, "getActiveFormGroup", "getActiveForm"),
                    form(sheet, "getActiveStackFormGroup", "getActiveStackForm"));
        } catch (ReflectiveOperationException | RuntimeException e) {
            failed(e);
            return null;
        }
    }

    private static Class<?> config() throws ClassNotFoundException {
        return Class.forName(DMZ + "common.config.ConfigManager");
    }

    private static String race(Object data) throws ReflectiveOperationException {
        return (String) Reflect.call(Reflect.call(data, "getCharacter"), "getRaceName");
    }

    private static List<String> named(Iterable<?> forms) throws ReflectiveOperationException {
        List<String> names = new ArrayList<>();
        for (Object form : forms) if (form != null) names.add((String) Reflect.call(form, "getName"));
        return names;
    }

    static Group group(Object data, String group, boolean stack) {
        if (group.isEmpty()) return Group.EMPTY;
        try {
            String race = race(data);
            Object found = stack ? Reflect.method(config(), "getStackFormGroup", String.class).invoke(null, group)
                    : Reflect.method(config(), "getFormGroup", String.class, String.class).invoke(null, race, group);
            if (found == null) return Group.EMPTY;
            Class<?> helper = Class.forName(DMZ + "common.util.TransformationsHelper");
            Object unlocked = stack ? Reflect.method(helper, "getUnlockedStackForms", data.getClass(), String.class).invoke(null,
                    data, group)
                    : Reflect.method(helper, "getUnlockedForms", data.getClass(), String.class, String.class).invoke(null, data,
                    race, group);
            Object direct = stack ? Reflect.method(helper, "getSelectableStackFormNames", data.getClass(), String.class).invoke(null,
                    data, group)
                    : Reflect.method(helper, "getSelectableFormNames", data.getClass(), String.class, String.class).invoke(null, data,
                    race, group);
            Set<String> names = new HashSet<>();
            for (Object name : (List<?>) direct) names.add((String) name);
            return new Group(named(((Map<?, ?>) Reflect.call(found, "getForms")).values()),
                    new HashSet<>(named((List<?>) unlocked)), names);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            failed(e);
            return Group.EMPTY;
        }
    }

    /** All the forms of the race, or all the Kaioken and equivalents. */
    static List<Choice> choices(boolean stack) {
        List<Choice> list = new ArrayList<>();
        Object data = data();
        if (data == null) return list;
        try {
            Map<?, ?> groups = (Map<?, ?>) (stack ? Reflect.method(config(), "getAllStackForms").invoke(null)
                    : Reflect.method(config(), "getAllFormsForRace", String.class).invoke(null, race(data)));
            if (groups == null) return list;
            for (Object key : groups.keySet()) {
                Group group = group(data, (String) key, stack);
                String title = translated(stack ? "race.dragonminez.stack.group." + key : "race.dragonminez." + race(data) + ".group." + key,
                        (String) key);
                for (String name : group.order()) {
                    Form form = new Form((String) key, name);
                    if (!name.equalsIgnoreCase("androidbase"))
                        list.add(new Choice(form, label(form, stack), group.unlocked().contains(name), title));
                }
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            failed(e);
        }
        return list;
    }

    static String label(Form form, boolean stack) {
        if (form.none()) return stack ? L.t("None") : L.t("Base form");
        if (stack) {
            String group = translated("race.dragonminez.stack.group." + form.group(), form.group());
            String name = translated("race.dragonminez.stack.form." + form.group() + "." + form.name(), form.name());
            return group.equalsIgnoreCase(name) ? name : group + " " + name;
        }
        Object data = data();
        try {
            return data == null ? form.name()
                    : translated("race.dragonminez." + race(data) + ".form." + form.group() + "." + form.name(), form.name());
        } catch (ReflectiveOperationException e) {
            return form.name();
        }
    }

    private static String translated(String key, String other) {
        String text = Component.translatable(key).getString();
        return text.equals(key) ? other : ChatLogic.plain(text);
    }

    /** The character in this form, as in the server wheel; on screen only. */
    static void preview(GuiGraphics g, int x, int y, int scale, int mouseX, int mouseY, Form form, Form stack) {
        if (noPreview) return;
        try {
            Class<?> type = Class.forName(DMZ + "client.gui.radial.FormPreview");
            boolean pile = form == null || form.none();
            Form shown = pile ? stack : form;
            Object look = shown == null || shown.none() ? null : type.getConstructor(String.class, String.class, boolean.class)
                    .newInstance(shown.group(), shown.name(), pile);
            Reflect.method(Class.forName(DMZ + "client.gui.radial.ModelFormPreview"), "render", GuiGraphics.class,
                    int.class, int.class, int.class, float.class, float.class, type).invoke(null, g, x, y, scale, (float) mouseX,
                    (float) mouseY, look);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            noPreview = true;
            ZenkaiSMPUtilities.LOGGER.warn("DragonMineZ form preview unavailable", e);
        }
    }

    private static boolean noPreview;

    private static double number(String method) {
        try {
            Object data = data();
            return data == null ? 0 : ((Number) Reflect.call(data, method)).doubleValue();
        } catch (ReflectiveOperationException | RuntimeException e) {
            failed(e);
            return 0;
        }
    }

    /** Energy drain of the current form. */
    static double drain() {
        return number("getAdjustedEnergyDrain");
    }

    public static double maxEnergy() {
        return number("getMaxEnergy");
    }

    public static double energy() {
        try {
            Object data = data();
            return data == null ? 0 : ((Number) Reflect.call(Reflect.call(data, "getResources"), "getCurrentEnergy")).doubleValue();
        } catch (ReflectiveOperationException | RuntimeException e) {
            failed(e);
            return 0;
        }
    }

    /** Mastery of a form, and the one DragonMineZ requires for the instant one; null when unreadable. */
    static double[] mastery(Form form, boolean stack) {
        Object data = data();
        if (data == null || form.none()) return null;
        try {
            Object group = stack ? Reflect.method(config(), "getStackFormGroup", String.class).invoke(null, form.group())
                    : Reflect.method(config(), "getFormGroup", String.class, String.class).invoke(null, race(data), form.group());
            Object found = group == null ? null : Reflect.method(group.getClass(), "getForm", String.class).invoke(group, form.name());
            if (found == null) return null;
            Object masteries = Reflect.call(Reflect.call(data, "getCharacter"), stack ? "getStackFormMasteries" : "getFormMasteries");
            return new double[]{(double) Reflect.method(masteries.getClass(), "getMastery", String.class, String.class)
                    .invoke(masteries, form.group(), form.name()),
                    ((Number) Reflect.call(found, "getInstantTransformOnMastery")).doubleValue()};
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            failed(e);
            return null;
        }
    }

    // ------------------------------------------------------------------ requests

    static void select(Form form, boolean stack) throws ReflectiveOperationException {
        packet(Class.forName(C2S + "SelectFormC2S").getConstructor(String.class, String.class, boolean.class)
                .newInstance(form.group(), form.name(), stack));
    }

    public static void action(String name) throws ReflectiveOperationException {
        Class<?> type = Class.forName(C2S + "ExecuteActionC2S$ActionType");
        packet(Class.forName(C2S + "ExecuteActionC2S").getConstructor(type).newInstance(type.getField(name).get(null)));
    }

    static void limit(int percent) throws ReflectiveOperationException {
        packet(Class.forName(C2S + "SetReleaseLimitC2S").getConstructor(int.class).newInstance(percent));
    }

    /** Key of DragonMineZ, by the name of its field in KeyBinds. */
    static KeyMapping key(String field) throws ReflectiveOperationException {
        return (KeyMapping) Reflect.field(Class.forName(DMZ + "client.util.KeyBinds"), field).get(null);
    }

    private static void packet(Object message) throws ReflectiveOperationException {
        Reflect.method(Class.forName(DMZ + "common.network.NetworkHandler"), "sendToServer", Object.class).invoke(null, message);
    }
}
