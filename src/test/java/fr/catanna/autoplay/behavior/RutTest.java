package fr.catanna.autoplay.behavior;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

class RutTest {
    private static final int FLIGHT = 6;
    private static final int RETURN = 9;

    private final Rut rut = new Rut();

    private boolean sways(int times, float seconds, double stride, int gain) {
        boolean caught = false;
        for (int round = 0; round < times; round++) {
            rut.pass(seconds, round * gain);
            caught |= rut.turn(RETURN, FLIGHT, new Vector3d(round * stride, 64, 0));
            rut.pass(seconds, round * gain);
            caught |= rut.turn(FLIGHT, RETURN, new Vector3d(round * stride, 64, 0));
        }
        return caught;
    }

    @Test
    void catchesABotThatFleesAndComesBack() {
        assertTrue(sways(Rut.REPEATS, 4, 1, 0));
    }

    @Test
    void letsABotThatGainsSomethingGoOn() {
        assertFalse(sways(20, 4, 1, 1));
    }

    @Test
    void letsATravellerGoOn() {
        assertFalse(sways(20, 4, 30, 0));
    }

    @Test
    void forgetsRareReturns() {
        assertFalse(sways(20, 20, 1, 0));
    }
}
