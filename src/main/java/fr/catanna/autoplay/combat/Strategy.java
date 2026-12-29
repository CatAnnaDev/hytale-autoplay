package fr.catanna.autoplay.combat;

import java.util.List;

public final class Strategy {
    public enum Manner {
        CHARGE("charge"), SKIRMISH("tire a distance"), SHELTER("s'abrite et attend le corps a corps"), RETREAT("se replie");

        private final String label;

        Manner(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    public record Means(double health, double damagePerSecond, double reach, double arrowsPerSecond, double volley, double exposure,
                        double pace, boolean cover, int front) {}

    public record Plan(Manner manner, Foe target, double harm, boolean wins) {}

    static final double CERTAIN = 1e6;
    private static final double SPRINT = 7;
    private static final double MARGIN = 0.9;
    private static final double STEADY = 0.8;
    private static final double CONTACT = 3.5;
    private static final double HOPELESS_LEAD = 6;

    private Strategy() {}

    public static Plan choose(Means means, List<Foe> foes, Plan current) {
        List<Foe> hunters = foes.stream().filter(Foe::hunting).toList();
        if (hunters.isEmpty()) {
            return null;
        }
        Plan close = best(means, hunters, current, List.of(Manner.CHARGE));
        Plan remote = best(means, hunters, current, List.of(Manner.SKIRMISH, Manner.SHELTER));
        boolean distant = means.arrowsPerSecond() > 0 && nearest(hunters).distance() > Archery.NEAREST;
        Plan best = remote == null ? close : distant && (remote.wins || !close.wins) ? remote
            : steadier(close, remote, current);
        return best.wins || !escapes(means, hunters) ? best : new Plan(Manner.RETREAT, nearest(hunters), best.harm, false);
    }

    private static Plan steadier(Plan close, Plan remote, Plan current) {
        double closeShare = current != null && current.manner == close.manner ? STEADY : 1;
        double remoteShare = current != null && current.manner == remote.manner ? STEADY : 1;
        return close.harm * closeShare < remote.harm * remoteShare ? close : remote;
    }

    private static Plan best(Means means, List<Foe> hunters, Plan current, List<Manner> manners) {
        Plan best = null;
        Plan kept = null;
        for (Manner manner : manners) {
            if (!offers(manner, means, hunters)) {
                continue;
            }
            for (int first = 0; first < hunters.size(); first++) {
                if (manner == Manner.SHELTER && !hunters.get(first).rushes()) {
                    continue;
                }
                Plan plan = weigh(means, hunters, manner, first);
                best = best == null || plan.harm < best.harm ? plan : best;
                kept = current != null && current.manner == manner && current.target.ref() == plan.target.ref() ? plan : kept;
            }
        }
        return kept != null && kept.harm * STEADY <= best.harm ? kept : best;
    }

    private static Plan weigh(Means means, List<Foe> hunters, Manner manner, int first) {
        Forecast.Outcome outcome = Forecast.of(means, hunters, manner, first);
        return new Plan(manner, hunters.get(first), outcome.harm() + (outcome.cleared() ? 0 : CERTAIN + outcome.left()),
            outcome.cleared() && outcome.harm() < means.health() * MARGIN);
    }

    private static boolean offers(Manner manner, Means means, List<Foe> hunters) {
        return switch (manner) {
            case CHARGE -> true;
            case SKIRMISH -> means.arrowsPerSecond() > 0;
            case SHELTER -> means.cover() && hunters.stream().anyMatch(Foe::rushes)
                && hunters.stream().anyMatch(foe -> foe.bite().flies(foe.distance()));
            case RETREAT -> false;
        };
    }

    static boolean escapes(Means means, List<Foe> hunters) {
        double pace = SPRINT * means.pace();
        for (Foe foe : hunters) {
            boolean shoots = foe.bite().flies(foe.distance());
            if (shoots ? !means.cover() : foe.distance() < CONTACT || foe.catches(pace, HOPELESS_LEAD)) {
                return false;
            }
        }
        return true;
    }

    private static Foe nearest(List<Foe> foes) {
        Foe nearest = foes.getFirst();
        for (Foe foe : foes) {
            nearest = foe.distance() < nearest.distance() ? foe : nearest;
        }
        return nearest;
    }
}
