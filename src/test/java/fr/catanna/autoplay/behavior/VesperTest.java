package fr.catanna.autoplay.behavior;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.catanna.autoplay.behavior.Vesper.Choice;
import fr.catanna.autoplay.behavior.Vesper.Evening;
import org.junit.jupiter.api.Test;

class VesperTest {
    private static final double NIGHT = 1115;

    private static Choice choose(double left, double handicap, double bed, double home, double camp) {
        return Vesper.choose(new Evening(left, handicap, bed, home, camp));
    }

    @Test
    void keepsHuntingSkeletonsEvenBesideABed() {
        assertEquals(Choice.STAY, choose(NIGHT, 0, 0, 0, 25));
    }

    @Test
    void sleepsWhenTheGameOnlyComesByDay() {
        double camp = Vesper.campSeconds(20, 20, false);
        assertEquals(Choice.CAMP, choose(NIGHT, 0.8, Vesper.NEVER, Vesper.NEVER, camp));
        assertEquals(Choice.BED, choose(NIGHT, 0.8, 2, 2, camp));
        assertEquals(Choice.HOME, choose(NIGHT, 0.8, Vesper.NEVER, 40, Vesper.campSeconds(0, 20, true)));
    }

    @Test
    void doesNotBotherAtTheEndOfTheNight() {
        assertEquals(Choice.STAY, choose(40, 0.15, 1, 1, 60));
        assertEquals(Choice.COCOON, choose(20, 1, 30, 30, 60));
    }

    @Test
    void aFrailBotWithoutABedStillHides() {
        assertEquals(Choice.COCOON, choose(NIGHT, 1, Vesper.NEVER, Vesper.NEVER, Vesper.NEVER));
        assertEquals(Choice.STAY, choose(NIGHT, 0.8, Vesper.NEVER, Vesper.NEVER, Vesper.NEVER));
    }

    @Test
    void losingTheHomeBedMakesTheCampDearer() {
        assertTrue(Vesper.campSeconds(20, 20, true) > Vesper.campSeconds(20, 20, false));
        assertTrue(Vesper.campSeconds(0, 20, false) > Vesper.campSeconds(20, 20, false));
    }

    @Test
    void countsTheNightThatSleepSkipped() {
        assertEquals(1000, Vesper.skipped(1007, 0, 7));
        assertEquals(493, Vesper.skipped(1000, 500, 7));
        assertEquals(1000, Vesper.skipped(1007, 1700, 7));
        assertEquals(0, Vesper.skipped(5, 0, 7));
    }
}
