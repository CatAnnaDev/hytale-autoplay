package fr.catanna.autoplay.items;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public sealed interface Step {
    Set<String> PORTABLE = Set.of("Workbench", "Furnace", "Campfire");

    static List<MaterialQuantity> scaled(Formula formula, int times, MaterialQuantity fuel) {
        int rounds = formula.smelts() ? times : 1;
        List<MaterialQuantity> inputs = new ArrayList<>(formula.inputs().size() + 1);
        formula.inputs().forEach(input -> inputs.add(input.clone(input.getQuantity() * rounds)));
        if (fuel != null) {
            inputs.add(fuel);
        }
        return inputs;
    }

    record Gather(MaterialQuantity material, int missing) implements Step {}

    record Hunt(MaterialQuantity material, int missing) implements Step {}

    record Seek(MaterialQuantity material, int missing) implements Step {}

    record Craft(Formula formula) implements Step {}

    record Smelt(Formula formula, int times) implements Step {}

    record Collect(String station) implements Step {}

    record Upgrade(String station, List<MaterialQuantity> inputs) implements Step {}

    record Return(String station, int tier) implements Step {}

    record Place(String item, String station, List<MaterialQuantity> inputs) implements Step {
        public Place(String item, String station) {
            this(item, station, List.of());
        }

        public boolean rooted() {
            return item.startsWith("Bench_") && !PORTABLE.contains(station);
        }
    }
}
