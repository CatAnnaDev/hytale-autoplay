package fr.catanna.autoplay.combat;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class GuardTest {
    @Test
    void reactsLikeAHumanNotBeforeSeeingTheBlow() {
        assertFalse(Guard.worthwhile(0.1f, 10, 10, false));
        assertTrue(Guard.worthwhile(0.3f, 10, 10, false));
    }

    @Test
    void neverRaisesAGuardItCannotPayFor() {
        assertFalse(Guard.worthwhile(1, 1, 10, false));
        assertTrue(Guard.worthwhile(1, 2, 10, false));
        assertTrue(Guard.worthwhile(1, 1.5, 10, true));
        assertFalse(Guard.worthwhile(1, 1, 10, true));
    }
}
