package fr.catanna.autoplay.items;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class Foresight {
    private static final int HORIZON = 3;
    private static final String AXE = "Tool_Hatchet_Crude";
    private static final MaterialQuantity WOOD = new MaterialQuantity(null, Goals.WOOD, null, 1, null);

    private final Lore lore;
    private final Supplies supplies;
    private final Estimate estimate;
    private List<String> horizon = List.of();

    Foresight(Lore lore, Supplies supplies, Estimate estimate) {
        this.lore = lore;
        this.supplies = supplies;
        this.estimate = estimate;
    }

    void look(List<String> goals) {
        horizon = goals.subList(0, Math.min(goals.size(), HORIZON));
    }

    Step.Gather gather(MaterialQuantity material, int missing) {
        if (lore.shed(material) && supplies.owns(AXE)) {
            Set<String> met = new HashSet<>();
            int logs = -supplies.count(WOOD);
            for (String goal : horizon) {
                logs += logs(goal, 1, met);
            }
            if (logs > 0) {
                return new Step.Gather(new MaterialQuantity(null, Goals.WOOD, null, logs, null), logs);
            }
        }
        return new Step.Gather(material, missing);
    }

    private int logs(String item, int amount, Set<String> met) {
        Formula formula = estimate.best(item);
        if (formula == null || !met.add(item)) {
            return 0;
        }
        int times = Math.ceilDiv(amount, formula.quantity());
        int logs = 0;
        if (formula.station() != null && !supplies.placed(formula.station())) {
            String bench = lore.stationItem(formula.station());
            logs += bench == null || supplies.owns(bench) ? 0 : logs(bench, 1, met);
        }
        for (MaterialQuantity input : formula.inputs()) {
            int needed = input.getQuantity() * times;
            if (Goals.WOOD.equals(input.getResourceTypeId())) {
                logs += needed;
            } else if (input.getItemId() != null && !lore.gatherable(input) && needed > supplies.count(input)) {
                logs += logs(input.getItemId(), needed - supplies.count(input), met);
            }
        }
        return logs;
    }
}
