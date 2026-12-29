package fr.catanna.autoplay.items;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class Climb {
    private Climb() {}

    static List<MaterialQuantity> costs(Lore lore, Supplies supplies, List<String> goals) {
        List<MaterialQuantity> costs = new ArrayList<>();
        Set<String> climbed = new HashSet<>();
        for (String goal : goals) {
            Formula formula = lore.formula(goal);
            if (formula == null || formula.station() == null) {
                continue;
            }
            int level = Math.max(1, supplies.level(formula.station()));
            if (formula.tier() > level && !goals.contains(Ascent.name(lore.stationItem(formula.station()), level + 1))
                && climbed.add(formula.station())) {
                costs.addAll(lore.upgrade(formula.station(), level));
            }
        }
        return costs;
    }
}
