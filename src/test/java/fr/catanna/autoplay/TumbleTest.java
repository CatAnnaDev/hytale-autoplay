package fr.catanna.autoplay;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class TumbleTest {
    @Test
    void rollsOnlyWhereTheGameLetsAPlayerRoll() {
        assertFalse(Tumble.rolls(21, 21, 31));
        assertTrue(Tumble.rolls(24, 21, 31));
        assertTrue(Tumble.rolls(31, 21, 31));
        assertFalse(Tumble.rolls(32, 21, 31));
    }
}
