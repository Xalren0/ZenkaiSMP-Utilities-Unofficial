package fr.zenkaismputilities.slot;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import fr.zenkaismputilities.body.Bodies;
import fr.zenkaismputilities.core.Disk;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.form.FormBook;
import fr.zenkaismputilities.spell.SpellBook;
import fr.zenkaismputilities.wardrobe.PresetLogic;
import fr.zenkaismputilities.wardrobe.Wardrobe;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/** The character slots of each account, and their file. */
public final class SlotBook {
    private SlotBook() {}

    private static final String FILE = "slots.json";

    /** A whole character. What is null is left alone when the character is put on. */
    public static final class Slot {
        public String name = "";
        public Sheet sheet = new Sheet();
        /** Name of the preset it comes from, and its content: the slot survives the removal of the preset. */
        public String outfitName = "", spellsName = "";
        public Map<String, String> outfit;
        public List<String> spells;
        /** Tattoos, beard and size (Bodies.whole). */
        public String look;
        /** Name of the form preset started at the end; empty for none. */
        public String form = "";

        Slot copy() {
            Slot made = new Slot();
            made.name = name;
            made.sheet = sheet.copy();
            made.outfitName = outfitName;
            made.spellsName = spellsName;
            made.outfit = outfit == null ? null : new HashMap<>(outfit);
            made.spells = spells == null ? null : new ArrayList<>(spells);
            made.look = look;
            made.form = form;
            return made;
        }
    }

    private static final class Saved {
        Map<String, List<Slot>> players = new HashMap<>();
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Saved saved;

    private static Saved saved() {
        if (saved != null) return saved;
        Saved read = Disk.read(Disk.both(FILE), text -> GSON.fromJson(text, Saved.class));
        saved = read == null || read.players == null ? new Saved() : read;
        saved.players.values().removeIf(Objects::isNull);
        for (List<Slot> list : saved.players.values()) {
            list.removeIf(s -> s == null || s.sheet == null);
            while (list.size() > SlotLogic.MAX) list.remove(list.size() - 1);
            for (Slot s : list) clean(s);
        }
        return saved;
    }

    private static void clean(Slot s) {
        SlotLogic.clean(s.sheet);
        s.name = PresetLogic.clean(s.name);
        if (s.name.isEmpty()) s.name = "?";
        s.outfitName = PresetLogic.clean(s.outfitName);
        s.spellsName = PresetLogic.clean(s.spellsName);
        s.form = PresetLogic.clean(s.form);
        if (s.look != null && s.look.length() > SlotLogic.MAX_HAIR) s.look = null;
        if (s.outfit != null) s.outfit.entrySet().removeIf(e -> !PresetLogic.slot(e.getKey()) || e.getValue() == null
                || e.getValue().length() > PresetLogic.MAX_ID);
        if (s.spells != null && (s.spells.size() > 8 || s.spells.contains(null))) s.spells = null;
    }

    static void save() {
        String text = GSON.toJson(saved());
        Disk.later("slots", () -> Disk.writeBoth(FILE, text));
    }

    public static List<Slot> all() {
        LocalPlayer me = Minecraft.getInstance().player;
        return me == null ? new ArrayList<>() : saved().players.computeIfAbsent(me.getUUID().toString(), id -> new ArrayList<>());
    }

    public static List<String> names() {
        return all().stream().map(s -> s.name).toList();
    }

    /** The player as they are now: race, looks, outfit, tattoos and spells. Null when DragonMineZ is unreadable or the list is full. */
    static Slot create() {
        Sheet now = SheetApi.read(SheetApi.mine());
        if (now == null || all().size() >= SlotLogic.MAX) return null;
        Slot made = new Slot();
        made.name = PresetLogic.free(names(), L.t("Character"));
        made.sheet = now;
        made.outfit = Wardrobe.worn();
        made.look = Bodies.whole();
        String[] spells = SpellBook.slots();
        if (spells != null && !Arrays.stream(spells).allMatch(String::isEmpty)) made.spells = new ArrayList<>(Arrays.asList(spells));
        all().add(made);
        save();
        return made;
    }

    static Slot duplicate(Slot from) {
        if (all().size() >= SlotLogic.MAX) return null;
        Slot made = from.copy();
        made.name = PresetLogic.free(names(), L.t("Character"));
        all().add(all().indexOf(from) + 1, made);
        save();
        return made;
    }

    /** Form worn by the form preset of this slot: "group:form", or empty. */
    static String form(Slot slot) {
        return slot.form.isEmpty() ? "" : FormBook.formOf(slot.form);
    }
}
