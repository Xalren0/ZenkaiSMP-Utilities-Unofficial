package fr.zenkaismputilities.form;

import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.body.Bodies;
import fr.zenkaismputilities.chat.ChatLogic;
import fr.zenkaismputilities.core.L;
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
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * Transformation presets (Ki, form, Kaioken, skin preset). Only sends what the DragonMineZ keys and menu do, one action at a time,
 * waiting for the answer of the server, which keeps its own conditions.
 */
public final class Forms {
    private Forms() {}

    // ------------------------------------------------------------------ run

    /** Longest time with a held key and still Ki before giving up, in milliseconds. */
    private static final long HOLD = 14000, STALL = 2500, LOWERING = 30_000;
    /** The server may ignore two actions too close together: once one had to be sent again, the next ones are spaced further. */
    private static long pace = 60;
    private static final int MAX_STEPS = 24, TRIES = 3;

    private static FormBook.Power running;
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

    public static void launch(String name) {
        int at = PresetLogic.find(FormBook.names(), name);
        if (at < 0) say(L.t("No form preset named %s").formatted(PresetLogic.clean(name)), false);
        else launch(FormBook.all().get(at));
    }

    /** The preset after the current one, then the first one again. */
    public static void cycle() {
        List<FormBook.Power> all = FormBook.all();
        if (all.isEmpty()) {
            say(L.t("No form preset yet: menu > Combat > Form presets."), true);
            return;
        }
        String from = last;
        if (running == null) {
            State now = FormApi.state();
            FormBook.Power known = PresetLogic.find(FormBook.names(), last) < 0 ? null : all.get(PresetLogic.find(FormBook.names(), last));
            // Form changed by hand since: start again from the preset that matches it.
            if (known == null || !FormBook.active(known, now)) for (FormBook.Power p : all) if (FormBook.active(p, now)) from = p.name;
        }
        launch(all.get(PresetLogic.after(FormBook.names(), from)));
    }

    /** Leaves the form and the Kaioken, without touching the Ki. */
    public static void base() {
        FormBook.Power base = new FormBook.Power();
        base.name = L.t("Base form");
        base.ki = FormLogic.KEEP;
        base.form = base.stack = "";
        launch(base);
    }

    public static void launch(FormBook.Power power) {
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
        Object data = FormApi.data();
        State now = FormApi.state();
        if (data == null || now == null) {
            say(L.t("The forms of DragonMineZ cannot be read right now."), false);
            return;
        }
        Form form = power.form == null ? null : Form.of(power.form), stack = power.stack == null ? null : Form.of(power.stack);
        want = new Want(power.ki, form, stack, form == null ? Group.EMPTY : FormApi.group(data, form.group(), false),
                stack == null ? Group.EMPTY : FormApi.group(data, stack.group(), true));
        running = power;
        last = power.name;
        Warm.watch();
        startedAt = System.currentTimeMillis();
        TRACE.append(now).append(" energy ").append(Math.round(FormApi.energy())).append('/').append(Math.round(FormApi.maxEnergy()));
        if (power.look != null) FormLook.choose(power.look);
        Bodies.preset(power.body);
        if (power.skins.isEmpty()) return;
        if (PresetLogic.find(Wardrobe.names(), power.skins) < 0) PROBLEMS.add(L.t("skins preset %s not found").formatted(power.skins));
        else Wardrobe.apply(power.skins);
    }

    /** True while a preset is changing the form. */
    public static boolean busy() {
        return running != null;
    }

    /** The form, then what is on top of it: "group:form", empty for none. Null when they cannot be read. */
    public static String[] now() {
        State now = FormApi.state();
        return now == null ? null : new String[]{now.form().id(), now.stack().id()};
    }

