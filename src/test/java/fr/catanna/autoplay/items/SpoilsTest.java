package fr.catanna.autoplay.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SpoilsTest {
    private final Spoils spoils = new Spoils();

    private static MaterialQuantity item(String id) {
        return new MaterialQuantity(id, null, null, 1, null);
    }

    @BeforeEach
    void observe() {
        spoils.learn("Pig", true, List.of("Hide", "Pork"));
        spoils.learn("Tamed_Pig", true, List.of("Hide", "Pork"));
        spoils.learn("Skeleton", false, List.of("Linen"));
        spoils.learn("Skeleton_Archer", false, List.of("Linen"));
        spoils.learn("Goblin_Miner", false, List.of("Ore"));
    }

    @Test
    void neverLearnsFromTamedAnimals() {
        assertEquals(Set.of("Pig"), spoils.rolesFor(item("Hide")));
        assertTrue(Spoils.tamed("Tamed_Pig"));
    }

    @Test
    void prefersAnimalsToRareBlocks() {
        assertTrue(spoils.worthHunting(item("Hide"), () -> 25));
    }

    @Test
    void fightsHostilesOnlyForWhatBlocksHardlyGive() {
        assertTrue(spoils.worthHunting(item("Linen"), () -> 1));
        assertFalse(spoils.worthHunting(item("Ore"), () -> 7));
        assertFalse(spoils.worthHunting(item("Stick"), () -> 0));
    }
}
