package fr.catanna.autoplay.items;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import java.util.List;

final class Solver {
    static final int MAX_DEPTH = 12;

    private final Lore lore;
    private final Supplies supplies;
    private final Prospects prospects;
    private final Estimate estimate;
    private final Foresight foresight;
    private final Shortfall shortfall;
    private Step base;
    private String raised;

    Solver(Lore lore, Supplies supplies, Prospects prospects) {
        this.lore = lore;
        this.supplies = supplies;
        this.prospects = prospects;
        estimate = new Estimate(lore, supplies, prospects.scarcity());
        shortfall = new Shortfall(lore, supplies, estimate, prospects.elusive());
        foresight = new Foresight(lore, supplies, estimate);
    }

    Estimate estimate() {
        return estimate;
    }

    boolean precious(MaterialQuantity material) {
        return shortfall.precious(material);
    }

    void aim(List<String> goals) {
        raised = null;
        Formula formula = estimate.best(goals.getFirst());
        base = formula != null && supplies.remote(formula.station(), formula.tier())
            ? new Step.Return(formula.station(), formula.tier()) : null;
        foresight.look(goals);
    }

    List<Plan.Need> needs(String item) {
        Formula formula = estimate.best(item);
        List<MaterialQuantity> inputs = raised != null ? lore.upgrade(raised, supplies.level(raised))
            : formula == null ? List.of() : formula.inputs();
        return inputs.stream().map(input -> new Plan.Need(input, supplies.count(input))).toList();
    }

    Step produce(String item, int amount, List<String> reasons) {
        Formula formula = estimate.best(item);
        if (formula == null || reasons.size() >= MAX_DEPTH || reasons.contains(item)) {
            return null;
        }
        reasons.add(item);
        int times = Math.ceilDiv(amount, formula.quantity());
        List<Shortfall.Lack> lacking = shortfall.of(formula.inputs(), times);
        boolean served = formula.station() == null || supplies.serves(formula);
        if (!served && formula.tier() > 1 && supplies.settled(formula.station())) {
            return improve(formula.station(), reasons);
        }
        String bench = served ? null : lore.stationItem(formula.station());
        if (!served && !shortfall.awaits(lacking)) {
            if (base != null || bench == null) {
                return base;
            }
            if (!supplies.owns(bench)) {
                return produce(bench, 1, reasons);
            }
        }
        if (!lacking.isEmpty()) {
            return obtain(lacking, reasons);
        }
        boolean fueled = formula.smelts() && lore.fueled(formula.station());
        MaterialQuantity fuel = fueled ? Stoking.fuel(formula, times) : null;
        int missing = fueled ? fuel.getQuantity() - supplies.count(fuel) : 0;
        if (missing > 0) {
            return obtain(new MaterialQuantity(null, Goals.WOOD, null, missing, null), missing, reasons);
        }
        if (!served) {
            return supplies.owns(bench) ? new Step.Place(bench, formula.station(), Step.scaled(formula, times, fuel))
                : produce(bench, 1, reasons);
        }
        return formula.smelts() ? new Step.Smelt(formula, times) : finish(item, formula);
    }

    private Step improve(String station, List<String> reasons) {
        int level = supplies.level(station);
        List<MaterialQuantity> inputs = lore.upgrade(station, level);
        List<Shortfall.Lack> lacking = shortfall.of(inputs, 1);
        raised = station;
        reasons.add("%s niveau %d".formatted(lore.stationItem(station), level + 1));
        if (!lacking.isEmpty()) {
            return obtain(lacking, reasons);
        }
        return inputs.isEmpty() ? null : at(station, level, new Step.Upgrade(station, inputs));
    }

    private Step finish(String item, Formula formula) {
        return formula.station() == null ? new Step.Craft(formula) : at(formula.station(), formula.tier(),
            Ascent.of(item) == null ? new Step.Craft(formula) : new Step.Upgrade(formula.station(), formula.inputs()));
    }

    private Step at(String station, int tier, Step work) {
        return supplies.remote(station, tier) ? new Step.Return(station, tier) : work;
    }

    private Step obtain(List<Shortfall.Lack> lacking, List<String> reasons) {
        int depth = reasons.size();
        for (Shortfall.Lack lack : lacking) {
            Step step = obtain(lack.material(), lack.missing(), reasons);
            if (step != null) {
                return step;
            }
            reasons.subList(depth, reasons.size()).clear();
        }
        return null;
    }

    private Step gather(MaterialQuantity material, int missing) {
        Step.Gather step = foresight.gather(material, missing);
        if (!prospects.elusive().test(step.material())) {
            return step;
        }
        return prospects.elusive().test(material) ? null : new Step.Gather(material, missing);
    }

    Step obtain(MaterialQuantity material, int missing, List<String> reasons) {
        String item = material.getItemId();
        Formula formula = item == null ? null : estimate.best(item);
        if (formula != null && formula.smelts()) {
            return prospects.elusive().test(material) ? null : produce(item, missing, reasons);
        }
        if (lore.huntable(material)) {
            return prospects.elusive().test(material) ? null : new Step.Hunt(material, missing);
        }
        String tool = lore.tool(material);
        if (tool != null && !supplies.owns(tool)) {
            return produce(tool, 1, reasons);
        }
        double gathering = estimate.gather(material, missing);
        double crafting = item == null ? Double.POSITIVE_INFINITY : estimate.craft(item, missing);
        if (gathering <= crafting && gathering < Double.POSITIVE_INFINITY) {
            return gather(material, missing);
        }
        int depth = reasons.size();
        Step step = item == null ? null : produce(item, missing, reasons);
        if (step == null && gathering < Double.POSITIVE_INFINITY) {
            reasons.subList(depth, reasons.size()).clear();
            return gather(material, missing);
        }
        return step == null && item != null ? seek(material, missing, reasons) : step;
    }

    private Step seek(MaterialQuantity material, int missing, List<String> reasons) {
        String item = material.getItemId();
        if (prospects.elusive().test(material) || reasons.contains(item) || reasons.size() >= MAX_DEPTH) {
            return null;
        }
        if (lore.stashed(material)) {
            List<Shortfall.Lack> lacking = shortfall.of(lore.price(item), 1);
            reasons.add(item);
            return lacking.isEmpty() ? new Step.Seek(material, missing) : obtain(lacking, reasons);
        }
        String scroll = lore.formula(item) == null ? lore.scroll(item) : null;
        return scroll == null || supplies.owns(scroll) ? null
            : obtain(new MaterialQuantity(scroll, null, null, 1, null), 1, reasons);
    }
}
