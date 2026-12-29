package fr.catanna.autoplay.items;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class WishesTest {
    private static final Map<String, Formula> FORMULAS = Map.of(
        "Pickaxe", new Formula("Pickaxe", 1, "Bench", false, List.of(item("Bar", 3), item("Trunk", 2)), null),
        "Bar", new Formula("Bar", 1, "Bench", true, List.of(item("Ore", 2)), null),
        "Bench", new Formula("Bench", 1, null, false, List.of(item("Trunk", 4)), null),
        "Torch", new Formula("Torch", 4, null, false, List.of(item("Sap", 1)), null),
        "Loop", new Formula("Loop", 1, null, false, List.of(item("Loop", 1)), null));

    private static final Lore LORE = new Lore() {
        @Override
        public Formula formula(String item) {
            return FORMULAS.get(item);
        }

        @Override
        public String stationItem(String station) {
            return station;
        }

        @Override
        public String stationOf(String item) {
            return null;
        }

        @Override
        public boolean gatherable(MaterialQuantity material) {
            return true;
        }
    };

    private static MaterialQuantity item(String id, int quantity) {
        return new MaterialQuantity(id, null, null, quantity, null);
    }

    private static int wanted(String item, String... goals) {
        return Wishes.of(LORE, List.of(goals), (material, id) -> id.equals(material.getItemId())).stream()
            .filter(want -> want.fits().test(item)).mapToInt(Thrift.Want::amount).sum();
    }

    @Test
    void followsTheWholeChain() {
        assertEquals(6, wanted("Trunk", "Pickaxe"));
        assertEquals(3, wanted("Bar", "Pickaxe"));
        assertEquals(6, wanted("Ore", "Pickaxe"));
        assertEquals(0, wanted("Flower", "Pickaxe"));
    }

    @Test
    void addsGoalsAndSurvivesLoops() {
        assertEquals(1, wanted("Sap", "Torch", "Loop"));
        assertEquals(1, wanted("Loop", "Loop"));
    }
}
