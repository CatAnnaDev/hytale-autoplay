package fr.catanna.autoplay.combat;

import java.util.List;

public final class Prowess {
    private static final double FIRST_GUESS = 0.5;
    private static final double LEARNING = 0.3;
    private static final double LEAST = 0.2;
    private static final double MOST = 1;
    private static final double MEANINGFUL = 15;
    private static final double MELEE_RANGE = 6;

    private double share = FIRST_GUESS;
    private double expected;
    private double taken;
    private float health = -1;

    public double share() {
        return share;
    }

    public double share(List<Foe> foes) {
        return crowded(share, foes.stream().filter(Foe::hunting).count());
    }

    static double crowded(double share, long hunters) {
        return hunters < 2 ? share : 1 - (1 - share) / hunters;
    }

    public void feel(float delta, float ownHealth, List<Foe> foes) {
        for (Foe foe : foes) {
            expected += foe.hunting() && foe.distance() <= Math.max(MELEE_RANGE, foe.bite().reach())
                ? foe.bite().perSecond() * delta : 0;
        }
        if (health >= 0 && ownHealth < health) {
            taken += health - ownHealth;
        }
        health = ownHealth;
    }

    public String conclude() {
        String verdict = "";
        if (expected >= MEANINGFUL) {
            share += LEARNING * (Math.clamp(taken / expected, LEAST, MOST) - share);
            verdict = "took %.0f of %.0f expected, now counts on %.0f%%".formatted(taken, expected, share * 100);
        }
        forget();
        return verdict;
    }

    public void defeat() {
        share += LEARNING * (MOST - share);
        forget();
    }

    private void forget() {
        expected = 0;
        taken = 0;
        health = -1;
    }
}
