package fr.zenkaismputilities.body;

import fr.zenkaismputilities.core.Kept;
import fr.zenkaismputilities.core.Section;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Tattoos and beards. */
public final class BodySettings extends Section {
    /** What is seen of the other players. */
    public static final int ALL = 0, NO_DRAWINGS = 1, NOTHING = 2;
    /** Forms with their own look, for one account. */
    static final int FORMS = 64;

    /** Per account: the look, and the player's own drawing (Drawing, in Base64). */
    @Kept
    public Map<String, BodyLook> bodyLooks = new HashMap<>();
    /** Per account, then per form ("group:form" in small letters): its own look. */
    @Kept
    public Map<String, Map<String, BodyLook>> bodyForms = new HashMap<>();
    /** Look of the base form before an outfit preset replaced it. */
    @Kept
    public Map<String, BodyLook> bodyBefore = new HashMap<>();
    @Kept
    public Map<String, String> bodyDrawings = new HashMap<>();
    /** Beard made by the player (Lock). */
    @Kept
    public Map<String, String> bodyBeards = new HashMap<>();
    public int bodyOthers = ALL;
    /** Players whose tattoos and beard are not shown: identifier, then name. */
    @Kept
    public Map<String, String> bodyMuted = new HashMap<>();

    @Override
    public void sanitize() {
        if (bodyLooks == null) bodyLooks = new HashMap<>();
        if (bodyDrawings == null) bodyDrawings = new HashMap<>();
        if (bodyBeards == null) bodyBeards = new HashMap<>();
        if (bodyMuted == null) bodyMuted = new HashMap<>();
        bodyLooks.values().removeIf(Objects::isNull);
        bodyLooks.values().forEach(BodyLook::clean);
        if (bodyForms == null) bodyForms = new HashMap<>();
        if (bodyBefore == null) bodyBefore = new HashMap<>();
        bodyForms.values().removeIf(Objects::isNull);
        for (Map<String, BodyLook> forms : bodyForms.values()) {
            forms.values().removeIf(Objects::isNull);
            forms.values().forEach(BodyLook::clean);
        }
        bodyBefore.values().removeIf(Objects::isNull);
        bodyBefore.values().forEach(BodyLook::clean);
        bodyDrawings.values().removeIf(text -> points(text) == null);
        bodyBeards.values().removeIf(text -> locks(text) == null);
        bodyMuted.values().removeIf(Objects::isNull);
        bodyOthers = clamp(bodyOthers, ALL, NOTHING);
    }

    private static byte[] bytes(String text) {
        try {
            return text == null ? null : Base64.getDecoder().decode(text);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** Null for a damaged text. */
    static byte[] points(String text) {
        byte[] points = bytes(text);
        return points != null && points.length == Drawing.BYTES ? points : null;
    }

    static List<Lock> locks(String text) {
        return Lock.read(bytes(text));
    }

    /** Look kept in a preset; null for a preset without one, or a damaged text. */
    static BodyLook look(String text) {
        return BodyLook.read(bytes(text));
    }

    static String text(byte[] bytes) {
        return Base64.getEncoder().encodeToString(bytes);
    }
}
