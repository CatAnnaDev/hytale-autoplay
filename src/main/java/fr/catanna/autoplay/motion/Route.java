package fr.catanna.autoplay.motion;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public record Route(PathFinder.Step origin, List<PathFinder.Step> steps, double[] costs, boolean complete) {
    static final Route EMPTY = new Route(null, List.of(), new double[0], false);

    static Route plain(List<PathFinder.Step> steps) {
        return new Route(null, steps, new double[steps.size()], true);
    }

    Route partial() {
        return new Route(origin, steps, costs, false);
    }

    Route tail(int from) {
        double[] spent = Arrays.copyOfRange(costs, from, costs.length);
        double base = from == 0 ? 0 : costs[from - 1];
        for (int index = 0; index < spent.length; index++) {
            spent[index] -= base;
        }
        return new Route(before(from), steps.subList(from, steps.size()), spent, false);
    }

    int size() {
        return steps.size();
    }

    PathFinder.Step before(int index) {
        return index == 0 ? origin : steps.get(index - 1);
    }

    PathFinder.Step end() {
        return before(steps.size());
    }

    double remaining(int index) {
        return costs.length == 0 ? 0 : costs[costs.length - 1] - (index == 0 ? 0 : costs[index - 1]);
    }

    Route splice(int at, Route tail) {
        List<PathFinder.Step> joined = new ArrayList<>(at + tail.size());
        joined.addAll(steps.subList(0, at));
        joined.addAll(tail.steps);
        double[] spent = Arrays.copyOf(costs, joined.size());
        double base = at == 0 ? 0 : costs[at - 1];
        for (int index = 0; index < tail.size(); index++) {
            spent[at + index] = base + tail.costs[index];
        }
        return new Route(origin, joined, spent, tail.complete);
    }
}
