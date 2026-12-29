package fr.catanna.autoplay.behavior;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class LeisureTest {
    @Test
    void aHouseStartsOnlyWithTimeAndSurplus() {
        assertTrue(new Leisure(2, 8, false, 10, 80, 20, 10, true, true, true, false).begins());
        assertFalse(new Leisure(1, 8, false, 10, 80, 20, 10, true, true, true, false).begins());
        assertFalse(new Leisure(2, 16, false, 10, 80, 20, 10, true, true, true, false).begins());
        assertFalse(new Leisure(2, 8, false, 90, 80, 20, 10, true, true, true, false).begins());
        assertFalse(new Leisure(2, 8, false, 10, 10, 20, 10, true, true, true, false).begins());
        assertFalse(new Leisure(2, 8, false, 10, 80, 2, 10, true, true, true, false).begins());
        assertFalse(new Leisure(2, 8, false, 10, 80, 20, 1, true, true, true, false).begins());
        assertFalse(new Leisure(2, 8, false, 10, 80, 20, 10, true, true, false, false).begins());
        assertTrue(new Leisure(2, 8, false, 10, 80, 20, 10, true, true, false, false).continues());
    }

    @Test
    void dangerNightAndTravelSuspendTheWork() {
        assertTrue(new Leisure(0, 17, false, 90, 0, 0, 0, true, true, true, false).continues());
        assertFalse(new Leisure(2, 8, true, 10, 80, 20, 10, true, true, true, false).continues());
        assertFalse(new Leisure(2, 8, false, 10, 80, 20, 10, false, true, true, false).continues());
        assertFalse(new Leisure(2, 8, false, 10, 80, 20, 10, true, false, true, false).continues());
        assertFalse(new Leisure(2, 8, false, 10, 80, 20, 10, true, true, true, true).continues());
    }

    @Test
    void aMissingStockIsFetchedInTheMorningAndNamed() {
        Leisure poor = new Leisure(2, 8, false, 90, 45, 4, 10, true, true, true, false);
        assertFalse(poor.begins());
        assertTrue(poor.eager());
        assertEquals("manque 15 pierres ou terre, manque 8 troncs, loin de l'etabli", poor.obstacle());
        assertFalse(new Leisure(2, 16, false, 10, 45, 4, 10, true, true, true, false).eager());
        assertEquals("apres le cuivre", new Leisure(1, 8, false, 90, 45, 4, 10, true, true, true, false).obstacle());
        assertEquals("", new Leisure(2, 8, false, 10, 80, 20, 10, true, true, true, false).obstacle());
    }
}
