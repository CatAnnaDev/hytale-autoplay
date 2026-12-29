package fr.catanna.autoplay.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class EnduranceTest {
    @Test
    void countsStrikesLeft() {
        assertEquals(800, Endurance.strikes(200, 0.25));
        assertEquals(0, Endurance.strikes(0.2, 0.25));
    }

    @Test
    void keepsEnoughToDigBackAfterTheWayDown() {
        int digging = 300;
        assertTrue(Endurance.roundTrip(digging) - digging >= Endurance.wayBack(digging));
    }
}
