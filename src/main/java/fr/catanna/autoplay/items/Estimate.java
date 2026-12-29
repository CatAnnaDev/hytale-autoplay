package fr.catanna.autoplay.items;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.ToDoubleFunction;

final class Estimate {
    private static final double NEVER = Double.POSITIVE_INFINITY;
    private static final double SEARCH = 12;
    private static final double LOOTING = 180;
    private static final double GATHERING = 2.5;
    private static final double MINING = 6;
    private static final double TRACKING = 20;
    private static final double HUNTING = 15;
    private static final double CRAFTING = 2;
    private static final double HEATING = 20;
    private static final double SMELTING = 10;
    private static final double BUILDING = 30;
    private static final double UPGRADING = 600;
    private static final int MAX_DEPTH = 6;

    private final Lore lore;
    private final Supplies supplies;
    private final ToDoubleFunction<MaterialQuantity> scarcity;
    private final Map<String, Formula> chosen = new HashMap<>();
    private final Set<String> visiting = new HashSet<>();

    Estimate(Lore lore, Supplies supplies, ToDoubleFunction<MaterialQuantity> scarcity) {
        this.lore = lore;
        this.supplies = supplies;
        this.scarcity = scarcity;
    }

    Formula best(String item) {
        Formula known = chosen.get(item);
        if (known != null) {
            return known;
        }
        List<Formula> variants = lore.formulas(item);
        if (variants.isEmpty()) {
            return null;
        }
        Formula best = variants.getFirst();
        if (variants.size() > 1) {
            double least = NEVER;
            visiting.add(item);
            for (Formula variant : variants) {
                double seconds = follow(variant, 1);
                if (seconds < least) {
                    least = seconds;
                    best = variant;
                }
            }
            visiting.remove(item);
        }
        if (visiting.isEmpty()) {
            chosen.put(item, best);
        }
        return best;
    }

    double craft(String item, int amount) {
        if (visiting.size() >= MAX_DEPTH || !visiting.add(item)) {
            return NEVER;
        }
        double least = NEVER;
        for (Formula variant : lore.formulas(item)) {
            least = Math.min(least, follow(variant, Math.ceilDiv(amount, variant.quantity())));
        }
        visiting.remove(item);
        return least;
    }

    double gather(MaterialQuantity material, int missing) {
        String item = material.getItemId();
        return !lore.gatherable(material) ? NEVER : SEARCH + scarcity.applyAsDouble(material)
            + (lore.built(material) ? LOOTING : 0)
            + missing * (item != null && item.startsWith(Goals.MINED) ? MINING : GATHERING);
    }

    private double obtain(MaterialQuantity material, int missing) {
        if (missing <= 0) {
            return 0;
        }
        double least = gather(material, missing);
        if (lore.huntable(material)) {
            least = Math.min(least, TRACKING + missing * HUNTING);
        }
        return material.getItemId() == null ? least : Math.min(least, craft(material.getItemId(), missing));
    }

    private double follow(Formula formula, int times) {
        double seconds = formula.smelts() ? HEATING + times * SMELTING : CRAFTING;
        if (formula.station() != null) {
            if (!supplies.settled(formula.station()) || formula.tier() <= 1 && !supplies.serves(formula)) {
                String bench = lore.stationItem(formula.station());
                seconds += bench == null ? NEVER : BUILDING + (supplies.owns(bench) ? 0 : craft(bench, 1));
            }
            seconds += formula.tier() > Math.max(1, supplies.level(formula.station())) ? UPGRADING : 0;
        }
        for (MaterialQuantity input : formula.inputs()) {
            seconds += obtain(input, input.getQuantity() * times - supplies.count(input));
        }
        return seconds;
    }
}
