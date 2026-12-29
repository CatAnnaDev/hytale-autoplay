package fr.catanna.autoplay.items;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import fr.catanna.autoplay.world.Blueprint;
import fr.catanna.autoplay.world.Blueprint.Piece;
import fr.catanna.autoplay.world.Deed;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public record Bill(Map<String, Integer> items, int filler) {
    public record Order(String item, Plan plan) {}

    private static final String DIRT = "Soil_Dirt";
    private static final int BATCH = 300;
    private static final int SCAFFOLDING = 16;
    private static final int MOST_FILLER = 90;
    private static final int NEST_EGG = 120;
    private static final int ARMFUL = 100;

    public static Bill of(List<Piece> remaining) {
        Map<String, Integer> fittings = new LinkedHashMap<>();
        Map<String, Integer> blocks = new LinkedHashMap<>();
        int filler = 0;
        for (Piece piece : remaining.subList(0, Math.min(BATCH, remaining.size()))) {
            if (piece.loose()) {
                filler++;
            } else {
                (piece.fitting() ? fittings : blocks).merge(piece.item(), 1, Integer::sum);
            }
        }
        fittings.putAll(blocks);
        return new Bill(fittings, Math.min(MOST_FILLER, filler + SCAFFOLDING));
    }

    public static MaterialQuantity exactly(String item) {
        return new MaterialQuantity(item, null, null, 1, null);
    }

    public Order next(Lore lore, Planner planner, Supplies stock, int bricks, Set<String> barred) {
        for (Map.Entry<String, Integer> entry : items.entrySet()) {
            String item = entry.getKey();
            int missing = entry.getValue() - stock.count(exactly(item));
            if (missing <= 0 || barred.contains(item)) {
                continue;
            }
            Plan plan = lore.formula(item) == null ? null : planner.make(item, missing);
            return new Order(item, plan != null || !lore.gatherable(exactly(item)) ? plan : gathering(item, missing));
        }
        int loose = filler - spare(bricks);
        return loose > 0 ? new Order(Blueprint.ANY, gathering(DIRT, loose)) : null;
    }

    public List<Step.Gather> carry(Supplies bag) {
        List<Step.Gather> lacking = new ArrayList<>();
        items.forEach((item, amount) -> {
            int missing = amount - bag.count(exactly(item));
            if (missing > 0) {
                lacking.add(new Step.Gather(exactly(item), missing));
            }
        });
        return lacking;
    }

    private int spare(int bricks) {
        int masonry = items.entrySet().stream().filter(entry -> entry.getKey().startsWith("Rock_"))
            .mapToInt(Map.Entry::getValue).sum();
        return Math.max(0, bricks - masonry);
    }

    public static List<Thrift.Want> wants(Deed deed) {
        if (deed.stage() == Deed.Stage.BUILT) {
            return List.of();
        }
        if (deed.stage() == Deed.Stage.NONE) {
            return List.of(new Thrift.Want(item -> item.startsWith("Rock_") && item.endsWith("_Cobble"), NEST_EGG));
        }
        int most = deed.stage() == Deed.Stage.GROWING ? ARMFUL : Integer.MAX_VALUE;
        List<Thrift.Want> wants = new ArrayList<>();
        deed.house().bill().forEach((item, amount) -> wants.add(new Thrift.Want(item::equals, Math.min(amount, most))));
        return wants;
    }

    private static Plan gathering(String item, int missing) {
        return new Plan(new Step.Gather(exactly(item), missing), List.of(item), List.of(), List.of());
    }
}
