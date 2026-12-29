package fr.catanna.autoplay.motion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.catanna.autoplay.world.Terrain;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

class BrinkTest {
    private static final Vector3d STILL = new Vector3d();
    private final Terrain island = (x, y, z) -> y < 64 && y > 58 && x < 10 ? Terrain.Cell.SOLID : Terrain.Cell.OPEN;
    private final Brink brink = new Brink(island);

    private static Motion running(double dx, double dz, boolean jump) {
        return new Motion(dx, dz, dx, 0, dz, jump, !jump, 1, Motion.NO_LEDGE);
    }

    @Test
    void sprintsFarFromTheEdge() {
        Motion motion = running(5, 0, false);
        assertSame(motion, brink.temper(motion, new Vector3d(0.5, 64, 0.5), STILL, true));
    }

    @Test
    void slowsDownTowardsTheEdge() {
        Motion wary = brink.temper(running(5, 0, false), new Vector3d(5.5, 64, 0.5), STILL, true);
        assertFalse(wary.sprint());
        assertEquals(1, wary.pace());
        assertTrue(brink.temper(running(5, 0, false), new Vector3d(8.5, 64, 0.5), STILL, true).pace() < 1);
    }

    @Test
    void sprintsAlongTheEdge() {
        assertTrue(brink.temper(running(0, 5, false), new Vector3d(9.5, 64, 0.5), new Vector3d(0, 0, 8), true).sprint());
    }

    @Test
    void mindsTheMomentumMoreThanTheHeading() {
        assertFalse(brink.temper(running(0, 5, false), new Vector3d(8.5, 64, 0.5), new Vector3d(8, 0, 0), true).sprint());
    }

    @Test
    void steersBackWhenFlungOverTheVoid() {
        assertTrue(brink.temper(running(-1, 2, false), new Vector3d(9.5, 64.5, 0.5), new Vector3d(8, 0, 0), false).veer());
    }

    @Test
    void keepsItsLeapOverAGap() {
        Terrain gap = (x, y, z) -> y < 64 && x != 10 ? Terrain.Cell.SOLID : Terrain.Cell.OPEN;
        Motion leap = running(1.5, 0, true);
        assertFalse(new Brink(gap).temper(leap, new Vector3d(9.8, 65, 0.5), new Vector3d(3.8, 0, 0), false).veer());
        assertEquals(1, new Brink(gap).temper(leap, new Vector3d(9.8, 64, 0.5), STILL, true).pace());
    }
}
