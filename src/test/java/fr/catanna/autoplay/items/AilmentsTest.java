package fr.catanna.autoplay.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class AilmentsTest {
    @Test
    void addsUpThePoisonLeftToSuffer() {
        assertEquals(18, Ailments.NONE.with("Poison_T1", 16).venom(), 1e-9);
        assertEquals(72 + 12, Ailments.NONE.with("Poison_T3", 31).with("Ability_Poison_Stack_A", 6).venom(), 1e-9);
    }

    @Test
    void ignoresPoisonNoAntidoteCures() {
        assertSame(Ailments.NONE, Ailments.NONE.with("Dungeon_Cauldron_Goo_Poison", 3));
    }

    @Test
    void waterSparesWhatTheFireHasLeft() {
        Ailments burning = Ailments.NONE.with("Lava_Burn", 5);
        assertEquals(30, burning.spared(10, 5), 1e-9);
        assertEquals(0, burning.spared(40, 5), 1e-9);
    }

    @Test
    void remembersActivePotions() {
        Ailments potions = Ailments.NONE.with("Potion_Health_Regen_Small", 3).with("Potion_Signature_Regen_Lesser", 9);
        assertEquals(2, potions.mending());
        assertTrue(potions.energized());
    }
}
