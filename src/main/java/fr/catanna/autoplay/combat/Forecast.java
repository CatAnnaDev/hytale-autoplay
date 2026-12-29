package fr.catanna.autoplay.combat;

import java.util.List;

final class Forecast {
    record Outcome(double harm, double seconds, double left) {
        boolean cleared() {
            return left <= 0;
        }
    }

    private static final double STEP = 0.25;
    private static final double LONGEST = 90;
    private static final double CONTACT = 1.8;
    private static final double SAFE_DRAW = 5;

    private final Strategy.Means means;
    private final Foe[] foes;
    private final double[] distances;
    private final double[] healths;
    private double volley;

    private Forecast(Strategy.Means means, List<Foe> foes) {
        this.means = means;
        volley = means.volley();
        this.foes = foes.toArray(Foe[]::new);
        distances = foes.stream().mapToDouble(Foe::distance).toArray();
        healths = foes.stream().mapToDouble(Foe::health).toArray();
    }

    static Outcome of(Strategy.Means means, List<Foe> foes, Strategy.Manner manner, int first) {
        return new Forecast(means, foes).play(manner, first);
    }

    private Outcome play(Strategy.Manner manner, int first) {
        double harm = 0;
        double clock = 0;
        int target = first;
        while (clock < LONGEST) {
            target = target >= 0 && healths[target] > 0 ? target : next(manner);
            if (target < 0) {
                break;
            }
            boolean sheltered = manner == Strategy.Manner.SHELTER && rushers() > 0;
            if (sheltered && !foes[target].rushes()) {
                target = next(manner);
            }
            act(manner, target, sheltered);
            harm += suffer(sheltered);
            clock += STEP;
        }
        double left = 0;
        for (double health : healths) {
            left += Math.max(0, health);
        }
        return new Outcome(harm, clock, left);
    }

    private void act(Strategy.Manner manner, int target, boolean sheltered) {
        boolean shoots = means.arrowsPerSecond() > 0 && volley > 0 && manner != Strategy.Manner.CHARGE && !sheltered
            && distances[target] > SAFE_DRAW && nearestRusher() > SAFE_DRAW;
        if (distances[target] <= means.reach()) {
            healths[target] -= means.damagePerSecond() * STEP;
        } else if (shoots) {
            healths[target] -= means.arrowsPerSecond() * STEP;
            volley -= means.arrowsPerSecond() * STEP;
        } else if (!sheltered) {
            distances[target] = Math.max(CONTACT, distances[target] - Weave.STRIDE * STEP);
        }
        for (int index = 0; index < foes.length; index++) {
            if (foes[index].rushes()) {
                distances[index] = Math.max(CONTACT, distances[index] - foes[index].speed() * STEP);
            }
        }
    }

    private double suffer(boolean sheltered) {
        int attackers = 0;
        int room = means.front();
        double strength = 0;
        for (int index = 0; index < foes.length; index++) {
            Bite bite = foes[index].bite();
            boolean flies = bite.flies(distances[index]);
            if (healths[index] > 0 && foes[index].hunting()
                && (flies ? !sheltered : bite.touches(distances[index]) && room-- > 0)) {
                attackers++;
                strength += bite.perSecond(distances[index]);
            }
        }
        return strength * Prowess.crowded(means.exposure(), attackers) * STEP;
    }

    private int next(Strategy.Manner manner) {
        int best = -1;
        double highest = Double.NEGATIVE_INFINITY;
        for (int index = 0; index < foes.length; index++) {
            if (healths[index] <= 0) {
                continue;
            }
            double seconds = healths[index] / Math.max(1, means.damagePerSecond())
                + Math.max(0, distances[index] - means.reach()) / Weave.STRIDE;
            double worth = foes[index].bite().perSecond(distances[index]) / Math.max(STEP, seconds)
                + (manner == Strategy.Manner.SHELTER && foes[index].rushes() ? Strategy.CERTAIN : 0);
            if (worth > highest) {
                highest = worth;
                best = index;
            }
        }
        return best;
    }

    private int rushers() {
        int count = 0;
        for (int index = 0; index < foes.length; index++) {
            count += healths[index] > 0 && foes[index].rushes() ? 1 : 0;
        }
        return count;
    }

    private double nearestRusher() {
        double nearest = Double.POSITIVE_INFINITY;
        for (int index = 0; index < foes.length; index++) {
            nearest = healths[index] > 0 && foes[index].rushes() ? Math.min(nearest, distances[index]) : nearest;
        }
        return nearest;
    }
}
