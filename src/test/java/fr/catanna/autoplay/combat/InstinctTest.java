package fr.catanna.autoplay.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

class InstinctTest {
    private static final double SWORD = 17;
    private static final double FISTS = 2.2;

    private static Foe foe(double distance, float health, boolean hunting) {
        return new Foe(null, "test", new Vector3d(), distance, health, health, new Bite(health * 0.15, 0.5), hunting);
    }

    @Test
    void anArcherFarAwayIsWeighedByItsArrowsNotItsDaggers() {
        Bite daggers = new Bite(23, 0.5).with(new Shot(15, 0.5, 1, 50, 0));
        Foe far = new Foe(null, "Hunter", new Vector3d(), 20, 61, 61, daggers, true);
        Foe close = new Foe(null, "Hunter", new Vector3d(), 2, 61, 61, daggers, true);
        assertEquals(10, daggers.perSecond(20), 1e-9);
        assertEquals(46, daggers.perSecond(2), 1e-9);
        assertTrue(Instinct.harm(18, List.of(far), 30) < Instinct.harm(18, List.of(close), 30));
    }

    @Test
    void weighsAFightBeforeStartingIt() {
        assertTrue(Instinct.winnable(100, SWORD, List.of()));
        assertTrue(Instinct.winnable(100, SWORD, List.of(foe(8, 30, false))));
        assertFalse(Instinct.winnable(100, SWORD, List.of(foe(8, 120, false))));
        assertFalse(Instinct.winnable(15, SWORD, List.of(foe(8, 30, false))));
    }

}
