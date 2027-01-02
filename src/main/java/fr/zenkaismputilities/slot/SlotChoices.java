package fr.zenkaismputilities.slot;

import fr.zenkaismputilities.body.Bodies;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.form.FormBook;
import fr.zenkaismputilities.slot.SheetApi.Pick;
import fr.zenkaismputilities.slot.SlotBook.Slot;
import fr.zenkaismputilities.spell.SpellBook;
import fr.zenkaismputilities.spell.SpellPresets;
import fr.zenkaismputilities.spell.SpellSettings;
import fr.zenkaismputilities.wardrobe.Preview;
import fr.zenkaismputilities.wardrobe.Wardrobe;
import fr.zenkaismputilities.wardrobe.WardrobeSettings;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * What each page of the editor offers for a character, and what a click changes in it. Nothing is drawn here (SlotScreen). pick: part of
 * the body of this page, null on the others. worn: outfit of the character.
 */
record SlotChoices(Slot slot, SlotChoices.Page page, Pick pick, Preview.Costume worn) {
    enum Page { RACE, BODY, HAIR, FACE, CLASS, OUTFIT, LOOK, FORM, SPELLS }

    static final Preview.Costume BARE = Preview.Costume.bare();
    static final String NO_LOOK = Bodies.nothing();

    /** One color of the character. */
    record Tint(String label, Function<Sheet, String> get, BiConsumer<Sheet, String> set) {}

    /** One small live character to click: name null without a label. */
    record Cell(Sheet sheet, Preview.Costume costume, String look, String form, String name, boolean lit, Runnable run) {}

    static List<Tint> tints(Page page) {
        return switch (page) {
            case BODY -> List.of(new Tint("1", s -> s.skin, (s, c) -> s.skin = c), new Tint("2", s -> s.skin2, (s, c) -> s.skin2 = c),
                    new Tint("3", s -> s.skin3, (s, c) -> s.skin3 = c));
            case HAIR -> List.of(new Tint("", s -> s.hairColor, (s, c) -> s.hairColor = c));
            case FACE -> List.of(new Tint(L.t("Left"), s -> s.eye1, (s, c) -> s.eye1 = c), new Tint(L.t("Right"), s -> s.eye2, (s, c) -> s.eye2 = c));
            case CLASS -> List.of(new Tint("", s -> s.aura, (s, c) -> s.aura = c));
            default -> List.of();
        };
    }

    static String title(Page page) {
        return switch (page) {
            case RACE -> L.t("Race");
            case BODY -> L.t("Body and skin");
            case HAIR -> L.t("Hair and head");
            case FACE -> L.t("Face");
            case CLASS -> L.t("Class and Ki color");
            case OUTFIT -> L.t("Outfit");
            case LOOK -> L.t("Tattoos and beard");
            case FORM -> L.t("Form preset");
            case SPELLS -> L.t("Spells");
        };
    }

    /** One choice of a list: its name, whether it is worn, and what a click does. */
    record Choice(String label, boolean lit, Runnable run) {}

    /** Names of this page, for what cannot be seen on a character. */
    List<Choice> names() {
        List<Choice> all = new ArrayList<>();
        Sheet s = slot.sheet;
        switch (page) {
            case CLASS -> {
                for (String cls : SheetApi.classes(s.race)) all.add(new Choice(SheetApi.cls(cls), cls.equals(s.cls), () -> s.cls = cls));
            }
            case SPELLS -> {
                all.add(new Choice(L.t("Equipped now"), false, () -> {
                    String[] now = SpellBook.slots();
                    if (now != null) spells("", Arrays.asList(now));
                }));
                all.add(new Choice(L.t("Do not change"), slot.spells == null, () -> spells("", null)));
                for (SpellSettings.SpellPreset preset : SpellPresets.all())
                    all.add(new Choice(preset.name, preset.name.equals(slot.spellsName), () -> spells(preset.name, preset.slots)));
            }
            default -> { }
        }
        return all;
    }

    /** Characters of this page. */
    List<Cell> cells() {
        List<Cell> cells = new ArrayList<>();
        Sheet s = slot.sheet;
        switch (page) {
            case RACE -> {
                for (String race : SheetApi.races()) {
                    boolean own = race.equals(s.race);
                    Sheet to = s.copy();
                    if (!own) SheetApi.race(to, race);
                    cells.add(new Cell(to, BARE, slot.look, "", SheetApi.race(race), own, () -> {
                        if (!own) SheetApi.race(s, race);
                    }));
                }
            }
            case OUTFIT -> {
                cells.add(new Cell(s, null, slot.look, "", L.t("Worn now"), false, () -> outfit("", Wardrobe.worn())));
                cells.add(new Cell(s, null, slot.look, "", L.t("As is"), slot.outfit == null, () -> outfit("", null)));
                for (WardrobeSettings.SkinPreset preset : Wardrobe.presets())
                    cells.add(new Cell(s, new Preview.Costume(preset.slots), slot.look, "", preset.name, preset.name.equals(slot.outfitName),
                            () -> outfit(preset.name, preset.slots)));
            }
            case LOOK -> {
                String now = Bodies.whole();
                cells.add(new Cell(s, BARE, now, "", L.t("Worn now"), now.equals(slot.look), () -> slot.look = now));
                cells.add(new Cell(s, BARE, NO_LOOK, "", L.t("None"), NO_LOOK.equals(slot.look), () -> slot.look = NO_LOOK));
                cells.add(new Cell(s, BARE, null, "", L.t("As is"), slot.look == null, () -> slot.look = null));
                for (Slot other : SlotBook.all()) if (other != slot && other.look != null && !other.look.equals(now) && !other.look.equals(NO_LOOK))
                    cells.add(new Cell(s, BARE, other.look, "", other.name, other.look.equals(slot.look), () -> slot.look = other.look));
            }
            case FORM -> {
                cells.add(new Cell(s, worn, slot.look, "", L.t("None"), slot.form.isEmpty(), () -> slot.form = ""));
                for (String name : FormBook.names())
                    cells.add(new Cell(s, worn, slot.look, FormBook.formOf(name), name, name.equals(slot.form), () -> slot.form = name));
            }
            default -> {
                int count = SheetApi.count(s, pick);
                for (int i = 0; i < count; i++) {
                    int value = i;
                    Sheet to = s.copy();
                    SheetApi.choose(to, pick, i);
                    cells.add(new Cell(to, BARE, NO_LOOK, "", null, SheetApi.on(s, pick, i), () -> SheetApi.choose(s, pick, value)));
                }
            }
        }
        return cells;
    }

    private void outfit(String name, Map<String, String> worn) {
        slot.outfitName = name;
        slot.outfit = worn == null ? null : new HashMap<>(worn);
    }

    private void spells(String name, List<String> ids) {
        slot.spellsName = name;
        slot.spells = ids == null ? null : new ArrayList<>(ids);
    }
}
