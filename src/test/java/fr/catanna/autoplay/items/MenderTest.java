package fr.catanna.autoplay.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class MenderTest {
    @Test
    void losesOnlyTheShareOfWhatWasWorn() {
        assertEquals(180, Mender.restored(0, 200, 200, 0.1));
        assertEquals(190, Mender.restored(100, 200, 200, 0.1));
        assertEquals(200, Mender.restored(10, 200, 200, 0));
    }

    @Test
    void waitsUntilTheItemIsTired() {
        assertFalse(Mender.worthwhile(120, 200, 200, 0.1));
        assertTrue(Mender.worthwhile(60, 200, 200, 0.1));
    }

    @Test
    void replacesWhatHasBeenRepairedTooOften() {
        assertFalse(Mender.worthwhile(5, 105, 200, 0.1));
        assertFalse(Mender.worthwhile(0, 0, 200, 0.1));
    }
}
