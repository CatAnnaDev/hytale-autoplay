package fr.catanna.autoplay.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ForecastTest {
    private final Map<String, Integer> bag = new HashMap<>();
    private int level = 1;
    private final Map<String, Formula> formulas = Map.of(
        "Daggers", new Formula("Daggers", 1, null, false, List.of(item("Bar", 4), item("Leather", 2)), null),
        "Drill", new Formula("Drill", 1, "Bench", false, List.of(item("Bar", 1)), null, 2),
        "Chest", new Formula("Chest", 1, null, false, List.of(item("Bar", 16)), null),
        "Leather", new Formula("Leather", 1, null, true, List.of(item("Hide", 1)), null),
        "Bar", new Formula("Bar", 1, null, true, List.of(item("Ore_Iron", 1)), null));

    private final Lore lore = new Lore() {
        @Override
        public Formula formula(String item) {
            return formulas.get(item);
        }

        @Override
        public String stationItem(String station) {
            return null;
        }

        @Override
        public String stationOf(String item) {
            return null;
        }

        @Override
        public boolean gatherable(MaterialQuantity material) {
            return true;
        }

        @Override
        public List<MaterialQuantity> upgrade(String station, int level) {
            return level == 1 ? List.of(item("Bar", 20), item("Venom", 15)) : List.of(item("Ember", 9));
        }

        @Override
        public boolean huntable(MaterialQuantity material) {
            return "Hide".equals(material.getItemId()) || "Venom".equals(material.getItemId());
        }
    };

    private final Supplies supplies = new Supplies() {
        @Override
        public int count(MaterialQuantity material) {
            return bag.getOrDefault(material.getItemId(), 0);
        }

        @Override
        public boolean owns(String item) {
            return bag.getOrDefault(item, 0) > 0;
        }

        @Override
        public boolean placed(String station) {
            return false;
        }

        @Override
        public int level(String station) {
            return level;
        }
    };

    private static MaterialQuantity item(String id, int quantity) {
        return new MaterialQuantity(id, null, null, quantity, null);
    }

    @Test
    void addsUpTheOreOfEveryGoalMinusWhatIsHeld() {
        bag.putAll(Map.of("Bar", 3, "Ore_Iron", 5));
        List<MaterialQuantity> ores = new Forecast(lore, supplies).ores(List.of("Daggers", "Chest"));
        assertEquals(1, ores.size());
        assertEquals(12, ores.getFirst().getQuantity());
    }

    @Test
    void separatesGameFromOre() {
        List<MaterialQuantity> game = new Forecast(lore, supplies).game(List.of("Daggers"));
        assertEquals("Hide", game.getFirst().getItemId());
        bag.putAll(Map.of("Leather", 2));
        assertTrue(new Forecast(lore, supplies).game(List.of("Daggers")).isEmpty());
    }

    @Test
    void foreseesWhatTheNextBenchLevelCosts() {
        Forecast forecast = new Forecast(lore, supplies);
        assertEquals(21, forecast.ores(List.of("Drill")).getFirst().getQuantity());
        assertEquals(15, forecast.game(List.of("Drill")).getFirst().getQuantity());
        level = 2;
        assertEquals(1, forecast.ores(List.of("Drill")).getFirst().getQuantity());
        assertTrue(forecast.game(List.of("Drill")).isEmpty());
    }

    @Test
    void paysForEachBenchOnce() {
        bag.put("Bar", 5);
        assertEquals(21, new Forecast(lore, supplies).ores(List.of("Drill", "Daggers", "Drill")).getFirst()
            .getQuantity());
    }

    @Test
    void aGoalIsSuppliedOnceNothingIsLeftToHuntOrMine() {
        Forecast forecast = new Forecast(lore, supplies);
        bag.putAll(Map.of("Bar", 1, "Ore_Iron", 3, "Hide", 1));
        assertFalse(forecast.supplied("Daggers"));
        bag.put("Hide", 2);
        assertTrue(forecast.supplied("Daggers"));
        assertFalse(forecast.supplied("Chest"));
        assertFalse(forecast.supplied("Drill"));
    }
}
