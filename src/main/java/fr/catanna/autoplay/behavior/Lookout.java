package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.combat.Fauna;
import fr.catanna.autoplay.combat.Foe;
import fr.catanna.autoplay.items.Spoils;
import fr.catanna.autoplay.world.Self;
import org.joml.Vector3dc;

final class Lookout implements Behavior {
    private static final float GLANCE_SECONDS = 2;
    private static final double EARSHOT = 6;
    private static final double CHEST_HEIGHT = 0.5;

    private final Kit kit;
    private final Fauna fauna;
    private final Trail trail;
    private final Scavenge scavenge;
    private float untilGlance;

    Lookout(Kit kit, Fauna fauna, Trail trail, Scavenge scavenge) {
        this.scavenge = scavenge;
        this.kit = kit;
        this.fauna = fauna;
        this.trail = trail;
    }

    @Override
    public boolean act(float delta, Self self) {
        kit.weapons().observe(self);
        scavenge.observe(delta, self);
        untilGlance -= delta;
        if (untilGlance > 0 || !kit.shared().almanac().isDone()) {
            return false;
        }
        untilGlance = GLANCE_SECONDS;
        Spoils spoils = kit.shared().almanac().join().spoils();
        long now = System.nanoTime();
        for (Foe seen : fauna.spot(self, spoils, Hunt.SIGHT)) {
            if (notices(kit, self, seen.position())) {
                trail.remember(seen.name(), seen.position(), now);
            }
        }
        return false;
    }

    static boolean notices(Kit kit, Self self, Vector3dc place) {
        return place.distance(self.position()) < EARSHOT || sees(kit, self, place);
    }

    static boolean sees(Kit kit, Self self, Vector3dc place) {
        return kit.legs().terrain().visible(self.position().x(), self.position().y() + Self.EYE_HEIGHT,
            self.position().z(), (int) Math.floor(place.x()), (int) Math.floor(place.y() + CHEST_HEIGHT),
            (int) Math.floor(place.z()));
    }
}
