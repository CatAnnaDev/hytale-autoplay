package fr.catanna.autoplay.motion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.catanna.autoplay.world.Terrain;
import java.util.List;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

class TreadTest {
    private static final double SLAB = 0.5;
    private final Tread tread = new Tread();
    private final Terrain slabs = new Terrain() {
        @Override
        public Cell at(int x, int y, int z) {
            return y < 64 || y == 64 && x >= 5 ? Cell.SOLID : Cell.OPEN;
        }

        @Override
        public double surface(int x, int y, int z) {
            return y == 65 ? y - SLAB : y;
        }
    };

    private static Motion against(double kerb, boolean jump) {
        return new Motion(1, 0, 1, 0, 0, jump, false, 1, Motion.NO_LEDGE, 0, false,
            new Footing(kerb, 0, 0, 0));
    }

    @Test
    void liftsOnlyOnceHeldAgainstAStep() {
        assertFalse(tread.blocks(0.05f, against(SLAB, false)));
        assertFalse(tread.blocks(0.05f, against(SLAB, false)));
        assertTrue(tread.blocks(0.05f, against(SLAB, false)));
        assertFalse(tread.blocks(0.05f, against(SLAB, false)));
    }

    @Test
    void neverLiftsOnTheFlatNorDuringAJump() {
        for (int tick = 0; tick < 20; tick++) {
            assertFalse(tread.blocks(0.05f, against(0, false)));
            assertFalse(tread.blocks(0.05f, against(SLAB, true)));
        }
    }

    @Test
    void measuresTheStepInFrontOfTheBody() {
        assertEquals(SLAB, Tread.kerb(slabs, new Vector3d(4.7, 64, 0.5), 1, 0), 1e-9);
        assertEquals(0, Tread.kerb(slabs, new Vector3d(4.5, 64, 0.5), 1, 0), 1e-9);
        assertEquals(0, Tread.kerb(slabs, new Vector3d(5.5, 64.5, 0.5), 1, 0), 1e-9);
    }

    @Test
    void aLateHeightIsReadFromTheLastStep() {
        List<PathFinder.Step> path = List.of(new PathFinder.Step(5, 65, 0), new PathFinder.Step(6, 65, 0));
        assertEquals(64.5, Tread.feet(slabs, path, 1, new Vector3d(5.4, 64, 0.5)), 1e-9);
        assertEquals(62, Tread.feet(slabs, path, 1, new Vector3d(5.4, 62, 0.5)), 1e-9);
    }
}
