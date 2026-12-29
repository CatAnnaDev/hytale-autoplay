package fr.catanna.autoplay.items;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import java.util.List;

public sealed interface Step {
    record Gather(MaterialQuantity material, int missing) implements Step {}

    record Hunt(MaterialQuantity material, int missing) implements Step {}

    record Seek(MaterialQuantity material, int missing) implements Step {}

    record Craft(Formula formula) implements Step {}

    record Smelt(Formula formula, int times) implements Step {}

    record Collect(String station) implements Step {}

    record Upgrade(String station, List<MaterialQuantity> inputs) implements Step {}

    record Return(String station, int tier) implements Step {}

    record Place(String item, String station) implements Step {}
}
