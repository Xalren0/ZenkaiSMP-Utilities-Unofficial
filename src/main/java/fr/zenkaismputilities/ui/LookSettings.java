package fr.zenkaismputilities.ui;

import fr.zenkaismputilities.core.Kept;
import fr.zenkaismputilities.core.Section;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.minecraft.resources.ResourceLocation;

/** Look of the mod: theme, colours, sounds, icons and animations. */
public final class LookSettings extends Section {
    private static final int DIVINE_A = 0xFF3B3B, DIVINE_B = 0xFFB02E, OLD_A = 0xFF9C08, OLD_B = 0xFF3D6E;
    private static final double OLD_CLEAR = 0.5;

    /** Chosen theme (Theme), empty for the mod's own. A locked theme stays recorded but is not shown. */
    public String theme = Theme.CUSTOM;
    /** The colours of the mod became "Divine" in 3.1, once, for those who had never changed them. */
    @Kept
    public boolean divine;
    /** "My colours" theme: top colour, bottom colour, and gradient from one to the other. */
    public int customA = DIVINE_A, customB = DIVINE_B;
    public boolean customGradient = true;
    /** Themes unlocked per account, and trophy names: read from the server, never reset. */
    @Kept
    public Map<String, List<String>> themesOwned = new HashMap<>();
    @Kept
    public Map<String, String> themeNames = new HashMap<>();
    /** Chosen sounds (Sfx.Slot) and icons of the menu tabs; anything missing keeps its original value. */
    public Map<String, String> sounds = new HashMap<>(), tabIcons = new HashMap<>();
    /** How much of the game shows through the menus: 0 none, 1 no veil at all and light panels. */
    public double menuClear = 1;
    /** Animations of the menu: complete, reduced or none (Motion). */
    public int menuMotion;
    /** Volume of the mod sounds, from 0 to 1. */
    public double soundVolume = 1.0;
    /** Trophies requested from the server once per launch, without opening /trophies. */
    public boolean trophyAuto = true;

    @Override
    public void sanitize() {
        if (!divine) {
            divine = true;
            if ((theme == null || theme.isEmpty()) && customA == OLD_A && customB == OLD_B && !customGradient) {
                theme = Theme.CUSTOM;
                customA = DIVINE_A;
                customB = DIVINE_B;
                customGradient = true;
                if (menuClear == OLD_CLEAR) menuClear = 1;
            }
        }
        if (theme == null || !Theme.known(theme)) theme = "";
        customA &= 0xFFFFFF;
        customB &= 0xFFFFFF;
        if (themesOwned == null) themesOwned = new HashMap<>();
        themesOwned.values().removeIf(Objects::isNull);
        for (List<String> owned : themesOwned.values()) owned.removeIf(id -> id == null || !Theme.known(id));
        if (themeNames == null) themeNames = new HashMap<>();
        themeNames.values().removeIf(Objects::isNull);
        if (sounds == null) sounds = new HashMap<>();
        sounds.values().removeIf(id -> id == null || !Sfx.known(id));
        soundVolume = clamp(soundVolume, 0, 1.0);
        if (tabIcons == null) tabIcons = new HashMap<>();
        tabIcons.values().removeIf(id -> id == null || ResourceLocation.tryParse(id) == null);
        menuClear = clamp(menuClear, 0, 1.0);
        menuMotion = clamp(menuMotion, 0, Motion.LEVELS - 1);
    }

    @Override
    public void reset() {
        super.reset();
        Theme.refresh();
    }
}
