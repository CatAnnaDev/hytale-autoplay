package fr.catanna.autoplay.behavior;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import fr.catanna.autoplay.combat.Combat;
import fr.catanna.autoplay.combat.Fauna;
import fr.catanna.autoplay.combat.Foe;
import fr.catanna.autoplay.combat.Prey;
import fr.catanna.autoplay.items.Spoils;
import fr.catanna.autoplay.motion.Navigation;
import fr.catanna.autoplay.world.Self;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.joml.Vector3d;
import org.joml.Vector3dc;

final class Hunt implements Behavior {
    static final double SIGHT = 64;
    private static final double LOST = 80;
    private static final double CLOSE = 14;
    private static final double MOVED = 6;
    private static final double GAIN = 1;
    private static final double FLEEING = 1.5;
    private static final double LEAD_SECONDS = 0.8;
    private static final double STRIKING_SHARE = 0.7;
    private static final double CHEST_HEIGHT = 0.5;
    private static final float ROUTE_SECONDS = 0.5f;
    private static final float LIMIT_SECONDS = 45;
    private static final float SECONDS_PER_BLOCK = 0.75f;
    private static final float GAIN_SECONDS = 12;
    private static final float MEMORY_SECONDS = 4;
    private static final int MAX_FAILURES = 2;
    private static final int MAX_ROUTES = 3;

    private final Kit kit;
    private final Fauna fauna;
    private final Caution caution;
    private final Scavenge scavenge;
    private final Map<Ref<EntityStore>, Integer> failures = new HashMap<>();
    private final Vector3d seen = new Vector3d();
    private final Vector3d drift = new Vector3d();
    private final Vector3d headed = new Vector3d();
    private Prey prey;
    private boolean travelling;
    private boolean struck;
    private boolean skittish;
    private double closest;
    private float spent;
    private float limit;
    private float sinceGain;
    private float untilRoute;
    private float unseen;

    Hunt(Kit kit, Fauna fauna, Caution caution, Scavenge scavenge) {
        this.kit = kit;
        this.caution = caution;
        this.scavenge = scavenge;
        this.fauna = fauna;
    }

    boolean begin(Self self, Spoils spoils, MaterialQuantity wanted) {
        return begin(self, spoils, wanted, SIGHT);
    }

    boolean begin(Self self, Spoils spoils, MaterialQuantity wanted, double range) {
        failures.keySet().removeIf(ref -> !ref.isValid());
        int routes = 0;
        for (Prey found : fauna.graze(self, spoils, wanted, range)) {
            Foe foe = found.foe();
            if (failures.getOrDefault(foe.ref(), 0) >= MAX_FAILURES
                || !Lookout.notices(kit, self, foe.position())) {
                continue;
            }
            if (!caution.accepts(self, found, foe.position())) {
                continue;
            }
            travelling = false;
            seen.set(foe.position());
            drift.zero();
            if (route(self, foe.position())) {
                start(found);
                return true;
            }
            fail(foe);
            if (++routes == MAX_ROUTES) {
                break;
            }
        }
        return false;
    }

    @Override
    public boolean act(float delta, Self self) {
        if (prey == null) {
            return false;
        }
        Foe foe = prey.foe();
        if (!fauna.alive(self, foe)) {
            return finish(self, foe);
        }
        Vector3dc place = kit.threats().locate(self, foe);
        double distance = place.distance(self.position());
        spent += delta;
        sinceGain += delta;
        untilRoute -= delta;
        unseen = Lookout.notices(kit, self, place) ? 0 : unseen + delta;
        if (unseen > 0) {
            place = seen;
            distance = Double.POSITIVE_INFINITY;
        }
        if (distance < closest - GAIN) {
            closest = distance;
            sinceGain = 0;
        }
        kit.marker().entity(self, foe.ref(), true);
        if (unseen > MEMORY_SECONDS) {
            abandon("lost from sight");
        } else if (unseen == 0 && distance > LOST) {
            abandon("too far");
        } else if (spent > limit) {
            abandon("too long");
        } else if (sinceGain > GAIN_SECONDS) {
            abandon("out of reach");
        } else if (untilRoute <= 0 && !caution.accepts(self, prey, place)) {
            abandon("too dangerous");
        } else {
            pursue(delta, self, foe, place, distance);
        }
        return true;
    }

