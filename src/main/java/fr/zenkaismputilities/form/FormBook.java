package fr.zenkaismputilities.form;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.mojang.blaze3d.platform.InputConstants;
import fr.zenkaismputilities.ModCommands;
import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.core.Disk;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.form.FormLogic.Form;
import fr.zenkaismputilities.form.FormLogic.State;
import fr.zenkaismputilities.wardrobe.PresetLogic;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.loading.FMLPaths;
import org.lwjgl.glfw.GLFW;

/** The form presets of each account: their file, their names and their keys. */
public final class FormBook {
    private FormBook() {}

    public static final class Power {
        public String name = "", icon = "minecraft:nether_star", skins = "";
        /** Key that starts it, under its game name ("key.keyboard.g"), or empty. */
        String key = "";
        int ki = FormLogic.MAX;
        /** "group:form", empty for none, null to leave it alone. */
        String form, stack;
        /** Body shown over the form (FormLook), null to leave it alone. */
        String look;
        /** Tattoos, beard and size (Bodies), null for those of the form. */
        public String body;
    }

    private static final class Saved {
        Map<String, List<Power>> players = new HashMap<>();
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Saved saved;

    private static Path file() {
        return Disk.home("forms.json");
    }

    /** Copy in the folder of the game: a player who changes computer copies that one, and knows nothing of the other. */
    private static Path copy() {
        return FMLPaths.CONFIGDIR.get().resolve(ZenkaiSMPUtilities.ID + "-forms.json");
    }

    private static Saved read(Path path) {
        return Disk.read(path, text -> GSON.fromJson(text, Saved.class));
    }

    private static Saved saved() {
        if (saved != null) return saved;
        Saved read = read(file());
        if (read == null || read.players == null || read.players.isEmpty()) read = read(copy());
        saved = read == null || read.players == null ? new Saved() : read;
        for (List<Power> list : saved.players.values()) {
            if (list == null) continue;
            list.removeIf(p -> p == null || PresetLogic.clean(p.name).isEmpty());
            for (Power p : list) {
                p.name = PresetLogic.clean(p.name);
                if (p.icon == null) p.icon = "minecraft:nether_star";
                if (p.skins == null) p.skins = "";
                if (p.key == null) p.key = "";
                if (p.look != null && p.look.length() > PresetLogic.MAX_ID) p.look = null;
                if (p.body != null && p.body.length() > PresetLogic.MAX_BODY) p.body = null;
                p.ki = Math.max(FormLogic.ZERO, Math.min(p.ki, 1000));
            }
        }
        saved.players.values().removeIf(Objects::isNull);
        if (!saved.players.isEmpty() && Files.notExists(copy())) save();
        return saved;
    }

    public static void save() {
        String text = GSON.toJson(saved());
        Disk.later("forms", () -> {
            Disk.write(file(), text);
            Disk.write(copy(), text);
        });
    }

    public static List<Power> all() {
        LocalPlayer me = Minecraft.getInstance().player;
        return me == null ? new ArrayList<>() : saved().players.computeIfAbsent(me.getUUID().toString(), id -> new ArrayList<>());
    }

    public static List<String> names() {
        return all().stream().map(p -> p.name).toList();
    }

    /** Form of the preset with this name, "group:form", or empty. */
    public static String formOf(String name) {
        int at = PresetLogic.find(names(), name);
        String form = at < 0 ? null : all().get(at).form;
        return form == null ? "" : form;
    }

    static String command(String name) {
        return "/" + ModCommands.FORM + " " + name;
    }

    /** New preset: the current form and Kaioken. Null when the list is full or unreadable. */
    static Power create() {
        LocalPlayer me = Minecraft.getInstance().player;
        if (me == null || FormApi.data() == null || all().size() >= PresetLogic.MAX) return null;
        Power made = new Power();
        made.name = PresetLogic.free(names(), L.t("Form"));
        copyNow(made);
        all().add(made);
        save();
        return made;
    }

    static void copyNow(Power power) {
        State now = FormApi.state();
        if (now == null) return;
        power.form = now.form().id();
        power.stack = now.stack().id();
    }

    /** True when the form and Kaioken of this preset are the current ones. */
    static boolean active(Power power, State now) {
        if (now == null || power.form == null && power.stack == null) return false;
        return (power.form == null || Form.of(power.form).same(now.form()))
                && (power.stack == null || Form.of(power.stack).same(now.stack()));
    }

    /** Preset keys: they change in game, whereas a game key must be declared at launch. */
    private static void pressed(InputConstants.Key key) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null || mc.player == null || key.equals(InputConstants.UNKNOWN)) return;
        for (Power p : List.copyOf(all())) if (p.key.equals(key.getName())) Forms.launch(p);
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
}
