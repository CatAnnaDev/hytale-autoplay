package fr.catanna.autoplay.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GazetteerTest {
    private static final Habitat CAVES = Habitat.whole("Zone3_Tier1");
    private static final Habitat FOREST = new Habitat("Zone1_Tier2", "Oak");

    private static Manifest read(String text) throws IOException {
        return new Manifest.Reader().read(new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void readsBlocksChestsAndCreaturesOfAStructure() throws IOException {
        Manifest manifest = read("""
            {"blocks": [{"x": 1, "name": "Rock_Stone"}, {"x": 2, "name": "Rock_Stone"},
              {"name": "Block_Spawner_Block", "components": {"BlockSpawner": {"BlockSpawnerId": "Zone3_Encounters"}}},
              {"name": "Rock_Stone"}],
             "entities": [{"Nameplate": {"Text": "name"}, "SpawnMarker": "Outlander", "note": "a \\"name\\" quoted"}]}""");
        assertEquals(Set.of("Rock_Stone", "Block_Spawner_Block"), manifest.blocks());
        assertEquals(Set.of("Zone3_Encounters"), manifest.troves());
        assertEquals(Set.of("Outlander"), manifest.lairs());
    }

    @Test
    void readsStructuresLargerThanItsBuffer() throws IOException {
        String filler = "{\"name\": \"Rock_Stone\"},".repeat(60_000);
        assertEquals(Set.of("Rock_Stone", "Ore_Cobalt"),
            read("[" + filler + "{\"name\": \"Ore_Cobalt\"}]").blocks());
    }

    @Test
    void survivesARestartButNotAGameUpdate(@TempDir Path folder) throws IOException {
        Gazetteer gazetteer = new Gazetteer();
        gazetteer.note(Gazetteer.Kind.BLOCK, "Ore_Cobalt", CAVES);
        gazetteer.note(Gazetteer.Kind.TROVE, "Zone3_Encounters", CAVES);
        gazetteer.note(Gazetteer.Kind.LAIR, "Outlander", FOREST);
        Path file = folder.resolve("map/places.tsv");
        gazetteer.save(file, "0.8.3");
        Gazetteer found = Gazetteer.load(file, "0.8.3");
        assertEquals(Set.of(CAVES), found.of(Gazetteer.Kind.BLOCK, "Ore_Cobalt"));
        assertEquals(Set.of(CAVES), found.of(Gazetteer.Kind.TROVE, "Zone3_Encounters"));
        assertEquals(Set.of(FOREST), found.of(Gazetteer.Kind.LAIR, "Outlander"));
        assertNull(Gazetteer.load(file, "0.9.0"));
    }

    @Test
    void recognisesWhereAThingLives() {
        assertTrue(CAVES.covers(new Survey.Site("Zone3_Tier1", "Tundra", Set.of(), false)));
        assertTrue(FOREST.covers(new Survey.Site("Zone1_Tier2", "Oak", Set.of(), false)));
        assertFalse(FOREST.covers(new Survey.Site("Zone1_Tier2", "Birch", Set.of(), false)));
        assertEquals(3, CAVES.rank());
    }
}
