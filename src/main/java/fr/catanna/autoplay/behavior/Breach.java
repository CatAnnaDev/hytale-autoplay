package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.motion.Navigation;
import fr.catanna.autoplay.world.Landmarks;
import fr.catanna.autoplay.world.Self;
import java.util.HashSet;
import java.util.Set;
import org.joml.Vector3i;

final class Breach implements Behavior {
    private static final double RANGE = 150;
    private static final double ARRIVED = 8;
    private static final float WAIT_SECONDS = 30;
    private static final float LIMIT_SECONDS = 240;

    private final Kit kit;
    private final Incursion incursion;
    private final Set<Vector3i> ignored = new HashSet<>();
    private Vector3i place;
    private float spent;
    private float waited;

    Breach(Kit kit) {
        this.kit = kit;
        incursion = new Incursion(kit);
    }

    boolean active() {
        return place != null;
    }

    boolean begin(Self self) {
        Vector3i found = Landmarks.breach(self.world(), self.position());
        if (found == null || !Heal.fit(kit, self) || ignored.contains(found)
            || self.position().distance(found.x, found.y, found.z) > RANGE) {
            return false;
        }
        place = found;
        spent = 0;
        waited = 0;
        kit.voice().say(self, "Breche gobeline reperee, va la fermer");
        kit.weapons().ready(self);
        kit.legs().head(self.position(), place.x, place.y, place.z);
        return true;
    }

    @Override
    public boolean act(float delta, Self self) {
        if (place == null) {
            return false;
        }
        if (incursion.entering()) {
            return incursion.advance(delta, self) || abandon();
        }
        if (!Landmarks.breached(self.world(), place)) {
            kit.voice().say(self, "Breche fermee");
            leave();
            return false;
        }
        spent += delta;
        kit.marker().block(self, place);
        if (self.position().distance(place.x, place.y, place.z) <= ARRIVED) {
            waited += delta;
            kit.legs().stop();
            kit.legs().rest(self);
            if (incursion.begin(self, place, delta, waited)) {
                ignored.add(place);
                return true;
            }
        } else if (kit.legs().go(delta, self) != Navigation.Progress.MOVING && self.settled()) {
            waited += 1;
            kit.legs().head(self.position(), place.x, place.y, place.z);
        }
        if (waited > WAIT_SECONDS || spent > LIMIT_SECONDS) {
            kit.voice().say(self, "Breche laissee de cote");
            ignored.add(place);
            leave();
        }
        return place != null;
    }

    @Override
    public boolean patient() {
        return place != null && waited > 0;
    }

    @Override
    public void interrupt() {
        incursion.interrupt();
        place = null;
    }

    private boolean abandon() {
        place = null;
        return false;
    }

    private void leave() {
        place = null;
        kit.legs().stop();
    }
}