    /** Unlocked forms, then what goes on top: identifier, then name. */
    public static Map<String, String> known() {
        Map<String, String> known = new LinkedHashMap<>();
        for (int i = 0; i < 2; i++) for (FormApi.Choice choice : FormApi.choices(i == 1)) if (choice.ready()) known.put(choice.form().id(), choice.label());
        return known;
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

    /** True when the energy is not enough for an instant transformation from the current form. */
    private static boolean poor() {
        return !Minecraft.getInstance().player.isCreative() && FormApi.energy() < (int) (FormApi.drain() * 4);
    }

    /** False: the transformation must be charged. When in doubt, the instant one is tried. */
    private static boolean instant(Step step, State now) {
        if (step.select() == null || step.what() != Do.FORM && step.what() != Do.STACK || Minecraft.getInstance().player.isCreative())
            return true;
        boolean stack = step.what() == Do.STACK;
        double[] mastery = FormApi.mastery(FormLogic.gives(step, now, stack ? want.stacks() : want.forms()), stack);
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
        State now = FormApi.state();
        long time = System.currentTimeMillis();
        if (now == null || !mc.player.isAlive()) {
            // Death or lobby change: nothing is sent blindly.
            stop();
            return;
        }
        try {
            if (asked != null) {
                boolean waiting = going(mc, now, time);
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
                skip(step.what(), L.t("%s: not unlocked").formatted(FormApi.label(stack ? want.stack() : want.form(), stack)));
                return;
            }
            asked = step;
            before = now;
            askedAt = movedAt = time;
            lastRelease = now.release();
            tries = 0;
            sentAt = 0;
            reason = "";
            going(mc, now, time);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            ZenkaiSMPUtilities.LOGGER.warn("Transformation preset not sent", e);
            stop();
            say(L.t("DragonMineZ changed: the form presets no longer work."), false);
        }
    }

    private static boolean going(Minecraft mc, State now, long time) throws ReflectiveOperationException {
        return switch (asked.what()) {
            case RELEASE -> raising(mc, now, time);
            case LOWER -> lowering(mc, now, time);
            default -> waiting(mc, now, time);
        };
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

    /** The Ki goes down to nothing: DragonMineZ believes its own key is held (SpellKeyMixin). True as long as there is something to wait for. */
    private static boolean lowering(Minecraft mc, State now, long time) {
        if (now.release() <= 0) return false;
        if (now.release() != lastRelease || mc.screen != null) {
            lastRelease = now.release();
            movedAt = time;
        }
        if (time - askedAt < LOWERING && time - movedAt < STALL) return true;
        skip(Do.LOWER, L.t("Ki stopped at %s%%").formatted(now.release()));
        return false;
    }

    public static boolean lowers(KeyMapping key) {
        return asked != null && asked.what() == Do.LOWER && Minecraft.getInstance().screen == null
                && key.getName().equals("key.dragonminez.lower_release");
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
            FormApi.select(asked.select(), asked.what() == Do.STACK);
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
            case FORM -> FormApi.label(want.form(), false) + " : " + why;
            case STACK -> FormApi.label(want.stack(), true) + " : " + why;
            case DESCEND -> L.t("cannot leave the current form");
            case LIMIT -> L.t("Ki limit refused");
            case RELEASE, LOWER -> L.t("Ki not fully charged");
        };
    }

    private static void finish(State now) {
        String name = running.name;
        List<String> problems = List.copyOf(PROBLEMS);
        long took = System.currentTimeMillis() - startedAt;
        ZenkaiSMPUtilities.LOGGER.info("Preset {}: {} ms, {} => {} energy {}/{} {}", name, took, TRACE, now, Math.round(FormApi.energy()),
                Math.round(FormApi.maxEnergy()), problems);
        stop();
        if (problems.isEmpty()) say(L.t("%s: ready").formatted(name), true);
        else say(name + ": " + String.join(", ", problems), false);
    }

    /** Normal charge, like a key held by the player. An open screen releases it: it is resumed when the screen closes. */
    static void hold(Minecraft mc, String field) throws ReflectiveOperationException {
        if (!heldName.equals(field)) {
            release();
            held = FormApi.key(field);
            heldName = field;
        }
        held.setDown(mc.screen == null);
    }

    private static void send(Step step) throws ReflectiveOperationException {
        switch (step.what()) {
            case LIMIT -> FormApi.limit(FormLogic.limit(want.ki(), FormApi.state().max()));
            case FORM, STACK -> {
                FormApi.select(step.select(), step.what() == Do.STACK);
                FormApi.action("INSTANT_TRANSFORM");
            }
            case DESCEND -> FormApi.action("FORCE_DESCEND");
            // The Ki has no message of its own: its key is held (raising).
            case RELEASE, LOWER -> { }
        }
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

    /** Why the server refuses a form: DragonMineZ writes it above the hotbar. */
    @SubscribeEvent
    public static void onAnswer(ClientChatReceivedEvent.System event) {
        if (running != null && event.isOverlay() && event.getMessage().getContents() instanceof TranslatableContents text
                && text.getKey().startsWith("message.dragonminez.form.")) reason = ChatLogic.plain(event.getMessage().getString());
    }
}
