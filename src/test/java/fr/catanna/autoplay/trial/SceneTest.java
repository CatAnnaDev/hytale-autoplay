package fr.catanna.autoplay.trial;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class SceneTest {
    @Test
    void readsCuesInOrder() {
        Scene scene = Scene.parse(List.of("about demo", "hour 20", "limit 30", "block 1 0 2 Rock_Stone",
            "give Tool_Hatchet_Iron", "give Food_Bread 3", "spawn Wolf_Black 5 0 -2", "expect have Ore_Iron* >= 4",
            "after 2 spawn Wolf_Black 8 0 0", "expect litter <= 0", "forbid death"));
        assertEquals(20, scene.hour());
        assertEquals(List.of("give Tool_Hatchet_Iron", "give Food_Bread --quantity=3",
            "npc spawn Wolf_Black --posOffset=5,0,-2 --spawnOnGround"), scene.orders());
        assertEquals(1, scene.events().getFirst().step());
        assertEquals(2, scene.steps().size());
    }

    @Test
    void comparesBothWays() {
        assertTrue(Check.parse("have Ore_Iron >= 4").holds(4));
        assertFalse(Check.parse("have Ore_Iron >= 4").holds(3));
        assertTrue(Check.parse("litter <= 0").holds(0));
        assertTrue(Check.parse("death").holds(1));
        assertFalse(Check.parse("death").holds(0));
    }

    @Test
    void refusesUnknownCues() {
        assertThrows(IllegalArgumentException.class, () -> Scene.parse(List.of("dance", "expect death")));
        assertThrows(IllegalArgumentException.class, () -> Scene.parse(List.of("limit 5")));
    }

    @Test
    void everySceneOfTheProjectReads() throws IOException {
        try (Stream<Path> files = Files.list(Path.of("trials"))) {
            for (Path file : files.filter(path -> path.toString().endsWith(".trial")).toList()) {
                Scene.parse(Files.readAllLines(file));
            }
        }
    }
}
