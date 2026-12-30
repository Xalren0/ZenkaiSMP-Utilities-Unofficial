package fr.zenkaismputilities;

import java.util.List;
import java.util.Set;

/** Présets de transformation : prochaine action à demander, sans Minecraft. */
final class FormLogic {
    private FormLogic() {}

    /** Ki d'un préset : au maximum du joueur, ou laissé tel quel. */
    static final int MAX = -1, KEEP = 0;

    enum Do { LIMIT, FORM, STACK, DESCEND, RELEASE }

    /** Une forme et son groupe ; les deux vides : aucune. */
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

    /** Groupe de la forme voulue : ses formes dans l'ordre, celles débloquées, et celles qu'on peut choisir directement. */
    record Group(List<String> order, Set<String> unlocked, Set<String> direct) {
        static final Group EMPTY = new Group(List.of(), Set.of(), Set.of());

        int at(String name) {
            for (int i = 0; i < order.size(); i++) if (order.get(i).equalsIgnoreCase(name)) return i;
            return -1;
        }

        /** Vrai si on peut monter une par une de la place from (non comprise) à la place to. */
        boolean climbs(int from, int to) {
            for (int i = from + 1; i <= to; i++) if (!unlocked.contains(order.get(i))) return false;
            return true;
        }
    }

    record State(int release, int limit, int max, Form form, Form stack) {}

    /** form et stack à null : ne pas y toucher. */
    record Want(int ki, Form form, Form stack, Group forms, Group stacks) {}

    /** select : forme à choisir avant de se transformer. */
    record Step(Do what, Form select) {}

    /** Limite de Ki à régler ; 0 : aucune. DragonMineZ ne connaît que les multiples de 5. */
    static int limit(int ki, int max) {
        return ki == MAX || ki >= max ? 0 : Math.max(5, ki / 5 * 5);
    }

    static int target(int ki, int max) {
        int limit = limit(ki, max);
        return limit == 0 ? max : limit;
    }

    /** Vrai si la réponse attendue est arrivée : le Ki qui monte pendant une charge ne compte pas pour une forme. */
    static boolean answered(Do what, State before, State now) {
        return switch (what) {
            case FORM, STACK, DESCEND -> !before.form.same(now.form) || !before.stack.same(now.stack);
            case LIMIT -> before.limit != now.limit;
            case RELEASE -> before.release != now.release;
        };
    }

    /** Forme que donnera vraiment la transformation demandée : dans le même groupe, toujours la suivante. */
    static Form gives(Step step, State now, Group group) {
        Form active = step.what == Do.STACK ? now.stack : now.form;
        if (active.none() || !active.group.equalsIgnoreCase(step.select.group)) return step.select;
        int next = group.at(active.name) + 1;
        return next > 0 && next < group.order.size() ? new Form(active.group, group.order.get(next)) : step.select;
    }

    static Step next(Want want, State now, Set<Do> skipped) {
        return next(want, now, skipped, false, false);
    }

    /**
     * Prochaine action, ou null si tout est en place. Une action de skipped a déjà échoué.
     * poor : pas assez d'énergie pour changer de forme d'ici ; depuis la forme de base, c'est gratuit.
     * slow : la transformation devra être chargée ; le Ki passe alors devant.
     */
    static Step next(Want want, State now, Set<Do> skipped, boolean poor, boolean slow) {
        // La limite d'abord : une transformation chargée à la main fait aussi monter le Ki.
        if (want.ki != KEEP && now.limit != limit(want.ki, now.max) && !skipped.contains(Do.LIMIT)) return new Step(Do.LIMIT, null);
        boolean release = want.ki != KEEP && now.release < target(want.ki, now.max) && !skipped.contains(Do.RELEASE);
        if (slow && release) return new Step(Do.RELEASE, null);
        // Les formes avant le Ki : elles coûtent d'autant plus que le Ki est haut.
        if (want.form != null && !want.form.same(now.form) && !skipped.contains(Do.FORM)) {
            // DragonMineZ enlève toujours le Kaioken avant la forme : il est remis ensuite.
            Step step = toward(Do.FORM, want.form, now.form, want.forms, poor && !skipped.contains(Do.DESCEND));
            if (step == null || !skipped.contains(step.what)) return step == null ? new Step(Do.FORM, null) : step;
        }
        if (want.stack != null && !want.stack.same(now.stack) && !skipped.contains(Do.STACK)) {
            Step step = toward(Do.STACK, want.stack, now.stack, want.stacks, true);
            if (step == null || !skipped.contains(step.what)) return step == null ? new Step(Do.STACK, null) : step;
        }
        return release ? new Step(Do.RELEASE, null) : null;
    }

    /** Null : forme pas débloquée, aucun chemin. */
    private static Step toward(Do what, Form wanted, Form active, Group group, boolean leaveFirst) {
        if (wanted.none()) return new Step(Do.DESCEND, null);
        int to = group.at(wanted.name);
        if (to < 0) return null;
        if (!active.none() && active.group.equalsIgnoreCase(wanted.group)) {
            int from = group.at(active.name);
            // Dans le même groupe, se transformer donne toujours la forme suivante, quelle que soit celle choisie.
            return from >= 0 && from < to && group.climbs(from, to) ? new Step(what, wanted) : new Step(Do.DESCEND, null);
        }
        int start = to;
        while (start >= 0 && !group.direct.contains(group.order.get(start))) start--;
        if (start < 0 || !group.climbs(start, to)) return null;
        // Un autre Kaioken déjà actif : DragonMineZ resterait dans son groupe. Une forme : trop chère d'ici.
        if (!active.none() && leaveFirst) return new Step(Do.DESCEND, null);
        return new Step(what, new Form(wanted.group, group.order.get(start)));
    }
}
