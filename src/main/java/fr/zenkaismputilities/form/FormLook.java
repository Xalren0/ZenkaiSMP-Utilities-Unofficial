package fr.zenkaismputilities.form;

import com.mojang.blaze3d.systems.RenderSystem;
import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Reflect;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.form.FormLogic.Form;
import fr.zenkaismputilities.hud.MenuTwin;
import fr.zenkaismputilities.wardrobe.Looks;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.player.Player;

/**
 * Body of another form of the same race, or of the base form, drawn over the active form. The aura, the sparks, the size, the hitbox and
 * the strength stay those of the real form: only the drawing of the body reads this choice. The other players of the mod receive it
 * (Looks).
 */
public final class FormLook {
    private FormLook() {}

    /** Direct read of the DragonMineZ sheet, without the choice made here (LookSheetMixin). */
    public interface Sheet {
        String zenkaismp$race();

        String zenkaismp$formGroup();

        String zenkaismp$form();

        String zenkaismp$pickedGroup();
    }

    private static final String DMZ = "com.dragonminez.";
    private static final long FRESH = 2000;

    private record Race(List<String> ids, long read) {}

    private static final Map<String, Race> RACES = new HashMap<>();
    private static boolean broken;

    // ------------------------------------------------------------------ choice

    /** "" for the real form, FormLogic.BASE, or "group:form". */
    static String mine() {
        Player me = Minecraft.getInstance().player;
        return me == null ? "" : Settings.get().combat.formLooks.getOrDefault(me.getUUID().toString(), "");
    }

    static void choose(String id) {
        Player me = Minecraft.getInstance().player;
        if (me == null) return;
        if (id.isEmpty()) Settings.get().combat.formLooks.remove(me.getUUID().toString());
        else Settings.get().combat.formLooks.put(me.getUUID().toString(), id);
    }

    /** Name of a choice, for the buttons. */
    public static String label() {
        return label(mine());
    }

    static String label(String id) {
        return id == null ? L.t("Do not change") : id.isEmpty() ? L.t("Real form")
                : FormApi.label(id.equals(FormLogic.BASE) ? Form.NONE : Form.of(id), stacked(Form.of(id)));
    }

    /** Number sent to the other players; 0 for the real form, or for a choice that does not belong to this race. */
    public static int number() {
        String id = mine();
        if (id.isEmpty()) return 0;
        Sheet sheet = sheet(Minecraft.getInstance().player);
        return sheet == null ? 0 : FormLogic.number(id, ids(sheet.zenkaismp$race()));
    }

