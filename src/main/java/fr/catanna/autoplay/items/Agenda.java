package fr.catanna.autoplay.items;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import java.util.ArrayList;
import java.util.List;

final class Agenda {
    private final Lore lore;
    private final Supplies supplies;

    Agenda(Lore lore, Supplies supplies) {
        this.lore = lore;
        this.supplies = supplies;
    }

    List<String> open(List<List<String>> goals) {
        return open(goals, false);
    }

    List<String> open(List<List<String>> goals, boolean eager) {
        List<String> unmet = new ArrayList<>();
        for (List<String> alternatives : goals) {
            if (alternatives.stream().noneMatch(this::reached) && (eager || !skipped(alternatives.getFirst()))) {
                unmet.add(alternatives.getFirst());
            }
        }
        return unmet.stream().filter(goal -> !moot(goal, unmet)).toList();
    }

    List<String> active(List<String> open) {
        List<String> active = open.stream().filter(goal -> !dormant(goal)).toList();
        return active.isEmpty() ? open : active;
    }

    static List<String> favour(List<String> active, String goal) {
        if (goal == null || !active.contains(goal) || Goals.stage(goal) > stage(active)) {
            return active;
        }
        List<String> ranked = new ArrayList<>(active);
        ranked.remove(goal);
        ranked.addFirst(goal);
        return ranked;
    }

    static int stage(List<String> open) {
        return open.stream().filter(goal -> !Goals.comfort(goal)).mapToInt(Goals::stage).findFirst().orElse(0);
    }

    private boolean skipped(String goal) {
        if (!Goals.optional(goal)) {
            return false;
        }
        Formula formula = lore.formula(goal);
        return formula == null || supplies.level(formula.station()) < formula.tier()
            || formula.inputs().stream().anyMatch(input -> supplies.count(input) < input.getQuantity());
    }

    private boolean reached(String goal) {
        Ascent ascent = Ascent.of(goal);
        if (ascent != null) {
            String station = lore.stationOf(ascent.bench());
            return station != null && supplies.level(station) >= ascent.level();
        }
        if (supplies.owns(goal)) {
            return true;
        }
        String station = lore.stationOf(goal);
        return station != null && supplies.placed(station);
    }

    private boolean moot(String goal, List<String> unmet) {
        Ascent ascent = Ascent.of(goal);
        if (ascent == null) {
            return false;
        }
        if (lore.formula(goal) == null) {
            return true;
        }
        if (Goals.comfort(goal)) {
            return unmet.stream().noneMatch(other -> Ascent.of(other) == null && Goals.stage(other) >= Goals.stage(goal));
        }
        String station = lore.stationOf(ascent.bench());
        return unmet.stream().filter(other -> Ascent.of(other) == null).map(lore::formula)
            .noneMatch(formula -> formula != null && station.equals(formula.station())
                && formula.tier() >= ascent.level());
    }

    private boolean dormant(String goal) {
        Formula formula = lore.formula(goal);
        if (formula == null) {
            return false;
        }
        for (MaterialQuantity input : formula.inputs()) {
            if (Goals.TROPHY.equals(input.getItemId()) && supplies.count(input) < input.getQuantity()) {
                return true;
            }
        }
        return Ascent.of(goal) == null && formula.tier() > 1 && supplies.level(formula.station()) < formula.tier()
            && dormant(Ascent.name(lore.stationItem(formula.station()), formula.tier()));
    }
}
