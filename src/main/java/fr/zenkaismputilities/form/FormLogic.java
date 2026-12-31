package fr.zenkaismputilities.form;

import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Transformation presets: next action to request, without Minecraft. */
final class FormLogic {
    private FormLogic() {}

    /** Ki of a preset: at the player's maximum, or left as is. */
    static final int MAX = -1, KEEP = 0;

    // ------------------------------------------------------------------ appearance (FormLook)

    /** Body of the base form, over any form. */
    static final String BASE = "base";

    /** The great apes and the base form of androids are no body to exchange. */
    static boolean replaceable(String form) {
        return !form.toLowerCase(Locale.ROOT).contains("ozaru") && !form.equalsIgnoreCase("androidbase");
    }

    /** Forms that can be chosen, in an order that does not depend on the file they come from. */
    static List<String> looks(List<String> ids) {
        return ids.stream().filter(id -> replaceable(id.substring(id.indexOf(':') + 1))).distinct().sorted().toList();
    }

    /** Number of a choice for the message to the others: 0 for the real form or an unknown one, 1 for the base form, then the forms. */
    static int number(String id, List<String> looks) {
        return id.isEmpty() ? 0 : id.equals(BASE) ? 1 : looks.contains(id) ? looks.indexOf(id) + 2 : 0;
    }

    static String look(int number, List<String> looks) {
        return number == 1 ? BASE : number >= 2 && number - 2 < looks.size() ? looks.get(number - 2) : "";
    }

    enum Do { LIMIT, FORM, STACK, DESCEND, RELEASE }

    /** A form and its group; both empty: none. */
    record Form(String group, String name) {
        static final Form NONE = new Form("", "");

        boolean none() {
            return name.isEmpty();
        }

        boolean same(Form other) {
            return group.equalsIgnoreCase(other.group) && name.equalsIgnoreCase(other.name);
        }

        String id() {
            return none() ? "" : group + ":" + name;
        }

        static Form of(String id) {
            int cut = id == null ? -1 : id.indexOf(':');
            return cut <= 0 || cut == id.length() - 1 ? NONE : new Form(id.substring(0, cut), id.substring(cut + 1));
        }
    }

    /** Group of the wanted form: its forms in order, the unlocked ones, and those that can be chosen directly. */
    record Group(List<String> order, Set<String> unlocked, Set<String> direct) {
        static final Group EMPTY = new Group(List.of(), Set.of(), Set.of());

        int at(String name) {
            for (int i = 0; i < order.size(); i++) if (order.get(i).equalsIgnoreCase(name)) return i;
            return -1;
        }

        /** True when one can climb one by one from place from (excluded) to place to. */
        boolean climbs(int from, int to) {
            for (int i = from + 1; i <= to; i++) if (!unlocked.contains(order.get(i))) return false;
            return true;
        }
    }

    record State(int release, int limit, int max, Form form, Form stack) {}

    /** form and stack null: leave them alone. */
    record Want(int ki, Form form, Form stack, Group forms, Group stacks) {}

    /** select: form to choose before transforming. */
    record Step(Do what, Form select) {}

    /** Ki limit to set; 0: none. DragonMineZ only knows multiples of 5. */
    static int limit(int ki, int max) {
        return ki == MAX || ki >= max ? 0 : Math.max(5, ki / 5 * 5);
    }

    static int target(int ki, int max) {
        int limit = limit(ki, max);
        return limit == 0 ? max : limit;
    }

    /** True when the expected answer has arrived: Ki rising during a charge does not count for a form. */
    static boolean answered(Do what, State before, State now) {
        return switch (what) {
            case FORM, STACK, DESCEND -> !before.form.same(now.form) || !before.stack.same(now.stack);
            case LIMIT -> before.limit != now.limit;
            case RELEASE -> before.release != now.release;
        };
    }

    /** Form the requested transformation will really give: within the same group, always the next one. */
    static Form gives(Step step, State now, Group group) {
        Form active = step.what == Do.STACK ? now.stack : now.form;
        if (active.none() || !active.group.equalsIgnoreCase(step.select.group)) return step.select;
        int next = group.at(active.name) + 1;
        return next > 0 && next < group.order.size() ? new Form(active.group, group.order.get(next)) : step.select;
    }

    static Step next(Want want, State now, Set<Do> skipped) {
        return next(want, now, skipped, false);
    }

    /**
     * Next action, or null when everything is in place. An action in skipped has already failed. poor: not enough energy to change form
     * from here; from the base form, it is free.
     */
    static Step next(Want want, State now, Set<Do> skipped, boolean poor) {
        // The limit first: a transformation charged by hand also raises the Ki.
        if (want.ki != KEEP && now.limit != limit(want.ki, now.max) && !skipped.contains(Do.LIMIT)) return new Step(Do.LIMIT, null);
        boolean release = want.ki != KEEP && now.release < target(want.ki, now.max) && !skipped.contains(Do.RELEASE);
        // Forms before the Ki: the higher the Ki, the more they cost.
        if (want.form != null && !want.form.same(now.form) && !skipped.contains(Do.FORM)) {
            // DragonMineZ always removes the Kaioken before the form: it is put back afterwards.
            Step step = toward(Do.FORM, want.form, now.form, want.forms, poor && !skipped.contains(Do.DESCEND));
            if (step == null || !skipped.contains(step.what)) return step == null ? new Step(Do.FORM, null) : step;
        }
        if (want.stack != null && !want.stack.same(now.stack) && !skipped.contains(Do.STACK)) {
            Step step = toward(Do.STACK, want.stack, now.stack, want.stacks, true);
            if (step == null || !skipped.contains(step.what)) return step == null ? new Step(Do.STACK, null) : step;
        }
        return release ? new Step(Do.RELEASE, null) : null;
    }

    /** Null: form not unlocked, no path. */
    private static Step toward(Do what, Form wanted, Form active, Group group, boolean leaveFirst) {
        if (wanted.none()) return new Step(Do.DESCEND, null);
        int to = group.at(wanted.name);
        if (to < 0) return null;
        if (!active.none() && active.group.equalsIgnoreCase(wanted.group)) {
            int from = group.at(active.name);
            // Within the same group, transforming always gives the next form, whichever one is chosen.
            return from >= 0 && from < to && group.climbs(from, to) ? new Step(what, wanted) : new Step(Do.DESCEND, null);
        }
        int start = to;
        while (start >= 0 && !group.direct.contains(group.order.get(start))) start--;
        if (start < 0 || !group.climbs(start, to)) return null;
        // Another Kaioken already active: DragonMineZ would stay in its group. A form: too expensive from here.
        if (!active.none() && leaveFirst) return new Step(Do.DESCEND, null);
        return new Step(what, new Form(wanted.group, group.order.get(start)));
    }
}
