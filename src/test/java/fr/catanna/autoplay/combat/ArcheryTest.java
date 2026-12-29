package fr.catanna.autoplay.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

class ArcheryTest {
    private static final Ballistics ARROW = new Ballistics(85, 25, 50);
    private static final double TICK = 1.0 / 2000;

    private static double miss(Vector3d target, Vector3d motion) {
        Vector3d aim = ARROW.aim(new Vector3d(), target, motion, 0);
        Vector3d velocity = new Vector3d(aim).normalize(ARROW.speed());
        Vector3d arrow = new Vector3d();
        Vector3d mark = new Vector3d(target);
        double closest = Double.POSITIVE_INFINITY;
        for (int tick = 0; tick < 4000; tick++) {
            double drag = ARROW.gravity() / (ARROW.terminalSpeed() * ARROW.terminalSpeed()) * velocity.length();
            velocity.add(new Vector3d(velocity).mul(-drag * TICK)).add(0, -ARROW.gravity() * TICK, 0);
            arrow.add(new Vector3d(velocity).mul(TICK));
            mark.add(new Vector3d(motion).mul(TICK));
            closest = Math.min(closest, arrow.distance(mark));
        }
        return closest;
    }

    @Test
    void hitsWhatStandsStill() {
        assertTrue(miss(new Vector3d(10, 0, 0), new Vector3d()) < 0.1);
        assertTrue(miss(new Vector3d(0, -4, 27), new Vector3d()) < 0.2);
    }

    @Test
    void leadsWhatRunsAway() {
        assertTrue(miss(new Vector3d(18, 1, 0), new Vector3d(3, 0, 6)) < 0.2);
    }

    @Test
    void aimsHigherFromFarther() {
        double near = ARROW.aim(new Vector3d(), new Vector3d(10, 0, 0), new Vector3d(), 0).y;
        double far = ARROW.aim(new Vector3d(), new Vector3d(25, 0, 0), new Vector3d(), 0).y;
        assertTrue(far > 4 * near);
        assertEquals(0, near, 0.3);
    }

    @Test
    void putsTheBowAwayWhenTheEnemyIsUponIt() {
        assertTrue(Archery.suits(12, true, false, 0));
        assertFalse(Archery.suits(7, true, false, 0));
        assertTrue(Archery.suits(7, true, false, 0.9));
        assertFalse(Archery.suits(4, true, false, 0.9));
        assertTrue(Archery.suits(3, false, true, 0));
        assertFalse(Archery.suits(40, false, false, 0));
    }
}
