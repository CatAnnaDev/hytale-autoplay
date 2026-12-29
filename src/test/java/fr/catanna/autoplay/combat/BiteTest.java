package fr.catanna.autoplay.combat;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class BiteTest {
    @Test
    void aBunnyIsNoEnemy() {
        assertTrue(new Bite(1, 1.5).harmless());
        assertFalse(new Bite(6, 1).harmless());
    }
}
