package fr.catanna.autoplay.behavior;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import fr.catanna.autoplay.items.Spoils;
import fr.catanna.autoplay.motion.Navigation;
import fr.catanna.autoplay.world.Self;
import java.util.Set;
import java.util.stream.Collectors;
import org.joml.Vector3i;

final class Stalk implements Behavior {
    private static final double RANGE = 300;
    private static final double ARRIVED = 14;
    private static final double USEFUL_LEG = 8;
    private static final float GLANCE_SECONDS = 1;
    private static final int MAX_FAILURES = 3;

    private final Kit kit;
    private final Hunt hunt;
    private final Trail trail;
    private final Dread dread;
    private Spoils spoils;
    private MaterialQuantity wanted;
    private Set<String> roles = Set.of();
    private Vector3i place;
    private double legStart;
    private float untilGlance;
    private int failures;

    Stalk(Kit kit, Hunt hunt, Trail trail, Dread dread) {
        this.dread = dread;
        this.kit = kit;
        this.hunt = hunt;
        this.trail = trail;
    }

    boolean begin(Self self, Spoils known, MaterialQuantity material) {
        return begin(self, known, material, RANGE);
    }

    boolean begin(Self self, Spoils known, MaterialQuantity material, double range) {
        Set<String> droppers = known.rolesFor(material).stream()
            .filter(role -> !dread.of(role)).collect(Collectors.toSet());
        Vector3i found = trail.nearest(droppers, self.position(), range, System.nanoTime());
        if (found == null) {
            return false;
        }
        spoils = known;
        wanted = material;
        roles = droppers;
        place = found;
        failures = 0;
        untilGlance = GLANCE_SECONDS;
        head(self);
        kit.voice().note("Autoplay tracks game last seen at %d %d %d, %.0f m".formatted(
            found.x, found.y, found.z, away(self)));
        return true;
    }

    @Override
    public boolean act(float delta, Self self) {
        if (place == null) {
            return false;
        }
        untilGlance -= delta;
        if (untilGlance <= 0) {
            untilGlance = GLANCE_SECONDS;
            if (hunt.begin(self, spoils, wanted)) {
                place = null;
                return hunt.act(delta, self);
            }
        }
        if (away(self) < ARRIVED) {
            return lose();
        }
        if (kit.legs().go(delta, self) == Navigation.Progress.MOVING || !self.settled()) {
            return true;
        }
        if (legStart - away(self) < USEFUL_LEG && ++failures >= MAX_FAILURES) {
            return lose();
        }
        head(self);
        return true;
    }

    @Override
    public void interrupt() {
        if (place != null) {
            trail.bar(place, System.nanoTime());
        }
        place = null;
    }

    private boolean lose() {
        trail.forget(roles, place);
        place = null;
        kit.legs().stop();
        return false;
    }

    private void head(Self self) {
        legStart = away(self);
        kit.weapons().ready(self);
        kit.legs().head(self.position(), place.x, place.y, place.z);
    }

    private double away(Self self) {
        return Math.hypot(place.x - self.position().x(), place.z - self.position().z());
    }
}
