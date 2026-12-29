package fr.catanna.autoplay;

import com.hypixel.hytale.component.Component;
import com.hypixel.hytale.logger.HytaleLogger;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import fr.catanna.autoplay.behavior.PanelVoice;
import fr.catanna.autoplay.behavior.Priorities;
import fr.catanna.autoplay.behavior.Shared;
import fr.catanna.autoplay.combat.Guard;
import fr.catanna.autoplay.motion.Body;
import fr.catanna.autoplay.motion.Legs;
import fr.catanna.autoplay.motion.Reckoning;
import fr.catanna.autoplay.world.Dimension;
import fr.catanna.autoplay.world.Geography;
import fr.catanna.autoplay.world.Self;
import fr.catanna.autoplay.world.Stopwatch;
import fr.catanna.autoplay.world.Tally;
import fr.catanna.autoplay.world.Sketch;
import java.util.logging.Level;
import org.joml.Vector3dc;

public final class Autopilot implements Component<EntityStore> {
    private record Mind(World world, Legs legs, Priorities priorities, Geography map) {}

    private static final String INSTANCE = "instance-";
    private static final float GAUGE_SECONDS = 5;
    private static final float RESPAWN_SECONDS = 2;
    private static final float RESPAWN_RETRY_SECONDS = 10;

    private final Shared shared;
    private final Body body;
    private final Drill drill;
    private final Range range;
    private final Reckoning reckoning = new Reckoning();
    private Mind mind;
    private Mind home;
    private boolean dead;
    private float untilRespawn;
    private float untilGauge;

    Autopilot(Shared shared) {
        this.shared = shared;
        body = new Body(shared.timer());
        drill = Drill.load(shared.memory().resolveSibling("debug").resolve("drill.txt"));
        range = new Range(shared.memory().resolveSibling("debug"), shared, body);
    }

    Vector3dc locate(Vector3dc position, Vector3dc velocity, boolean stale, boolean grounded, float delta) {
        return reckoning.update(position, velocity, stale, grounded, delta,
            mind == null ? null : mind.legs.terrain());
    }

    void live(float delta, Self self, HytaleLogger logger) {
        if (mind == null || mind.world != self.world()) {
            mind = home != null && home.world == self.world() ? home : awaken(self.world(), logger);
            home = Dimension.of(self.world()).foreign() ? home : mind;
            mind.legs.stop();
            mind.priorities.interrupt();
            Guard.drop(self.commands(), self.ref());
            logger.at(Level.INFO).log("Autoplay lives in %s", self.world().getName());
        }
        dead = false;
        mind.map.follow(self, mind.legs.terrain());
        if (!drill.run(delta, self, mind.legs) && !range.run(delta, self, mind.legs)) {
            long start = System.nanoTime();
            mind.priorities.act(delta, self);
            Stopwatch.lap("tick", start);
        }
        untilGauge -= delta;
        if (untilGauge <= 0) {
            untilGauge = GAUGE_SECONDS;
            logger.at(Level.INFO).log("Autoplay path at %.0f %.0f: %s | %s", self.position().x(), self.position().z(),
                mind.legs.status(), Stopwatch.digest());
        }
        String mishap = mind.legs.mishap();
        if (mishap != null) {
            logger.at(Level.INFO).log("Autoplay stumbles: %s", mishap);
        }
    }

    String mode() {
        return !drill.stage().isEmpty() ? drill.stage() : mind == null ? "" : mind.priorities.mode();
    }

    private Mind awaken(World world, HytaleLogger logger) {
        Sketch sketch = new Sketch(world);
        Geography map = map(world);
        Legs legs = new Legs(world, body, sketch, map);
        return new Mind(world, legs,
            Priorities.of(shared, world, body, legs, new PanelVoice(logger), sketch, map), map);
    }

    private Geography map(World world) {
        return world.getName().startsWith(INSTANCE) ? Geography.fleeting()
            : Geography.open(shared.memory().resolve(world.getName() + ".map"), shared.timer());
    }

    boolean die(Self self, boolean robbed) {
        if (dead) {
            return false;
        }
        dead = true;
        shared.tally().add(Tally.Count.DEATHS, 1);
        shared.tally().save(shared.timer());
        untilRespawn = RESPAWN_SECONDS;
        body.release();
        body.rest(self);
        if (mind != null) {
            mind.priorities.mourn(self, robbed);
            mind.legs.stop();
        }
        return true;
    }

    boolean wantsRespawn(float delta) {
        untilRespawn -= delta;
        if (untilRespawn > 0) {
            return false;
        }
        untilRespawn = RESPAWN_RETRY_SECONDS;
        return true;
    }

    void halt() {
        body.release();
    }

    @Override
    public Autopilot clone() {
        return new Autopilot(shared);
    }
}
