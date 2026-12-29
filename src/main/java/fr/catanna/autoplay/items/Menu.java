package fr.catanna.autoplay.items;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import java.util.ArrayList;
import java.util.List;

final class Menu {
    static final String KITCHEN = "Cookingbench";
    static final String MEAT = "Food_Kebab_Meat";
    static final List<String> GREENS = List.of("Food_Salad_Berry", "Food_Kebab_Mushroom", "Food_Salad_Mushroom",
        "Food_Kebab_Fruit", "Food_Kebab_Vegetable");
    static final List<String> MEALS = meals();

    private static final int BOOSTS = 2;
    private static final String AFFLUENCE = "Tool_Pickaxe_Copper";
    private static final double ERRAND = 64;
    private static final double NEAR = 16;

    private final Lore lore;

    Menu(Lore lore) {
        this.lore = lore;
    }

    Plan treat(Planner planner, Supplies supplies, double kitchen, double workbench) {
        if (supplies.placed(KITCHEN) ? kitchen > ERRAND : workbench > NEAR || !supplies.owns(AFFLUENCE)
            || !supplies.home()) {
            return null;
        }
        Plan meat = lacks(supplies, List.of(MEAT)) ? prepare(MEAT, planner, supplies) : null;
        if (meat != null || !lacks(supplies, GREENS)) {
            return meat;
        }
        for (String dish : GREENS) {
            Plan plan = prepare(dish, planner, supplies);
            if (plan != null) {
                return plan;
            }
        }
        return null;
    }

    int appetite(Supplies supplies) {
        Formula formula = lore.formula(MEAT);
        return formula == null || !supplies.placed(KITCHEN) ? 0
            : Math.max(0, BOOSTS - count(supplies, MEAT)) * formula.inputs().getLast().getQuantity();
    }

    static int ready(Supplies supplies) {
        int ready = count(supplies, MEAT);
        for (String meal : MEALS) {
            ready += count(supplies, meal);
        }
        for (String dish : GREENS) {
            ready += count(supplies, dish);
        }
        return ready;
    }

    private Plan prepare(String dish, Planner planner, Supplies supplies) {
        Formula formula = lore.formula(dish);
        if (formula == null) {
            return null;
        }
        for (MaterialQuantity input : formula.inputs()) {
            boolean makeable = input.getItemId() != null && lore.formula(input.getItemId()) != null;
            if (!makeable && supplies.count(input) < input.getQuantity()) {
                return null;
            }
        }
        Plan plan = planner.make(dish, 1);
        return plan != null && (plan.step() instanceof Step.Craft || plan.step() instanceof Step.Place) ? plan : null;
    }

    private static boolean lacks(Supplies supplies, List<String> dishes) {
        int owned = 0;
        for (String dish : dishes) {
            owned += count(supplies, dish);
        }
        return owned < BOOSTS;
    }

    private static int count(Supplies supplies, String item) {
        return supplies.count(new MaterialQuantity(item, null, null, 1, null));
    }

    private static List<String> meals() {
        List<String> meals = new ArrayList<>(Goals.MEALS);
        meals.add("Food_Vegetable_Cooked");
        return List.copyOf(meals);
    }
}
