package fr.zenkaismputilities.form;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.mojang.blaze3d.platform.InputConstants;
import fr.zenkaismputilities.ClientEvents;
import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.chat.ChatLogic;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Reflect;
import fr.zenkaismputilities.form.FormLogic.Do;
import fr.zenkaismputilities.form.FormLogic.Form;
import fr.zenkaismputilities.form.FormLogic.Group;
import fr.zenkaismputilities.form.FormLogic.State;
import fr.zenkaismputilities.form.FormLogic.Step;
import fr.zenkaismputilities.form.FormLogic.Want;
import fr.zenkaismputilities.render.Warm;
import fr.zenkaismputilities.ui.Ui;
import fr.zenkaismputilities.wardrobe.PresetLogic;
import fr.zenkaismputilities.wardrobe.Wardrobe;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.lwjgl.glfw.GLFW;

/**
 * Transformation presets (Ki, form, Kaioken, skin preset). Only sends what the DragonMineZ keys and menu do, one action at a time,
 * waiting for the answer of the server, which keeps its own conditions.
 */
public final class Forms {
    private Forms() {}

    private static final String DMZ = "com.dragonminez.", C2S = DMZ + "common.network.C2S.";
    public static final class Power {
        public String name = "", icon = "minecraft:nether_star", skins = "";
        /** Key that starts it, under its game name ("key.keyboard.g"), or empty. */
        String key = "";
        int ki = FormLogic.MAX;
        /** "group:form", empty for none, null to leave it alone. */
        String form, stack;
        /** Body shown over the form (FormLook), null to leave it alone. */
        String look;
    }

    private static final class Saved {
        Map<String, List<Power>> players = new HashMap<>();
    }

    /** A row of the form lists. */
    record Choice(Form form, String label, boolean ready, String group) {}

    // ------------------------------------------------------------------ list and file

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Saved saved;

    /** Folder shared by all installations of the game. */
    public static Path folder() {
        return Paths.get(System.getProperty("user.home"), "ZenkaiSMPUtilities");
    }

    private static Path file() {
        return folder().resolve("forms.json");
    }

    private static Saved saved() {
        if (saved != null) return saved;
        Saved read = null;
        try {
            if (Files.exists(file())) {
                read = GSON.fromJson(Files.readString(file()), Saved.class);
                if (read == null || read.players == null) throw new IllegalStateException("empty file");
            }
        } catch (Exception e) {
            ZenkaiSMPUtilities.LOGGER.warn("Form presets unreadable", e);
            read = null;
            try {
                // Kept aside: the next save would overwrite presets that may be repairable.
                Files.move(file(), file().resolveSibling("forms.bad.json"), StandardCopyOption.REPLACE_EXISTING);
            } catch (Exception ignored) {
                // Nothing more to do.
            }
        }
        saved = read == null ? new Saved() : read;
        for (List<Power> list : saved.players.values()) {
            if (list == null) continue;
            list.removeIf(p -> p == null || PresetLogic.clean(p.name).isEmpty());
            for (Power p : list) {
                p.name = PresetLogic.clean(p.name);
                if (p.icon == null) p.icon = "minecraft:nether_star";
                if (p.skins == null) p.skins = "";
                if (p.key == null) p.key = "";
                if (p.look != null && p.look.length() > PresetLogic.MAX_ID) p.look = null;
                p.ki = Math.max(FormLogic.MAX, Math.min(p.ki, 1000));
            }
        }
        saved.players.values().removeIf(java.util.Objects::isNull);
        return saved;
    }

