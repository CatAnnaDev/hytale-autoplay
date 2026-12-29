package fr.catanna.autoplay.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class PackTest {
    @Test
    void opensOnlyTheNextSize() {
        assertTrue(Pack.opens("Upgrade_Backpack_1", 0));
        assertFalse(Pack.opens("Upgrade_Backpack_1", 9));
        assertFalse(Pack.opens("Upgrade_Backpack_2", 0));
        assertTrue(Pack.opens("Upgrade_Backpack_2", 9));
        assertFalse(Pack.opens("Ingredient_Stick", 0));
    }

    @Test
    void aBiggerPackCoversTheSmallerOnes() {
        assertFalse(Pack.covers(0, "Upgrade_Backpack_1"));
        assertTrue(Pack.covers(9, "Upgrade_Backpack_1"));
        assertTrue(Pack.covers(18, "Upgrade_Backpack_1"));
        assertFalse(Pack.covers(9, "Upgrade_Backpack_2"));
    }

    @Test
    void theFirstPackComesWithIronBeforeTheArmour() {
        int pack = Goals.PROGRESSION.indexOf(List.of("Upgrade_Backpack_1"));
        assertEquals(2, Goals.tier("Upgrade_Backpack_1"));
        assertEquals("Tool_Pickaxe_Iron", Goals.PROGRESSION.get(pack - 3).getFirst());
        assertEquals("Armor_Iron_Chest", Goals.PROGRESSION.get(pack + 1).getFirst());
    }
}
