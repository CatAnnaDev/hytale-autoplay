package fr.catanna.autoplay.items;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ReservesTest {
    private static final Map<String, Integer> CHEST = Map.of("Trunk", 7, "Ore", 4);

    private static final Supplies BAG = new Supplies() {
        @Override
        public int count(MaterialQuantity material) {
            return "Trunk".equals(material.getItemId()) ? 3 : 0;
        }

        @Override
        public boolean owns(String item) {
            return false;
        }

        @Override
        public boolean placed(String station) {
            return false;
        }
    };

    private final Reserves reserves =
        new Reserves(BAG, material -> CHEST.getOrDefault(material.getItemId(), 0));

    private static MaterialQuantity item(String id, int quantity) {
        return new MaterialQuantity(id, null, null, quantity, null);
    }

    private List<Integer> missing(Step step) {
        return reserves.lacking(step).stream().map(Step.Gather::missing).toList();
    }

    @Test
    void countsBothPlaces() {
        assertEquals(10, reserves.count(item("Trunk", 1)));
    }

    @Test
    void asksOnlyForWhatTheBagLacks() {
        Formula chest = new Formula("Chest", 1, null, false, List.of(item("Trunk", 10)), null);
        assertEquals(List.of(7), missing(new Step.Craft(chest)));
        Formula handle = new Formula("Handle", 1, null, false, List.of(item("Trunk", 3)), null);
        assertEquals(List.of(), missing(new Step.Craft(handle)));
    }

    @Test
    void smeltingAlsoNeedsFuel() {
        Formula bar = new Formula("Bar", 1, "Furnace", true, List.of(item("Ore", 1)), null);
        assertEquals(List.of(4, 2), missing(new Step.Smelt(bar, 4)));
    }

    @Test
    void takesFromTheChestBeforeGathering() {
        assertEquals(List.of(4), missing(new Step.Gather(item("Ore", 1), 9)));
        assertEquals(List.of(2), missing(new Step.Gather(item("Ore", 1), 2)));
        assertEquals(List.of(), missing(new Step.Gather(item("Sap", 1), 2)));
    }

    @Test
    void aFarChestCountsButNeverInterruptsAHarvest() {
        Reserves far = new Reserves(BAG, material -> 7, material -> 0);
        assertEquals(10, far.count(item("Trunk", 1)));
        assertEquals(List.of(), far.lacking(new Step.Gather(item("Trunk", 1), 5)));
    }
}
