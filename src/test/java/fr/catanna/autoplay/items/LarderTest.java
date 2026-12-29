package fr.catanna.autoplay.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class LarderTest {
    private static final String COOKED = "Food_Wildmeat_Cooked";
    private static final String MEATS = "Meats";
    private static final String CAMPFIRE = "Campfire";
    private static final String BENCH = "Bench_Campfire";

    private final Map<String, Integer> bag = new HashMap<>(Map.of("Weapon_Sword_Crude", 1, "Fuel", 9));
    private boolean lit = true;

    private final Lore lore = new Lore() {
        @Override
        public Formula formula(String item) {
            return switch (item) {
                case COOKED -> new Formula(COOKED, 1, CAMPFIRE, true,
                    List.of(new MaterialQuantity(null, MEATS, null, 1, null)), null);
                case BENCH -> new Formula(BENCH, 1, null, false,
                    List.of(new MaterialQuantity("Ingredient_Stick", null, null, 4, null)), null);
                default -> null;
            };
        }

        @Override
        public String stationItem(String station) {
            return BENCH;
        }

        @Override
        public String stationOf(String item) {
            return BENCH.equals(item) ? CAMPFIRE : null;
        }

        @Override
        public boolean gatherable(MaterialQuantity material) {
            return true;
        }

        @Override
        public boolean huntable(MaterialQuantity material) {
            return MEATS.equals(material.getResourceTypeId());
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
            return lit;
        }
    };

    private final Larder larder = new Larder(lore);
    private final Planner planner = new Planner(lore, supplies);

    @Test
    void waitsForAWeapon() {
        bag.remove("Weapon_Sword_Crude");
        assertNull(larder.hunt(supplies));
    }

    @Test
    void restocksUntilFullThenRests() {
        assertEquals(8, assertInstanceOf(Step.Hunt.class, larder.hunt(supplies).step()).missing());
        bag.put(MEATS, 5);
        assertEquals(3, assertInstanceOf(Step.Hunt.class, larder.hunt(supplies).step()).missing());
        bag.put(MEATS, 8);
        assertNull(larder.hunt(supplies));
        bag.put(MEATS, 4);
        assertNull(larder.hunt(supplies));
        bag.put(MEATS, 2);
        assertNotNull(larder.hunt(supplies));
    }

    @Test
    void cooksWhatItCarries() {
        assertNull(larder.cook(planner, supplies, formula -> false));
        bag.put(MEATS, 5);
        assertEquals(5, assertInstanceOf(Step.Smelt.class, larder.cook(planner, supplies, formula -> false).step()).times());
        bag.put(COOKED, 6);
        assertEquals(2, assertInstanceOf(Step.Smelt.class, larder.cook(planner, supplies, formula -> false).step()).times());
        bag.put(MEATS, 1);
        assertNull(larder.cook(planner, supplies, formula -> false));
    }

    @Test
    void leavesABatchAlreadyCooking() {
        bag.put(MEATS, 5);
        assertNull(larder.cook(planner, supplies, formula -> true));
    }

    @Test
    void buildsACampfireWhenNoneIsNear() {
        lit = false;
        bag.put(MEATS, 3);
        assertInstanceOf(Step.Gather.class, larder.cook(planner, supplies, formula -> false).step());
        bag.put("Ingredient_Stick", 4);
        assertInstanceOf(Step.Craft.class, larder.cook(planner, supplies, formula -> false).step());
        bag.put(BENCH, 1);
        assertEquals(CAMPFIRE, assertInstanceOf(Step.Place.class, larder.cook(planner, supplies, formula -> false).step()).station());
    }
}
