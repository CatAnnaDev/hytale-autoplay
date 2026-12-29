package fr.catanna.autoplay.items;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class Forecast {
    private static final int HORIZON = 12;
    private static final int MAX_DEPTH = 6;

    private final Lore lore;
    private final Supplies supplies;

    public Forecast(Lore lore, Supplies supplies) {
        this.lore = lore;
        this.supplies = supplies;
    }

    public List<MaterialQuantity> game(List<String> goals) {
        return near(goals).stream().filter(lore::huntable).toList();
    }

    public List<MaterialQuantity> ores(List<String> goals) {
        return near(goals).stream().filter(material -> material.getItemId().startsWith(Goals.MINED)).toList();
    }

    public boolean supplied(String goal) {
        return near(List.of(goal)).stream()
            .noneMatch(material -> lore.huntable(material) || material.getItemId().startsWith(Goals.MINED));
    }

    List<MaterialQuantity> raw(List<String> goals) {
        Map<String, Integer> demand = new LinkedHashMap<>();
        goals.forEach(goal -> demand.merge(goal, 1, Integer::sum));
        return refine(demand);
    }

    private List<MaterialQuantity> near(List<String> goals) {
        Map<String, Integer> demand = new HashMap<>();
        List<String> near = goals.subList(0, Math.min(HORIZON, goals.size()));
        for (String goal : near) {
            demand.merge(goal, 1, Integer::sum);
        }
        for (MaterialQuantity cost : Climb.costs(lore, supplies, near)) {
            if (cost.getItemId() != null) {
                demand.merge(cost.getItemId(), cost.getQuantity(), Integer::sum);
            }
        }
        return refine(demand);
    }

    private List<MaterialQuantity> refine(Map<String, Integer> goals) {
        Map<String, Integer> demand = goals;
        Map<String, Integer> raw = new LinkedHashMap<>();
        Map<String, Integer> stock = new HashMap<>();
        for (int depth = 0; depth < MAX_DEPTH && !demand.isEmpty(); depth++) {
            demand = expand(demand, stock, raw);
        }
        return raw.entrySet().stream()
            .map(need -> new MaterialQuantity(need.getKey(), null, null, need.getValue(), null)).toList();
    }

    private Map<String, Integer> expand(Map<String, Integer> demand, Map<String, Integer> stock,
                                        Map<String, Integer> raw) {
        Map<String, Integer> next = new LinkedHashMap<>();
        demand.forEach((item, amount) -> {
            int held = stock.computeIfAbsent(item,
                key -> supplies.count(new MaterialQuantity(key, null, null, 1, null)));
            stock.put(item, Math.max(0, held - amount));
            int missing = amount - held;
            if (missing <= 0) {
                return;
            }
            Formula formula = lore.formula(item);
            if (formula == null) {
                raw.merge(item, missing, Integer::sum);
                return;
            }
            int times = Math.ceilDiv(missing, formula.quantity());
            for (MaterialQuantity input : formula.inputs()) {
                if (input.getItemId() != null) {
                    next.merge(input.getItemId(), input.getQuantity() * times, Integer::sum);
                }
            }
        });
        return next;
    }
}
