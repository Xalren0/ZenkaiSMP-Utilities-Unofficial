package fr.zenkaismputilities;

import fr.zenkaismputilities.PartyLogic.Act;
import fr.zenkaismputilities.PartyLogic.Kind;
import fr.zenkaismputilities.PartyLogic.View;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.*;

/** Une party n'est reformée qu'avec de vrais compagnons, et jamais en insistant. */
public class PartyLogicTest {
    private static final View ALONE = new View(null, "", List.of(), List.of("Goku")), EMPTY = new View(null, "", List.of(), List.of());
    private static final View MINE = new View("p1", "Bulma", List.of("Goku"), List.of("Goku"));

    /** Le joueur est le chef, Goku l'a rejoint, puis tout le monde change de lobby. */
    private static PartyLogic together() {
        PartyLogic party = new PartyLogic("Bulma");
        party.arrive(0);
        assertNull(party.line("[DMZ-Party] Goku joined the party!", 1_000));
        assertNull(party.update(2_000, MINE, true));
        party.arrive(10_000);
        return party;
    }

    private static Act run(PartyLogic party, View view, long from, long to, boolean acts) {
        for (long now = from; now <= to; now += 500) {
            Act act = party.update(now, view, acts);
            if (act != null) return act;
        }
        return null;
    }

    @Test
    public void theLeaderInvitesAgain() {
        PartyLogic party = together();
        assertNull("le lobby n'a pas fini d'envoyer", run(party, ALONE, 10_000, 13_500, true));
        assertEquals(new Act(Kind.INVITE, "Goku"), run(party, ALONE, 14_000, 16_000, true));
        assertNull("une invitation dure une minute", run(party, ALONE, 16_500, 70_000, true));
        assertEquals(Kind.INVITE, run(party, ALONE, 70_000, 90_000, true).kind());
        assertEquals(Kind.STUCK, run(party, ALONE, 90_000, 160_000, true).kind());
        assertNull(run(party, ALONE, 160_000, 400_000, true));
    }

    @Test
    public void staysQuiet() {
        assertNull("donjon", run(together(), ALONE, 10_000, 60_000, false));
        assertNull("compagnon absent", run(together(), EMPTY, 10_000, 60_000, true));
        PartyLogic party = together();
        party.line("[DMZ-Party] You left the party", 10_500);
        assertNull("parti exprès", run(party, ALONE, 11_000, 60_000, true));
        party = together();
        party.line("[DMZ-Party] Goku left the party", 10_500);
        assertFalse(party.knows("Goku"));
    }

    @Test
    public void acceptsOnlyCompanions() {
        PartyLogic party = together();
        assertEquals("Goku", party.line("[DMZ-Party] You have been invited to join Goku's party", 11_000));
        assertNull(party.line("[DMZ-Party] You have been invited to join Frieza's party", 11_000));
        assertNull(party.line("<Goku> [DMZ-Party] You have been invited to join Goku's party", 11_000));
    }

    @Test
    public void leavesOnlyAnOldParty() {
        View old = new View("p9", "Frieza", List.of("Frieza"), List.of("Goku"));
        assertEquals(Kind.LEAVE, run(together(), old, 10_000, 20_000, true).kind());
    }
}
