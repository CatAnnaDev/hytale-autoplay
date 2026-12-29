package fr.catanna.autoplay.world;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;
import org.joml.Vector3i;
import org.junit.jupiter.api.Test;

class NarrowsTest {
    private record Room(Set<Vector3i> walls, Set<Vector3i> doors) implements Narrows {
        @Override
        public Terrain.Cell bare(int x, int y, int z) {
            return y < 64 || walls.contains(new Vector3i(x, y, z)) ? Terrain.Cell.SOLID : Terrain.Cell.OPEN;
        }

        @Override
        public boolean gateway(int x, int y, int z) {
            return doors.contains(new Vector3i(x, y, z));
        }
    }

    @Test
    void rubbleOnlyHindersWhereTheCeilingIsLow() {
        assertFalse(new Room(Set.of(), Set.of()).cramped(0, 64, 0));
        assertTrue(new Room(Set.of(new Vector3i(0, 66, 0)), Set.of()).cramped(0, 64, 0));
        assertTrue(new Room(Set.of(new Vector3i(1, 66, 0)), Set.of()).cramped(0, 64, 0));
        assertFalse(new Room(Set.of(new Vector3i(0, 67, 0)), Set.of()).cramped(0, 64, 0));
    }

    @Test
    void aPlainWallBesideRubbleIsNoLintel() {
        Set<Vector3i> wall = Set.of(new Vector3i(1, 64, 0), new Vector3i(1, 65, 0), new Vector3i(1, 66, 0));
        assertFalse(new Room(wall, Set.of()).cramped(0, 64, 0));
    }

    @Test
    void aDoorNarrowsItsOwnCellAndTheOnesInFront() {
        Room room = new Room(Set.of(), Set.of(new Vector3i(0, 64, 0)));
        assertTrue(room.flanked(0, 64, 0));
        assertTrue(room.flanked(0, 64, 1));
        assertFalse(room.flanked(0, 64, 2));
    }
}
