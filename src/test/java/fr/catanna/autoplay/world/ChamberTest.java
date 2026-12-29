package fr.catanna.autoplay.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.hypixel.hytale.server.core.asset.type.blocktype.config.Rotation;
import fr.catanna.autoplay.world.Terrain.Cell;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.joml.Vector3i;
import org.junit.jupiter.api.Test;

class ChamberTest {
    private static final double EYE = 1.6;
    private final Map<Vector3i, Cell> changes = new HashMap<>();
    private final Terrain terrain = (x, y, z) ->
        changes.getOrDefault(new Vector3i(x, y, z), y < 64 ? Cell.SOLID : Cell.OPEN);

    private boolean touchesSolid(Vector3i cell) {
        return terrain.at(cell.x + 1, cell.y, cell.z).solid() || terrain.at(cell.x - 1, cell.y, cell.z).solid()
            || terrain.at(cell.x, cell.y + 1, cell.z).solid() || terrain.at(cell.x, cell.y - 1, cell.z).solid()
            || terrain.at(cell.x, cell.y, cell.z + 1).solid() || terrain.at(cell.x, cell.y, cell.z - 1).solid();
    }

    private int build(Chamber chamber) {
        Vector3i post = chamber.post();
        int placed = 0;
        for (Vector3i brick = chamber.next(terrain); brick != null && !chamber.sealed(terrain);
             brick = chamber.next(terrain)) {
            assertTrue(touchesSolid(brick), "floating " + brick);
            assertFalse(chamber.holds(brick.x, brick.y, brick.z), "inside " + brick);
            assertTrue(new org.joml.Vector3d(post.x + 0.5, post.y + EYE, post.z + 0.5)
                .distance(brick.x + 0.5, brick.y + 0.5, brick.z + 0.5) <= 4, "too far " + brick);
            assertTrue(terrain.glimpsed(post.x + 0.5, post.y + EYE, post.z + 0.5, brick.x, brick.y, brick.z),
                "hidden " + brick);
            changes.put(brick, Cell.SOLID);
            placed++;
        }
        return placed;
    }

    @Test
    void closesOnOpenGroundInEveryDirection() {
        for (int turn = 0; turn < 4; turn++) {
            changes.clear();
            Chamber chamber = Chamber.turned(new Vector3i(-3, 64, 5), turn);
            int gaps = chamber.gaps(terrain);
            assertTrue(gaps > 0 && gaps <= Chamber.MOST_BRICKS, "gaps " + gaps);
            assertFalse(chamber.sealed(terrain));
            assertEquals(gaps, build(chamber));
            assertTrue(chamber.sealed(terrain));
        }
    }

    @Test
    void theBedLiesTheWayTheGameTurnsIt() {
        for (int turn = 0; turn < 4; turn++) {
            Chamber chamber = Chamber.turned(new Vector3i(7, 64, -2), turn);
            Vector3i foot = Rotation.VALUES[turn].rotateY(new Vector3i(0, 0, 1), new Vector3i());
            assertEquals(new Vector3i(7, 64, -2).add(foot), chamber.foot());
            assertEquals(turn, chamber.turn());
            assertEquals(chamber, Chamber.behind(chamber.post().x, 64, chamber.post().z, chamber.dx(), chamber.dz()));
        }
    }

    @Test
    void openingTheGateLetsTheSleeperOut() {
        Chamber chamber = Chamber.turned(new Vector3i(0, 64, 0), 0);
        build(chamber);
        List<Vector3i> gate = chamber.gate(terrain);
        assertEquals(2, gate.size());
        gate.forEach(brick -> changes.put(brick, Cell.OPEN));
        assertFalse(chamber.sealed(terrain));
        assertEquals(2, chamber.gaps(terrain));
        assertTrue(chamber.gate(terrain).isEmpty());
    }

    @Test
    void theGateAvoidsACliffFace() {
        changes.put(new Vector3i(0, 64, 4), Cell.SOLID);
        Chamber chamber = Chamber.turned(new Vector3i(0, 64, 0), 0);
        build(chamber);
        for (Vector3i brick : chamber.gate(terrain)) {
            assertEquals(2, brick.z);
        }
    }

    @Test
    void prefersTheSnuggestDirection() {
        for (int x = -4; x <= -1; x++) {
            for (int side = -1; side <= 1; side += 2) {
                changes.put(new Vector3i(x, 64, side), Cell.SOLID);
                changes.put(new Vector3i(x, 65, side), Cell.SOLID);
            }
        }
        Chamber chamber = Chamber.snuggest(terrain, 0, 64, 0, Chamber.MOST_BRICKS);
        assertNotNull(chamber);
        assertEquals(new Vector3i(-2, 64, 0), chamber.bed());
        assertNull(Chamber.snuggest(terrain, 0, 64, 0, 3));
    }

    @Test
    void refusesWaterHolesAndLowCeilings() {
        Chamber chamber = Chamber.turned(new Vector3i(0, 64, 0), 0);
        changes.put(new Vector3i(1, 64, 0), Cell.WATER);
        assertEquals(Chamber.UNFIT, chamber.gaps(terrain));
        changes.clear();
        changes.put(new Vector3i(0, 63, 1), Cell.OPEN);
        assertEquals(Chamber.UNFIT, chamber.gaps(terrain));
        changes.clear();
        changes.put(new Vector3i(0, 65, 0), Cell.SOLID);
        assertEquals(Chamber.UNFIT, chamber.gaps(terrain));
    }

    @Test
    void aHouseWithADoorIsAlreadyClosed() {
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                changes.put(new Vector3i(x, 66, z), Cell.SOLID);
                if (Math.max(Math.abs(x), Math.abs(z)) == 3) {
                    changes.put(new Vector3i(x, 64, z), Cell.SOLID);
                    changes.put(new Vector3i(x, 65, z), Cell.SOLID);
                }
            }
        }
        Chamber chamber = Chamber.turned(new Vector3i(0, 64, 0), 0);
        assertTrue(chamber.sealed(terrain));
        assertTrue(chamber.gate(terrain).isEmpty());
        changes.put(new Vector3i(3, 64, 0), Cell.DOOR);
        changes.put(new Vector3i(3, 65, 0), Cell.DOOR);
        assertTrue(chamber.sealed(terrain));
        changes.put(new Vector3i(3, 65, 0), Cell.OPEN);
        assertFalse(chamber.sealed(terrain));
    }
}
