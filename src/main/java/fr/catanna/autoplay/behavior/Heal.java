package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.items.Scene;
import fr.catanna.autoplay.world.Self;

final class Heal implements Behavior {
    private static final double WOUNDED = 0.6;
    private static final double HEALTHY = 0.85;
    private static final double RESTED = 0.95;
    private static final double SOON_SECONDS = 5;
    private static final double CALM_SECONDS = 20;

    private final Kit kit;
    private final Dram dram;
    private boolean healing;

    Heal(Kit kit) {
        this.kit = kit;
        dram = new Dram(kit);
    }

    static boolean fit(Kit kit, Self self) {
        return kit.threats().prospect(self, SOON_SECONDS) >= HEALTHY;
    }

    static boolean sturdy(Kit kit, Self self) {
        return kit.threats().prospect(self, SOON_SECONDS) >= WOUNDED;
    }

    @Override
    public boolean act(float delta, Self self) {
        if (!healing && dram.sip(delta, self, Scene.CALM)) {
            kit.legs().stop();
            kit.legs().rest(self);
            return true;
        }
        boolean wary = !kit.threats().watch(0, self).isEmpty();
        boolean wanted = kit.threats().prospect(self, wary ? SOON_SECONDS : CALM_SECONDS) < (healing ? RESTED : wary ? HEALTHY : WOUNDED);
        boolean eating = wanted && kit.hands().eat(delta, self);
        if (eating && !healing) {
            kit.legs().stop();
            kit.voice().say(self, "Mange pour se soigner");
            kit.voice().note("Autoplay eats, health %.0f".formatted(kit.threats().health(self)));
        }
        healing = eating;
        return eating;
    }

    @Override
    public boolean essential() {
        return true;
    }

    @Override
    public void interrupt() {
        healing = false;
        dram.forget();
    }
}
