package fr.catanna.autoplay.behavior;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.joml.Vector3i;
import org.junit.jupiter.api.Test;

class RefusalsTest {
    @Test
    void looksFurtherAfterEachRefusalThenForgets() {
        Refusals refusals = new Refusals();
        refusals.add(new Vector3i(0, 64, 0), 0);
        assertTrue(refusals.covers(1, 64, 0, 1));
        assertFalse(refusals.covers(4, 64, 0, 1));
        refusals.add(new Vector3i(4, 64, 0), 1);
        assertTrue(refusals.covers(8, 64, 0, 2));
        assertFalse(refusals.covers(8, 64, 0, Refusals.MEMORY_NANOS + 2));
    }
}
