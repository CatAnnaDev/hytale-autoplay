package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.items.Gates;
import fr.catanna.autoplay.items.Muster;
import fr.catanna.autoplay.motion.Navigation;
import fr.catanna.autoplay.world.Lease;
import fr.catanna.autoplay.world.Self;
import org.joml.Vector3d;
import org.joml.Vector3i;

final class Retreat implements Behavior {
    private static final float THINK_SECONDS = 1;
    private static final float SEARCH_SECONDS = 5;
    private static final double AT_ENTRY = 12;
    private static final int MAX_DEATHS = 2;

    private final Kit kit;
    private final Gates gates;
    private final Doorway doorway;
    private Vector3d entry;
    private Vector3i exit;
    private boolean leaving;
    private boolean pressing;
    private boolean walking;
    private float untilThought;
    private float untilSearch;
    private int deaths;

    Retreat(Kit kit) {
        this.kit = kit;
        gates = new Gates(kit.blocks());
        doorway = new Doorway(kit);
    }

    @Override
    public boolean act(float delta, Self self) {
        untilThought -= delta;
        untilSearch -= delta;
        if (entry == null) {
            if (!self.settled()) {
                return false;
            }
            entry = new Vector3d(self.position());
        }
        if (exit == null && untilSearch <= 0) {
            untilSearch = SEARCH_SECONDS;
            exit = gates.exit(self);
        }
        if (!leaving && untilThought <= 0) {
            untilThought = THINK_SECONDS;
            String reason = Curfew.call(Lease.remaining(self), distance(self),
                Muster.of(self, kit.threats().vigor(self)), deaths >= MAX_DEATHS);
            leaving = reason != null;
            if (leaving) {
                kit.voice().say(self, "Quitte le portail : " + reason);
                if (Lease.leave(self)) {
                    return true;
                }
            }
        }
        return leaving && withdraw(delta, self);
    }

    @Override
    public void interrupt() {
        pressing = false;
        walking = false;
        kit.legs().terrain().admit(false);
    }

    @Override
    public void mourn() {
        deaths++;
    }

    private boolean withdraw(float delta, Self self) {
        if (exit != null) {
            if (!pressing) {
                pressing = true;
                doorway.begin(self, exit);
            }
            if (doorway.advance(delta, self) != Navigation.Progress.MOVING) {
                pressing = false;
                kit.voice().say(self, "Sortie manquee, recommence");
            }
            return true;
        }
        if (entry.distance(self.position()) < AT_ENTRY) {
            return false;
        }
        if (!walking) {
            walking = kit.legs().head(self.position(), floor(entry.x), floor(entry.y), floor(entry.z));
        }
        if (kit.legs().go(delta, self) != Navigation.Progress.MOVING && self.settled()) {
            walking = false;
        }
        return true;
    }

    private double distance(Self self) {
        return exit != null ? self.position().distance(exit.x, exit.y, exit.z) : entry.distance(self.position());
    }

    private static int floor(double value) {
        return (int) Math.floor(value);
    }
}
