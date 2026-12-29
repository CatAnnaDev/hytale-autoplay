package fr.catanna.autoplay.combat;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.logger.HytaleLogger;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.modules.entitystats.EntityStatMap;
import com.hypixel.hytale.server.core.modules.entitystats.asset.DefaultEntityStatTypes;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import fr.catanna.autoplay.world.Self;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;
import java.util.logging.Level;
import org.joml.Vector3d;
import org.joml.Vector3dc;

final class Tracer {
    private static final HytaleLogger LOGGER = HytaleLogger.forEnclosingClass();
    private static final double VERDICT_SECONDS = 0.2;
    private static final double STILL = 1;
    private static final int LESSON = 2;
    private static final long GRUDGE_NANOS = 8_000_000_000L;

    private static final class Shot {
        Ref<EntityStore> target;
        String story;
        Vector3d expected;
        float health;
        long at;
        double flight;
        boolean still;
        double miss = Double.NaN;
    }

    private final Deque<Shot> shots = new ArrayDeque<>();
    private long shotAt;
    private Ref<EntityStore> dodger;
    private int wasted;
    private long wastedAt;

    void fired(Self self, Ref<EntityStore> target, Vector3dc place, Track track, double flight,
               String name, float waited) {
        long now = System.nanoTime();
        Shot shot = new Shot();
        shot.target = target;
        shot.at = now;
        shot.flight = flight;
        shot.health = health(self, target);
        shot.expected = track.velocity().mul(flight).add(place);
        shot.story = "%s at %.0f m, target %.1f m/s steady %s, gap %.2f s, waited %.2f".formatted(name,
            place.distance(self.position()), track.velocity().length(), track.steady(),
            shotAt == 0 ? 0 : (now - shotAt) * 1e-9, waited);
        shot.still = track.velocity().length() < STILL;
        shotAt = now;
        shots.add(shot);
    }

    void judge(Self self) {
        for (Iterator<Shot> pending = shots.iterator(); pending.hasNext();) {
            Shot shot = pending.next();
            double age = (System.nanoTime() - shot.at) * 1e-9;
            boolean gone = !shot.target.isValid();
            if (Double.isNaN(shot.miss) && age >= shot.flight && !gone) {
                Vector3dc place = self.commands().getComponent(shot.target, TransformComponent.getComponentType())
                    .getPosition();
                shot.miss = Math.hypot(shot.expected.x - place.x(), shot.expected.z - place.z());
            }
            if (gone || age >= shot.flight + VERDICT_SECONDS) {
                float dealt = gone ? shot.health : shot.health - health(self, shot.target);
                LOGGER.at(Level.INFO).log("Autoplay shot %s, dealt %.0f, off by %.2f", shot.story, dealt, shot.miss);
                learn(shot, dealt);
                pending.remove();
            }
        }
    }

    boolean blocked(Ref<EntityStore> target) {
        return target.equals(dodger) && wasted >= LESSON && System.nanoTime() - wastedAt < GRUDGE_NANOS;
    }

    private void learn(Shot shot, float dealt) {
        if (!shot.target.equals(dodger) || dealt > 0) {
            dodger = shot.target;
            wasted = 0;
        }
        if (dealt <= 0 && shot.still) {
            wasted++;
            wastedAt = System.nanoTime();
        }
    }

    private static float health(Self self, Ref<EntityStore> target) {
        EntityStatMap stats = target.isValid()
            ? self.commands().getComponent(target, EntityStatMap.getComponentType()) : null;
        return stats == null ? 0 : stats.get(DefaultEntityStatTypes.getHealth()).get();
    }
}
