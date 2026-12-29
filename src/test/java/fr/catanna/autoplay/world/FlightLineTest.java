package fr.catanna.autoplay.world;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

class FlightLineTest {
    private static final Vector3d BOW = new Vector3d(0.5, 65.6, 0.5);

    private static Terrain chestAt(int column, int level) {
        return (x, y, z) -> y < 64 || x == column && y == level && z == 0 ? Terrain.Cell.SOLID : Terrain.Cell.OPEN;
    }

    @Test
    void aChestOnTheWayStopsTheArrow() {
        assertFalse(chestAt(4, 64).flies(BOW, new Vector3d(5.5, 64.3, 0.5)));
        assertFalse(chestAt(4, 65).flies(BOW, new Vector3d(8.5, 65.4, 0.5)));
    }

    @Test
    void anOpenLineLetsItThrough() {
        assertTrue(chestAt(4, 64).flies(BOW, new Vector3d(8.5, 65.4, 0.5)));
        assertTrue(chestAt(-3, 64).flies(BOW, new Vector3d(5.5, 64.3, 0.5)));
    }
}