    @Override
    public void interrupt() {
        prey = null;
    }

    private void start(Prey found) {
        prey = found;
        struck = false;
        skittish = false;
        closest = found.foe().distance();
        spent = 0;
        limit = LIMIT_SECONDS + SECONDS_PER_BLOCK * (float) found.foe().distance();
        unseen = 0;
        sinceGain = 0;
        untilRoute = ROUTE_SECONDS;
        kit.voice().note("Autoplay hunts %s, %.0f blocks away, %.0f health".formatted(
            found.foe().name(), found.foe().distance(), found.foe().health()));
    }

    private boolean finish(Self self, Foe foe) {
        prey = null;
        kit.legs().stop();
        if (!struck) {
            return false;
        }
        kit.voice().note("Autoplay killed %s in %.0f s | %s".formatted(foe.name(), spent, kit.weapons().tell()));
        scavenge.expect(self, foe);
        return true;
    }

    private void pursue(float delta, Self self, Foe foe, Vector3dc place, double distance) {
        boolean reachable = distance <= Combat.REACH && Lookout.sees(kit, self, place);
        if (untilRoute <= 0) {
            untilRoute = ROUTE_SECONDS;
            place.sub(seen, drift).div(ROUTE_SECONDS);
            drift.y = 0;
            seen.set(place);
            if ((!reachable || fleeing()) && !route(self, place)) {
                abandon("unreachable");
                return;
            }
        }
        skittish |= !reachable && fleeing();
        if (!reachable && unseen == 0 && skittish && Lookout.sees(kit, self, place)
            && kit.weapons().shoot(delta, self, kit.legs().terrain(), foe, distance, !prey.armed())) {
            struck = true;
            sinceGain = 0;
            kit.legs().stop();
            kit.legs().rest(self);
            return;
        }
        if (reachable && !fleeing()) {
            kit.legs().stop();
            kit.legs().rest(self);
        } else if (kit.legs().go(delta, self) != Navigation.Progress.MOVING) {
            travelling = false;
        } else if (travelling && !fleeing()) {
            sinceGain = 0;
        }
        if (reachable) {
            struck = true;
            sinceGain = 0;
            kit.legs().face(self, place.x(), place.y() + CHEST_HEIGHT, place.z());
            kit.weapons().strike(delta, self, foe, List.of(foe));
        }
    }

    private boolean route(Self self, Vector3dc place) {
        if (place.distance(self.position()) > CLOSE) {
            if (travelling && headed.distance(place) < MOVED) {
                return true;
            }
            travelling = kit.legs().head(self.position(), (int) Math.floor(place.x()),
                (int) Math.floor(place.y()), (int) Math.floor(place.z()));
            headed.set(place);
            return travelling;
        }
        travelling = false;
        return fleeing() && approach(self, new Vector3d(drift).mul(LEAD_SECONDS).add(place)) || approach(self, place);
    }

    private boolean approach(Self self, Vector3dc place) {
        return kit.legs().reach(self.position(), step -> place.distanceSquared(
            step.x() + 0.5, step.y(), step.z() + 0.5) < Combat.REACH * Combat.REACH * STRIKING_SHARE);
    }

    private boolean fleeing() {
        return drift.lengthSquared() > FLEEING * FLEEING;
    }

    private void abandon(String reason) {
        kit.voice().note("Autoplay gives up hunting %s, %s".formatted(prey.foe().name(), reason));
        fail(prey.foe());
        prey = null;
        kit.legs().stop();
    }

    private void fail(Foe foe) {
        failures.merge(foe.ref(), 1, Integer::sum);
    }
}
