package fr.catanna.autoplay.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.joml.Vector3d;
import org.joml.Vector3i;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ChronicleTest {
    @TempDir
    Path folder;

    private Chronicle open() {
        return new Chronicle(folder.resolve("memory/world.tsv"), Runnable::run);
    }

    @Test
    void basesAndGravesSurviveARestart() {
        Chronicle first = open();
        first.remember("Workbench", new Vector3i(-10, 64, 5));
        first.remember("Workbench", new Vector3i(90, 64, 5));
        first.mourn(new Vector3d(-3.5, 70.2, 8.9), 1234);
        Chronicle second = open();
        assertEquals(2, second.bases());
        assertEquals(new Vector3i(90, 64, 5), second.nearest("Workbench", new Vector3d(80, 64, 5), 200));
        assertNull(second.nearest("Workbench", new Vector3d(5000, 64, 5), 200));
        assertEquals(new Chronicle.Grave(new Vector3i(-4, 70, 8), 1234, 0), second.graves().getFirst());
    }

    @Test
    void onlyTheLastThreeDeathsAreKept() {
        Chronicle chronicle = open();
        for (int death = 0; death < 5; death++) {
            chronicle.mourn(new Vector3d(death * 100, 64, 0), death);
        }
        assertEquals(3, chronicle.graves().size());
        assertEquals(4, chronicle.graves().getFirst().expiry());
    }

    @Test
    void dyingAgainAtTheSamePlaceCountsAsAFailedTry() {
        Chronicle chronicle = open();
        chronicle.mourn(new Vector3d(0, 64, 0), 1);
        chronicle.mourn(new Vector3d(10, 64, 0), 2);
        chronicle.mourn(new Vector3d(5, 64, 0), 3);
        assertTrue(chronicle.graves().stream().allMatch(grave -> grave.tries() >= 1));
        assertEquals(2, chronicle.graves().getFirst().tries());
    }

    @Test
    void onlyTheFirstCampThenTheHouseIsTheBase() {
        Chronicle chronicle = open();
        Vector3i camp = new Vector3i(900, 64, 0);
        assertTrue(chronicle.based(camp));
        chronicle.remember("Workbench", new Vector3i(0, 64, 0));
        chronicle.remember("Workbench", camp);
        assertTrue(chronicle.based(new Vector3i(10, 64, 0)));
        assertFalse(chronicle.based(camp));
        chronicle.deed().open(new Blueprint("cabane", List.of(
            new Blueprint.Piece(new Vector3i(890, 64, 0), "Rock_Stone_Cobble", 0, List.of())), Set.of(), List.of()));
        assertTrue(chronicle.based(camp));
        assertFalse(chronicle.based(new Vector3i(0, 64, 0)));
    }

    @Test
    void aDestroyedBaseIsForgotten() {
        Chronicle chronicle = open();
        chronicle.remember("Furnace", new Vector3i(1, 2, 3));
        chronicle.prune("Furnace", place -> true);
        assertEquals(0, open().bases());
    }

    @Test
    void anImprovedBenchIsPreferredAndRemembered() {
        Chronicle chronicle = open();
        chronicle.remember("Workbench", new Vector3i(5, 64, 0));
        chronicle.remember("Workbench", new Vector3i(3000, 64, 0));
        chronicle.grade(new Vector3i(3000, 64, 0), 2);
        Chronicle later = open();
        assertEquals(1, later.rank("Workbench"));
        assertEquals(new Vector3i(5, 64, 0), later.seat("Workbench"));
        later.grade(new Vector3i(5, 64, 0), 3);
        assertEquals(3, open().rank("Workbench"));
        later.grade(new Vector3i(5, 64, 0), 1);
        assertEquals(new Vector3i(5, 64, 0), later.nearest("Workbench", new Vector3d(0, 64, 0), 200));
        assertEquals(new Vector3i(3000, 64, 0),
            later.nearest("Workbench", 2, new Vector3d(0, 64, 0), Double.POSITIVE_INFINITY));
        later.prune("Workbench", place -> place.x == 3000);
        assertEquals(1, open().rank("Workbench"));
    }

    @Test
    void whatFallsOutOfTheWorldIsLost() {
        Chronicle chronicle = open();
        chronicle.mourn(new Vector3d(0, -14, 0), 1);
        assertTrue(chronicle.graves().isEmpty());
    }
}
