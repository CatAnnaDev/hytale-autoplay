package fr.catanna.autoplay.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class PlannerTest {
    private final Map<String, Integer> bag = new HashMap<>();
    private final Map<String, Integer> levels = new HashMap<>();
    private final Set<String> placed = new HashSet<>();
    private final Map<String, Formula> formulas = Map.of(
        "Drill", new Formula("Drill", 1, "Bench", false, List.of(item("Trunk", 1)), null, 2),
        "Pickaxe", new Formula("Pickaxe", 1, "Bench", false, List.of(item("Bar", 3), item("Trunk", 2)), null),
        "Bar", new Formula("Bar", 1, "Furnace", true, List.of(item("Ore", 1)), null),
        "Furnace", new Formula("Furnace", 1, "Bench", false, List.of(item("Rock", 6)), null),
        "Bench", new Formula("Bench", 1, null, false, List.of(item("Trunk", 4)), null));

    private final Set<String> hunted = new HashSet<>();
    private final Set<String> unfueled = new HashSet<>();

    private final Lore lore = new Lore() {
        @Override
        public boolean huntable(MaterialQuantity material) {
            return hunted.contains(material.getItemId());
        }

        @Override
        public boolean fueled(String station) {
            return !unfueled.contains(station);
        }

        @Override
        public List<MaterialQuantity> upgrade(String station, int level) {
            return level == 1 ? List.of(item("Trunk", 5)) : List.of();
        }

        @Override
        public Formula formula(String item) {
            return formulas.get(item);
        }

        @Override
        public String stationItem(String station) {
            return station;
        }

        @Override
        public String stationOf(String item) {
            return item.equals("Bench") || item.equals("Furnace") ? item : null;
        }

        @Override
        public boolean gatherable(MaterialQuantity material) {
            return !"Bar".equals(material.getItemId());
        }
    };

    private final Supplies supplies = new Supplies() {
        @Override
        public int count(MaterialQuantity material) {
            return bag.getOrDefault(material.getItemId() == null ? material.getResourceTypeId() : material.getItemId(), 0);
        }

        @Override
        public boolean owns(String item) {
            return bag.getOrDefault(item, 0) > 0;
        }

        @Override
        public int level(String station) {
            return levels.getOrDefault(station, 1);
        }

        @Override
        public boolean placed(String station) {
            return placed.contains(station);
        }
    };

    private static MaterialQuantity item(String id, int quantity) {
        return new MaterialQuantity(id, null, null, quantity, null);
    }

    private Plan plan() {
        return new Planner(lore, supplies).next(List.of(List.of("Pickaxe"), List.of("Bench")));
    }

    private void assertGathers(String material, int missing) {
        Step.Gather gather = assertInstanceOf(Step.Gather.class, plan().step());
        MaterialQuantity wanted = gather.material();
        assertEquals(material, wanted.getItemId() == null ? wanted.getResourceTypeId() : wanted.getItemId());
        assertEquals(missing, gather.missing());
    }

    @Test
    void climbsTheWholeChain() {
        assertGathers("Trunk", 4);
        bag.put("Trunk", 4);
        assertEquals("Bench", assertInstanceOf(Step.Craft.class, plan().step()).formula().output());
        bag.putAll(Map.of("Trunk", 0, "Bench", 1));
        assertGathers("Rock", 6);
        bag.put("Rock", 6);
        Step.Place place = assertInstanceOf(Step.Place.class, plan().step());
        assertEquals("Bench", place.station());
        assertEquals(6, place.inputs().getFirst().getQuantity());
        placed.add("Bench");
        bag.putAll(Map.of("Bench", 0, "Rock", 0));
        assertGathers("Rock", 6);
        placed.add("Furnace");
        assertGathers("Ore", 3);
        bag.put("Ore", 3);
        assertGathers("Wood_Trunk", 2);
        bag.put("Fuel", 2);
        assertEquals(3, assertInstanceOf(Step.Smelt.class, plan().step()).times());
        bag.putAll(Map.of("Ore", 0, "Bar", 3, "Trunk", 2));
        assertEquals("Pickaxe", assertInstanceOf(Step.Craft.class, plan().step()).formula().output());
        bag.put("Pickaxe", 1);
        assertNull(plan());
    }

    @Test
    void explainsWhy() {
        placed.add("Bench");
        assertEquals(List.of("Pickaxe", "Bar", "Furnace"), plan().reasons());
    }

    @Test
    void carriesWhatASpareNeeds() {
        Planner planner = new Planner(lore, supplies);
        assertInstanceOf(Step.Gather.class, planner.provision("Bench").step());
        bag.put("Trunk", 4);
        assertNull(planner.provision("Bench"));
    }

    @Test
    void huntsBeforeBuildingTheBenchItWouldLeaveBehind() {
        hunted.add("Ore");
        assertEquals(3, assertInstanceOf(Step.Hunt.class, plan().step()).missing());
        bag.put("Bar", 3);
        assertGathers("Trunk", 4);
    }

    @Test
    void smeltsBeforeBuildingTheBenchThatNeedsTheBars() {
        placed.add("Furnace");
        bag.put("Ore", 3);
        assertGathers("Wood_Trunk", 2);
        bag.put("Fuel", 2);
        assertEquals("Bar", assertInstanceOf(Step.Smelt.class, plan().step()).formula().output());
    }

    @Test
    void huntsWhatAnimalsCarry() {
        placed.addAll(Set.of("Bench", "Furnace"));
        hunted.add("Ore");
        assertEquals(3, assertInstanceOf(Step.Hunt.class, plan().step()).missing());
    }

    @Test
    void advancesOnTheRestWhileSomethingCannotBeFound() {
        placed.addAll(Set.of("Bench", "Furnace"));
        hunted.add("Ore");
        Planner planner = new Planner(lore, supplies, new Prospects(
            material -> 0, material -> "Ore".equals(material.getItemId()), material -> false, Homeland.ANYWHERE));
        assertEquals("Trunk", assertInstanceOf(Step.Gather.class,
            planner.make("Pickaxe", 1).step()).material().getItemId());
        bag.put("Trunk", 2);
        assertNull(planner.make("Pickaxe", 1));
    }

    @Test
    void neverChasesTheNextMetalBeforeThisOneIsDone() {
        placed.add("Bench");
        Lore metals = new Lore() {
            @Override
            public Formula formula(String item) {
                return switch (item) {
                    case "Sword_Iron" -> new Formula(item, 1, null, false, List.of(item("Hide", 1)), null);
                    case "Sword_Thorium" -> new Formula(item, 1, null, false, List.of(item("Trunk", 1)), null);
                    default -> null;
                };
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
        Planner planner = new Planner(metals, supplies, new Prospects(
            material -> 0, material -> "Hide".equals(material.getItemId()), material -> false, Homeland.ANYWHERE));
        assertNull(planner.next(List.of(List.of("Sword_Iron"), List.of("Sword_Thorium"))));
    }

    @Test
    void foreseesTheGameItsGearWillNeed() {
        hunted.add("Ore");
        bag.put("Bar", 1);
        List<MaterialQuantity> game = new Forecast(lore, supplies).game(List.of("Pickaxe"));
        assertEquals("Ore", game.getFirst().getItemId());
        assertEquals(2, game.getFirst().getQuantity());
    }

    @Test
    void needsNoFuelAtAPassiveStation() {
        placed.addAll(Set.of("Bench", "Furnace"));
        unfueled.add("Furnace");
        bag.put("Ore", 3);
        assertEquals(3, assertInstanceOf(Step.Smelt.class, plan().step()).times());
    }

    @Test
    void improvesTheStationBeforeAdvancedRecipes() {
        placed.add("Bench");
        Planner planner = new Planner(lore, supplies);
        Step.Gather gather = assertInstanceOf(Step.Gather.class, planner.make("Drill", 1).step());
        assertEquals(5, gather.missing());
        Plan plan = planner.make("Drill", 1);
        assertEquals("Bench niveau 2", plan.reasons().get(1));
        assertEquals(5, plan.needs().getFirst().material().getQuantity());
        bag.put("Trunk", 5);
        assertInstanceOf(Step.Upgrade.class, planner.make("Drill", 1).step());
        levels.put("Bench", 2);
        assertInstanceOf(Step.Craft.class, planner.make("Drill", 1).step());
    }

    @Test
    void returnsToADistantImprovedStationInsteadOfBuildingAnother() {
        levels.put("Bench", 2);
        Planner planner = new Planner(lore, supplies);
        bag.put("Trunk", 5);
        assertInstanceOf(Step.Craft.class, planner.make("Drill", 1).step());
        assertEquals("Drill", ((Step.Craft) planner.make("Drill", 1).step()).formula().output());
    }

    @Test
    void aLesserGoalNeverSpendsWhatABlockedOneIsWaitingFor() {
        placed.addAll(Set.of("Bench", "Furnace"));
        hunted.add("Trunk");
        bag.put("Trunk", 1);
        Planner planner = new Planner(lore, supplies, new Prospects(
            material -> 0, material -> true, material -> false, Homeland.ANYWHERE));
        levels.put("Bench", 2);
        assertInstanceOf(Step.Craft.class, planner.next(List.of(List.of("Drill"))).step());
        assertNull(planner.next(List.of(List.of("Pickaxe"), List.of("Drill"))));
    }
}
