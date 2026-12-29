package fr.catanna.autoplay.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class SolverTest {
    private static final Set<String> STASHED = Set.of("Spices", "Relic", "Recipe_Pie");

    private final Map<String, Integer> bag = new HashMap<>();
    private final Lore lore = new Lore() {
        @Override
        public Formula formula(String item) {
            return null;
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
            return false;
        }

        @Override
        public boolean huntable(MaterialQuantity material) {
            return "Essence".equals(material.getItemId());
        }

        @Override
        public boolean stashed(MaterialQuantity material) {
            return STASHED.contains(material.getItemId());
        }

        @Override
        public List<MaterialQuantity> price(String item) {
            return "Spices".equals(item) ? List.of(new MaterialQuantity("Essence", null, null, 20, null)) : List.of();
        }

        @Override
        public String scroll(String item) {
            return "Pie".equals(item) ? "Recipe_Pie" : null;
        }
    };
    private final Supplies supplies = new Supplies() {
        @Override
        public int count(MaterialQuantity material) {
            return bag.getOrDefault(material.getItemId(), 0);
        }

        @Override
        public boolean owns(String item) {
            return bag.containsKey(item);
        }

        @Override
        public boolean placed(String station) {
            return false;
        }
    };

    private Plan plan(String item) {
        return new Planner(lore, supplies).acquire(item, 1);
    }

    @Test
    void looksIntoChestsForWhatNothingElseGives() {
        assertEquals("Relic", assertInstanceOf(Step.Seek.class, plan("Relic").step()).material().getItemId());
        assertNull(plan("Legend"));
    }

    @Test
    void earnsThePriceBeforeSeeingTheMerchant() {
        assertEquals(20, assertInstanceOf(Step.Hunt.class, plan("Spices").step()).missing());
        bag.put("Essence", 20);
        assertInstanceOf(Step.Seek.class, plan("Spices").step());
    }

    @Test
    void looksForTheScrollOfARecipeItDoesNotKnow() {
        assertEquals("Recipe_Pie",
            assertInstanceOf(Step.Seek.class, plan("Pie").step()).material().getItemId());
        bag.put("Recipe_Pie", 1);
        assertNull(plan("Pie"));
    }

    @Test
    void onlyTheThreePortableBenchesArePlacedAwayFromHome() {
        assertFalse(new Step.Place("Bench_WorkBench", "Workbench").rooted());
        assertFalse(new Step.Place("Bench_Furnace", "Furnace").rooted());
        assertTrue(new Step.Place("Bench_Cooking", "Cookingbench").rooted());
        assertTrue(new Step.Place("Bench_Weapon", "Weapon_Bench").rooted());
        assertFalse(new Step.Place("Furniture_Crude_Chest_Small", "Workbench").rooted());
    }
}
