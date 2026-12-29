package fr.catanna.autoplay.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CoffersTest {
    @Test
    void theStateIsReadFromTheBlock() {
        assertEquals(Coffers.State.LOCKED, Coffers.state("*Furniture_Goblin_Coffer_State_Definitions_Locked"));
        assertEquals(Coffers.State.ACTIVE, Coffers.state("*Furniture_Goblin_Coffer_State_Definitions_Active"));
        assertEquals(Coffers.State.ACTIVE, Coffers.state("*Furniture_Goblin_Coffer_State_Definitions_Loot_Rare"));
        assertEquals(Coffers.State.GONE, Coffers.state("Empty"));
    }

    @Test
    void aTrialIsNeverSearchedLikeAChest() {
        assertTrue(Coffers.trial("*Furniture_Goblin_Coffer_State_Definitions_Locked"));
        assertTrue(Coffers.trial("*Furniture_Goblin_Coffer_State_Definitions_Active"));
        assertFalse(Coffers.trial("Furniture_Goblin_Chest_Small"));
    }
}
