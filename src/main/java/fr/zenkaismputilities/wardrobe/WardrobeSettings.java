package fr.zenkaismputilities.wardrobe;

import fr.zenkaismputilities.core.Kept;
import fr.zenkaismputilities.core.Section;
import fr.zenkaismputilities.item.Senzuwarma;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** Outfits, their presets, HD skins and hidden body parts. */
public final class WardrobeSettings extends Section {
    /** Skin preset: slot of PresetLogic, then identifier; empty to wear nothing. */
    public static final class SkinPreset {
        public String name;
        public Map<String, String> slots = new HashMap<>();
        /** Tattoos, beard and size (Bodies), null to leave them alone: the presets made before the 3.1 have none. */
        public String body;

        public SkinPreset() {}

        public SkinPreset(String name) {
            this.name = name;
        }
    }

    /** Skin presets per account (never reset), and the last one used. */
    @Kept
    public Map<String, List<SkinPreset>> skinPresets = new HashMap<>();
    /** Outfits seen in the server shops: shop, then outfit and price. Never cleared by a reset. */
    @Kept
    public Map<String, Map<String, String>> shopOutfits = new HashMap<>();
    /** Per account: skin chosen for each armour piece, and unlocked pieces (Looks). */
    @Kept
    public Map<String, Map<String, String>> armorLooks = new HashMap<>();
    @Kept
    public Map<String, Set<String>> armorUnlocked = new HashMap<>();
    @Kept
    public String lastPreset = "";
    /** beerusHd: joined armorsHd in the 3.0, no longer read. */
    public boolean beerusHd = true, armorsHd = true, champaSkin, doomNoMask, doomHoodDown, hornsOnly;
    /** Look of the Senzu Bean, 0 for the plain one (Senzuwarma), and whether the page to choose it was already shown. */
    public int senzuwarmaPick = Senzuwarma.DEFAULT;
    @Kept
    public boolean senzuwarmaAsked;
    /** Hair of male Majins (MajinHair): shown, and offered by the menus of DragonMineZ. */
    public boolean majinHair = true;
    /** Hidden body parts: see LimbLogic.level. */
    public int hiddenLimbs = 0;

    @Override
    public void sanitize() {
        if (lastPreset == null) lastPreset = "";
        if (skinPresets == null) skinPresets = new HashMap<>();
        if (armorLooks == null) armorLooks = new HashMap<>();
        if (armorUnlocked == null) armorUnlocked = new HashMap<>();
        armorLooks.values().removeIf(Objects::isNull);
        armorUnlocked.values().removeIf(Objects::isNull);
        for (Map<String, String> look : armorLooks.values()) {
            look.entrySet().removeIf(e -> !LookLogic.SLOTS.contains(e.getKey()) || e.getValue() == null
                    || e.getValue().length() > PresetLogic.MAX_ID);
        }
        if (shopOutfits == null) shopOutfits = new HashMap<>();
        shopOutfits.values().removeIf(Objects::isNull);
        skinPresets.values().removeIf(Objects::isNull);
        for (List<SkinPreset> presets : skinPresets.values()) {
            presets.removeIf(p -> p == null || p.slots == null || PresetLogic.clean(p.name).isEmpty());
            for (SkinPreset p : presets) {
                p.name = PresetLogic.clean(p.name);
                if (p.body != null && p.body.length() > PresetLogic.MAX_BODY) p.body = null;
                p.slots.entrySet().removeIf(e -> !PresetLogic.slot(e.getKey()) || e.getValue() == null
                        || e.getValue().length() > PresetLogic.MAX_ID);
            }
            cut(presets, PresetLogic.MAX);
        }
        senzuwarmaPick = clamp(senzuwarmaPick, 0, Senzuwarma.COUNT - 1);
        hiddenLimbs = clamp(hiddenLimbs, 0, LimbLogic.VALUES - 1);
    }

    /** The current player also takes off the outfit; presets and unlocked pieces are kept. */
    @Override
    public void reset() {
        for (int i = 0; i < LookLogic.PARTS; i++) Looks.choose(i, "");
        super.reset();
    }
}
