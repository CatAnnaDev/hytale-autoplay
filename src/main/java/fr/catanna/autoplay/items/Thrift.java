package fr.catanna.autoplay.items;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

public final class Thrift {
    public enum Worth { GEAR, OUTCLASSED, WORN, SUPPLY, TREASURE, GOODS, JUNK }

    public enum Fate { KEEP, STORE, DROP }

    public enum Depot { NONE, SACRIFICE, GOODS_ONLY, EVERYTHING }

    public record Holding(short slot, String item, int quantity, Worth worth) {}

    public record Want(Predicate<String> fits, int amount, boolean later) {
        public Want(Predicate<String> fits, int amount) {
            this(fits, amount, false);
        }

        Want postponed() {
            return new Want(fits, amount, true);
        }
    }

    public record Rule(Depot depot, int shortfall, boolean lodge, boolean desperate) {
        boolean chest() {
            return depot == Depot.EVERYTHING || depot == Depot.GOODS_ONLY;
        }
    }

    public record Verdict(Holding holding, Fate fate) {}

    private Thrift() {}

    public static List<Verdict> sort(List<Holding> holdings, List<Want> wants, Rule rule) {
        List<Holding> ordered = new ArrayList<>(holdings);
        ordered.sort((left, right) -> Integer.compare(right.quantity, left.quantity));
        int[] remaining = new int[wants.size()];
        for (int index = 0; index < remaining.length; index++) {
            remaining[index] = wants.get(index).amount;
        }
        List<Verdict> verdicts = new ArrayList<>(ordered.size());
        List<Integer> spares = new ArrayList<>();
        List<Integer> reluctant = new ArrayList<>();
        int freed = 0;
        for (Holding holding : ordered) {
            boolean claimable = holding.worth != Worth.GEAR && holding.worth != Worth.WORN
                && holding.worth != Worth.OUTCLASSED;
            boolean wanted = claimable && claim(holding, wants, remaining, false);
            boolean later = claimable && !wanted && holding.worth != Worth.JUNK && claim(holding, wants, remaining, true);
            Fate fate = wanted ? Fate.KEEP : later ? rule.chest() && rule.lodge ? Fate.STORE : Fate.KEEP
                : fate(holding.worth, rule.depot);
            if (fate != Fate.KEEP) {
                freed++;
            } else if (!wanted) {
                List<Integer> group = group(holding.worth, later, rule, spares, reluctant);
                if (group != null) {
                    group.add(verdicts.size());
                }
            }
            verdicts.add(new Verdict(holding, fate));
        }
        freed = release(verdicts, spares, rule, freed, rule.shortfall);
        release(verdicts, reluctant, rule, freed, rule.chest() ? rule.shortfall : Math.min(1, rule.shortfall));
        return verdicts;
    }

    private static List<Integer> group(Worth worth, boolean later, Rule rule, List<Integer> spares,
                                       List<Integer> reluctant) {
        if (rule.chest()) {
            return later ? reluctant : worth == Worth.SUPPLY ? spares : null;
        }
        if (rule.depot != Depot.SACRIFICE || later) {
            return null;
        }
        return worth == Worth.GOODS ? spares : worth == Worth.TREASURE && rule.desperate ? reluctant : null;
    }

    private static int release(List<Verdict> verdicts, List<Integer> group, Rule rule, int freed, int goal) {
        int released = freed;
        for (int index = group.size() - 1; index >= 0 && released < goal; index--, released++) {
            int spare = group.get(index);
            verdicts.set(spare, new Verdict(verdicts.get(spare).holding, rule.chest() ? Fate.STORE : Fate.DROP));
        }
        return released;
    }

    private static Fate fate(Worth worth, Depot depot) {
        return switch (worth) {
            case GEAR, SUPPLY -> Fate.KEEP;
            case GOODS, TREASURE -> depot == Depot.NONE || depot == Depot.SACRIFICE ? Fate.KEEP : Fate.STORE;
            case WORN -> depot == Depot.NONE ? Fate.KEEP : depot == Depot.SACRIFICE ? Fate.DROP : Fate.STORE;
            case OUTCLASSED -> depot == Depot.NONE || depot == Depot.SACRIFICE ? Fate.DROP : Fate.STORE;
            case JUNK -> depot == Depot.EVERYTHING ? Fate.STORE : Fate.DROP;
        };
    }

    private static boolean claim(Holding holding, List<Want> wants, int[] remaining, boolean later) {
        int left = holding.quantity;
        for (int index = 0; index < remaining.length && left > 0; index++) {
            if (remaining[index] > 0 && wants.get(index).later == later && wants.get(index).fits.test(holding.item)) {
                int used = Math.min(left, remaining[index]);
                remaining[index] -= used;
                left -= used;
            }
        }
        return left < holding.quantity;
    }
}
