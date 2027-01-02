package fr.zenkaismputilities.wheel;

import fr.zenkaismputilities.core.Kept;
import fr.zenkaismputilities.core.Section;
import java.util.ArrayList;
import java.util.List;

/** Shortcut wheels. */
public final class WheelSettings extends Section {
    public static final int MAX_SHORTCUTS = 8;
    public static final int MAX_WHEELS = 20;
    /** One more for those who already had them all when the new first wheel came. */
    static final int MOST_WHEELS = MAX_WHEELS + 1;

    public static final class Shortcut {
        public String label, command, icon;

        public Shortcut() {}

        public Shortcut(String label, String command, String icon) {
            this.label = label;
            this.command = command;
            this.icon = icon;
        }
    }

    public double wheelAllOpacity = 1.0;
    /** Wheel style (WheelSkin): 0 the server's, 1 the first one of the mod, 2 the Dragon Balls. */
    public int wheelStyle;
    /** Wheel colours: 0 the original ones, 1 the theme chosen for the menus, 2 "My colours". */
    public int wheelColors;
    /** List of the player's homes next to the /home shortcut, and the known names of each account (never reset). */
    public boolean wheelHomes = true;
    public int wheelRadius = 90;
    public double wheelOpacity = 0.6;
    public boolean wheelAnimation = true;
    public boolean wheelSound = true;
    /** Left click: previous wheel. */
    public boolean wheelLeftBack = true;
    /** A shortcut is chosen with left click, like on the server wheel; otherwise on releasing the key. */
    public boolean wheelClick;
    /** The menu shortcut was already added to the wheels: once deleted by the player, it does not come back. */
    @Kept
    public boolean menuShortcut;
    /** Same for auto smelting. */
    @Kept
    public boolean smeltShortcut;
    /** Same for the lobby map. */
    @Kept
    public boolean lobbyShortcut;
    /** Same for the workshop (blocks, recipes) and the planets. */
    @Kept
    public boolean toolShortcuts;
    /** Same for the screen of all the automated menus. */
    @Kept
    public boolean autoShortcut;
    /** Same for the new first wheel of 3.1. */
    @Kept
    public boolean firstWheel;
    /** The wheels of the player before it, or the new ones when the player took theirs back (wheelsOld). Null: nothing to put back. */
    @Kept
    public List<List<Shortcut>> wheelsBefore;
    @Kept
    public boolean wheelsOld;
    /** From 1 to MAX_WHEELS wheels. */
    public List<List<Shortcut>> wheels;
    /** Former wheels 1 and 2, read only once to carry them over. */
    @Kept
    public List<Shortcut> shortcuts, shortcuts2;

    @Override
    public void sanitize() {
        Wheels.sanitize(this);
        wheelStyle = clamp(wheelStyle, 0, WheelSkin.COUNT - 1);
        wheelColors = clamp(wheelColors, 0, 2);
        wheelRadius = clamp(wheelRadius, 60, 110);
        wheelOpacity = clamp(wheelOpacity, 0.2, 0.9);
        wheelAllOpacity = clamp(wheelAllOpacity, 0.2, 1.0);
    }

    @Override
    public void reset() {
        super.reset();
        wheels = Wheels.defaults();
    }

    /** Adds an empty wheel at the end. False when the limit is reached. */
    public boolean addWheel() {
        if (wheels.size() >= MAX_WHEELS) return false;
        wheels.add(new ArrayList<>());
        return true;
    }

    /** At least one wheel always remains. */
    public boolean removeWheel(int index) {
        if (wheels.size() <= 1 || index < 0 || index >= wheels.size()) return false;
        wheels.remove(index);
        return true;
    }

    /** First wheel with some room, otherwise a new one. */
    public void place(Shortcut added) {
        if (!Wheels.room(this, added) && addWheel()) wheels.get(wheels.size() - 1).add(added);
    }
}
