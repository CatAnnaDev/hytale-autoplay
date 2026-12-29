package fr.catanna.autoplay.motion;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class TrapsTest {
    private final Traps traps = new Traps();

    @Test
    void straysAreForgivenTwice() {
        assertFalse(traps.strayedTooOften());
        assertFalse(traps.strayedTooOften());
        assertTrue(traps.strayedTooOften());
    }

    @Test
    void sevenTrapsAreHopeless() {
        for (int x = 0; x < 6; x++) {
            traps.set(new PathFinder.Step(x, 64, 0));
        }
        assertFalse(traps.hopeless());
        traps.set(new PathFinder.Step(9, 64, 0));
        assertTrue(traps.hopeless());
        traps.clear();
        assertFalse(traps.hopeless());
    }
}
