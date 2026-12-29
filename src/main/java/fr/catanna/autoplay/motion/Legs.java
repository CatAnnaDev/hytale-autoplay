package fr.catanna.autoplay.motion;

import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.accessor.SectionReader;
import fr.catanna.autoplay.world.Geography;
import fr.catanna.autoplay.world.Self;
import fr.catanna.autoplay.world.Stopwatch;
import fr.catanna.autoplay.world.Sketch;
import fr.catanna.autoplay.world.Terrain;
import fr.catanna.autoplay.world.WorldTerrain;
import java.util.List;
import java.util.function.Predicate;
import org.joml.Vector3dc;

public final class Legs implements Navigation {
    private static final int MAX_RETRIES = 3;
    private static final double NUDGE_PACE = 0.4;
    private static final double NUDGE_EASE = 1.5;

    private final Body body;
    private final WorldTerrain terrain;
    private final Walker walker;
    private final Router router;
    private final Mishap mishaps;
    private final Usher usher;
    private final Brink brink;
    private final Sweeper sweeper;
    private final Sketch sketch;
    private final Explorer explorer = new Explorer();
    private Crew crew;
    private Predicate<PathFinder.Step> wanted;
    private int retries;
    private Explorer.Target heading;
    private boolean roaming;

    public Legs(World world, Body body, Sketch sketch, Geography map) {
        this.body = body;
        this.sketch = sketch;
        terrain = new WorldTerrain(world);
        walker = new Walker(terrain);
        mishaps = new Mishap(terrain, walker);
        usher = new Usher(terrain, new SectionReader(world.getChunkStore()), body);
        router = new Router(terrain, walker, map, mishaps);
        brink = new Brink(terrain);
        sweeper = new Sweeper(terrain);
    }

    @Override
    public Terrain terrain() {
        return terrain;
    }

    @Override
    public void hire(Crew workers) {
        crew = workers;
    }

    @Override
    public boolean reach(Vector3dc position, Predicate<PathFinder.Step> goal) {
        router.cancel();
        wanted = goal;
        retries = 0;
        long start = System.nanoTime();
        boolean found = walker.planNearest(position, goal);
        Stopwatch.lap(found ? "reach" : "reach fail", start);
        return found;
    }

    @Override
    public boolean stand(Vector3dc position, Predicate<PathFinder.Step> goal) {
        if (!reach(position, goal)) {
            return false;
        }
        if (walker.arrived()) {
            walker.center(position);
        }
        return true;
    }

    @Override
    public void roam(Vector3dc position) {
        heading = explorer.next((int) Math.floor(position.x()), (int) Math.floor(position.z()));
        roaming = true;
        router.head(new PathFinder.Step(heading.x(), PathFinder.ANY_HEIGHT, heading.z()), true);
    }

    @Override
    public boolean head(Vector3dc position, int x, int z) {
        return head(position, x, PathFinder.ANY_HEIGHT, z);
    }

    @Override
    public String status() {
        return router.searching() ? "CALCUL..." : "%d PAS  %d MS  REROUTE %s".formatted(
            walker.ahead(Integer.MAX_VALUE).size(), router.searchMillis(), router.troubles());
    }

    @Override
    public boolean head(Vector3dc position, int x, int y, int z) {
        roaming = false;
        router.head(new PathFinder.Step(x, y, z), false);
        return true;
    }

    @Override
    public void follow(List<PathFinder.Step> steps) {
        router.cancel();
        wanted = null;
        walker.follow(steps);
    }

    @Override
    public void avoidHeading() {
        if (heading != null) {
            explorer.blocked(heading);
        }
    }

    @Override
    public Progress go(float delta, Self self) {
        mishaps.at(self.position());
        if (sweeper.busy(delta, self, crew)) {
            return Progress.MOVING;
        }
        return router.leads() ? travel(delta, self) : stroll(delta, self);
    }

    private Progress travel(float delta, Self self) {
        router.tend(delta, self, crew);
        if (walker.arrived()) {
            body.rest(self);
            if (!router.done()) {
                return Progress.MOVING;
            }
            boolean reached = router.reached(self.position());
            if (roaming && !reached) {
                avoidHeading();
            }
            return reached ? Progress.ARRIVED : Progress.STUCK;
        }
        if (walker.gated()) {
            labor(delta, self);
            return Progress.MOVING;
        }
        advance(delta, self);
        return Progress.MOVING;
    }

    private void labor(float delta, Self self) {
        Passage task = walker.obstacle();
        if (task.kind() == Passage.Kind.BROKEN || crew == null) {
            body.rest(self);
        } else if (!crew.work(delta, self, task)) {
            router.trap(walker.route().steps().get(walker.index()), task.kind().name());
        }
        trail(self);
    }

    public String mishap() {
        return mishaps.take();
    }

    private Progress stroll(float delta, Self self) {
        boolean lost = walker.stuck() || self.settled() && (walker.broken() || walker.strayed(self.position()));
        if (lost) {
            mishaps.record(walker.stuck() ? "COINCE A PIED" : "DEVIE A PIED");
        }
        if (lost && retry(self.position())) {
            return Progress.MOVING;
        }
        if (walker.stuck()) {
            body.rest(self);
            return Progress.STUCK;
        }
        return advance(delta, self);
    }

    private boolean retry(Vector3dc position) {
        return wanted != null && retries++ < MAX_RETRIES && walker.planNearest(position, wanted);
    }

    private Progress advance(float delta, Self self) {
        Motion motion = walker.step(delta, self.position(), body.speed(self), explorer);
        if (motion == null) {
            body.rest(self);
            return Progress.ARRIVED;
        }
        if (!usher.opens(self, walker)) {
            body.rest(self);
            return Progress.SHUT;
        }
        body.move(delta, self, brink.temper(motion, self.position(), body.momentum(self), self.settled()));
        trail(self);
        return Progress.MOVING;
    }

    private void trail(Self self) {
        sketch.trail(self.world(), Trail.points(self.position(), walker.ahead(Trail.SHOWN_STEPS)),
            walker.ahead(Integer.MAX_VALUE).size() + " PAS");
    }

    @Override
    public void nudge(float delta, Self self, double dx, double dz) {
        body.move(delta, self, new Motion(dx, dz, dx, 0, dz, false, false,
            Math.min(NUDGE_PACE, Math.hypot(dx, dz) * NUDGE_EASE), Motion.NO_LEDGE));
    }

    @Override
    public void sidle(float delta, Self self, double dx, double dz) {
        body.sidle(delta, self, dx, dz, 1);
    }

    @Override
    public void strafe(float delta, Self self, double dx, double dz, double pace) {
        body.sidle(delta, self, dx, dz, pace);
    }

    @Override
    public void surge(float delta, Self self, double dx, double dy, double dz, double pace) {
        body.surge(delta, self, dx, dy, dz, pace);
    }

    @Override
    public void hop(Self self) {
        body.hop(self);
    }

    @Override
    public boolean arrived() {
        return walker.arrived() && (!router.leads() || router.done());
    }

    @Override
    public void stop() {
        router.cancel();
        walker.stop();
    }

    @Override
    public void face(Self self, double x, double y, double z) {
        body.look(self, x, y, z);
    }

    @Override
    public void rest(Self self) {
        body.rest(self);
    }
}
