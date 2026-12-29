package fr.catanna.autoplay.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.Map;
import org.junit.jupiter.api.Test;

class MenaceTest {
    @Test
    void spreadsTheBlowsOverTheirRealRhythm() {
        Onslaught golem = new Onslaught();
        for (int swing = 0; swing < 2; swing++) {
            golem.add(0, 0.733);
            golem.add(0, 0.767);
            golem.add(10, 0);
        }
        assertEquals(10, golem.bite(1.1).blow());
        assertEquals(1.5, golem.bite(1.1).seconds(), 1e-9);
    }

    @Test
    void aCreatureThatNeverHitsIsHarmless() {
        assertNull(new Onslaught().bite(1));
    }

    @Test
    void neverDividesByNothing() {
        Onslaught bite = new Onslaught();
        bite.add(4, 0);
        assertEquals(8, bite.bite(0).perSecond(), 1e-9);
    }

    @Test
    void countsTheFirstBlowEvenInAShortFight() {
        assertEquals(23, new Bite(23, 2).harm(1, 0));
        assertEquals(46, new Bite(23, 2).harm(3, 0));
    }

    @Test
    void answersTheMoveBeingPlayed() {
        Bite slash = new Bite(45, 2, 0.17, 3.4);
        Bite charge = new Bite(30, 5, 1, 8).paced(slash.seconds());
        Menace.Repertoire knight = new Menace.Repertoire(slash, Map.of("Charge", charge, "Summon", slash.idle()));
        assertEquals(slash, knight.facing(null));
        assertEquals(slash, knight.facing("Unknown"));
        assertEquals(1, knight.facing("Charge").windup());
        assertFalse(Reflex.dodgeNow(0.3f, knight.facing("Summon"), 2));
    }
}
