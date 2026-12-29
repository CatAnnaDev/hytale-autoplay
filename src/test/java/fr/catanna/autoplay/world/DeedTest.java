package fr.catanna.autoplay.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.catanna.autoplay.world.Blueprint.Piece;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.joml.Vector3i;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DeedTest {
    @TempDir
    Path folder;

    private static Blueprint plan() {
        return new Blueprint("cabane", List.of(
            new Piece(new Vector3i(-10, 64, 5), "Rock_Stone_Cobble", 0, List.of()),
            new Piece(new Vector3i(-8, 65, -5), "Furniture_Crude_Door", 3, List.of(new Vector3i(-8, 66, -5)))),
            Set.of(new Vector3i(-9, 65, 0)), List.of(new Vector3i(-9, 65, 0)));
    }

    private Deed deed() {
        return new Deed(folder.resolve("monde.tsv.house"), Runnable::run);
    }

    @Test
    void aProjectSurvivesARestart() {
        Deed deed = deed();
        assertEquals(Deed.Stage.NONE, deed.stage());
        assertNull(deed.house());
        deed.open(plan());
        deed.prop(new Vector3i(1, 2, 3));
        deed.prop(new Vector3i(4, 5, 6));
        deed.unprop(new Vector3i(1, 2, 3));
        Deed reread = deed();
        assertEquals(Deed.Stage.OPEN, reread.stage());
        assertEquals(plan(), reread.house());
        assertEquals(Set.of(new Vector3i(4, 5, 6)), reread.props());
        assertEquals(List.of(), reread.berth());
        reread.mark(Deed.Stage.BUILT);
        assertEquals(List.of(new Vector3i(-9, 65, 0)), deed().berth());
    }

    @Test
    void theHouseIsGuarded() {
        Deed deed = deed();
        assertFalse(deed.guards(new Vector3i(-10, 64, 5)));
        deed.open(plan());
        assertTrue(deed.guards(new Vector3i(-10, 64, 5)));
        assertTrue(deed.covers(-9, 6));
        assertFalse(deed.covers(-9, 7));
        assertFalse(deed.guards(new Vector3i(-20, 64, 5)));
    }

    @Test
    void onlyAFinishedHouseIsTheBase() {
        Deed deed = deed();
        assertFalse(deed.home(new Vector3i(-10, 64, 5)));
        deed.open(plan());
        assertFalse(deed.home(new Vector3i(-10, 64, 5)));
        deed.mark(Deed.Stage.BUILT);
        assertTrue(deed.home(new Vector3i(-10, 64, 20)));
        assertFalse(deed.home(new Vector3i(-10, 64, 40)));
    }
}
