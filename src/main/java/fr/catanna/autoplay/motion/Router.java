package fr.catanna.autoplay.motion;

import fr.catanna.autoplay.world.Geography;
import fr.catanna.autoplay.world.Region;
import fr.catanna.autoplay.world.Self;
import fr.catanna.autoplay.world.WorldTerrain;
import java.util.concurrent.CompletableFuture;
import org.joml.Vector3dc;

final class Router {
    private static final float REFRESH_SECONDS = 1.5f;
    private static final float SEARCH_SHARE = 5;
    private static final int LEAD = 6;
    private static final int LONGEST_LEAD = 24;
    private static final int EXTENDING = 30;
    private static final double BETTER = 0.9;
    private static final double REACHED = 2;
    private static final int AHEAD = 270;
    private static final int DETOUR = 8;
    private static final float PAUSE_SECONDS = 3;

    private record Search(CompletableFuture<Scout.Found> result, Route base, int from, long startedAt) {
        boolean prolongs() {
            return from > 0 && from == base.size();
        }
    }

    private final WorldTerrain terrain;
    private final Scout scout;
    private final Walker walker;
    private final Mishap mishaps;
    private final Traps traps = new Traps();
    private final Tether tether = new Tether();
    private final Odometer odometer = new Odometer();
    private Search search;
    private PathFinder.Step destination;
    private boolean onFoot;
    private boolean stale;
    private boolean finished;
    private int lead = LEAD;
    private float sinceSearch;
    private float pause;
    private long searchMillis;
    private int reroutes;
    private String trouble = "";

    Router(WorldTerrain terrain, Walker walker, Geography map, Mishap mishaps) {
        this.terrain = terrain;
        scout = new Scout(terrain, map);
        this.walker = walker;
        this.mishaps = mishaps;
    }

    void head(PathFinder.Step goal, boolean walking) {
        if (destination == null) {
            walker.stop();
        }
        boolean prolonged = destination != null && !goal.equals(destination) && !stale && walking == onFoot
            && walker.leadsTo(goal);
        if (!goal.equals(destination)) {
            odometer.reset();
            traps.clear();
            reroutes = 0;
            trouble = "";
            scout.forget();
        }
        destination = goal;
        onFoot = walking;
        stale = !prolonged;
        finished = false;
        pause = 0;
        odometer.retry();
        search = null;
    }

    void cancel() {
        if (destination != null && !onFoot) {
            tether.keep(walker.route(), walker.index());
        }
        destination = null;
        search = null;
    }

    boolean leads() {
        return destination != null;
    }

    boolean done() {
        Route route = walker.route();
        return walker.arrived() && !stale && (finished || route.complete() && route.size() > 0);
    }

    boolean reached(Vector3dc position) {
        double height = destination.y() == PathFinder.ANY_HEIGHT ? 0 : destination.y() - position.y();
        return Math.hypot(Math.hypot(destination.x() + 0.5 - position.x(), destination.z() + 0.5 - position.z()),
            height) <= REACHED + 1;
    }

    boolean searching() {
        return search != null && walker.arrived();
    }

    long searchMillis() {
        return searchMillis;
    }

    String troubles() {
        return reroutes + trouble;
    }

    void trap(PathFinder.Step step, String reason) {
        tether.keep(walker.route(), Math.min(walker.index() + DETOUR, walker.route().size()));
        traps.set(step);
        finished = traps.hopeless();
        scout.scar(step);
        detour(reason);
    }

    private void detour(String reason) {
        mishaps.record(reason);
        trouble = " " + reason;
        reroutes++;
        search = null;
        walker.stop();
    }

    private void stray() {
        if (traps.strayedTooOften()) {
            trap(walker.route().steps().get(walker.index()), "DEVIE");
        } else {
            tether.keep(walker.route(), walker.index());
            detour("DEVIE");
        }
    }