    /** Forms of a race in an order that is the same for everyone: the server sends them. */
    private static List<String> ids(String race) {
        long now = System.currentTimeMillis();
        Race known = RACES.get(race);
        if (known != null && now - known.read < FRESH) return known.ids;
        List<String> ids = new ArrayList<>();
        try {
            Map<?, ?> groups = (Map<?, ?>) Reflect.method(config(), "getAllFormsForRace", String.class).invoke(null, race);
            if (groups != null) for (Map.Entry<?, ?> group : groups.entrySet()) {
                for (Object form : ((Map<?, ?>) Reflect.call(group.getValue(), "getForms")).values())
                    if (form != null) ids.add(group.getKey() + ":" + Reflect.call(form, "getName"));
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            failed(e);
        }
        ids = FormLogic.looks(ids, ultimate() != null);
        RACES.put(race, new Race(ids, now));
        return ids;
    }

    private static boolean stacked(Form form) {
        return form.same(FormLogic.ULTIMATE);
    }

    /** Sheet of Ultimate, kept by DragonMineZ with the Kaioken; null when the server does not have it. */
    private static Object ultimate() {
        try {
            return Reflect.method(config(), "getStackForm", String.class, String.class).invoke(null, FormLogic.ULTIMATE.group(),
                    FormLogic.ULTIMATE.name());
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            return null;
        }
    }

    /** Ultimate is not a form of the race: while it is drawn, its group is searched for where it really is (LookGroupMixin). */
    public static Object group(String name) {
        if ((drawn == null && rising == null) || paused > 0 || !stacked(body) || !body.group().equalsIgnoreCase(name)
                || !RenderSystem.isOnRenderThread()) return null;
        try {
            return Reflect.method(config(), "getStackFormGroup", String.class).invoke(null, name);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    private static Class<?> config() throws ClassNotFoundException {
        return Class.forName(DMZ + "common.config.ConfigManager");
    }

    private static Sheet sheet(Player player) {
        if (player == null || broken) return null;
        try {
            Object stats = Reflect.stats(player);
            return stats != null && Reflect.call(stats, "getCharacter") instanceof Sheet sheet ? sheet : null;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            failed(e);
            return null;
        }
    }

    private static void failed(Throwable why) {
        broken = true;
        ZenkaiSMPUtilities.LOGGER.warn("Form appearance unavailable", why);
    }

    // ------------------------------------------------------------------ drawing

    /** Sheet being drawn with another body, and that body. */
    private static Sheet drawn;
    private static Form body = Form.NONE;
    private static Object data;
    /** The player is about to transform: their body already goes towards the chosen one. */
    private static Sheet rising;
    /** The body itself is being drawn; before that, the animations need the real next form. */
    private static boolean painting;
    private static int paused;

    public static void begin(Player player) {
        end();
        if (player == null || broken) return;
        Player real = MenuTwin.real(player);
        boolean me = real == Minecraft.getInstance().player;
        String id = !me ? "" : tried != null ? tried : mine();
        int number = me ? 0 : Looks.formLook(real);
        if (id.isEmpty() && number == 0 || shown()) return;
        Sheet sheet = sheet(player);
        if (sheet == null) return;
        String race = sheet.zenkaismp$race();
        if (!me) id = FormLogic.look(number, ids(race));
        else if (FormLogic.number(id, ids(race)) == 0) return;
        String form = sheet.zenkaismp$form();
        boolean base = form == null || form.isEmpty() || form.equalsIgnoreCase("base");
        // A great ape is another animal: its body cannot be exchanged with the others.
        if (id.isEmpty() || !base && !FormLogic.replaceable(form)) return;
        Form chosen = id.equals(FormLogic.BASE) ? Form.NONE : Form.of(id);
        if (!base && chosen.same(new Form(sheet.zenkaismp$formGroup(), form))) return;
        try {
            Object read = chosen.none() ? null : stacked(chosen) ? ultimate() : Reflect.method(config(), "getForm", String.class, String.class, String.class)
                    .invoke(null, race, chosen.group(), chosen.name());
            if (read == null && !chosen.none()) return;
            body = chosen;
            data = read;
            if (base) rising = "oozaru".equalsIgnoreCase(sheet.zenkaismp$pickedGroup()) ? null : sheet;
            else drawn = sheet;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            end();
            failed(e);
        }
    }

    public static void end() {
        drawn = rising = null;
        body = Form.NONE;
        data = null;
        painting = false;
        paused = 0;
    }

    /** Screens that show a form chosen in them: that one is drawn, not the player's choice. */
    private static boolean shown() {
        var screen = Minecraft.getInstance().screen;
        if (screen == null) return false;
        if (screen instanceof fr.zenkaismputilities.slot.SlotScreen) return true;
        try {
            return screen.getClass().getName().startsWith(DMZ + "client.gui.character.CharacterCustomization")
                    || Reflect.field(Class.forName(DMZ + "client.render.layer.DMZSkinLayer"), "PREVIEW_MODE").getBoolean(null);
        } catch (ReflectiveOperationException | LinkageError e) {
            return false;
        }
    }

    public static void paint() {
        painting = true;
    }

    /**
     * The aura is read between these two: it keeps the real form. In a solo world, the server reads its own sheets meanwhile: not
     * its business.
     */
    public static void pause() {
        if (RenderSystem.isOnRenderThread()) paused++;
    }

    public static void resume() {
        if (paused > 0 && RenderSystem.isOnRenderThread()) paused--;
    }

    /** True when this sheet is read to draw a body that is not the one of its form. */
    public static boolean on(Object sheet) {
        return sheet == drawn && drawn != null && paused == 0;
    }

    public static boolean active() {
        return drawn != null && paused == 0;
    }

    public static String group() {
        return body.group();
    }

    public static String form() {
        return body.name();
    }

    public static Object data() {
        return data;
    }

    /** Form towards which the body changes during a transformation: the chosen body, or none when it is already drawn. */
    public static Object next(Object real) {
        if (!painting || paused > 0 || real == null || !RenderSystem.isOnRenderThread()) return real;
        return drawn != null ? null : rising != null ? data : real;
    }

    public static String nextGroup(Object sheet, String real) {
        return painting && sheet == rising && rising != null && !body.none() ? body.group() : real;
    }

    /** Colour of the aura of the real form; that of the Kaioken goes first, as in DragonMineZ. */
    public static float[] aura(Object sheet, Object stack, float[] read) {
        pause();
        try {
            if (stack != null && Reflect.call(stack, "getRgbAuraColor") != null) return read;
            Object form = Reflect.call(sheet, "getActiveFormData"), color = form == null ? null : Reflect.call(form, "getRgbAuraColor");
            return (float[]) (color == null ? Reflect.call(sheet, "getRgbAuraColor") : color);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return read;
        } finally {
            resume();
        }
    }

    /** Choice shown in the page instead of the player's; null outside of it. */
    private static String tried;

    static void preview(GuiGraphics g, int x, int y, int scale, int mouseX, int mouseY, String id) {
        tried = id;
        try {
            // Without a form, there is nothing to cover: the form itself is shown.
            Form form = id.isEmpty() || id.equals(FormLogic.BASE) ? null : Form.of(id);
            boolean stack = form != null && stacked(form);
            FormApi.preview(g, x, y, scale, mouseX, mouseY, stack ? null : form, stack ? form : null);
        } finally {
            tried = null;
        }
    }
}
