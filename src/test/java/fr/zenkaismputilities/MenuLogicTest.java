package fr.zenkaismputilities;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class MenuLogicTest {
    private static final int[][] BASE = {{0, 1, 9}, {2, 4}, {5}};
    private static final List<List<Integer>> START = List.of(List.of(0, 1, 9), List.of(2, 4), List.of(5));

    @Test
    public void movesInsideAndBetweenCategories() {
        assertEquals(List.of(List.of(1, 9, 0), List.of(2, 4), List.of(5)), MenuLogic.move(START, 0, 0, 3));
        assertEquals(List.of(List.of(9, 0, 1), List.of(2, 4), List.of(5)), MenuLogic.move(START, 9, 0, 0));
        assertEquals(List.of(List.of(0, 9), List.of(2, 1, 4), List.of(5)), MenuLogic.move(START, 1, 1, 1));
        assertEquals(START, MenuLogic.move(START, 1, 0, 1));
        assertEquals(START, MenuLogic.move(START, 1, 0, 2));
    }

    @Test
    public void lastTabOfACategoryStays() {
        assertEquals(START, MenuLogic.move(START, 5, 0, 0));
        assertEquals(START, MenuLogic.move(START, 77, 0, 0));
    }

    @Test
    public void repairsASavedOrder() {
        assertEquals(START, MenuLogic.clean(null, BASE));
        assertEquals(START, MenuLogic.clean(List.of(), BASE));
        // Inconnu, double, vide, et un onglet qui n'existait pas encore : à la fin de sa catégorie.
        assertEquals(List.of(List.of(4, 0, 9), List.of(2), List.of(1, 5)),
                MenuLogic.clean(Arrays.asList(Arrays.asList(4, 77, null, 0, 4), null, List.of(1)), BASE));
        assertEquals(START, MenuLogic.clean(List.of(List.of(0, 1, 9, 2, 4)), BASE));
        assertTrue(MenuLogic.original(MenuLogic.clean(null, BASE), BASE));
    }
}
