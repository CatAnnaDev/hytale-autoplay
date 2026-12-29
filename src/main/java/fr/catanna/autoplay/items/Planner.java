package fr.catanna.autoplay.items;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import java.util.ArrayList;
import java.util.List;

public final class Planner {
    private static final int UPCOMING = 6;

    private final Lore lore;
    private final Supplies supplies;
    private final Estimate estimate;
    private final Solver solver;
    private final Agenda agenda;
    private final Errands errands;
    private final Prospects prospects;

    public Planner(Lore lore, Supplies supplies) {
        this(lore, supplies, Prospects.CLEAR);
    }

    public Planner(Lore lore, Supplies supplies, Prospects prospects) {
        this.lore = lore;
        this.supplies = supplies;
        this.prospects = prospects;
        agenda = new Agenda(lore, supplies);
        errands = new Errands(lore, supplies, prospects);
        solver = new Solver(lore, supplies, prospects);
        estimate = solver.estimate();
    }

    Lore lore() {
        return lore;
    }

    public List<String> open(List<List<String>> goals) {
        return agenda.open(goals);
    }

    public List<String> pending(List<List<String>> goals) {
        return agenda.open(goals, true);
    }

    public Plan next(List<List<String>> goals) {
        return next(goals, null);
    }

    public Plan next(List<List<String>> goals, String favoured) {
        Plan plan = advance(agenda.open(goals), favoured);
        return plan != null ? plan : advance(pending(goals), favoured);
    }

    private Plan advance(List<String> open, String favoured) {
        int stage = Agenda.stage(agenda.active(open));
        List<String> active = Agenda.favour(agenda.active(open), favoured);
        Earmarks earmarks = new Earmarks(supplies, solver::precious);
        for (int index = 0; index < active.size() && Goals.stage(active.get(index)) <= stage; index++) {
            String goal = active.get(index);
            List<String> reasons = new ArrayList<>();
            solver.aim(active.subList(index, active.size()));
            Step step = solver.produce(goal, 1, reasons);
            List<Plan.Need> needs = solver.needs(goal);
            if (step != null && earmarks.allow(step)) {
                Step chosen = detour(step, goal, open, stage);
                if (chosen != null) {
                    return new Plan(errands.whole(chosen, open), reasons,
                        List.copyOf(active.subList(index + 1, Math.min(active.size(), index + 1 + UPCOMING))), needs);
                }
            }
            earmarks.promise(needs);
        }
        return null;
    }

    private Step detour(Step step, String goal, List<String> open, int stage) {
        if (!(step instanceof Step.Return) && !Homeland.foreign(step, prospects.zone())) {
            return step;
        }
        if (Goals.comfort(goal)) {
            return null;
        }
        Errands.Call call = errands.before(step, open, stage);
        if (call == null) {
            return step;
        }
        return call.open() ? solver.obtain(call.material(), call.material().getQuantity(), new ArrayList<>(List.of(goal))) : null;
    }

    public Plan spare(String item) {
        Plan provision = provision(item);
        Formula formula = estimate.best(item);
        return provision != null || formula == null ? provision
            : new Plan(new Step.Craft(formula), List.of(item), List.of(), solver.needs(item));
    }

    public double seconds(String item) {
        return estimate.craft(item, 1);
    }

    public Plan make(String item, int amount) {
        List<String> reasons = new ArrayList<>();
        solver.aim(List.of(item));
        Step step = solver.produce(item, amount, reasons);
        return step == null ? null : new Plan(step, reasons, List.of(), solver.needs(item));
    }

    public Plan acquire(String item, int missing) {
        List<String> reasons = new ArrayList<>();
        solver.aim(List.of(item));
        Step step = solver.obtain(new MaterialQuantity(item, null, null, missing, null), missing, reasons);
        if (reasons.isEmpty()) {
            reasons.add(item);
        }
        return step == null ? null : new Plan(step, reasons, List.of(), solver.needs(item));
    }

    public Plan provision(String item) {
        Formula formula = estimate.best(item);
        if (formula == null) {
            return null;
        }
        solver.aim(List.of(item));
        for (MaterialQuantity input : formula.inputs()) {
            int missing = input.getQuantity() - supplies.count(input);
            List<String> reasons = new ArrayList<>(List.of(item));
            Step step = missing > 0 ? solver.obtain(input, missing, reasons) : null;
            if (step != null) {
                return new Plan(step, reasons, List.of(), solver.needs(item));
            }
        }
        return null;
    }
}
