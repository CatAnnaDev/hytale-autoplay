package fr.catanna.autoplay.items;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import java.util.List;
import java.util.function.Predicate;

final class Shortfall {
    record Lack(MaterialQuantity material, int missing) {}

    private final Lore lore;
    private final Supplies supplies;
    private final Estimate estimate;
    private final Predicate<MaterialQuantity> elusive;

    Shortfall(Lore lore, Supplies supplies, Estimate estimate, Predicate<MaterialQuantity> elusive) {
        this.lore = lore;
        this.supplies = supplies;
        this.estimate = estimate;
        this.elusive = elusive;
    }

    List<Lack> of(List<MaterialQuantity> inputs, int times) {
        return inputs.stream()
            .map(input -> new Lack(input, input.getQuantity() * times - supplies.count(input)))
            .filter(lack -> lack.missing > 0).toList();
    }

    boolean precious(MaterialQuantity material) {
        return lore.huntable(material) || elusive.test(material);
    }

    boolean awaits(List<Lack> lacking) {
        return awaits(lacking, 0);
    }

    private boolean awaits(List<Lack> lacking, int depth) {
        for (Lack lack : lacking) {
            if (precious(lack.material)) {
                return true;
            }
            String item = lack.material.getItemId();
            Formula formula = item == null || depth == Solver.MAX_DEPTH ? null : estimate.best(item);
            if (formula != null && (formula.smelts() || awaits(
                of(formula.inputs(), Math.ceilDiv(lack.missing, formula.quantity())), depth + 1))) {
                return true;
            }
        }
        return false;
    }
}
