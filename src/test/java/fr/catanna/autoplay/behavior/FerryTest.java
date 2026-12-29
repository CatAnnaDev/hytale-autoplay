package fr.catanna.autoplay.behavior;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.catanna.autoplay.items.Pads;
import fr.catanna.autoplay.motion.PathFinder;
import fr.catanna.autoplay.world.Chronicle;
import fr.catanna.autoplay.world.Terrain;
import fr.catanna.autoplay.world.Terrain.Cell;
import java.nio.file.Path;
import java.util.List;
import org.joml.Vector3i;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FerryTest {
    private static final Terrain FLAT = (x, y, z) -> y < 64 ? Cell.SOLID : Cell.OPEN;

    @TempDir
    Path folder;

    @Test
    void paysForPadsOnceWalkingHasCostAsMuch() {
        assertFalse(Fare.due(1000, 1200));
        assertTrue(Fare.due(3000, 1200));
        assertFalse(Fare.due(1_000_000, Double.POSITIVE_INFINITY));
    }

    @Test
    void finishesItsThoriumGearFirst() {
        assertFalse(Fare.equipped(List.of("Armor_Thorium_Chest")));
        assertFalse(Fare.equipped(List.of("Tool_Pickaxe_Iron", "Armor_Cobalt_Chest")));
        assertTrue(Fare.equipped(List.of("Tool_Pickaxe_Cobalt")));
        assertTrue(Fare.equipped(List.of()));
    }

    @Test
    void addsUpOnlyTripsBackToTheBaseAndRemembersThem() {
        Path file = folder.resolve("world.tsv");
        Chronicle records = new Chronicle(file, Runnable::run);
        records.remember("Workbench", new Vector3i(10, 64, 20));
        Fare.walked(records, 500, 500, 800);
        assertEquals(0, Fare.meters(records));
        Fare.walked(records, 10, 20, 800);
        Fare.walked(records, 10, 20, 450);
        assertEquals(1250, Fare.meters(new Chronicle(file, Runnable::run)));
        assertEquals(1, records.bases());
    }

    @Test
    void respectsThePlacementLimitOfTheGame() {
        assertEquals(List.of(2, 2, 3, 4, 6, 8, 8),
            List.of(0, 1, 2, 3, 4, 5, 6).stream().map(Pads::limit).toList());
    }

    @Test
    void wantsFlatOpenRoomForTheArch() {
        assertTrue(Berth.clear(FLAT, 0, 64, 0));
        assertFalse(Berth.clear((x, y, z) -> x == 2 && y == 66 && z == 0 ? Cell.SOLID : FLAT.at(x, y, z), 0, 64, 0));
        assertFalse(Berth.clear((x, y, z) -> x == 1 && y == 63 ? Cell.OPEN : FLAT.at(x, y, z), 0, 64, 0));
    }

    @Test
    void entersThePadFromItsOpenSides() {
        Vector3i pad = new Vector3i(5, 64, 5);
        assertTrue(Berth.faces(new PathFinder.Step(5, 64, 7), pad));
        assertTrue(Berth.faces(new PathFinder.Step(5, 65, 3), pad));
        assertFalse(Berth.faces(new PathFinder.Step(7, 64, 5), pad));
    }
}
