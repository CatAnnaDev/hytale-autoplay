package fr.catanna.autoplay.items;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import java.util.List;
import java.util.function.Predicate;

public final class Larder {
    private static final int LOW = 3;
    private static final int FULL = 8;
    private static final int BATCH = 3;

    private final Lore lore;
    private final Menu menu;
    private boolean restocking;

    public Larder(Lore lore) {
        this.lore = lore;
        menu = new Menu(lore);
    }

    public Plan hunt(Supplies supplies) {
        MaterialQuantity meat = raw(Goals.MEALS.getFirst());
        if (meat == null || !lore.huntable(meat) || !armed(supplies)) {
            return null;
        }
        int full = FULL + menu.appetite(supplies);
        int stock = Menu.ready(supplies);
        for (String meal : Menu.MEALS) {
            stock += portions(meal, supplies);
        }
        restocking = stock < LOW || restocking && stock < full;
        int missing = full - stock;
        return restocking ? new Plan(new Step.Hunt(meat, missing), List.of(Goals.MEALS.getFirst()), List.of(),
            List.of(new Plan.Need(meat, supplies.count(meat)))) : null;
    }

    public Plan treat(Planner planner, Supplies supplies, double kitchen, double workbench) {
        return Menu.ready(supplies) < LOW || !armed(supplies) ? null
            : menu.treat(planner, supplies, kitchen, workbench);
    }

    public Plan cook(Planner planner, Supplies supplies, Predicate<Formula> cooking) {
        int ready = Menu.ready(supplies);
        if (ready >= FULL || !armed(supplies)) {
            return null;
        }
        for (String meal : Menu.MEALS) {
            int portions = portions(meal, supplies);
            if ((portions >= BATCH || portions > 0 && ready < LOW) && !cooking.test(lore.formula(meal))) {
                return planner.make(meal, Math.min(portions, FULL - ready));
            }
        }
        return null;
    }

    private static boolean armed(Supplies supplies) {
        for (String blade : Goals.BLADES) {
            if (supplies.owns(blade)) {
                return true;
            }
        }
        return false;
    }

    private int portions(String meal, Supplies supplies) {
        MaterialQuantity raw = raw(meal);
        return raw == null ? 0 : supplies.count(raw) / raw.getQuantity();
    }

    private MaterialQuantity raw(String meal) {
        Formula formula = lore.formula(meal);
        return formula == null ? null : formula.inputs().getFirst();
    }
}
