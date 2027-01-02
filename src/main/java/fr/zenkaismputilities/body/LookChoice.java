package fr.zenkaismputilities.body;

import java.util.Locale;
import java.util.Map;

/** Which look is worn: the one of a form preset until the next transformation, then the one of the form, then the one of the base form. */
final class LookChoice {
    private LookChoice() {}

    static String key(String form) {
        return form.toLowerCase(Locale.ROOT);
    }

    /** form, stack: "group:form", empty for none. What is put on top of a form goes first. */
    static <T> T of(T preset, Map<String, T> forms, String form, String stack, T base) {
        if (preset != null) return preset;
        T own = forms.get(key(stack));
        if (own == null) own = forms.get(key(form));
        return own == null ? base : own;
    }
}
