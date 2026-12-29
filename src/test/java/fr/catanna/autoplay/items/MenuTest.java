package fr.catanna.autoplay.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class MenuTest {
    private static final String STICK = "Ingredient_Stick";
    private static final String BENCH = "Bench_Cooking";
    private static final String MUSHROOM_KEBAB = "Food_Kebab_Mushroom";

    private final Map<String, Integer> bag = new HashMap<>(Map.of("Weapon_Sword_Crude", 1, STICK, 9));
    private boolean kitchen = true;

    private static Formula dish(String item, String resource, int amount) {
        return new Formula(item, 1, Menu.KITCHEN, false, List.of(new MaterialQuantity(STICK, null, null, 1, null),
            new MaterialQuantity(null, resource, null, amount, null)), null);
    }

    private final Lore lore = new Lore() {
        @Override
        public Formula formula(String item) {
            return switch (item) {
                case Menu.MEAT -> dish(item, "Meats", 4);
                case MUSHROOM_KEBAB -> dish(item, "Mushrooms", 3);
                case STICK -> new Formula(STICK, 4, null, false,
                    List.of(new MaterialQuantity(null, "Wood_Trunk", null, 1, null)), null);
                case BENCH -> new Formula(BENCH, 1, "Workbench", false,
                    List.of(new MaterialQuantity("Ingredient_Bar_Copper", null, null, 2, null)), null);
                default -> null;
            };
        }

        @Override
        public String stationItem(String station) {
            return Menu.KITCHEN.equals(station) ? BENCH : null;
        }

        @Override
        public String stationOf(String item) {
            return BENCH.equals(item) ? Menu.KITCHEN : null;
        }

        @Override
        public boolean gatherable(MaterialQuantity material) {
            return true;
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
            return !Menu.KITCHEN.equals(station) || kitchen;
        }
    };

    private final Larder larder = new Larder(lore);
    private final Planner planner = new Planner(lore, supplies);

    private Plan treat(double distance) {
        return larder.treat(planner, supplies, distance, 5);
    }

    private String crafted() {
        return assertInstanceOf(Step.Craft.class, treat(5).step()).formula().output();
    }

    @Test
    void keepsPlainMealsFirst() {
        bag.put("Meats", 8);
        bag.put(Goals.MEALS.getFirst(), 2);
        assertNull(treat(5));
        bag.put(Goals.MEALS.getFirst(), 3);
        assertEquals(Menu.MEAT, crafted());
    }

    @Test
    void stopsOnceTwoOfEachAreCarried() {
        bag.put(Goals.MEALS.getFirst(), 3);
        bag.put("Meats", 8);
        bag.put("Mushrooms", 6);
        bag.put(Menu.MEAT, 2);
        assertEquals(MUSHROOM_KEBAB, crafted());
        bag.put(MUSHROOM_KEBAB, 2);
        assertNull(treat(5));
    }

    @Test
    void neverWalksFarOrFetchesForATreat() {
        bag.put(Goals.MEALS.getFirst(), 3);
        bag.put("Meats", 3);
        assertNull(treat(5));
        bag.put("Meats", 4);
        assertNull(treat(100));
    }

    @Test
    void buildsAKitchenOnlyOnceCopperToolsAreOwned() {
        kitchen = false;
        bag.put(Goals.MEALS.getFirst(), 3);
        bag.put("Meats", 4);
        bag.put("Ingredient_Bar_Copper", 2);
        assertNull(treat(Double.POSITIVE_INFINITY));
        bag.put("Tool_Pickaxe_Copper", 1);
        assertEquals(BENCH, crafted());
        bag.put("Ingredient_Bar_Copper", 1);
        assertNull(treat(Double.POSITIVE_INFINITY));
    }

    @Test
    void huntsMoreWhenAKitchenAwaits() {
        assertEquals(16, assertInstanceOf(Step.Hunt.class, new Larder(new Lore() {
            @Override
            public Formula formula(String item) {
                return Goals.MEALS.getFirst().equals(item) ? new Formula(item, 1, "Campfire", true,
                    List.of(new MaterialQuantity(null, "Meats", null, 1, null)), null) : lore.formula(item);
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
            public boolean huntable(MaterialQuantity material) {
                return true;
            }
        }).hunt(supplies).step()).missing());
    }
}
