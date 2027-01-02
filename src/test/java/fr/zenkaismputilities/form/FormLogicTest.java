package fr.zenkaismputilities.form;

import fr.zenkaismputilities.form.FormLogic.Do;
import fr.zenkaismputilities.form.FormLogic.Form;
import fr.zenkaismputilities.form.FormLogic.Group;
import fr.zenkaismputilities.form.FormLogic.State;
import fr.zenkaismputilities.form.FormLogic.Step;
import fr.zenkaismputilities.form.FormLogic.Want;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class FormLogicTest {
    private static final Form SERAPH = new Form("zenkaigod", "ascended"), X20 = new Form("kaioken", "x20");
    private static final List<String> GOD = List.of("divine", "truegod", "ascended"),
            KAIO = List.of("x2", "x3", "x4", "x10", "x20", "x100");

    private static Group all(List<String> order) {
        return new Group(order, Set.copyOf(order), Set.copyOf(order));
    }

    private static Want full() {
        return new Want(FormLogic.MAX, SERAPH, X20, all(GOD), all(KAIO));
    }

    private static Step next(Want want, State now) {
        return FormLogic.next(want, now, EnumSet.noneOf(Do.class));
    }

    @Test
    public void fromBaseToFullPower() {
        assertEquals(new Step(Do.LIMIT, null), next(full(), new State(0, 50, 100, Form.NONE, Form.NONE)));
        assertEquals(new Step(Do.FORM, SERAPH), next(full(), new State(0, 0, 100, Form.NONE, Form.NONE)));
        assertEquals(new Step(Do.STACK, X20), next(full(), new State(0, 0, 100, SERAPH, Form.NONE)));
        assertEquals(new Step(Do.RELEASE, null), next(full(), new State(0, 0, 100, SERAPH, X20)));
        assertNull(next(full(), new State(100, 0, 100, SERAPH, X20)));
    }

    @Test
    public void zeroLowersTheKiOnceTheFormIsOn() {
        Want want = new Want(FormLogic.ZERO, SERAPH, null, all(GOD), Group.EMPTY);
        assertEquals(new Step(Do.FORM, SERAPH), next(want, new State(80, 50, 100, Form.NONE, Form.NONE)));
        assertEquals(new Step(Do.LOWER, null), next(want, new State(80, 50, 100, SERAPH, Form.NONE)));
        assertNull(next(want, new State(0, 50, 100, SERAPH, Form.NONE)));
        assertNull(FormLogic.next(want, new State(80, 50, 100, SERAPH, Form.NONE), EnumSet.of(Do.LOWER)));
    }

    @Test
    public void theSliderKeepsUnchangedAndZeroApart() {
        for (int ki : new int[]{FormLogic.KEEP, FormLogic.ZERO, 5, 50, FormLogic.MAX}) {
            assertEquals(ki, FormLogic.slid(FormLogic.place(ki, 100), 100));
        }
        assertEquals(-5, FormLogic.place(FormLogic.KEEP, 100));
        assertEquals(0, FormLogic.target(FormLogic.ZERO, 100));
    }

    @Test
    public void sameGroupClimbsOrDescends() {
        assertEquals(Do.STACK, next(full(), new State(0, 0, 100, SERAPH, new Form("kaioken", "x10"))).what());
        assertEquals(Do.DESCEND, next(full(), new State(0, 0, 100, SERAPH, new Form("kaioken", "x100"))).what());
        Want first = new Want(0, new Form("zenkaigod", "divine"), null, all(GOD), Group.EMPTY);
        assertEquals(Do.DESCEND, next(first, new State(0, 0, 100, SERAPH, Form.NONE)).what());
    }

    @Test
    public void lowMasteryStartsLowerAndClimbs() {
        Want want = new Want(0, null, X20, Group.EMPTY, new Group(KAIO, Set.copyOf(KAIO), Set.of("x2", "x3")));
        assertEquals(new Step(Do.STACK, new Form("kaioken", "x3")), next(want, new State(0, 0, 100, Form.NONE, Form.NONE)));
    }

    @Test
    public void lockedFormHasNoTarget() {
        Want want = new Want(0, SERAPH, null, new Group(GOD, Set.of("divine"), Set.of("divine")), Group.EMPTY);
        assertEquals(new Step(Do.FORM, null), next(want, new State(0, 0, 100, Form.NONE, Form.NONE)));
        assertNull(FormLogic.next(want, new State(0, 0, 100, Form.NONE, Form.NONE), EnumSet.of(Do.FORM)));
    }

    @Test
    public void baseFormAndOtherStackGroup() {
        Want base = new Want(0, Form.NONE, Form.NONE, Group.EMPTY, Group.EMPTY);
        assertEquals(Do.DESCEND, next(base, new State(0, 0, 100, SERAPH, X20)).what());
        assertNull(next(base, new State(0, 0, 100, Form.NONE, Form.NONE)));
        assertEquals(Do.DESCEND, next(full(), new State(0, 0, 100, SERAPH, new Form("ultimate", "ultimate"))).what());
    }

    @Test
    public void kiIsLimitedToTheChoice() {
        assertEquals(0, FormLogic.limit(FormLogic.MAX, 85));
        assertEquals(0, FormLogic.limit(100, 85));
        assertEquals(40, FormLogic.limit(42, 100));
        Want half = new Want(50, null, null, Group.EMPTY, Group.EMPTY);
        assertEquals(Do.LIMIT, next(half, new State(100, 0, 100, SERAPH, X20)).what());
        assertNull(next(half, new State(50, 50, 100, SERAPH, X20)));
        assertNull(next(new Want(0, null, null, Group.EMPTY, Group.EMPTY), new State(3, 20, 100, SERAPH, X20)));
    }

    @Test
    public void formIds() {
        assertEquals(SERAPH, Form.of("zenkaigod:ascended"));
        assertEquals("zenkaigod:ascended", SERAPH.id());
        assertEquals(Form.NONE, Form.of("cassé"));
        assertEquals(Form.NONE, Form.of(null));
    }

    @Test
    public void tooPoorGoesThroughBaseForm() {
        Want angel = new Want(FormLogic.MAX, new Form("ascensao", "arcanjo"), Form.NONE, all(List.of("querubim", "serafim", "arcanjo")),
                Group.EMPTY);
        State now = new State(100, 0, 100, SERAPH, Form.NONE);
        assertEquals(Do.FORM, FormLogic.next(angel, now, EnumSet.noneOf(Do.class), false).what());
        assertEquals(Do.DESCEND, FormLogic.next(angel, now, EnumSet.noneOf(Do.class), true).what());
        assertEquals(Do.FORM, FormLogic.next(angel, now, EnumSet.of(Do.DESCEND), true).what());
        assertEquals(Do.FORM, FormLogic.next(angel, new State(100, 0, 100, Form.NONE, Form.NONE), EnumSet.noneOf(Do.class), true).what());
    }

    @Test
    public void answerIgnoresRisingKi() {
        State base = new State(0, 0, 100, Form.NONE, Form.NONE), more = new State(40, 0, 100, Form.NONE, Form.NONE);
        assertEquals(false, FormLogic.answered(Do.FORM, base, more));
        assertEquals(true, FormLogic.answered(Do.RELEASE, base, more));
        assertEquals(new Form("kaioken", "x20"),
                FormLogic.gives(new Step(Do.STACK, X20), new State(0, 0, 100, SERAPH, new Form("kaioken", "x10")), all(KAIO)));
    }

    /** Two players with the same forms, read in another order, must understand each other. */
    @Test
    public void appearanceHasTheSameNumberForEveryone() {
        List<String> one = FormLogic.looks(List.of("supersaiyan:supersaiyan", "oozaru:oozaru", "oozaru:supersaiyan4", "godforms:ssjblue"), false),
                two = FormLogic.looks(List.of("godforms:ssjblue", "oozaru:supersaiyan4", "supersaiyan:supersaiyan", "oozaru:goldenoozaru"), false);
        // Ultimate comes after the others: a player with an older version still sees the right body for them.
        List<String> more = FormLogic.looks(List.of("godforms:ssjblue", "oozaru:supersaiyan4", "supersaiyan:supersaiyan"), true);
        assertEquals(one, more.subList(0, one.size()));
        assertEquals("ultimate:ultimate", more.get(one.size()));
        assertEquals("", FormLogic.look(FormLogic.number("ultimate:ultimate", more), one));
        assertEquals(one, two);
        assertEquals(3, one.size());
        for (String id : one) assertEquals(id, FormLogic.look(FormLogic.number(id, one), two));
        assertEquals(FormLogic.BASE, FormLogic.look(FormLogic.number(FormLogic.BASE, one), two));
        assertEquals(0, FormLogic.number("", one));
        assertEquals(0, FormLogic.number("pureforms:kid", one));
        assertEquals("", FormLogic.look(0, one));
        assertEquals("", FormLogic.look(40, one));
    }
}
