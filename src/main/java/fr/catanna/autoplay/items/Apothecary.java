package fr.catanna.autoplay.items;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class Apothecary {
    static final String BENCH = "Bench_Alchemy";
    static final String STATION = "Alchemybench";

    private static final String WORKBENCH = "Workbench";
    private static final int WORKBENCH_LEVEL = 2;
    private static final int LOW = 3;
    private static final int GUARDED_GOALS = 4;
    private static final int MAX_DEPTH = 4;
    private static final double ERRAND = 64;
    private static final double YARD = 24;

    private record Brew(Flask.Kind kind, int reserve, List<String> items) {}

    private static final List<Brew> BREWS = List.of(
        new Brew(Flask.Kind.HEALTH, 6, List.of(Flask.HEALTH + "_Greater", Flask.HEALTH, Flask.HEALTH + "_Small",
            Flask.HEALTH + "_Lesser")),
        new Brew(Flask.Kind.ANTIDOTE, 2, List.of(Flask.ANTIDOTE)),
        new Brew(Flask.Kind.STAMINA, 3, List.of(Flask.STAMINA + "_Greater", Flask.STAMINA, Flask.STAMINA + "_Small",
            Flask.STAMINA + "_Lesser")),
        new Brew(Flask.Kind.ENERGY, 2, List.of(Flask.ENERGY + "_Greater", Flask.ENERGY, Flask.ENERGY + "_Small",
            Flask.ENERGY + "_Lesser")));

    private Apothecary() {}

    public static List<String> widen(List<String> goals, Supplies supplies) {
        List<String> wider = new ArrayList<>(goals);
        if (supplies.placed(STATION)) {
            for (Brew brew : BREWS.subList(0, 2)) {
                if (Flask.stock(brew.kind, supplies) < brew.reserve) {
                    wider.addFirst(brew.items.getLast());
                }
            }
        } else if (supplies.level(WORKBENCH) >= WORKBENCH_LEVEL && !supplies.owns(BENCH) && supplies.home()) {
            wider.addFirst(BENCH);
        }
        return wider;
    }

    static List<Thrift.Want> reserve() {
        return BREWS.stream().map(brew ->
            new Thrift.Want(item -> Flask.known(brew.kind, item), brew.reserve)).toList();
    }

    static Plan restock(Planner planner, Satchel bag) {
        return restock(planner, bag, bag.distance(WORKBENCH), bag.distance(STATION));
    }

    static Plan restock(Planner planner, Supplies supplies, double workbench, double station) {
        if (!supplies.placed(STATION)) {
            return workbench <= ERRAND && supplies.home() && supplies.level(WORKBENCH) >= WORKBENCH_LEVEL
                ? install(planner, supplies, workbench) : null;
        }
        if (station > ERRAND) {
            return null;
        }
        List<MaterialQuantity> promised = promised(planner, supplies);
        List<MaterialQuantity> climb = planner.lore().upgrade(STATION, Math.max(1, supplies.level(STATION)));
        if (!climb.isEmpty() && held(supplies, climb) && spares(supplies, climb, promised)) {
            return new Plan(new Step.Upgrade(STATION, climb), List.of(BENCH), List.of(), List.of());
        }
        for (Brew brew : BREWS) {
            Plan plan = brew(planner, supplies, brew, promised);
            if (plan != null) {
                return plan;
            }
        }
        return Flask.stock(Flask.Kind.HEALTH, supplies) < LOW ? seek(planner) : null;
    }

    private static Plan install(Planner planner, Supplies supplies, double workbench) {
        if (supplies.owns(BENCH)) {
            return workbench > YARD ? null
                : new Plan(new Step.Place(BENCH, STATION), List.of(BENCH), List.of(), List.of());
        }
        Formula formula = planner.lore().formula(BENCH);
        return formula != null && feasible(planner.lore(), supplies, formula, 1, 0)
            && spares(supplies, formula.inputs(), promised(planner, supplies)) ? settle(planner.make(BENCH, 1)) : null;
    }

    private static Plan brew(Planner planner, Supplies supplies, Brew brew, List<MaterialQuantity> promised) {
        boolean lacking = Flask.stock(brew.kind, supplies) < brew.reserve;
        for (String item : brew.items) {
            Formula formula = planner.lore().formula(item);
            if (formula == null || !supplies.serves(formula) || !lacking && !improves(brew.kind, formula)
                || !feasible(planner.lore(), supplies, formula, 1, 0)
                || !spares(supplies, formula.inputs(), promised)) {
                continue;
            }
            Plan plan = settle(planner.make(item, 1));
            if (plan != null) {
                return plan;
            }
        }
        return null;
    }

    private static Plan seek(Planner planner) {
        return settle(planner.make(BREWS.getFirst().items.getLast(), 1));
    }

    private static Plan settle(Plan plan) {
        return plan == null || plan.step() instanceof Step.Hunt || plan.step() instanceof Step.Upgrade ? null : plan;
    }

    private static boolean improves(Flask.Kind kind, Formula formula) {
        return formula.inputs().stream().anyMatch(input -> Flask.known(kind, input.getItemId()));
    }

    static boolean feasible(Lore lore, Supplies supplies, Formula formula, int times, int depth) {
        for (MaterialQuantity input : formula.inputs()) {
            int missing = input.getQuantity() * times - supplies.count(input);
            if (missing <= 0) {
                continue;
            }
            if (input.getItemId() == null) {
                if (!lore.gatherable(input)) {
                    return false;
                }
                continue;
            }
            Formula source = lore.formula(input.getItemId());
            if (source == null || depth >= MAX_DEPTH
                || !feasible(lore, supplies, source, Math.ceilDiv(missing, source.quantity()), depth + 1)) {
                return false;
            }
        }
        return true;
    }

    private static List<MaterialQuantity> promised(Planner planner, Supplies supplies) {
        List<String> open = planner.open(Goals.PROGRESSION);
        List<MaterialQuantity> promised = new ArrayList<>();
        for (String goal : open.subList(0, Math.min(GUARDED_GOALS, open.size()))) {
            Formula formula = planner.lore().formula(goal);
            if (formula != null) {
                promised.addAll(formula.inputs());
            }
        }
        promised.addAll(Climb.costs(planner.lore(), supplies, open.subList(0, Math.min(GUARDED_GOALS, open.size()))));
        return promised;
    }

    static boolean spares(Supplies supplies, List<MaterialQuantity> inputs, List<MaterialQuantity> promised) {
        for (MaterialQuantity input : inputs) {
            int claimed = 0;
            for (MaterialQuantity promise : promised) {
                claimed += input.getItemId() != null && Objects.equals(input.getItemId(), promise.getItemId())
                    ? promise.getQuantity() : 0;
            }
            if (claimed > 0 && supplies.count(input) - input.getQuantity() < claimed) {
                return false;
            }
        }
        return true;
    }

    private static boolean held(Supplies supplies, List<MaterialQuantity> inputs) {
        return inputs.stream().allMatch(input -> supplies.count(input) >= input.getQuantity());
    }
}
