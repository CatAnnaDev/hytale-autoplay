package fr.catanna.autoplay.behavior;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.catanna.autoplay.behavior.Acreage.Chore;
import fr.catanna.autoplay.behavior.Acreage.Growth;
import java.util.HashSet;
import java.util.List;
import org.joml.Vector3d;
import org.joml.Vector3i;
import org.junit.jupiter.api.Test;

class AcreageTest {
    @Test
    void coversNinePlotsNearestFirst() {
        Vector3i center = new Vector3i(10, 64, -5);
        assertEquals(Acreage.SIZE, new HashSet<>(Acreage.plots(center)).size());
        assertEquals(new Vector3i(9, 64, -6), Acreage.plots(List.of(center), new Vector3d(0, 64, -20), 48).getFirst());
    }

    @Test
    void findsFlatGroundAwayFromTheBench() {
        Vector3i base = new Vector3i(0, 64, 0);
        Vector3i site = Acreage.site(base, soil -> soil.y == 63 && soil.x > 0);
        assertEquals(63, site.y);
        assertTrue(Math.max(Math.abs(site.x), Math.abs(site.z)) >= 4 && site.x >= 2);
        assertNull(Acreage.site(base, soil -> soil.y == 63 && soil.x % 3 != 0));
    }

    @Test
    void reapsThenReplants() {
        assertEquals(Chore.REAP, Acreage.judge(true, false, Growth.RIPE, 0, 0));
        assertEquals(Chore.SOW, Acreage.judge(true, false, Growth.EMPTY, 1, 1));
        assertEquals(Chore.NONE, Acreage.judge(true, false, Growth.EMPTY, 0, 1));
        assertEquals(Chore.NONE, Acreage.judge(true, false, Growth.GROWING, 9, 0));
    }

    @Test
    void tillsNoMoreThanItCanPlant() {
        assertEquals(Chore.TILL, Acreage.judge(false, true, Growth.EMPTY, 3, 2));
        assertEquals(Chore.NONE, Acreage.judge(false, true, Growth.EMPTY, 2, 2));
        assertEquals(Chore.CLEAR, Acreage.judge(false, true, Growth.WEED, 3, 2));
        assertEquals(Chore.NONE, Acreage.judge(false, false, Growth.EMPTY, 9, 0));
        assertEquals(Chore.NONE, Acreage.judge(false, true, Growth.BLOCKED, 9, 0));
    }

    @Test
    void countsEssenceAsSeeds() {
        assertEquals(5, Acreage.seeds(2, 7, 2));
    }
}
