package fr.catanna.autoplay.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.catanna.autoplay.world.Chart.Ground;
import fr.catanna.autoplay.world.Terrain.Cell;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

class ChartTest {
    private final Chart chart = new Chart();

    private static short[] filled(Ground ground, int height) {
        short[] tiles = new short[Chart.SIDE * Chart.SIDE];
        Arrays.fill(tiles, Chart.tile(ground, height));
        return tiles;
    }

    @Test
    void keepsGroundAndHeightApart() {
        for (Ground ground : Ground.values()) {
            assertEquals(ground, Chart.ground(Chart.tile(ground, 319)));
            assertEquals(319, Chart.height(Chart.tile(ground, 319)));
        }
    }

    @Test
    void readsBackTilesInNegativeChunks() {
        chart.record(-1, -2, filled(Ground.WATER, 90));
        assertEquals(Ground.WATER, Chart.ground(chart.at(-1, -33)));
        assertEquals(Ground.UNKNOWN, Chart.ground(chart.at(0, -33)));
    }

    @Test
    void remembersScarsWhenTheGroundIsSurveyedAgain() {
        chart.record(0, 0, filled(Ground.LAND, 80));
        for (int hurt = 0; hurt < 5; hurt++) {
            chart.scar(5, 9);
        }
        chart.record(0, 0, filled(Ground.LAND, 81));
        assertEquals(3, Chart.scars(chart.at(5, 9)));
        assertEquals(81, Chart.height(chart.at(5, 9)));
        assertEquals(0, Chart.scars(chart.at(13, 9)));
    }

    @Test
    void forgetsTheOldestChunksOnceFull() {
        for (int chunk = 0; chunk < Chart.CAPACITY + 10; chunk++) {
            chart.record(chunk, 0, filled(Ground.LAND, 70));
        }
        assertEquals(Chart.CAPACITY, chart.size());
        assertEquals(Ground.UNKNOWN, Chart.ground(chart.at(0, 0)));
        assertEquals(Ground.LAND, Chart.ground(chart.at((Chart.CAPACITY + 9) * 32, 0)));
    }

    @Test
    void onlyAsksToBeSavedWhenSomethingIsNew() {
        chart.record(0, 0, filled(Ground.LAND, 80));
        assertTrue(chart.settle());
        chart.record(0, 0, filled(Ground.LAND, 80));
        assertEquals(false, chart.settle());
    }

    @Test
    void tellsLandWaterLavaAndCliffsApart() {
        assertEquals(Ground.LAND, seen((x, y, z) -> y < 70 ? Cell.SOLID : Cell.OPEN));
        assertEquals(Ground.WATER, seen((x, y, z) -> y < 60 ? Cell.SOLID : y < 70 ? Cell.WATER : Cell.OPEN));
        assertEquals(Ground.LAVA, seen((x, y, z) -> y < 60 ? Cell.SOLID : y < 62 ? Cell.DANGER : Cell.OPEN));
        assertEquals(Ground.STEEP, seen((x, y, z) -> y < ((x & 3) == 1 ? 70 : 90) ? Cell.SOLID : Cell.OPEN));
    }

    @Test
    void looksThroughTreetops() {
        Terrain forest = (x, y, z) -> y < 70 || y == 80 ? Cell.SOLID : Cell.OPEN;
        assertEquals(70, Surveyor.ground(forest, 3, 3));
        assertTrue(!Cover.buried(forest, 3, 70, 3));
        assertTrue(Cover.buried(forest, 3, 40, 3));
    }

    @Test
    void waitsForChunksThatAreNotLoaded() {
        Terrain unloaded = (x, y, z) -> x < 32 && y >= 70 ? Cell.OPEN : Cell.SOLID;
        assertNull(Surveyor.read(unloaded, 1, 0));
        assertEquals(1, new Surveyor(chart).survey(unloaded, 40, 5, 1, 1));
        assertEquals(Ground.UNKNOWN, Chart.ground(chart.at(40, 5)));
        assertNotEquals(0, chart.size());
    }

    private static Ground seen(Terrain terrain) {
        return Chart.ground(Surveyor.read(terrain, 0, 0)[0]);
    }
}
