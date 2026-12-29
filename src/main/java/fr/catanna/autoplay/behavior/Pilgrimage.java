package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.items.Memoirs;
import fr.catanna.autoplay.motion.Itinerary;
import fr.catanna.autoplay.motion.Navigation;
import fr.catanna.autoplay.world.Landmarks;
import fr.catanna.autoplay.world.Self;
import fr.catanna.autoplay.world.Tally;
import org.joml.Vector3i;

final class Pilgrimage implements Behavior {
    private static final double FAR = 100;
    private static final long RETRY_NANOS = 300_000_000_000L;
    private static final long GLANCE_NANOS = 10_000_000_000L;
    private static final int MAX_LEGS = 15;
    private static final String TEMPLE = "le Temple oublie";

    private final Kit kit;
    private final Voyage voyage;
    private final Commission commission;
    private final Doorway doorway;
    private boolean active;
    private boolean entering;
    private int legs;
    private double visits;
    private long glancedAt = System.nanoTime() - GLANCE_NANOS;
    private long triedAt = System.nanoTime() - RETRY_NANOS;

    Pilgrimage(Kit kit, Voyage voyage, Commission commission) {
        this.kit = kit;
        this.voyage = voyage;
        this.commission = commission;
        doorway = new Doorway(kit);
    }

    boolean begin(Self self) {
        long now = System.nanoTime();
        boolean due = Memoirs.due(self);
        if (now - triedAt < RETRY_NANOS || !due && now - glancedAt < GLANCE_NANOS) {
            return false;
        }
        glancedAt = now;
        Vector3i gate = Landmarks.gate(self.world(), self.position());
        Commission.State order =
            gate == null ? Commission.State.NONE : commission.check(self, away(self, gate));
        if (order == Commission.State.FETCHING) {
            return true;
        }
        if (!due && order == Commission.State.NONE && (gate == null || !Memoirs.worthwhile(self, away(self, gate)))) {
            return false;
        }
        triedAt = now;
        if (gate == null) {
            return false;
        }
        visits = visits();
        commission.depart();
        active = true;
        entering = false;
        legs = 0;
        kit.voice().say(self, (!Memoirs.awakened(self) ? "Va eveiller ses souvenirs dans "
            : order == Commission.State.READY ? "Va au labo gobelin dans " : "Va graver ses souvenirs dans ")
            + TEMPLE + ", %.0f m".formatted(away(self, gate)));
        return true;
    }

    @Override
    public boolean act(float delta, Self self) {
        if (!active || voyage.active()) {
            return false;
        }
        if (visits() > visits) {
            active = false;
            entering = false;
            kit.legs().stop();
            return false;
        }
        if (!entering) {
            Vector3i gate = Landmarks.gate(self.world(), self.position());
            if (gate == null || ++legs > MAX_LEGS) {
                giveUp(self, "Temple hors d'atteinte, plus tard");
                return false;
            }
            if (away(self, gate) > FAR) {
                voyage.travel(self, new Itinerary.Waypoint(gate.x, gate.z), TEMPLE);
                return false;
            }
            if (!Heal.fit(kit, self) && kit.hands().eat(delta, self)) {
                legs--;
                return true;
            }
            entering = true;
            kit.voice().say(self, "Entre dans " + TEMPLE);
            doorway.begin(self, gate);
        }
        if (doorway.advance(delta, self) != Navigation.Progress.MOVING) {
            giveUp(self, "Portail du temple inaccessible, plus tard");
        }
        return active;
    }

    @Override
    public void interrupt() {
        kit.legs().terrain().admit(false);
        entering = false;
    }

    private void giveUp(Self self, String reason) {
        kit.voice().say(self, reason);
        kit.legs().terrain().admit(false);
        active = false;
        entering = false;
        kit.legs().stop();
    }

    private double visits() {
        return kit.shared().tally().total(Tally.Count.TEMPLE_VISITS);
    }

    private static double away(Self self, Vector3i place) {
        return Math.hypot(place.x - self.position().x(), place.z - self.position().z());
    }
}
