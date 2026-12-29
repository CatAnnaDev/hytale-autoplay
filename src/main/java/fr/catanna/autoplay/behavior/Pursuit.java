package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.items.Almanac;
import fr.catanna.autoplay.items.Goals;
import fr.catanna.autoplay.items.Plan;
import fr.catanna.autoplay.items.Planner;
import fr.catanna.autoplay.items.Satchel;
import fr.catanna.autoplay.items.Step;
import fr.catanna.autoplay.world.Daylight;
import fr.catanna.autoplay.world.Rhythm;
import fr.catanna.autoplay.world.Self;
import fr.catanna.autoplay.world.Survey;
import org.joml.Vector3i;

final class Pursuit {
    private static final double BOLD_STRENGTH = 25;
    private static final double PACE = 5;
    private static final double GLOOM = 0.15;
    private static final double DAY_ONLY = 0.8;
    private static final long FRESH_NANOS = 15_000_000_000L;

    private final Kit kit;
    private Rhythm rhythm;
    private double handicap;
    private long freshUntil = System.nanoTime();

    Pursuit(Kit kit) {
        this.kit = kit;
    }

    Vesper.Choice choose(Self self, Vector3i bed, Vector3i home, double campSeconds) {
        return Vesper.choose(new Vesper.Evening(
            Daylight.nightLeft(self), handicap(self), trek(self, bed), trek(self, home), campSeconds));
    }

    private static double trek(Self self, Vector3i place) {
        return place == null ? Vesper.NEVER : self.position().distance(place.x, place.y, place.z) / PACE;
    }

    double handicap(Self self) {
        if (kit.weapons().damagePerSecond(self) < BOLD_STRENGTH || !Heal.sturdy(kit, self)) {
            return Vesper.HELPLESS;
        }
        long now = System.nanoTime();
        if (now >= freshUntil) {
            freshUntil = now + FRESH_NANOS;
            handicap = measure(self);
        }
        return handicap;
    }

    private double measure(Self self) {
        Almanac almanac = kit.shared().almanac().join();
        Plan plan = new Planner(almanac, new Satchel(self, kit.stations())).next(Goals.PROGRESSION);
        if (plan == null) {
            return GLOOM;
        }
        return switch (plan.step()) {
            case Step.Hunt hunt -> {
                if (rhythm == null) {
                    double[] hours = Daylight.hours(self);
                    rhythm = Rhythm.scan(hours[0], hours[1]);
                }
                Survey.Site site = kit.survey().at((int) self.position().x(), (int) self.position().z());
                yield DAY_ONLY * (1 - rhythm.abroad(almanac.spoils().rolesFor(hunt.material()), site.game()));
            }
            case Step.Gather gather when gather.material().getItemId() != null
                && gather.material().getItemId().startsWith(Goals.MINED) -> 0;
            default -> GLOOM;
        };
    }
}
