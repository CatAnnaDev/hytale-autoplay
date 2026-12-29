package fr.catanna.autoplay.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.hypixel.hytale.component.Ref;
import fr.catanna.autoplay.world.Terrain;
import java.util.List;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

class DuelTest {
    private static final Bite WOLF = new Bite(27, 2.5, 0.167, 2);

    private static Foe foe(double distance, float health, double reach, boolean hunting) {
        return new Foe(new Ref<>(null), "test", new Vector3d(), distance, health, health,
            new Bite(10, 2, 0.3, reach), hunting);
    }

    @Test
    void staysWhereItsSwordReachesAndTheWolfDoesNot() {
        double own = 2.75 + Sweep.BODY;
        double spacing = Duel.spacing(own, WOLF.reach() + Sweep.BODY);
        assertTrue(spacing < own && spacing > WOLF.reach() + Sweep.BODY);
        assertTrue(Duel.spacing(own, 6) < own);
    }

    @Test
    void picksTheHunterAndSticksToIt() {
        Foe hunter = foe(5, 40, 2, true);
        Foe sleeper = foe(4, 40, 2, false);
        assertSame(hunter, Triage.choose(List.of(sleeper, hunter), null, 20));
        Foe closer = foe(4, 40, 2, true);
        assertSame(hunter, Triage.choose(List.of(closer, hunter), hunter, 20));
        assertSame(closer, Triage.choose(List.of(closer, hunter), null, 20));
    }

    @Test
    void facesItsAttackerBeforeWhateverRunsAway() {
        Foe runaway = new Foe(new Ref<>(null), "runaway", new Vector3d(), 2, 5, 40, new Bite(40, 2, 0.3, 2), false);
        Foe attacker = foe(9, 40, 2, true);
        assertSame(attacker, Triage.choose(List.of(runaway, attacker), runaway, 20));
        Foe striker = new Foe(new Ref<>(null), "striker", new Vector3d(), 5, 40, 40, new Bite(10, 2, 0.3, 2), true, 0, true);
        assertSame(striker, Triage.choose(List.of(foe(4, 40, 2, true), striker), null, 20));
    }

    @Test
    void dodgesWithAHumanReactionAndOnTime() {
        Bite slow = new Bite(29, 2.5, 0.6, 2.5);
        assertFalse(Reflex.dodgeNow(0.1f, WOLF, 2));
        assertTrue(Reflex.dodgeNow(0.26f, WOLF, 2));
        assertFalse(Reflex.dodgeNow(0.26f, slow, 2));
        assertTrue(Reflex.dodgeNow(0.5f, slow, 2));
        assertFalse(Reflex.dodgeNow(0.5f, slow, 6));
        assertFalse(Reflex.dodgeNow(0.9f, slow, 2));
    }

    @Test
    void punishesAnAttackThatIsOver() {
        assertFalse(Reflex.spent(0.4f, WOLF));
        assertTrue(Reflex.spent(0.6f, WOLF));
        assertFalse(Reflex.spent(0.8f, new Bite(29, 2.5, 0.6, 2.5)));
    }

    @Test
    void neverClimbsAfterAFlyingEnemy() {
        Terrain plain = (x, y, z) -> y < 64 || x == 8 && y < 70 ? Terrain.Cell.SOLID : Terrain.Cell.OPEN;
        Vector3d here = new Vector3d(0.5, 64, 0.5);
        assertTrue(Perch.aloft(plain, here, new Vector3d(4.5, 70, 0.5)));
        assertFalse(Perch.aloft(plain, here, new Vector3d(4.5, 65, 0.5)));
        assertFalse(Perch.aloft(plain, here, new Vector3d(8.5, 70, 0.5)));
    }

    @Test
    void leavesAnEnemyItCannotGetTo() {
        Standoff standoff = new Standoff();
        Vector3d here = new Vector3d(0, 64, 0);
        for (int tick = 0; tick < 50; tick++) {
            assertFalse(standoff.pointless(0.1f, here, false));
        }
        assertFalse(standoff.pointless(0.1f, here, true));
        assertFalse(standoff.pointless(5, here, false));
        assertFalse(standoff.pointless(5, new Vector3d(4, 64, 0), false));
        assertTrue(standoff.pointless(5, new Vector3d(4, 64, 0), false));
    }

    @Test
    void learnsHowWellItFights() {
        Prowess prowess = new Prowess();
        List<Foe> foes = List.of(foe(2, 40, 2, true));
        for (int tick = 0; tick < 100; tick++) {
            prowess.feel(0.1f, 100, foes);
        }
        prowess.conclude();
        assertEquals(0.41, prowess.share(), 1e-6);
        prowess.conclude();
        assertEquals(0.41, prowess.share(), 1e-6);
    }
}
