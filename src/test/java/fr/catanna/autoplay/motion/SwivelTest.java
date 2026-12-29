package fr.catanna.autoplay.motion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SwivelTest {
    private static final double TICK = 1.0 / 30;

    @Test
    void settlesWithoutOvershoot() {
        Swivel swivel = new Swivel();
        double wanted = Math.toRadians(90);
        for (int tick = 0; tick < 60; tick++) {
            swivel.turn(TICK, wanted, Swivel.CALM);
            assertTrue(swivel.angle() <= wanted + 1e-6);
        }
        assertEquals(wanted, swivel.angle(), Math.toRadians(0.5));
    }

    @Test
    void neverJumps() {
        Swivel swivel = new Swivel();
        double previous = 0;
        for (int tick = 0; tick < 90; tick++) {
            swivel.turn(TICK, tick < 45 ? Math.toRadians(170) : Math.toRadians(-120), Swivel.CALM);
            assertTrue(Gaze.gap(swivel.angle(), previous) <= Math.toRadians(170) * TICK + 1e-9);
            previous = swivel.angle();
        }
    }

    @Test
    void takesTheShortWayAround() {
        Swivel swivel = new Swivel();
        swivel.reset(Math.toRadians(170));
        swivel.turn(TICK, Math.toRadians(-170), Swivel.CALM);
        assertTrue(Gaze.gap(swivel.angle(), Math.toRadians(-170)) < Math.toRadians(20));
    }

    @Test
    void looksAtItsWorkQuickly() {
        Swivel swivel = new Swivel();
        double wanted = Math.toRadians(45);
        for (int tick = 0; tick < 9; tick++) {
            swivel.turn(TICK, wanted, Swivel.BRISK);
        }
        assertEquals(wanted, swivel.angle(), Math.toRadians(8));
    }
}