    void tend(float delta, Self self, Crew crew) {
        sinceSearch += delta;
        pause -= delta;
        if (search != null && search.result.isDone()) {
            settle();
        }
        if (walker.stuck()) {
            trap(walker.route().steps().get(walker.index()), "COINCE");
        } else if (self.settled() && walker.strayed(self.position())) {
            stray();
        }
        Passage obstacle = walker.survey();
        if (search == null && !finished && due(obstacle)) {
            request(self, crew);
        }
    }

    private boolean due(Passage obstacle) {
        Route route = walker.route();
        int left = route.size() - walker.index();
        if (stale || left == 0 || obstacle.kind() == Passage.Kind.BROKEN) {
            return stale || !route.complete() || left > 0 || route.size() == 0;
        }
        if (!route.complete()) {
            return left < EXTENDING || left < AHEAD && pause <= 0;
        }
        return !walker.gated() && left > lead
            && sinceSearch > Math.max(REFRESH_SECONDS, searchMillis * SEARCH_SHARE / 1000);
    }

    private void request(Self self, Crew crew) {
        long now = System.nanoTime();
        Route route = walker.route();
        int from = splice(route);
        Region region = terrain.around(from > 0 && from == route.size() ? Pilot.point(route.end()) : self.position());
        traps.mark(region);
        Tether.Rejoin rejoin = from < 0 && !onFoot ? tether.take(self.position(), destination) : null;
        PathFinder.Step start = from < 0 ? Buoyancy.standing(terrain, self.position()) : route.before(from);
        Works works = onFoot || crew == null ? Works.NONE : new Site(region, crew.appraise(self));
        sinceSearch = 0;
        search = new Search(scout.seek(region, works, start, destination, onFoot, rejoin), route, from, now);
    }

    private int splice(Route route) {
        if (walker.arrived()) {
            return -1;
        }
        if (!route.complete() && !stale && walker.obstacle().kind() != Passage.Kind.BROKEN) {
            return route.size();
        }
        if (walker.gated()) {
            return -1;
        }
        int limit = walker.gate();
        int from = Math.min(walker.index() + lead, limit);
        return from > walker.index() ? from : -1;
    }

    private void settle() {
        Search done = search;
        search = null;
        searchMillis = (System.nanoTime() - done.startedAt) / 1_000_000;
        Scout.Found answer = done.result.exceptionally(failure -> Scout.Found.NOTHING).join();
        Route found = answer.route();
        if (done.from >= 0 && (walker.route() != done.base || walker.index() > done.from)) {
            lead = Math.min(LONGEST_LEAD, lead * 2);
            return;
        }
        lead = Math.max(LEAD, lead - 1);
        if (done.prolongs() && done.base.size() - walker.index() > EXTENDING
            && !(found.complete() && found.size() > 0)) {
            pause = PAUSE_SECONDS;
            return;
        }
        if (found.origin() == null) {
            finished = true;
            return;
        }
        Pilot.Leg leg = answer.leg();
        finished |= odometer.exhausted(leg, found.origin());
        if (!found.complete()) {
            if (odometer.hopeless(found)) {
                finished = true;
                scout.scar(found.end());
            }
        } else if (leg.staged() && found.size() > 0) {
            odometer.progress(found);
        } else if (done.from < 0 && found.size() == 0) {
            finished = !leg.staged() || odometer.missed();
        }
        if (leg.staged()) {
            found = found.partial();
        }
        if (done.from < 0) {
            walker.follow(found);
        } else if (preferable(done, found)) {
            walker.splice(done.from, found);
        }
        stale = false;
    }

    private boolean preferable(Search done, Route found) {
        Route route = done.base;
        Pilot.Leg leg = odometer.leg();
        if (stale || walker.obstacle().kind() == Passage.Kind.BROKEN) {
            return true;
        }
        if (!route.complete()) {
            return found.size() > 0 && (found.complete() || leg.gap(found.end()) < leg.gap(route.end()) - 1);
        }
        return found.complete() && found.remaining(0) < BETTER * route.remaining(done.from);
    }
}
