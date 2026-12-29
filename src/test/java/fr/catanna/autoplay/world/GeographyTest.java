package fr.catanna.autoplay.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.joml.Vector3d;
import org.joml.Vector3i;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GeographyTest {
    @TempDir
    Path folder;

    private static void walk(Footpaths paths, int blocks, boolean outdoors) {
        for (int x = 0; x <= blocks; x++) {
            paths.tread(new Vector3d(x + 0.5, 64, 0.5), () -> outdoors);
        }
    }

    private static boolean linked(Footpaths paths, int from, int to) {
        for (int slot = 0; slot < Footpaths.LINKS; slot++) {
            if (paths.link(from, slot) == to) {
                return true;
            }
        }
        return false;
    }

    @Test
    void findsTheSameWorldAfterARestart() {
        Path file = folder.resolve("deep").resolve("world.map");
        Geography before = Geography.open(file, Runnable::run);
        before.chart().scar(100, -40);
        walk(before.paths(), 60, true);
        before.save();
        Geography after = Geography.open(file, Runnable::run);
        assertEquals(1, Chart.scars(after.chart().at(100, -40)));
        assertEquals(before.paths().size(), after.paths().size());
        int start = after.paths().nearest(0.5, 64, 0.5, 4);
        assertEquals(new Vector3i(0, 64, 0), after.paths().place(start));
        assertTrue(after.paths().outdoors(start));
        assertTrue(linked(after.paths(), start, after.paths().nearest(6.5, 64, 0.5, 4)));
    }

    @Test
    void startsAfreshWhenTheFileIsDamaged() throws IOException {
        Path file = folder.resolve("world.map");
        Files.write(file, new byte[] {1, 2, 3, 4});
        Geography map = Geography.open(file, Runnable::run);
        assertEquals(0, map.chart().size());
        assertEquals(0, map.paths().size());
    }

    @Test
    void writesNothingWhenNothingWasLearnt() {
        Path file = folder.resolve("world.map");
        Geography.open(file, Runnable::run).save();
        assertFalse(Files.exists(file));
    }

    @Test
    void neverLinksPlacesAcrossATeleport() {
        Footpaths paths = new Footpaths();
        paths.tread(new Vector3d(0.5, 64, 0.5), () -> true);
        paths.tread(new Vector3d(900.5, 64, 0.5), () -> true);
        assertFalse(linked(paths, 0, 1) || linked(paths, 1, 0));
    }

    @Test
    void remembersASheerDropAsOneWay() {
        Footpaths paths = new Footpaths();
        paths.tread(new Vector3d(0.5, 74, 0.5), () -> true);
        paths.tread(new Vector3d(2.5, 64, 0.5), () -> true);
        assertTrue(linked(paths, 0, 1));
        assertFalse(linked(paths, 1, 0));
    }

    @Test
    void staysBoundedAndKeepsRecentPaths() {
        Footpaths paths = new Footpaths();
        int far = 6 * (Footpaths.CAPACITY + 500);
        walk(paths, far, true);
        assertTrue(paths.size() <= Footpaths.CAPACITY);
        assertTrue(paths.nearest(far, 64, 0.5, 8) >= 0);
        assertEquals(-1, paths.nearest(0.5, 64, 0.5, 8));
        int late = paths.nearest(far - 60, 64, 0.5, 8);
        assertTrue(paths.link(late, 0) >= 0 && paths.span(late, paths.link(late, 0)) < 14);
    }
}
