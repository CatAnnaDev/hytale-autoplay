package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.combat.Foe;
import fr.catanna.autoplay.combat.Instinct;
import fr.catanna.autoplay.combat.Prowess;
import fr.catanna.autoplay.world.Self;
import java.util.List;

final class Banquet implements Behavior {
    enum Occasion { NONE, BATTLE }

    private static final float GLANCE_SECONDS = 1;
    private static final double CLOSE = 12;
    private static final double AHEAD = 24;
    private static final float HARD_SHARE = 0.5f;
    private static final int BATTLE_RESERVE = 2;

    private final Kit kit;
    private final Breach breach;
    private final Prowess prowess;
    private Occasion occasion = Occasion.NONE;
    private float untilGlance;

    Banquet(Kit kit, Breach breach, Prowess prowess) {
        this.kit = kit;
        this.breach = breach;
        this.prowess = prowess;
    }

    static Occasion judge(boolean storming, float health, double damagePerSecond, List<Foe> foes,
                          double exposure) {
        boolean seen = false;
        for (Foe foe : foes) {
            if (foe.hunting() || foe.distance() < CLOSE) {
                return Occasion.NONE;
            }
            seen |= foe.distance() <= AHEAD;
        }
        boolean hard = seen && Instinct.winnable(health, damagePerSecond, foes, exposure)
            && !Instinct.winnable(health * HARD_SHARE, damagePerSecond, foes, exposure);
        return storming || hard ? Occasion.BATTLE : Occasion.NONE;
    }

    @Override
    public boolean act(float delta, Self self) {
        boolean started = occasion != Occasion.NONE;
        untilGlance -= delta;
        if (!started && untilGlance > 0 || !self.settled()) {
            return false;
        }
        if (!started) {
            untilGlance = GLANCE_SECONDS;
            occasion = judge(breach.active(), kit.threats().health(self),
                kit.weapons().damagePerSecond(self), kit.threats().watch(0, self), prowess.share());
        }
        if (occasion == Occasion.NONE) {
            return false;
        }
        boolean eating = kit.hands().feast(delta, self, BATTLE_RESERVE);
        if (eating && !started) {
            kit.voice().say(self, "Mange un bon plat avant un combat difficile");
        }
        if (!eating) {
            occasion = Occasion.NONE;
        }
        return eating;
    }

    @Override
    public boolean brief() {
        return true;
    }

    @Override
    public void interrupt() {
        occasion = Occasion.NONE;
    }
}
