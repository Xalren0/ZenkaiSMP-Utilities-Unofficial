package fr.zenkaismputilities;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Présets de skins : noms, ordre et prochaine action, sans Minecraft. */
final class PresetLogic {
    private PresetLogic() {}

    static final int MAX = 24, MAX_NAME = 24, MAX_ID = 64;
    static final String HEAD = "head", BACK = "back", SHOULDER = "shoulder", HALO = "halo", CAPE = "cape", AURA = "aura", WEAPON = "weapon";
    /** Portés sur le serveur, dans l'ordre où ils sont changés. L'arme en dernier : elle doit être en main. */
    static final List<String> WORN = List.of(CAPE, HEAD, BACK, SHOULDER, HALO, AURA, WEAPON);
    /** Réglages de l'onglet Skins, gardés avec le préset. */
    static final String CHAMPA = "champa", NO_MASK = "nomask";
    private static final Set<String> KNOWN = Set.of(HEAD, BACK, SHOULDER, HALO, CAPE, AURA, WEAPON, CHAMPA, NO_MASK);
    /** Début de l'identifiant d'une aura 3D de DragonMineZ, gratuite et réglée sur le PC. */
    static final String FREE_3D = "3d:";

    private static final Pattern PIECE = Pattern.compile("^(.+?)(?:_armor)?_(helmet|head|chestplate|chest|leggings|legs|boots)$");
    private static final Pattern NAMED = Pattern.compile("^(.*?)\\s*\\(([^()]+)\\)\\s*$");
    /** « Chesplate » et « Chesptlate » sont écrits ainsi dans DragonMineZ. */
    private static final Pattern PART = Pattern.compile("(?i)\\s+(che[a-z]*late|helmet|turban|leggings|boots|pants)$");

    /** « Plastron de l'Armure Saiyan », « Peto de la Armadura » : seule la tenue compte. */
    private static final Pattern FIRST_PART = Pattern.compile("(?i)^(?:plastron|casque|turban|peto|casco)\\s+(?:de la\\s+|de l['’]|de los\\s+|de las\\s+|del\\s+|des\\s+|du\\s+|de\\s+|d['’])?");

    record Step(String slot, String from, String to) {}

    record Name(String title, String detail) {}

    static boolean slot(String slot) {
        return slot != null && (KNOWN.contains(slot) || LookLogic.SLOTS.contains(slot) || OutfitPack.slot(slot));
    }

    /** Prochain emplacement à changer, ou null si tout est en place. Un emplacement absent du préset n'est pas touché. */
    static Step next(Map<String, String> wanted, Map<String, String> worn, Set<String> skipped) {
        for (String slot : WORN) {
            String to = wanted.get(slot);
            if (to == null || skipped.contains(slot)) continue;
            String from = worn.getOrDefault(slot, "");
            if (!to.equals(from)) return new Step(slot, from, to);
        }
        return null;
    }

    /** Prochain emplacement de sort à changer, ou -1. Un emplacement vide du préset n'est pas touché : le menu DragonMineZ ne sait pas le vider. */
    static int nextSpell(String[] now, List<String> wanted, Set<String> skipped) {
        for (int i = 0; i < now.length && i < wanted.size(); i++) {
            String id = wanted.get(i);
            if (!id.isEmpty() && !skipped.contains(id) && !id.equals(now[i])) return i;
        }
        return -1;
    }

    static String clean(String name) {
        if (name == null) return "";
        String trimmed = name.replace('\u00a7', ' ').strip().replaceAll("\\s+", " ");
        return trimmed.length() > MAX_NAME ? trimmed.substring(0, MAX_NAME).strip() : trimmed;
    }

    /** Place du préset de ce nom, sans tenir compte des majuscules, ou -1. */
    static int find(List<String> names, String name) {
        String wanted = clean(name).toLowerCase(Locale.ROOT);
        for (int i = 0; i < names.size(); i++) if (names.get(i).toLowerCase(Locale.ROOT).equals(wanted)) return i;
        return -1;
    }

    /** Premier nom libre : « Préset 1 », « Préset 2 »... */
    static String free(List<String> names, String base) {
        for (int i = 1; ; i++) {
            String name = base + " " + i;
            if (find(names, name) < 0) return name;
        }
    }

    /** Préset suivant ; le premier si le dernier utilisé n'existe plus. */
    static int after(List<String> names, String last) {
        return names.isEmpty() ? -1 : (find(names, last) + 1) % names.size();
    }

    /** Vrai si ce qui est porté correspond déjà au préset. */
    static boolean same(Map<String, String> wanted, Map<String, String> worn) {
        for (Map.Entry<String, String> e : wanted.entrySet()) {
            if (!Objects.equals(e.getValue(), worn.getOrDefault(e.getKey(), ""))) return false;
        }
        return true;
    }

    /** { ensemble, pièce } d'un objet d'armure, ou null. */
    static String[] piece(String path) {
        Matcher m = PIECE.matcher(path);
        if (!m.matches()) return null;
        // La combinaison spatiale de ZenkaiExtra écrit head, chest et legs.
        String part = switch (m.group(2)) {
            case "head" -> "helmet";
            case "chest" -> "chestplate";
            case "legs" -> "leggings";
            default -> m.group(2);
        };
        return new String[]{m.group(1), part};
    }

    /** « Saiyan Armor Chestplate (Vegeta - Namek) » : le personnage d'abord, la tenue en dessous. */
    static Name name(String full) {
        String text = full.strip(), who = "";
        Matcher m = NAMED.matcher(text);
        if (m.matches() && !m.group(1).isEmpty()) {
            text = m.group(1);
            who = m.group(2).strip();
        }
        String outfit = FIRST_PART.matcher(PART.matcher(text).replaceFirst("")).replaceFirst("");
        if (!outfit.isEmpty()) outfit = Character.toUpperCase(outfit.charAt(0)) + outfit.substring(1);
        return who.isEmpty() ? new Name(outfit, "") : new Name(who, outfit);
    }

    private static final Pattern NOT_WORD = Pattern.compile("[^\\p{L}\\p{N}]+");
    private static final Set<String> VAGUE = Set.of("", "set", "armor", "outfit", "the", "chestplate", "chesptlate", "chesplate");

    private static Set<String> words(String name) {
        Set<String> words = new HashSet<>(List.of(NOT_WORD.split(name.toLowerCase(Locale.ROOT))));
        words.removeAll(VAGUE);
        return words;
    }

    /** « Broly Control Jewelry Set » de la boutique est « Control Jewelry Set (Broly) » de l'inventaire. */
    static boolean sameOutfit(String sold, String known) {
        Set<String> words = words(sold);
        return !words.isEmpty() && words.equals(words(known));
    }
}
