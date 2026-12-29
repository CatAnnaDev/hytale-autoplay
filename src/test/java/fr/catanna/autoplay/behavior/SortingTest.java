package fr.catanna.autoplay.behavior;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.catanna.autoplay.items.Thrift;
import org.junit.jupiter.api.Test;

class SortingTest {
    private static boolean common(String item, Thrift.Worth worth) {
        return Sorting.common(new Thrift.Holding((short) 0, item, 1, worth));
    }

    @Test
    void onlyEverydayStuffCanBeInExcess() {
        assertTrue(common("Ingredient_Stick", Thrift.Worth.GOODS));
        assertTrue(common("Food_Pork_Raw", Thrift.Worth.SUPPLY));
        assertFalse(common("Ore_Iron", Thrift.Worth.SUPPLY));
        assertFalse(common("Ingredient_Voidheart", Thrift.Worth.TREASURE));
        assertFalse(common("Tool_Pickaxe_Iron", Thrift.Worth.GEAR));
    }
}
