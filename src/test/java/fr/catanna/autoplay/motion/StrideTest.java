package fr.catanna.autoplay.motion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class StrideTest {
    private static final double TICK = 1.0 / 30;

    private final Stride stride = new Stride();

    @Test
    void gathersSpeedGradually() {
        stride.push(TICK, 6, 0);
        assertTrue(stride.x() > 0.5 && stride.x() < 3);
        for (int tick = 0; tick < 30; tick++) {
            stride.push(TICK, 6, 0);
        }
        assertEquals(6, stride.x(), 0.05);
    }

    @Test
    void slowsDownInSharpTurns() {
        stride.adopt(6, 0);
        double slowest = 6;
        for (int tick = 0; tick < 45; tick++) {
            stride.push(TICK, 0, 6);
            slowest = Math.min(slowest, Math.hypot(stride.x(), stride.z()));
        }
        assertTrue(slowest < 4.5);
        assertEquals(6, stride.z(), 0.05);
    }
}
