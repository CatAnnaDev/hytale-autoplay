package fr.catanna.autoplay.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ApothecaryTest {
    private static final double NEAR = 5;
    private static final double AWAY = 500;
    private static final Set<String> WILD = Set.of("Plant_Fruit_Berries_Red", "Plant_Petals_Blood", "Ore_Gold", "Rock",
        "Sands", "Wood_Trunk");

    private final Map<String, Integer> bag = new HashMap<>(Map.of("Fuel", 50));
    private final Set<String> placed = new HashSet<>(Set.of("Workbench", "Furnace"));
    private final Map<String, Integer> levels = new HashMap<>(Map.of("Workbench", 2));

    private static MaterialQuantity item(String id, int quantity) {
        return new MaterialQuantity(id, null, null, quantity, null);
    }

    private static MaterialQuantity resource(String id, int quantity) {
        return new MaterialQuantity(null, id, null, quantity, null);
    }

    private static Formula brew(String output, int tier, MaterialQuantity... inputs) {
        return new Formula(output, 1, Apothecary.STATION, false, List.of(inputs), null, tier);
    }

    private final Lore lore = new Lore() {
        private final Map<String, Formula> formulas = Map.of(
            Apothecary.BENCH, new Formula(Apothecary.BENCH, 1, "Workbench", false, List.of(resource("Rock", 20),
                item("Ingredient_Bar_Gold", 5), item("Ingredient_Sac_Venom", 10),
                item("Ingredient_Bone_Fragment", 10)), null, 2),
            "Ingredient_Bar_Gold", new Formula("Ingredient_Bar_Gold", 1, "Furnace", true,
                List.of(item("Ore_Gold", 1)), null),
            "Potion_Empty", new Formula("Potion_Empty", 1, "Furnace", true, List.of(resource("Sands", 1)), null),
            "Potion_Empty_Small", new Formula("Potion_Empty_Small", 2, Apothecary.STATION, false,
                List.of(item("Potion_Empty", 1)), null),
            "Potion_Health_Lesser", brew("Potion_Health_Lesser", 1, item("Potion_Empty_Small", 1),
                item("Plant_Fruit_Berries_Red", 6), item("Plant_Petals_Blood", 3)),
            "Potion_Health_Small", brew("Potion_Health_Small", 2, item("Potion_Health_Lesser", 1),
                item("Plant_Crop_Health1", 1)),
            "Potion_Antidote", brew("Potion_Antidote", 1, item("Potion_Empty", 1), item("Ingredient_Fibre", 5),
                item("Ingredient_Life_Essence", 2), item("Ingredient_Sac_Venom", 1)));

        @Override
        public Formula formula(String item) {
            return formulas.get(item);
        }

        @Override
        public String stationItem(String station) {
            return Apothecary.STATION.equals(station) ? Apothecary.BENCH : null;
        }

        @Override
        public String stationOf(String item) {
            return Apothecary.BENCH.equals(item) ? Apothecary.STATION : null;
        }

        @Override
        public boolean gatherable(MaterialQuantity material) {
            return WILD.contains(material.getItemId() == null ? material.getResourceTypeId() : material.getItemId());
        }

        @Override
        public boolean huntable(MaterialQuantity material) {
            return "Ingredient_Sac_Venom".equals(material.getItemId())
                || "Ingredient_Bone_Fragment".equals(material.getItemId());
        }

        @Override
        public List<MaterialQuantity> upgrade(String station, int level) {
            return Apothecary.STATION.equals(station) && level == 1
                ? List.of(item("Ingredient_Bar_Silver", 5), item("Rock_Gem_Emerald", 1)) : List.of();
        }
    };

    private final Supplies supplies = new Supplies() {
        @Override
        public int count(MaterialQuantity material) {
            return bag.getOrDefault(
                material.getItemId() == null ? material.getResourceTypeId() : material.getItemId(), 0);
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
            return levels.getOrDefault(station, 1);
        }
    };

    private final Planner planner = new Planner(lore, supplies);

    private Step step(double workbench, double station) {
        Plan plan = Apothecary.restock(planner, supplies, workbench, station);
        return plan == null ? null : plan.step();
    }

    private static String crafted(Step step) {
        return assertInstanceOf(Step.Craft.class, step).formula().output();
    }

    private void benchInputs() {
        bag.putAll(Map.of("Rock", 20, "Ingredient_Bar_Gold", 5, "Ingredient_Sac_Venom", 10,
            "Ingredient_Bone_Fragment", 10));
    }

    @Test
    void neverHuntsForTheBench() {
        assertNull(step(NEAR, AWAY));
        benchInputs();
        bag.put("Ingredient_Sac_Venom", 9);
        assertNull(step(NEAR, AWAY));
    }

    @Test
    void buildsThenPlacesTheBench() {
        benchInputs();
        assertEquals(Apothecary.BENCH, crafted(step(NEAR, AWAY)));
        assertNull(step(AWAY, AWAY));
        bag.put(Apothecary.BENCH, 1);
        assertEquals(Apothecary.STATION, assertInstanceOf(Step.Place.class, step(NEAR, AWAY)).station());
    }

    @Test
    void waitsForTheSecondWorkbenchLevel() {
        benchInputs();
        levels.put("Workbench", 1);
        assertNull(step(NEAR, AWAY));
        assertFalse(Apothecary.widen(List.of("Goal"), supplies).contains(Apothecary.BENCH));
    }

    @Test
    void smeltsTheGoldItCarries() {
        benchInputs();
        bag.remove("Ingredient_Bar_Gold");
        assertNull(step(NEAR, AWAY));
        bag.put("Ore_Gold", 5);
        assertEquals(5, assertInstanceOf(Step.Smelt.class, step(NEAR, AWAY)).times());
    }

    @Test
    void brewsUntilTheReserveIsFull() {
        placed.add(Apothecary.STATION);
        bag.putAll(Map.of("Potion_Empty_Small", 4, "Plant_Fruit_Berries_Red", 30, "Plant_Petals_Blood", 20));
        assertEquals("Potion_Health_Lesser", crafted(step(NEAR, NEAR)));
        assertNull(step(NEAR, AWAY));
        bag.put("Potion_Health_Lesser", 6);
        assertNull(step(NEAR, NEAR));
    }

    @Test
    void improvesAPotionEvenWithAFullReserve() {
        placed.add(Apothecary.STATION);
        bag.putAll(Map.of("Potion_Health_Lesser", 6, "Plant_Crop_Health1", 1));
        assertNull(step(NEAR, NEAR));
        levels.put(Apothecary.STATION, 2);
        assertEquals("Potion_Health_Small", crafted(step(NEAR, NEAR)));
    }

    @Test
    void looksForPlantsOnlyWhenTheReserveIsLow() {
        placed.add(Apothecary.STATION);
        bag.put("Potion_Empty_Small", 1);
        assertEquals("Plant_Fruit_Berries_Red",
            assertInstanceOf(Step.Gather.class, step(NEAR, NEAR)).material().getItemId());
        bag.put("Potion_Health_Lesser", 3);
        assertNull(step(NEAR, NEAR));
    }

    @Test
    void brewsAntidotesFromSpareVenom() {
        placed.add(Apothecary.STATION);
        bag.putAll(Map.of("Potion_Health_Lesser", 6, "Potion_Empty", 1, "Ingredient_Fibre", 5,
            "Ingredient_Life_Essence", 2, "Ingredient_Sac_Venom", 1));
        assertEquals("Potion_Antidote", crafted(step(NEAR, NEAR)));
    }

    @Test
    void leavesPromisedMaterialsAlone() {
        List<MaterialQuantity> venom = List.of(item("Ingredient_Sac_Venom", 10));
        bag.put("Ingredient_Sac_Venom", 15);
        assertTrue(Apothecary.spares(supplies, venom, List.of()));
        assertTrue(Apothecary.spares(supplies, venom, List.of(item("Ingredient_Sac_Venom", 5))));
        assertFalse(Apothecary.spares(supplies, venom, List.of(item("Ingredient_Sac_Venom", 6))));
    }

    @Test
    void upgradesTheBenchWithWhatItHolds() {
        placed.add(Apothecary.STATION);
        bag.putAll(Map.of("Ingredient_Bar_Silver", 5, "Rock_Gem_Emerald", 1));
        assertInstanceOf(Step.Upgrade.class, step(NEAR, NEAR));
    }

    @Test
    void widensTheGoalsWithWhatIsMissing() {
        assertEquals(List.of(Apothecary.BENCH, "Goal"), Apothecary.widen(List.of("Goal"), supplies));
        placed.add(Apothecary.STATION);
        assertEquals(List.of("Potion_Antidote", "Potion_Health_Lesser", "Goal"),
            Apothecary.widen(List.of("Goal"), supplies));
        bag.putAll(Map.of("Potion_Health", 6, "Potion_Antidote", 2));
        assertEquals(List.of("Goal"), Apothecary.widen(List.of("Goal"), supplies));
    }

    @Test
    void sortingKeepsTheReserve() {
        List<Thrift.Holding> bag = List.of(
            new Thrift.Holding((short) 0, "Potion_Health_Lesser", 10, Thrift.Worth.SUPPLY),
            new Thrift.Holding((short) 1, "Potion_Antidote", 1, Thrift.Worth.SUPPLY),
            new Thrift.Holding((short) 2, "Potion_Morph_Dog", 1, Thrift.Worth.SUPPLY));
        List<Thrift.Verdict> verdicts = Thrift.sort(bag, Apothecary.reserve(), new Thrift.Rule(Thrift.Depot.EVERYTHING, 9, true, true));
        for (Thrift.Verdict verdict : verdicts) {
            assertEquals(verdict.holding().slot() == 2 ? Thrift.Fate.STORE : Thrift.Fate.KEEP, verdict.fate());
        }
    }
}
