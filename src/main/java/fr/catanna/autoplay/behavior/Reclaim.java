package fr.catanna.autoplay.behavior;

import com.hypixel.hytale.server.core.modules.time.TimeResource;
import fr.catanna.autoplay.motion.Navigation;
import fr.catanna.autoplay.world.Chronicle;
import fr.catanna.autoplay.world.Self;

final class Reclaim implements Behavior {
    private static final int MAX_TRIES = 2;
    private static final int MAX_LEGS = 5;
    private static final double SPEED = 4;
    private static final double AMONG_ITEMS = 4;
    private static final float THINK_SECONDS = 1;
    private static final float SEARCH_SECONDS = 2;

    private final Kit kit;
    private final Behavior pickup;
    private Chronicle.Grave target;
    private boolean walking;
    private float untilThought;
    private float searching;
    private int legs;

    Reclaim(Kit kit, Behavior pickup) {
        this.kit = kit;
        this.pickup = pickup;
    }

    static long now(Self self) {
        return self.commands().getResource(TimeResource.getResourceType()).getNow().toEpochMilli();
    }

    static void record(Kit kit, Self self) {
        Float lifetime = self.world().getGameplayConfig().getItemEntityConfig().getTtl();
        if (lifetime != null) {
            kit.records().mourn(self.position(), now(self) + (long) (lifetime * 1000));
        }
    }

    @Override
    public boolean act(float delta, Self self) {
        untilThought -= delta;
        if (target == null && (untilThought > 0 || !self.settled() || !choose(self))) {
            return false;
        }
        if (distance(self) <= AMONG_ITEMS) {
            return search(delta, self);
        }
        if (!walking) {
            walking = kit.legs().head(self.position(), target.place().x, target.place().y, target.place().z);
        }
        kit.marker().block(self, target.place());
        if (kit.legs().go(delta, self) == Navigation.Progress.MOVING || !self.settled()) {
            return true;
        }
        walking = false;
        if (++legs > MAX_LEGS) {
            finish(self, "Affaires hors d'atteinte");
        }
        return true;
    }

    @Override
    public void interrupt() {
        walking = false;
        pickup.interrupt();
    }

    @Override
    public void abandon(Self self) {
        if (target != null) {
            finish(self, "Laisse ses affaires, trop dangereux");
        }
    }

    private boolean choose(Self self) {
        untilThought = THINK_SECONDS;
        if (kit.records().graves().isEmpty()) {
            return false;
        }
        long now = now(self);
        kit.records().close(grave -> grave.tries() >= MAX_TRIES || grave.place().y < 0
            || now + (long) (distance(self, grave) / SPEED * 1000) >= grave.expiry());
        if (kit.records().graves().isEmpty()) {
            return false;
        }
        target = kit.records().graves().getFirst();
        walking = false;
        searching = 0;
        legs = 0;
        kit.voice().say(self, "Va recuperer ses affaires a %.0f m, encore %d s".formatted(
            distance(self), (target.expiry() - now) / 1000));
        return true;
    }

    private boolean search(float delta, Self self) {
        if (walking) {
            walking = false;
            kit.legs().stop();
            kit.threats().forgive(self.position());
        }
        if (pickup.act(delta, self)) {
            searching = 0;
            return true;
        }
        kit.legs().rest(self);
        searching += delta;
        if (searching > SEARCH_SECONDS) {
            finish(self, "Affaires recuperees");
        }
        return true;
    }

    private void finish(Self self, String thought) {
        Chronicle.Grave done = target;
        kit.records().close(grave -> grave.place().equals(done.place()));
        kit.voice().say(self, thought);
        kit.legs().stop();
        target = null;
    }

    private double distance(Self self) {
        return distance(self, target);
    }

    private static double distance(Self self, Chronicle.Grave grave) {
        return self.position().distance(grave.place().x + 0.5, grave.place().y, grave.place().z + 0.5);
    }
}
