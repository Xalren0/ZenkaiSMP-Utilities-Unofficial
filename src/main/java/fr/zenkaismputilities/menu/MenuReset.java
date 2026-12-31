package fr.zenkaismputilities.menu;

import fr.zenkaismputilities.camera.FreeLook;
import fr.zenkaismputilities.combat.StableFlight;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.ui.Theme;
import java.util.List;

/** Puts the settings of a function, or of a whole ball, back to their original value: only the fields listed in MenuMap. */
final class MenuReset {
    private MenuReset() {}

    /** Elements of the game hidden from the menu: shown again, and their place does not change. */
    private static final String SHOWN = "#shown";

    /** @param all also the lists, the layout and the password, marked with a "!" */
    static void run(MenuMap.Fn fn, boolean all) {
        FreeLook.stop();
        apply(Settings.get(), Settings.fresh(), fn, all);
        StableFlight.changed();
        Theme.refresh();
    }

    static void apply(Settings s, Settings original, MenuMap.Fn fn, boolean all) {
        for (String field : fields(fn)) {
            boolean own = field.startsWith("!");
            if (own && !all) continue;
            if (field.equals(SHOWN)) {
                s.layout.values().forEach(element -> element.hidden = false);
                continue;
            }
            try {
                var found = Settings.class.getField(own ? field.substring(1) : field);
                found.set(s, found.get(original));
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(field, e);
            }
        }
    }

    static List<String> fields(MenuMap.Fn fn) {
        return fn.fields().isEmpty() ? List.of() : List.of(fn.fields().split(" "));
    }

    /** Does its own reset also empty something the player made? */
    static boolean owns(MenuMap.Fn fn) {
        return fn.fields().contains("!");
    }
}
