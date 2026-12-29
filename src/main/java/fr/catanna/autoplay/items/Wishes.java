package fr.catanna.autoplay.items;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiPredicate;

public final class Wishes {
    private static final class Total {
        final MaterialQuantity material;
        int amount;

        Total(MaterialQuantity material) {
            this.material = material;
        }
    }

    private final Lore lore;
    private final Map<String, Total> totals = new LinkedHashMap<>();
    private final Set<String> path = new HashSet<>();
    private final Set<String> stations = new HashSet<>();

    private Wishes(Lore lore) {
        this.lore = lore;
    }

    public static List<Thrift.Want> of(Lore lore, List<String> items, BiPredicate<MaterialQuantity, String> fits) {
        Wishes wishes = new Wishes(lore);
        for (String item : items) {
            wishes.expand(item, 1);
        }
        List<Thrift.Want> wants = new ArrayList<>(wishes.totals.size());
        for (Total total : wishes.totals.values()) {
            wants.add(new Thrift.Want(item -> fits.test(total.material, item), total.amount));
        }
        return wants;
    }

    private void expand(String item, int amount) {
        Formula formula = lore.formula(item);
        if (formula == null || !path.add(item)) {
            return;
        }
        if (formula.station() != null && stations.add(formula.station())) {
            String bench = lore.stationItem(formula.station());
            if (bench != null) {
                expand(bench, 1);
            }
        }
        int times = Math.ceilDiv(amount, formula.quantity());
        for (MaterialQuantity input : formula.inputs()) {
            int wanted = input.getQuantity() * times;
            String key = input.getItemId() == null ? "#" + input.getResourceTypeId() : input.getItemId();
            totals.computeIfAbsent(key, name -> new Total(input)).amount += wanted;
            if (input.getItemId() != null) {
                expand(input.getItemId(), wanted);
            }
        }
        path.remove(item);
    }
}
