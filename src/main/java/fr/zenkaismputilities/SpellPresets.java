package fr.zenkaismputilities;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Présets de sorts : remet les 8 emplacements du menu DragonMineZ par la même action que ce menu, un à la fois. */
final class SpellPresets {
    private SpellPresets() {}

    private static final String NET = "com.dragonminez.common.network.";
    private static final long WAIT_MS = 4000;

    private static Constructor<?> equip;
    private static Method send;
    private static Settings.SpellPreset wanted;
    private static final Set<String> SKIPPED = new HashSet<>();
    /** Emplacement et sort demandés, en attente de la réponse du serveur ; -1 si rien n'est parti. */
    private static int asked = -1;
    private static long since;
    private static int missing, refused;

    static List<Settings.SpellPreset> all() {
        LocalPlayer me = Minecraft.getInstance().player;
        return me == null ? new ArrayList<>() : Settings.get().spellPresets.computeIfAbsent(me.getUUID().toString(), key -> new ArrayList<>());
    }

    static List<String> names() {
        return all().stream().map(preset -> preset.name).toList();
    }

    /** Garde les sorts équipés ; null si DragonMineZ n'en montre aucun ou si la liste est pleine. */
    static Settings.SpellPreset save() {
        String[] now = SpellWheel.slots();
        if (now == null || Arrays.stream(now).allMatch(String::isEmpty) || all().size() >= PresetLogic.MAX) return null;
        Settings.SpellPreset made = new Settings.SpellPreset(PresetLogic.free(names(), L.t("Spells", "Sorts")));
        made.slots = new ArrayList<>(Arrays.asList(now));
        all().add(made);
        Settings.get().lastSpellPreset = made.name;
        Settings.get().save();
        return made;
    }

    static void apply(String name) {
        int at = PresetLogic.find(names(), name);
        if (at < 0) say(L.t("No spell preset named %s", "Aucun préset de sorts nommé %s").formatted(PresetLogic.clean(name)), false);
        else apply(all().get(at));
    }

    static void next() {
        int at = PresetLogic.after(names(), Settings.get().lastSpellPreset);
        if (at < 0) say(L.t("No spell preset yet: Menu > Combat", "Pas encore de préset de sorts : Menu > Combat"), false);
        else apply(all().get(at));
    }

    static void apply(Settings.SpellPreset preset) {
        if (!ready() || SpellWheel.slots() == null) {
            say(L.t("DragonMineZ spells cannot be read right now.", "Les sorts de DragonMineZ sont illisibles pour le moment."), false);
            return;
        }
        Settings.get().lastSpellPreset = preset.name;
        Settings.get().save();
        wanted = preset;
        SKIPPED.clear();
        missing = refused = 0;
        // Un sort oublié depuis ne peut plus être équipé : le reste du préset l'est quand même.
        for (String id : preset.slots) if (!id.isEmpty() && SpellWheel.title(id) == null && SKIPPED.add(id)) missing++;
        since = System.currentTimeMillis();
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

    /** À chaque tick : le sort suivant part dès que le serveur a confirmé le précédent. */
    static void tick() {
        if (wanted == null) return;
        String[] now = SpellWheel.slots();
        long time = System.currentTimeMillis();
        if (now == null) {
            // Changement de lobby, mort ou déconnexion : rien ne part à l'aveugle.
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
        // Jamais pendant qu'un sort se charge.
        if (SpellWheel.casting()) {
            since = time;
            return;
        }
        int slot = PresetLogic.nextSpell(now, wanted.slots, SKIPPED);
        if (slot < 0) {
            String name = wanted.name;
            if (refused > 0) say(L.t("%s: spells refused by the server: %s", "%s : sorts refusés par le serveur : %s").formatted(name, refused), false);
            else if (missing > 0) say(L.t("%s: spells you do not have: %s", "%s : sorts que tu n'as pas : %s").formatted(name, missing), false);
            else say(L.t("Spells: %s", "Sorts : %s").formatted(name), true);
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
