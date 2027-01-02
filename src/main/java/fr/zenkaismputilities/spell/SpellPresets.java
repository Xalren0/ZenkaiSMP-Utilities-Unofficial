package fr.zenkaismputilities.spell;

import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Settings;
import fr.zenkaismputilities.ui.Ui;
import fr.zenkaismputilities.wardrobe.PresetLogic;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/** Technique presets: puts the 8 slots of the DragonMineZ menu back through the same action as that menu, one at a time. */
public final class SpellPresets {
    private SpellPresets() {}

    private static final String NET = "com.dragonminez.common.network.";
    private static final long WAIT_MS = 4000;

    private static Constructor<?> equip;
    private static Method send;
    private static SpellSettings.SpellPreset wanted;
    private static final Set<String> SKIPPED = new HashSet<>();
    /** Requested slot and technique, waiting for the server's answer; -1 when nothing was sent. */
    private static int asked = -1;
    private static long since;
    private static int missing, refused;

    public static List<SpellSettings.SpellPreset> all() {
        LocalPlayer me = Minecraft.getInstance().player;
        return me == null ? new ArrayList<>() : Settings.get().spell.spellPresets.computeIfAbsent(me.getUUID().toString(),
                key -> new ArrayList<>());
    }

    public static List<String> names() {
        return all().stream().map(preset -> preset.name).toList();
    }

    /** Keeps the equipped techniques; null when DragonMineZ shows none or when the list is full. */
    public static SpellSettings.SpellPreset save() {
        String[] now = SpellBook.slots();
        if (now == null || Arrays.stream(now).allMatch(String::isEmpty) || all().size() >= PresetLogic.MAX) return null;
        SpellSettings.SpellPreset made = new SpellSettings.SpellPreset(PresetLogic.free(names(), L.t("Spells")));
        made.slots = new ArrayList<>(Arrays.asList(now));
        all().add(made);
        Settings.get().spell.lastSpellPreset = made.name;
        Settings.get().save();
        return made;
    }

    public static void apply(String name) {
        int at = PresetLogic.find(names(), name);
        if (at < 0) say(L.t("No spell preset named %s").formatted(PresetLogic.clean(name)), false);
        else apply(all().get(at));
    }

    public static void next() {
        int at = PresetLogic.after(names(), Settings.get().spell.lastSpellPreset);
        if (at < 0) say(L.t("No spell preset yet: Menu > Combat > Spell presets"), false);
        else apply(all().get(at));
    }

    public static void apply(SpellSettings.SpellPreset preset) {
        if (!ready() || SpellBook.slots() == null) {
            say(L.t("DragonMineZ spells cannot be read right now."), false);
            return;
        }
        Settings.get().spell.lastSpellPreset = preset.name;
        Settings.get().save();
        wanted = preset;
        SKIPPED.clear();
        missing = refused = 0;
        // A technique forgotten since can no longer be equipped: the rest of the preset still is.
        for (String id : preset.slots) if (!id.isEmpty() && SpellBook.title(id) == null && SKIPPED.add(id)) missing++;
        since = System.currentTimeMillis();
    }

    /** True while the spells are being changed. */
    public static boolean busy() {
        return wanted != null;
    }

    private static boolean ready() {
        if (send != null) return true;
        try {
            equip = Class.forName(NET + "C2S.EquipTechniqueC2S").getConstructor(int.class, String.class);
            send = Class.forName(NET + "NetworkHandler").getMethod("sendToServer", Object.class);
            return true;
        } catch (ReflectiveOperationException | LinkageError e) {
            return false;
        }
    }

    /** On every tick: the next technique goes as soon as the server has confirmed the previous one. */
    public static void tick() {
        if (wanted == null) return;
        String[] now = SpellBook.slots();
        long time = System.currentTimeMillis();
        if (now == null) {
            // Lobby change, death or disconnection: nothing is sent blindly.
            if (time - since > WAIT_MS) stop();
            return;
        }
        if (asked >= 0) {
            String id = wanted.slots.get(asked);
            if (!now[asked].equals(id)) {
                if (time - since < WAIT_MS) return;
                SKIPPED.add(id);
                refused++;
            }
            asked = -1;
        }
        // Never while a technique is charging.
        if (SpellWheel.casting()) {
            since = time;
            return;
        }
        int slot = PresetLogic.nextSpell(now, wanted.slots, SKIPPED);
        if (slot < 0) {
            String name = wanted.name;
            if (refused > 0) say(L.t("%s: spells refused by the server: %s").formatted(name, refused), false);
            else if (missing > 0) say(L.t("%s: spells you do not have: %s").formatted(name, missing), false);
            else say(L.t("Spells: %s").formatted(name), true);
            stop();
            return;
        }
        try {
            send.invoke(null, equip.newInstance(slot, wanted.slots.get(slot)));
            asked = slot;
            since = time;
        } catch (ReflectiveOperationException | RuntimeException e) {
            ZenkaiSMPUtilities.LOGGER.warn("Spell preset not sent", e);
            stop();
        }
    }

    private static void stop() {
        wanted = null;
        asked = -1;
    }

    private static void say(String text, boolean bar) {
        LocalPlayer me = Minecraft.getInstance().player;
        if (me != null) me.displayClientMessage(Ui.text(bar ? text : "[Zenkai] " + text), bar);
    }
}
