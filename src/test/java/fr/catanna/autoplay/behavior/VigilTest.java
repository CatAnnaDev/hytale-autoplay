package fr.catanna.autoplay.behavior;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

class VigilTest {
    private final Vigil vigil = new Vigil(75);
    private final Vector3d here = new Vector3d(0, 64, 0);

    @Test
    void noticesWhenNothingHappens() {
        assertFalse(vigil.stalled(1, here, 3));
        assertFalse(vigil.stalled(75 - 1, here, 3));
        assertTrue(vigil.stalled(2, here, 3));
        assertFalse(vigil.stalled(1, here, 3));
    }

    @Test
    void staysQuietWhileProgressing() {
        vigil.stalled(1, here, 3);
        assertFalse(vigil.stalled(75 + 1, here, 4));
        assertFalse(vigil.stalled(75 + 1, new Vector3d(9, 64, 0), 4));
    }
}
