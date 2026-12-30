package fr.zenkaismputilities;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * Tenues ajoutées par une autre construction du mod. Elle les annonce dans le fichier outfits.txt du jar (le nom de sa classe) ;
 * sans ce fichier, il n'y en a pas et rien ne s'affiche.
 */
public abstract class OutfitPack {
    /** null : aucune tenue ajoutée. */
    static final OutfitPack ADDED = find();

    /** Emplacement dans les présets, et début du nom des cartes et des images. */
    protected abstract String key();

    /** Tenues numérotées de 1 à ce nombre, avant celle de Champa. */
    protected abstract int count();

    /** Tenue choisie, 0 : aucune. */
    protected abstract int chosen();

    protected abstract void choose(int outfit);

    protected abstract boolean allowed();

    protected abstract void tick();

    protected abstract String section();

    protected abstract String title();

    protected abstract String help();

    protected abstract String locked();

    protected abstract String name(int outfit);

    protected abstract String card(int outfit);

    private static OutfitPack find() {
        try (InputStream in = OutfitPack.class.getResourceAsStream("/outfits.txt")) {
            if (in == null) return null;
            String type = new String(in.readAllBytes(), StandardCharsets.UTF_8).strip();
            return (OutfitPack) Class.forName(type).getDeclaredConstructor().newInstance();
        } catch (Exception | LinkageError e) {
            ZenkaiSMPUtilities.LOGGER.warn("Added outfits not readable", e);
            return null;
        }
    }

    /** Tenue portée par le joueur, ou 0. */
    static int worn() {
        return ADDED != null && ADDED.allowed() ? ADDED.chosen() : 0;
    }

    static boolean slot(String slot) {
        return ADDED != null && ADDED.key().equals(slot);
    }

    static boolean known(int outfit) {
        return ADDED != null && outfit >= 1 && outfit <= ADDED.count();
    }

    /** Numéro écrit dans un préset, ou 0. */
    static int number(String text) {
        try {
            int outfit = Integer.parseInt(text);
            return known(outfit) ? outfit : 0;
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** Numéro de la tenue derrière une carte d'armure de la garde-robe, ou 0. */
    static int card(String id) {
        return ADDED != null && id.startsWith(ADDED.key()) ? number(id.substring(ADDED.key().length())) : 0;
    }
}
