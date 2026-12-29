package fr.catanna.autoplay.items;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;

final class Earmarks {
    private final Supplies supplies;
    private final Predicate<MaterialQuantity> precious;
    private final List<MaterialQuantity> promised = new ArrayList<>();

    Earmarks(Supplies supplies, Predicate<MaterialQuantity> precious) {
        this.supplies = supplies;
        this.precious = precious;
    }

    void promise(List<Plan.Need> needs) {
        needs.stream().map(Plan.Need::material).filter(precious).forEach(promised::add);
    }

    boolean allow(Step step) {
        return switch (step) {
            case Step.Craft craft -> spares(craft.formula().inputs());
            case Step.Upgrade upgrade -> spares(upgrade.inputs());
            default -> true;
        };
    }

    private boolean spares(List<MaterialQuantity> inputs) {
        for (MaterialQuantity input : inputs) {
            int left = supplies.count(input) - input.getQuantity();
            for (MaterialQuantity promise : promised) {
                if (same(input, promise) && left < promise.getQuantity()) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean same(MaterialQuantity left, MaterialQuantity right) {
        return Objects.equals(left.getItemId(), right.getItemId())
            && Objects.equals(left.getResourceTypeId(), right.getResourceTypeId());
    }
}
