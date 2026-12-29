package fr.catanna.autoplay.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class LeapTest {
    private static final float TICK = 0.05f;

    @Test
    void theBlowIsTimedOnTheFall() {
        Leap leap = new Leap(64);
        assertEquals(0.5, leap.left(), 1e-9);
        leap.rise(TICK, 65);
        leap.rise(TICK, 66);
        assertEquals(0.5, leap.left(), 1e-9);
        leap.rise(TICK, 65.5);
        assertEquals(0.15, leap.left(), 1e-6);
        leap.rise(TICK, 65);
        assertTrue(leap.left() < 0.15);
    }

    @Test
    void onceLandedTheBlowIsSpent() {
        Leap leap = new Leap(64);
        leap.rise(TICK, 65.5);
        leap.rise(TICK, 64);
        assertTrue(leap.left() < 0);
        leap.rise(TICK, 64);
        assertTrue(leap.left() < 0);
        leap.ground(64);
        assertEquals(0.5, leap.left(), 1e-9);
    }
}
