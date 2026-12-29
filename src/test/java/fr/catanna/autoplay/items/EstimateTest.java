package fr.catanna.autoplay.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class EstimateTest {
    private static final MaterialQuantity LOGS = new MaterialQuantity(null, Goals.WOOD, null, 4, null);

    private final Map<String, Integer> bag = new HashMap<>();
    private final Set<String> placed = new HashSet<>();
    private final Set<String> gathered = new HashSet<>(Set.of("Stick", "Ore", Goals.WOOD));
    private final Map<String, List<Formula>> formulas = Map.of(
        "Rope", List.of(new Formula("Rope", 1, "Loom", false, List.of(item("Silk", 2)), null),
            new Formula("Rope", 1, null, false, List.of(item("Stick", 2)), null)),
        "Silk", List.of(new Formula("Silk", 1, "Loom", false, List.of(item("Rope", 1)), null)),
        "Bow", List.of(new Formula("Bow", 1, null, false, List.of(item("Stick", 3), LOGS), null)),
        "Hut", List.of(new Formula("Hut", 1, null, false, List.of(item("Stick", 1)), null)));

    private final Lore lore = new Lore() {
        @Override
        public Formula formula(String item) {
            return formulas(item).isEmpty() ? null : formulas(item).getFirst();
        }

        @Override
        public List<Formula> formulas(String item) {
            return formulas.getOrDefault(item, List.of());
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
            return gathered.contains(name(material));
        }

        @Override
        public boolean shed(MaterialQuantity material) {
            return "Stick".equals(material.getItemId());
        }
    };

    private final Supplies supplies = new Supplies() {
        @Override
        public int count(MaterialQuantity material) {
            return bag.getOrDefault(name(material), 0);
        }

        @Override
        public boolean owns(String item) {
            return bag.getOrDefault(item, 0) > 0;
        }

        @Override
        public boolean placed(String station) {
            return placed.contains(station);
        }

        @Override
        public int level(String station) {
            return 1;
        }
    };

    private static MaterialQuantity item(String id, int quantity) {
        return new MaterialQuantity(id, null, null, quantity, null);
    }

    private static String name(MaterialQuantity material) {
        return material.getItemId() == null ? material.getResourceTypeId() : material.getItemId();
    }

    private Step.Gather gather(String goal) {
        return assertInstanceOf(Step.Gather.class, new Planner(lore, supplies).make(goal, 1).step());
    }

    @Test
    void picksTheRecipeItCanReallyFollow() {
        assertEquals(null, new Estimate(lore, supplies, material -> 0).best("Rope").station());
        placed.add("Loom");
        bag.put("Silk", 2);
        assertEquals("Loom", new Estimate(lore, supplies, material -> 0).best("Rope").station());
    }

    @Test
    void neverLoopsBetweenTwoRecipes() {
        gathered.clear();
        placed.add("Loom");
        assertEquals(Double.POSITIVE_INFINITY, new Estimate(lore, supplies, material -> 0).craft("Rope", 1));
    }

    @Test
    void buysTimeByCraftingWhatIsScarce() {
        gathered.add("Rope");
        assertTrue(new Estimate(lore, supplies, material -> 0).gather(item("Rope", 1), 1)
            < new Estimate(lore, supplies, material -> 0).craft("Rope", 1));
        Estimate scarce = new Estimate(lore, supplies, material -> "Rope".equals(material.getItemId()) ? 180 : 0);
        assertTrue(scarce.gather(item("Rope", 1), 1) > scarce.craft("Rope", 1));
    }

    @Test
    void fellsATreeFirstWhenBothWoodAndSticksAreMissing() {
        assertEquals("Stick", name(gather("Bow").material()));
        bag.put("Tool_Hatchet_Crude", 1);
        assertEquals(Goals.WOOD, name(gather("Bow").material()));
        assertEquals(4, gather("Bow").missing());
        bag.put(Goals.WOOD, 4);
        assertEquals("Stick", name(gather("Bow").material()));
        assertEquals("Stick", name(gather("Hut").material()));
    }

    @Test
    void fetchesFarOnlyWhatIsSlowToMake() {
        assertTrue(Chests.worthwhile("Ingredient_Bar_Iron") > Chests.worthwhile("Ore_Iron"));
        assertTrue(Chests.worthwhile("Ore_Iron") > Chests.worthwhile("Rubble_Stone"));
    }

    @Test
    void tellsBuildingsFromNature() {
        assertTrue(Toolkit.natural("Wood_Oak_Trunk"));
        assertTrue(Toolkit.natural("Rock_Stone"));
        assertFalse(Toolkit.natural("Wood_Hardwood_Planks"));
        assertFalse(Toolkit.natural("Rock_Stone_Cobble"));
        assertFalse(Toolkit.natural("Wood_Hardwood_Fence"));
    }
}
