package fr.catanna.autoplay.items;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import java.util.List;

public record Plan(Step step, List<String> reasons, List<String> upcoming, List<Need> needs) {
    public record Need(MaterialQuantity material, int owned) {}
}
