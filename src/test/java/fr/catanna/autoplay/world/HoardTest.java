package fr.catanna.autoplay.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.nio.file.Path;
import java.util.List;
import org.joml.Vector3i;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class HoardTest {
    private static final Vector3i CHEST = new Vector3i(-3, 64, 9);
    private static final Vector3i OVEN = new Vector3i(4, 64, 2);

    @TempDir
    private Path folder;

    private Hoard open() {
        return new Hoard(folder.resolve("memory/world.hoard"), Runnable::run);
    }

    @Test
    void remembersContentsAndCookingAfterARestart() {
        Hoard first = open();
        first.note(CHEST, new Hoard.Store(Hoard.Kind.CHEST,
            List.of(new Hoard.Good("Tool_Pickaxe_Iron", 1, 12.5, 200, true)), 17));
        first.note(OVEN, new Hoard.Store(Hoard.Kind.OVEN, List.of(new Hoard.Good("Bar", 4, 0, 0, true),
            new Hoard.Good("Ore", 6, 0, 0, false)), 0));
        first.cook(List.of(new Hoard.Cooking(OVEN, "Bar", 10, 123456)));
        Hoard second = open();
        assertEquals(first.at(CHEST), second.at(CHEST));
        assertEquals(first.cookings(), second.cookings());
        assertEquals(4, second.ready(OVEN, "Bar"));
        assertEquals(0, second.ready(OVEN, "Ore"));
        assertEquals(11, second.items());
    }

    @Test
    void forgetsOnlyWhatIsGone() {
        Chronicle records = new Chronicle(folder.resolve("world.tsv"), Runnable::run);
        records.remember("Furnace", OVEN);
        records.hoard().note(OVEN, new Hoard.Store(Hoard.Kind.OVEN, List.of(), 0));
        records.prune("Furnace", CHEST::equals);
        assertEquals(1, records.hoard().places().size());
        records.prune("Furnace", OVEN::equals);
        assertNull(records.hoard().at(OVEN));
    }
}
