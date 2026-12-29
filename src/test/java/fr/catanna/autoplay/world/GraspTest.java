package fr.catanna.autoplay.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.HashSet;
import java.util.Set;
import org.joml.Vector3i;
import org.junit.jupiter.api.Test;

class GraspTest {
    private final Set<Vector3i> solid = new HashSet<>();
    private final Terrain terrain =
        (x, y, z) -> solid.contains(new Vector3i(x, y, z)) ? Terrain.Cell.SOLID : Terrain.Cell.OPEN;

    private Grasp.Face anchor(int x, int y, int z) {
        return Grasp.anchor(terrain, 0.5, 1.6, 0.5, new Vector3i(x, y, z), 4);
    }

    @Test
    void nothingIsPlacedInTheAir() {
        assertNull(anchor(2, 1, 0));
    }

    @Test
    void theTopOfTheGroundIsClicked() {
        solid.add(new Vector3i(2, -1, 0));
        assertEquals(new Vector3i(0, 1, 0), anchor(2, 0, 0).normal());
    }

    @Test
    void aFaceTurnedAwayCannotBeClicked() {
        solid.add(new Vector3i(1, 1, 0));
        assertNull(anchor(2, 1, 0));
        solid.clear();
        solid.add(new Vector3i(3, 1, 0));
        assertEquals(new Vector3i(-1, 0, 0), anchor(2, 1, 0).normal());
    }

    @Test
    void aWallHidesWhatIsBehind() {
        solid.add(new Vector3i(3, 1, 0));
        for (int y = -4; y < 6; y++) {
            for (int z = -5; z < 6; z++) {
                solid.add(new Vector3i(1, y, z));
            }
        }
        assertNull(anchor(2, 1, 0));
        assertNotNull(Grasp.surface(terrain, 0.5, 1.6, 0.5, new Vector3i(1, 1, 0), 4));
        assertNull(Grasp.surface(terrain, 0.5, 1.6, 0.5, new Vector3i(3, 1, 0), 4));
    }

    @Test
    void reachIsLimited() {
        solid.add(new Vector3i(6, 0, 0));
        assertNull(anchor(6, 1, 0));
    }

    @Test
    void aCornerBetweenTwoWallsIsReachedFromAnywhereNearTheCenter() {
        solid.addAll(Set.of(new Vector3i(-1, -1, -1), new Vector3i(-1, 0, 0), new Vector3i(0, 0, -1)));
        for (double x = 0.46; x < 0.55; x += 0.02) {
            for (double z = 0.46; z < 0.55; z += 0.02) {
                assertNotNull(Grasp.anchor(terrain, x, 1.6, z, new Vector3i(-1, 0, -1), 4), x + " " + z);
            }
        }
    }
}
