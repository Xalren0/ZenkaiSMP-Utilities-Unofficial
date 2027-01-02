package fr.zenkaismputilities.spell;

import fr.zenkaismputilities.ZenkaiSMPUtilities;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/**
 * Techniques of the player, for the wheel, the presets and their screens. DragonMineZ is looked for once: after a failure,
 * everything is empty.
 */
public final class SpellBook {
    private SpellBook() {}

    private static SpellApi api;
    private static boolean broken;

    /** Null when DragonMineZ cannot be read. */
    static SpellApi api() {
        if (api != null || broken) return api;
        try {
            api = new SpellApi();
        } catch (ReflectiveOperationException | LinkageError e) {
            fail(e);
        }
        return api;
    }

    static void fail(Throwable why) {
        broken = true;
        api = null;
        ZenkaiSMPUtilities.LOGGER.warn("DragonMineZ techniques unreadable, the spell wheel stays closed", why);
    }

    static boolean broken() {
        return broken;
    }

    private interface Read<T> {
        T from(SpellApi api, LocalPlayer player) throws ReflectiveOperationException;
    }

    /** A page that cannot read the techniques shows none; only the wheel, which acts, stops for good. */
    private static <T> T read(Read<T> read, T otherwise) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || api() == null) return otherwise;
        try {
            return read.from(api, player);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return otherwise;
        }
    }

    /** Techniques currently equipped. */
    static List<Spell> equipped() {
        return read((api, player) -> api.read(player, null), List.of());
    }

    /** The 8 slots of the DragonMineZ menu, empty ones included; null when they are unreadable. */
    public static String[] slots() {
        return read(SpellApi::slots, null);
    }

    /** The techniques of a preset the player owns, to draw them. */
    static List<Spell> preview(List<String> ids) {
        return read((api, player) -> api.read(player, ids.toArray(new String[0])), List.of());
    }

    /** Name of a technique the player owns, null otherwise. */
    public static String title(String id) {
        List<Spell> found = preview(List.of(id));
        return found.isEmpty() ? null : found.get(0).name;
    }
}
