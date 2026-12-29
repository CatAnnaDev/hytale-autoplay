package fr.catanna.autoplay.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class OnslaughtTest {
    @Test
    void readsAnArcherAsAShooter() {
        Onslaught archer = new Onslaught();
        archer.add(0, 1);
        archer.launch(16, 50, 0);
        Bite bite = archer.bite(2);
        assertTrue(bite.ranged());
        assertEquals(16, bite.blow());
        assertEquals(8, bite.perSecond(), 1e-9);
        assertEquals(1.2, bite.strikes(10), 1e-9);
    }

    @Test
    void remembersTheWindupOfEachSwing() {
        Onslaught footman = new Onslaught();
        for (double windup : new double[] {0.444, 0.444, 1.444}) {
            footman.swing();
            footman.add(0, windup);
            footman.add(20, 0.111);
        }
        Bite bite = footman.bite(1);
        assertEquals(0.444, bite.swung(0).windup(), 1e-9);
        assertEquals(1.444, bite.swung(2).windup(), 1e-9);
        assertEquals(0.444, bite.swung(9).windup(), 1e-9);
    }

    @Test
    void keepsTheSpearOfAFighterWhoAlsoStabs() {
        Bite hunter = Menace.worst(List.of(new Bite(23, 2, 0.3, 2.5), Bite.of(new Shot(20, 3, 0.2, 50, 0))));
        assertFalse(hunter.ranged());
        assertFalse(hunter.flies(2));
        assertTrue(hunter.flies(10));
        assertEquals(20, hunter.danger(10));
        assertEquals(23, hunter.danger(2));
    }

    @Test
    void armorSoftensTheWoundButNotTheGuard() {
        Bite worn = new Bite(20, 2, 0.3, 2.5).through(0.75, 0.6);
        assertEquals(15, worn.blow(), 1e-9);
        assertEquals(20, worn.force(2), 1e-9);
        assertEquals(12, Bite.of(new Shot(20, 2, 1, 30, 0)).through(0.75, 0.6).blow(), 1e-9);
    }
}
