package fr.catanna.autoplay.items;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class QuiverTest {
    @Test
    void fillsUpBesideTheBenchButNeverCrossesTheMapForArrows() {
        assertTrue(Quiver.worthwhile(40, 5));
        assertFalse(Quiver.worthwhile(48, 5));
        assertTrue(Quiver.worthwhile(3, 50));
        assertFalse(Quiver.worthwhile(20, 50));
        assertFalse(Quiver.worthwhile(0, 141));
    }
}