    static void save() {
        try {
            Files.createDirectories(file().getParent());
            Path next = file().resolveSibling("forms.tmp");
            Files.writeString(next, GSON.toJson(saved()));
            Files.move(next, file(), StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception e) {
            ZenkaiSMPUtilities.LOGGER.warn("Form presets not saved", e);
        }
    }

    public static List<Power> all() {
        LocalPlayer me = Minecraft.getInstance().player;
        return me == null ? new ArrayList<>() : saved().players.computeIfAbsent(me.getUUID().toString(), id -> new ArrayList<>());
    }

    public static List<String> names() {
        return all().stream().map(p -> p.name).toList();
    }

    static String command(String name) {
        return "/" + ClientEvents.FORM + " " + name;
    }

    /** New preset: the current form and Kaioken. Null when the list is full or unreadable. */
    static Power create() {
        LocalPlayer me = Minecraft.getInstance().player;
        if (me == null || data() == null || all().size() >= PresetLogic.MAX) return null;
        Power made = new Power();
        made.name = PresetLogic.free(names(), L.t("Form"));
        copyNow(made);
        all().add(made);
        save();
        return made;
    }

    static void copyNow(Power power) {
        State now = state();
        if (now == null) return;
        power.form = now.form().id();
        power.stack = now.stack().id();
    }

    // ------------------------------------------------------------------ reading DragonMineZ

    private static boolean warned;

    private static void failed(Throwable why) {
        if (!warned) ZenkaiSMPUtilities.LOGGER.warn("DragonMineZ forms unreadable", why);
        warned = true;
    }

    private static Object data() {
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

    private static Group group(Object data, String group, boolean stack) {
        if (group.isEmpty()) return Group.EMPTY;
        try {
            String race = race(data);
            Object found = stack ? Reflect.method(config(), "getStackFormGroup", String.class).invoke(null, group)
                    : Reflect.method(config(), "getFormGroup", String.class, String.class).invoke(null, race, group);
            if (found == null) return Group.EMPTY;
            Class<?> helper = Class.forName(DMZ + "common.util.TransformationsHelper");
            Object unlocked = stack ? Reflect.method(helper, "getUnlockedStackForms", data.getClass(), String.class).invoke(null, data, group)
                    : Reflect.method(helper, "getUnlockedForms", data.getClass(), String.class, String.class).invoke(null, data, race, group);
            Object direct = stack ? Reflect.method(helper, "getSelectableStackFormNames", data.getClass(), String.class).invoke(null, data, group)
                    : Reflect.method(helper, "getSelectableFormNames", data.getClass(), String.class, String.class).invoke(null, data, race, group);
            Set<String> names = new HashSet<>();
            for (Object name : (List<?>) direct) names.add((String) name);
            return new Group(named(((Map<?, ?>) Reflect.call(found, "getForms")).values()), new HashSet<>(named((List<?>) unlocked)), names);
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
                    if (!name.equalsIgnoreCase("androidbase")) list.add(new Choice(form, label(form, stack), group.unlocked().contains(name), title));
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
    static void preview(net.minecraft.client.gui.GuiGraphics g, int x, int y, int scale, int mouseX, int mouseY, Form form, Form stack) {
        if (noPreview) return;
        try {
            Class<?> type = Class.forName(DMZ + "client.gui.radial.FormPreview");
            boolean pile = form == null || form.none();
            Form shown = pile ? stack : form;
            Object look = shown == null || shown.none() ? null : type.getConstructor(String.class, String.class, boolean.class)
                    .newInstance(shown.group(), shown.name(), pile);
            Reflect.method(Class.forName(DMZ + "client.gui.radial.ModelFormPreview"), "render", net.minecraft.client.gui.GuiGraphics.class,
                    int.class, int.class,
                    int.class, float.class, float.class, type).invoke(null, g, x, y, scale, (float) mouseX, (float) mouseY, look);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            noPreview = true;
            ZenkaiSMPUtilities.LOGGER.warn("DragonMineZ form preview unavailable", e);
        }
    }

    private static boolean noPreview;

    // ------------------------------------------------------------------ run

    /** Longest time with a held key and still Ki before giving up, in milliseconds. */
    private static final long HOLD = 14000, STALL = 2500;
    /** The server may ignore two actions too close together: once one had to be sent again, the next ones are spaced further. */
    private static long pace = 60;
    private static final int MAX_STEPS = 24, TRIES = 3;

    private static Power running;
    private static Want want;
    private static final Set<Do> SKIPPED = EnumSet.noneOf(Do.class);
    private static final List<String> PROBLEMS = new ArrayList<>();
    private static Step asked;
    private static State before;
    /** Start of the step, last request, last movement of the Ki. */
    private static long askedAt, sentAt, movedAt;
    private static int steps, tries, lastRelease;
    /** DragonMineZ key held to charge, and its name. */
    private static KeyMapping held;
    private static String heldName = "";
    /** Reason shown by the server above the hotbar. */
    private static String reason = "";
    /** Last preset started, for the "next preset" key. */
    private static String last = "";
    /** Progress written to the log: on the server, it is the only way to know which step was slow. */
    private static final StringBuilder TRACE = new StringBuilder();
    private static long startedAt;

    /** True when the form and Kaioken of this preset are the current ones. */
    static boolean active(Power power, State now) {
        if (now == null || power.form == null && power.stack == null) return false;
        return (power.form == null || Form.of(power.form).same(now.form())) && (power.stack == null || Form.of(power.stack).same(now.stack()));
    }

    public static void launch(String name) {
        int at = PresetLogic.find(names(), name);
        if (at < 0) say(L.t("No form preset named %s").formatted(PresetLogic.clean(name)), false);
        else launch(all().get(at));
    }

    /** The preset after the current one, then the first one again. */
    public static void cycle() {
        List<Power> all = all();
        if (all.isEmpty()) {
            say(L.t("No form preset yet: menu > Combat > Form presets."), true);
            return;
        }
        String from = last;
        if (running == null) {
            State now = state();
            Power known = PresetLogic.find(names(), last) < 0 ? null : all.get(PresetLogic.find(names(), last));
            // Form changed by hand since: start again from the preset that matches it.
            if (known == null || !active(known, now)) for (Power p : all) if (active(p, now)) from = p.name;
        }
        launch(all.get(PresetLogic.after(names(), from)));
    }

    /** Leaves the form and the Kaioken, without touching the Ki. */
    public static void base() {
        Power base = new Power();
        base.name = L.t("Base form");
        base.ki = FormLogic.KEEP;
        base.form = base.stack = "";
        launch(base);
    }

    public static void launch(Power power) {
        // Started again while running: this is how to stop it.
        if (running == power) {
            // A key pressed twice in a row by mistake stops nothing.
            if (System.currentTimeMillis() - startedAt < 400) return;
            stop();
            say(L.t("%s: stopped").formatted(power.name), true);
            return;
        }
        // Another preset on its way is replaced right away.
        stop();
        Object data = data();
        State now = state();
        if (data == null || now == null) {
            say(L.t("The forms of DragonMineZ cannot be read right now."), false);
            return;
        }
        Form form = power.form == null ? null : Form.of(power.form), stack = power.stack == null ? null : Form.of(power.stack);
        want = new Want(power.ki, form, stack, form == null ? Group.EMPTY : group(data, form.group(), false),
                stack == null ? Group.EMPTY : group(data, stack.group(), true));
        running = power;
        last = power.name;
        Warm.watch();
        startedAt = System.currentTimeMillis();
        TRACE.append(now).append(" energy ").append(Math.round(energy())).append('/').append(Math.round(maxEnergy()));
        if (power.look != null) FormLook.choose(power.look);
        if (power.skins.isEmpty()) return;
        if (PresetLogic.find(Wardrobe.names(), power.skins) < 0) PROBLEMS.add(L.t("skins preset %s not found").formatted(power.skins));
        else Wardrobe.apply(power.skins);
    }

    private static void stop() {
        release();
        running = null;
        want = null;
        asked = null;
        before = null;
        steps = 0;
        reason = "";
        SKIPPED.clear();
        PROBLEMS.clear();
        TRACE.setLength(0);
    }

    private static void release() {
        if (held != null) held.setDown(false);
        held = null;
        heldName = "";
    }

    private static double number(String method) {
        try {
            Object data = data();
            return data == null ? 0 : ((Number) Reflect.call(data, method)).doubleValue();
        } catch (ReflectiveOperationException | RuntimeException e) {
            failed(e);
            return 0;
        }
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

    /** True when the energy is not enough for an instant transformation from the current form. */
    private static boolean poor() {
        return !Minecraft.getInstance().player.isCreative() && energy() < (int) (number("getAdjustedEnergyDrain") * 4);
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

    /** False: the transformation must be charged. When in doubt, the instant one is tried. */
    private static boolean instant(Step step, State now) {
        if (step.select() == null || step.what() != Do.FORM && step.what() != Do.STACK || Minecraft.getInstance().player.isCreative()) return true;
        boolean stack = step.what() == Do.STACK;
        double[] mastery = mastery(FormLogic.gives(step, now, stack ? want.stacks() : want.forms()), stack);
        return mastery == null || mastery[0] >= mastery[1];
    }

    private static Step next(State now) {
        return FormLogic.next(want, now, SKIPPED, poor());
    }

    /** Delay before sending an unanswered action again: at least one round trip, otherwise it would count twice. */
    public static long answer(Minecraft mc) {
        PlayerInfo info = mc.getConnection() == null ? null : mc.getConnection().getPlayerInfo(mc.player.getUUID());
        return Math.max(300, Math.min(900, 250 + 2L * (info == null ? 100 : info.getLatency())));
    }

    private static void run(Minecraft mc) {
        State now = state();
        long time = System.currentTimeMillis();
        if (now == null || !mc.player.isAlive()) {
            // Death or lobby change: nothing is sent blindly.
            stop();
            return;
        }
        try {
            if (asked != null) {
                boolean waiting = asked.what() == Do.RELEASE ? raising(mc, now, time) : waiting(mc, now, time);
                if (waiting) return;
                TRACE.append(" | ").append(asked.what()).append(asked.select() == null ? "" : " " + asked.select().id()).append(' ')
                        .append(time - askedAt).append(" ms x").append(tries).append(heldName.isEmpty() ? "" : " " + heldName);
                release();
                asked = null;
            }
            Step step = next(now);
            if (step == null) {
                finish(now);
                return;
            }
            if (++steps > MAX_STEPS) {
                skip(step.what(), refusal(step.what()));
                finish(now);
                return;
            }
            if (step.select() == null && (step.what() == Do.FORM || step.what() == Do.STACK)) {
                boolean stack = step.what() == Do.STACK;
                skip(step.what(), L.t("%s: not unlocked").formatted(label(stack ? want.stack() : want.form(), stack)));
                return;
            }
            asked = step;
            before = now;
            askedAt = movedAt = time;
            lastRelease = now.release();
            tries = 0;
            sentAt = 0;
            reason = "";
            if (step.what() == Do.RELEASE) raising(mc, now, time);
            else waiting(mc, now, time);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            ZenkaiSMPUtilities.LOGGER.warn("Transformation preset not sent", e);
            stop();
            say(L.t("DragonMineZ changed: the form presets no longer work."), false);
        }
    }

    private static void resend(long time) throws ReflectiveOperationException {
        send(asked);
        sentAt = time;
        tries++;
    }

    /**
     * The Ki: the charge key of DragonMineZ is held in place of the player, up to the limit of the preset. True as long as there is
     * something to wait for.
     */
    private static boolean raising(Minecraft mc, State now, long time) throws ReflectiveOperationException {
        int target = FormLogic.target(want.ki(), now.max());
        if (now.release() >= target) return false;
        if (now.release() != lastRelease) {
            lastRelease = now.release();
            movedAt = time;
        }
        hold(mc, "KI_CHARGE");
        // An open screen releases the keys: this time does not count.
        if (mc.screen != null) movedAt = time;
        if (time - askedAt < HOLD && time - movedAt < STALL) return true;
        SKIPPED.add(Do.RELEASE);
        // The server may cap slightly lower than what the game computes: this is not a failure.
        if (now.release() < target * 0.9) PROBLEMS.add(L.t("Ki stopped at %s%%").formatted(now.release()));
        return false;
    }

    /** A form, a step back or the limit. True as long as there is something to wait for. */
    private static boolean waiting(Minecraft mc, State now, long time) throws ReflectiveOperationException {
        Do what = asked.what();
        if (tries > 0 && FormLogic.answered(what, before, now)) {
            if (tries > 1 && !heldName.equals("ACTION_KEY")) pace = 260;
            return time - sentAt < pace;
        }
        boolean change = what == Do.FORM || what == Do.STACK;
        if (time - askedAt >= HOLD) {
            skip(what, refusal(what));
            return false;
        }
        if (sentAt != 0 && time - sentAt < answer(mc)) return true;
        if (change && heldName.equals("ACTION_KEY")) {
            hold(mc, "ACTION_KEY");
            return true;
        }
        if (change && !instant(asked, before)) {
            // Mastery too low for the instant one: the form is chosen, then charged normally.
            select(asked);
            sentAt = time;
            tries++;
            hold(mc, "ACTION_KEY");
            return true;
        }
        if (change && poor()) {
            hold(mc, "KI_CHARGE");
            return true;
        }
        release();
        if (tries < TRIES) {
            resend(time);
            return true;
        }
        if (change) {
            hold(mc, "ACTION_KEY");
            return true;
        }
        skip(what, refusal(what));
        return false;
    }

    private static void skip(Do what, String why) {
        SKIPPED.add(what);
        PROBLEMS.add(why);
    }

    private static String refusal(Do what) {
        String why = reason.isEmpty() ? L.t("refused (Ki, mastery or forms that do not go together)") : reason;
        return switch (what) {
            case FORM -> label(want.form(), false) + " : " + why;
            case STACK -> label(want.stack(), true) + " : " + why;
            case DESCEND -> L.t("cannot leave the current form");
            case LIMIT -> L.t("Ki limit refused");
            case RELEASE -> L.t("Ki not fully charged");
        };
    }

    private static void finish(State now) {
        String name = running.name;
        List<String> problems = List.copyOf(PROBLEMS);
        long took = System.currentTimeMillis() - startedAt;
        ZenkaiSMPUtilities.LOGGER.info("Preset {}: {} ms, {} => {} energy {}/{} {}", name, took, TRACE, now, Math.round(energy()),
                Math.round(maxEnergy()), problems);
        stop();
        if (problems.isEmpty()) say(L.t("%s: ready").formatted(name), true);
        else say(name + ": " + String.join(", ", problems), false);
    }

    /** Normal charge, like a key held by the player. An open screen releases it: it is resumed when the screen closes. */
    static void hold(Minecraft mc, String field) throws ReflectiveOperationException {
        if (!heldName.equals(field)) {
            release();
            held = (KeyMapping) Reflect.field(Class.forName(DMZ + "client.util.KeyBinds"), field).get(null);
            heldName = field;
        }
        held.setDown(mc.screen == null);
    }

    private static void send(Step step) throws ReflectiveOperationException {
        switch (step.what()) {
            case LIMIT -> packet(Class.forName(C2S + "SetReleaseLimitC2S").getConstructor(int.class)
                    .newInstance(FormLogic.limit(want.ki(), state().max())));
            case FORM, STACK -> {
                select(step);
                action("INSTANT_TRANSFORM");
            }
            case DESCEND -> action("FORCE_DESCEND");
            // The Ki has no message of its own: its key is held (raising).
            case RELEASE -> { }
        }
    }

    private static void select(Step step) throws ReflectiveOperationException {
        packet(Class.forName(C2S + "SelectFormC2S").getConstructor(String.class, String.class, boolean.class)
                .newInstance(step.select().group(), step.select().name(), step.what() == Do.STACK));
    }

    public static void action(String name) throws ReflectiveOperationException {
        Class<?> type = Class.forName(C2S + "ExecuteActionC2S$ActionType");
        packet(Class.forName(C2S + "ExecuteActionC2S").getConstructor(type).newInstance(type.getField(name).get(null)));
    }

    private static void packet(Object message) throws ReflectiveOperationException {
        Reflect.method(Class.forName(DMZ + "common.network.NetworkHandler"), "sendToServer", Object.class).invoke(null, message);
    }

    private static void say(String text, boolean bar) {
        LocalPlayer me = Minecraft.getInstance().player;
        if (me != null) me.displayClientMessage(Ui.text(bar ? text : "[Zenkai] " + text), bar);
    }

    // ------------------------------------------------------------------ events

    public static void tick(Minecraft mc) {
        if (running == null) return;
        if (mc.player == null) stop();
        else run(mc);
    }

    /** Preset keys: they change in game, whereas a game key must be declared at launch. */
    private static void pressed(InputConstants.Key key) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null || mc.player == null || key.equals(InputConstants.UNKNOWN)) return;
        for (Power p : List.copyOf(all())) if (p.key.equals(key.getName())) launch(p);
    }

    @SubscribeEvent
    public static void onKey(InputEvent.Key event) {
        if (event.getAction() == GLFW.GLFW_PRESS) pressed(InputConstants.getKey(event.getKey(), event.getScanCode()));
    }

    @SubscribeEvent
    public static void onMouse(InputEvent.MouseButton.Post event) {
        if (event.getAction() == GLFW.GLFW_PRESS) pressed(InputConstants.Type.MOUSE.getOrCreate(event.getButton()));
    }

    /** A key only starts one preset: the former one loses it. */
    static void bind(Power power, InputConstants.Key key) {
        String name = key.equals(InputConstants.UNKNOWN) ? "" : key.getName();
        for (Power p : all()) if (!name.isEmpty() && p.key.equals(name)) p.key = "";
        power.key = name;
        save();
    }

    static String keyLabel(Power power) {
        return power.key.isEmpty() ? "" : InputConstants.getKey(power.key).getDisplayName().getString();
    }

    /** Name of the game action that already uses this key, or empty. */
    static String usedBy(Power power) {
        if (power.key.isEmpty()) return "";
        for (KeyMapping mapping : Minecraft.getInstance().options.keyMappings) {
            if (mapping.getKey().getName().equals(power.key)) return Component.translatable(mapping.getName()).getString();
        }
        return "";
    }

    /** Why the server refuses a form: DragonMineZ writes it above the hotbar. */
    @SubscribeEvent
    public static void onAnswer(ClientChatReceivedEvent.System event) {
        if (running != null && event.isOverlay() && event.getMessage().getContents() instanceof TranslatableContents text
                && text.getKey().startsWith("message.dragonminez.form.")) reason = ChatLogic.plain(event.getMessage().getString());
    }
}
