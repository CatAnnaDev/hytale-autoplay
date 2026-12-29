package fr.catanna.autoplay.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;

import fr.catanna.autoplay.world.Terrain;
import fr.catanna.autoplay.world.Terrain.Cell;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

class SidestepTest {
    private static final Vector3d HERE = new Vector3d(0.5, 64, 0.5);

    private static int refuge(Terrain terrain) {
        return Sidestep.refuge(terrain, HERE, 1, 0);
    }

    @Test
    void flatGroundGivesFullRoom() {
        assertEquals(3, refuge((x, y, z) -> y < 64 ? Cell.SOLID : Cell.OPEN));
    }

    @Test
    void aWallShortensTheStepWithoutForbiddingIt() {
        assertEquals(0, refuge((x, y, z) -> y < 64 || x >= 1 ? Cell.SOLID : Cell.OPEN));
    }

    @Test
    void aGentleSlopeIsFine() {
        assertEquals(3, refuge((x, y, z) -> y < 64 - x ? Cell.SOLID : Cell.OPEN));
    }

    @Test
    void theVoidAndLavaForbidIt() {
        assertEquals(-1, refuge((x, y, z) -> y < 64 && x < 2 ? Cell.SOLID : Cell.OPEN));
        assertEquals(-1, refuge((x, y, z) -> y < 64 ? x < 3 ? Cell.SOLID : Cell.DANGER : Cell.OPEN));
    }
}
