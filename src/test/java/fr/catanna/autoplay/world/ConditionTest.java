package fr.catanna.autoplay.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ConditionTest {
    private static Condition.Spell poison(double left) {
        return new Condition.Spell(new Trait("poison", Map.of("Poison", 12f), 0, false, 5, 1,
            false, false, false, false), left);
    }

    private static Condition.Spell meal(double left) {
        return new Condition.Spell(new Trait("meal", Map.of(), 1, true, 2, 1, false, false, false, false), left);
    }

    private static Condition.Spell chill(double pace, boolean rooted, boolean stunning) {
        return new Condition.Spell(new Trait("chill", Map.of(), 0, false, 0, pace,
            rooted, false, false, stunning), 2);
    }

    @Test
    void countsOnlyThePoisonStillToCome() {
        Condition bitten = new Condition(List.of(poison(11)));
        assertEquals(-24, bitten.tide(60, 160, cause -> 1), 1e-9);
        assertEquals(-12, bitten.tide(6, 160, cause -> 1), 1e-9);
        assertEquals(-6, bitten.tide(60, 160, cause -> 0.25), 1e-9);
    }

    @Test
    void aMealGivesBackAShareOfTheWholeHealth() {
        assertEquals(8, new Condition(List.of(meal(300))).tide(10, 160, cause -> 1), 1e-9);
        assertEquals(8 - 24, new Condition(List.of(meal(300), poison(16))).tide(10, 160, cause -> 1), 1e-9);
    }

    @Test
    void slowsAddUpAndFreezingStopsEverything() {
        Condition slowed = new Condition(List.of(chill(0.6, false, false), chill(0.5, false, false)));
        assertEquals(0.3, slowed.pace(), 1e-9);
        assertFalse(slowed.stunned());
        Condition frozen = new Condition(List.of(chill(0.6, false, false), chill(1, true, true)));
        assertEquals(0, frozen.pace(), 1e-9);
        assertTrue(frozen.stunned());
        assertEquals(1, Condition.CLEAR.pace(), 1e-9);
    }
}
