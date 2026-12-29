package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.items.Gates;
import fr.catanna.autoplay.items.Muster;
import fr.catanna.autoplay.items.Venture;
import fr.catanna.autoplay.motion.Navigation;
import fr.catanna.autoplay.world.Self;
import org.joml.Vector3i;

final class Incursion {
    private static final double BESIDE = 12;
    private static final float OPEN_SECONDS = 8;

    private final Kit kit;
    private final Gates gates;
    private final Doorway doorway;
    private boolean entering;

    Incursion(Kit kit) {
        this.kit = kit;
        gates = new Gates(kit.blocks());
        doorway = new Doorway(kit);
    }

    boolean entering() {
        return entering;
    }

    boolean begin(Self self, Vector3i place, float delta, float waited) {
        if (waited <= OPEN_SECONDS || waited - delta > OPEN_SECONDS) {
            return false;
        }
        String lacking = Venture.BREACH.lacking(Muster.of(self, kit.threats().vigor(self)));
        if (lacking != null) {
            kit.voice().say(self, "N'entre pas dans la breche, il manque " + lacking);
            return false;
        }
        Vector3i portal = gates.breach(self);
        if (portal == null || portal.distance(place) > BESIDE) {
            return false;
        }
        kit.voice().say(self, "Entre dans la breche gobeline");
        entering = true;
        doorway.begin(self, portal);
        return true;
    }

    boolean advance(float delta, Self self) {
        if (doorway.advance(delta, self) == Navigation.Progress.MOVING) {
            return true;
        }
        kit.voice().say(self, "Breche infranchissable");
        kit.legs().stop();
        interrupt();
        return false;
    }

    void interrupt() {
        if (entering) {
            entering = false;
            kit.legs().terrain().admit(false);
        }
    }
}
