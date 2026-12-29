package fr.catanna.autoplay.behavior;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.server.core.modules.entity.damage.DeathComponent;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import fr.catanna.autoplay.combat.Foe;
import fr.catanna.autoplay.motion.Navigation;
import fr.catanna.autoplay.world.Self;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.joml.Vector3d;
import org.joml.Vector3dc;

final class Scavenge implements Behavior {
    @FunctionalInterface
    interface Sweep {
        boolean collect(float delta, Self self, Vector3dc center);

        default void drop() {}
    }

    private static final double RANGE = 48;
    private static final double CLOSE = 14;
    private static final double BESIDE = 2;
    private static final double SHIFTED = 1.5;
    private static final float QUIET_SECONDS = 0.8f;
    private static final float PATIENCE_SECONDS = 20;
    private static final float SECONDS_PER_BLOCK = 0.5f;
    private static final float MEMORY_SECONDS = 150;
    private static final float RETRY_SECONDS = 0.7f;
    private static final int MAX_ROUTES = 6;

    private static final class Fall {
        final Foe foe;
        final Vector3d place;
        final float limit;
        float age;
        float spent;
        float quiet;
        float pause;
        int routes;

        Fall(Foe foe, Vector3dc place, double distance) {
            this.foe = foe;
            this.place = new Vector3d(place);
            limit = PATIENCE_SECONDS + SECONDS_PER_BLOCK * (float) distance;
        }

        double grasp() {
            return BESIDE + routes;
        }

        boolean lying() {
            return foe.ref().isValid();
        }
    }

    private final Kit kit;
    private final Caution caution;
    private final Sweep sweep;
    private final Map<Ref<EntityStore>, Foe> rivals = new HashMap<>();
    private final List<Fall> falls = new ArrayList<>();
    private final Map<String, Integer> slain = new HashMap<>();
    private final Vector3d goal = new Vector3d();
    private Fall target;
    private boolean routed;
    private boolean far;

    Scavenge(Kit kit, Caution caution, Sweep sweep) {
        this.kit = kit;
        this.caution = caution;
        this.sweep = sweep;
    }

    void observe(float delta, Self self) {
        for (Fall fall : falls) {
            fall.age += delta;
        }
        for (Foe foe : kit.threats().watch(0, self)) {
            if (foe.hunting() && foe.ref().isValid()) {
                rivals.put(foe.ref(), foe);
            }
        }
        rivals.values().removeIf(foe -> {
            if (!foe.ref().isValid()) {
                return true;
            }
            if (self.commands().getComponent(foe.ref(), DeathComponent.getComponentType()) != null) {
                expect(self, foe);
                return true;
            }
            return kit.threats().locate(self, foe).distance(self.position()) > RANGE;
        });
    }

    void expect(Self self, Foe foe) {
        for (Fall fall : falls) {
            if (fall.foe.ref().equals(foe.ref())) {
                return;
            }
        }
        Vector3dc place = kit.threats().locate(self, foe);
        double distance = place.distance(self.position());
        if (distance <= RANGE) {
            falls.add(new Fall(foe, place, distance));
            slain.merge(foe.name(), 1, Integer::sum);
        }
    }

    int slain(String clan) {
        return slain.entrySet().stream().filter(kill -> kill.getKey().contains(clan))
            .mapToInt(Map.Entry::getValue).sum();
    }

    @Override
    public boolean act(float delta, Self self) {
        falls.removeIf(fall -> fall.age > MEMORY_SECONDS);
        if (target == null || !falls.contains(target) || !caution.clear(self, target.place)) {
            interrupt();
            target = choose(self);
            if (target == null) {
                return false;
            }
            kit.voice().say(self, "Va prendre le butin");
        }
        target.spent += delta;
        if (target.lying()) {
            target.place.set(kit.threats().locate(self, target.foe));
        }
        if (target.spent > target.limit) {
            close("too long");
            return false;
        }
        if (target.quiet == 0 && target.place.distance(self.position()) > target.grasp()) {
            approach(delta, self);
            return true;
        }
        gather(delta, self);
        return true;
    }

    @Override
    public void interrupt() {
        if (target != null) {
            sweep.drop();
            target.quiet = 0;
        }
        target = null;
        routed = false;
    }

    private Fall choose(Self self) {
        Fall best = null;
        double nearest = Double.POSITIVE_INFINITY;
        for (Fall fall : falls) {
            double distance = fall.place.distanceSquared(self.position());
            if (distance < nearest && caution.clear(self, fall.place)) {
                nearest = distance;
                best = fall;
            }
        }
        return best;
    }

    private void approach(float delta, Self self) {
        target.pause -= delta;
        if (target.pause > 0) {
            kit.legs().rest(self);
            return;
        }
        boolean distant = target.place.distance(self.position()) > CLOSE;
        if (!routed || far && !distant || goal.distance(target.place) > SHIFTED) {
            route(self, distant);
        }
        if (routed && kit.legs().go(delta, self) == Navigation.Progress.MOVING) {
            return;
        }
        kit.legs().rest(self);
        routed = false;
        if (!self.settled()) {
            return;
        }
        target.pause = RETRY_SECONDS;
        if (++target.routes >= MAX_ROUTES) {
            close("no way, %.0f blocks left and %.0f up".formatted(
                target.place.distance(self.position()), target.place.y - self.position().y()));
        }
    }

    private void route(Self self, boolean distant) {
        Vector3dc place = goal.set(target.place);
        double grasp = target.grasp();
        far = distant;
        routed = distant
            ? kit.legs().head(self.position(), (int) Math.floor(place.x()), (int) Math.floor(place.y()),
                (int) Math.floor(place.z()))
            : kit.legs().reach(self.position(), step -> place.distanceSquared(
                step.x() + 0.5, step.y(), step.z() + 0.5) < grasp * grasp);
    }

    private void gather(float delta, Self self) {
        if (routed) {
            routed = false;
            kit.legs().stop();
        }
        if (target.lying()) {
            kit.legs().rest(self);
            return;
        }
        target.quiet += delta;
        if (sweep.collect(delta, self, target.place)) {
            target.quiet = delta;
            return;
        }
        kit.legs().rest(self);
        if (target.quiet > QUIET_SECONDS) {
            close("done");
        }
    }

    private void close(String outcome) {
        kit.voice().note("Autoplay loot of %s: %s after %.0f s".formatted(
            target.foe.name(), outcome, target.spent));
        falls.remove(target);
        interrupt();
        kit.legs().stop();
    }
}
