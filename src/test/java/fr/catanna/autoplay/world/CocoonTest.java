package fr.catanna.autoplay.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.catanna.autoplay.world.Terrain.Cell;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.joml.Vector3i;
import org.junit.jupiter.api.Test;

class CocoonTest {
    private final Map<Vector3i, Cell> changes = new HashMap<>();
    private final Terrain terrain = (x, y, z) ->
        changes.getOrDefault(new Vector3i(x, y, z), y < 64 ? Cell.SOLID : Cell.OPEN);

    private boolean touchesSolid(Vector3i cell) {
        return terrain.at(cell.x + 1, cell.y, cell.z).solid() || terrain.at(cell.x - 1, cell.y, cell.z).solid()
            || terrain.at(cell.x, cell.y + 1, cell.z).solid() || terrain.at(cell.x, cell.y - 1, cell.z).solid()
            || terrain.at(cell.x, cell.y, cell.z + 1).solid() || terrain.at(cell.x, cell.y, cell.z - 1).solid();
    }

    private int build() {
        int placed = 0;
        for (List<Vector3i> left = Cocoon.missing(terrain, 0, 64, 0); !left.isEmpty();
             left = Cocoon.missing(terrain, 0, 64, 0)) {
            assertTrue(touchesSolid(left.getFirst()), "floating " + left.getFirst());
            changes.put(left.getFirst(), Cell.SOLID);
            placed++;
        }
        return placed;
    }

    @Test
    void refusesARoofNothingCanHold() {
        assertNull(Cocoon.missing(terrain, 0, 64, 0));
    }

    @Test
    void refusesWallsAboveTheVoid() {
        changes.put(new Vector3i(1, 66, 0), Cell.SOLID);
        changes.put(new Vector3i(-1, 63, 0), Cell.OPEN);
        assertNull(Cocoon.missing(terrain, 0, 64, 0));
    }

    @Test
    void closesItselfUnderALedge() {
        changes.put(new Vector3i(1, 66, 0), Cell.SOLID);
        assertFalse(Cocoon.sealed(terrain, 0, 64, 0));
        assertEquals(9, build());
        assertTrue(Cocoon.sealed(terrain, 0, 64, 0));
        assertEquals(Cell.OPEN, terrain.at(0, 64, 0));
        assertEquals(Cell.OPEN, terrain.at(0, 65, 0));
    }

    @Test
    void usesTheWallsOfANiche() {
        for (int height = 64; height < 67; height++) {
            changes.put(new Vector3i(1, height, 0), Cell.SOLID);
        }
        assertEquals(7, build());
    }

    @Test
    void aPitNeedsOnlyALid() {
        assertTrue(Cocoon.pit(terrain, 0, 64, 0));
        for (int depth = 1; depth <= Cocoon.DEPTH; depth++) {
            changes.put(new Vector3i(0, 64 - depth, 0), Cell.OPEN);
        }
        int bottom = 64 - Cocoon.DEPTH;
        assertTrue(Cocoon.walled(terrain, 0, bottom, 0));
        assertEquals(List.of(new Vector3i(0, 63, 0)), Cocoon.missing(terrain, 0, bottom, 0));
    }

    @Test
    void neverDigsNextToWaterOrACave() {
        changes.put(new Vector3i(1, 62, 0), Cell.WATER);
        assertFalse(Cocoon.pit(terrain, 0, 64, 0));
        changes.put(new Vector3i(1, 62, 0), Cell.OPEN);
        assertFalse(Cocoon.pit(terrain, 0, 64, 0));
    }

    @Test
    void refusesWaterAndDoors() {
        changes.put(new Vector3i(1, 66, 0), Cell.SOLID);
        changes.put(new Vector3i(0, 64, 1), Cell.WATER);
        assertNull(Cocoon.missing(terrain, 0, 64, 0));
        changes.put(new Vector3i(0, 64, 1), Cell.DOOR);
        assertNull(Cocoon.missing(terrain, 0, 64, 0));
    }
}
