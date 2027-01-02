package fr.zenkaismputilities.spell;

import fr.zenkaismputilities.core.Kept;
import fr.zenkaismputilities.core.Section;
import fr.zenkaismputilities.wardrobe.PresetLogic;
import fr.zenkaismputilities.wheel.WheelSkin;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Fast spell wheel and technique presets. */
public final class SpellSettings extends Section {
    /** Technique preset: the identifier of each of the 8 DragonMineZ slots; empty to leave it alone. */
    public static final class SpellPreset {
        public String name;
        public List<String> slots = new ArrayList<>();

        public SpellPreset() {}

        public SpellPreset(String name) {
            this.name = name;
        }
    }

    /** Size, opacity and gesture distance of the technique wheel (SpellWheel). */
    public double spellSize = 1.0, spellOpacity = 0.85;
    /** Style (WheelSkin), and colours: 0 those of each technique, 1 menu theme, 2 my colours. */
    public int spellStyle = WheelSkin.CLASSIC, spellPaint;
    /** Colour chosen by the player for a technique, by DragonMineZ identifier: it goes before spellPaint. */
    public Map<String, Integer> spellColors = new HashMap<>();
    public int spellFlick = 60;
    /** The technique fires during the gesture; otherwise, on releasing the key. */
    public boolean spellInstant = true;
    /** The technique fires on left click, with the key held. Goes before spellInstant. */
    public boolean spellClick;
    /** Technique presets per account, and the last one equipped. */
    @Kept
    public Map<String, List<SpellPreset>> spellPresets = new HashMap<>();
    @Kept
    public String lastSpellPreset = "";
    /** The technique wheel has been given its original key, only once. */
    @Kept
    public boolean spellKeyGiven;

    @Override
    public void sanitize() {
        spellStyle = clamp(spellStyle, 0, WheelSkin.COUNT - 1);
        spellPaint = clamp(spellPaint, 0, 2);
        if (spellColors == null) spellColors = new HashMap<>();
        spellColors.entrySet().removeIf(e -> e.getKey() == null || e.getValue() == null || e.getKey().length() > 200);
        spellColors.replaceAll((id, rgb) -> rgb & 0xFFFFFF);
        spellSize = clamp(spellSize, 0.6, 1.5);
        spellOpacity = clamp(spellOpacity, 0.3, 1.0);
        spellFlick = clamp(spellFlick, SpellLogic.MIN_FLICK, SpellLogic.MAX_FLICK);
        if (lastSpellPreset == null) lastSpellPreset = "";
        if (spellPresets == null) spellPresets = new HashMap<>();
        spellPresets.values().removeIf(Objects::isNull);
        for (List<SpellPreset> presets : spellPresets.values()) {
            presets.removeIf(p -> p == null || p.slots == null || PresetLogic.clean(p.name).isEmpty());
            for (SpellPreset p : presets) {
                p.name = PresetLogic.clean(p.name);
                p.slots.replaceAll(id -> id == null ? "" : id);
                cut(p.slots, 8);
            }
            cut(presets, PresetLogic.MAX);
        }
    }
}
