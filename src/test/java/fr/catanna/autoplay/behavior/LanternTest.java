package fr.catanna.autoplay.behavior;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.catanna.autoplay.world.Daylight;
import org.junit.jupiter.api.Test;

class LanternTest {
    @Test
    void lightsOnlyTheDark() {
        assertTrue(Lantern.due(0, Double.POSITIVE_INFINITY));
        assertFalse(Lantern.due(9, Double.POSITIVE_INFINITY));
    }

    @Test
    void waitsForTheLastTorchToShine() {
        assertFalse(Lantern.due(0, 2));
        assertTrue(Lantern.due(2, 8));
    }

    @Test
    void spacesTorchesWhenLightIsUnknown() {
        assertFalse(Lantern.due(Daylight.UNKNOWN, 8));
        assertTrue(Lantern.due(Daylight.UNKNOWN, 12));
    }
}
