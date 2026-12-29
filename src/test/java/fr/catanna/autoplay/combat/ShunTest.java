package fr.catanna.autoplay.combat;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ShunTest {
    @Test
    void aFoeGivenUpTwiceMustComeCloserToCount() {
        Threats.Shun once = Threats.Shun.again(null, 0);
        assertFalse(once.holds(3.5, 1));
        Threats.Shun twice = Threats.Shun.again(once, 0);
        assertTrue(twice.holds(3.5, 1));
        assertFalse(twice.holds(1.5, 1));
    }

    @Test
    void itIsForgottenAfterAWhile() {
        assertFalse(Threats.Shun.again(null, 0).holds(20, 20_000_000_000L));
    }
}
