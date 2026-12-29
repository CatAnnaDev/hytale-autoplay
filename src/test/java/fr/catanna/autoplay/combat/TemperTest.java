package fr.catanna.autoplay.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class TemperTest {
    @Test
    void frightenedAnimalsAreHarmless() {
        assertEquals(Temper.Mood.PEACEFUL, Temper.mood("Flee.Default", true));
        assertEquals(Temper.Mood.PEACEFUL, Temper.mood("Panic.Default", true));
        assertEquals(Temper.Mood.HUNTING, Temper.mood("Flee.Default", true, true));
        assertEquals(Temper.Mood.PEACEFUL, Temper.mood("Flee.Default", false, true));
        assertEquals(Temper.Mood.HUNTING, Temper.mood("Flee.Attack", true));
    }

    @Test
    void watchingIsNotHunting() {
        assertEquals(Temper.Mood.WARY, Temper.mood("Alerted.Default", true));
        assertEquals(Temper.Mood.WARY, Temper.mood("Combat.Default", false));
        assertEquals(Temper.Mood.HUNTING, Temper.mood("Combat.Default", true));
    }
}
