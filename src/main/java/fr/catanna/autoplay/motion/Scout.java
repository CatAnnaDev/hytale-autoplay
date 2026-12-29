package fr.catanna.autoplay.motion;

import fr.catanna.autoplay.world.Cover;
import fr.catanna.autoplay.world.Geography;
import fr.catanna.autoplay.world.Surveyor;
import fr.catanna.autoplay.world.Terrain;
import java.util.concurrent.CompletableFuture;

final class Scout {
    record Found(Route route, Pilot.Leg leg) {
        static final Found NOTHING = new Found(Route.EMPTY, null);
    }

    private static final int SURVEYED_CHUNKS = 4;
    private static final int SURVEY_BUDGET = 6;

    private final Terrain terrain;
    private final Geography map;
    private final Pilot pilot;
    private final Surveyor surveyor;

    Scout(Terrain terrain, Geography map) {
        this.terrain = terrain;
        this.map = map;
        pilot = new Pilot(map);
        surveyor = new Surveyor(map.chart());
    }

    void forget() {
        pilot.forget();
    }

    CompletableFuture<Found> seek(Terrain region, Works works, PathFinder.Step start, PathFinder.Step target,
                                  boolean onFoot, Tether.Rejoin rejoin) {
        CompletableFuture<Found> search =
            CompletableFuture.supplyAsync(() -> {
                Found joined = rejoin == null ? null : rejoin(region, works, start, target, rejoin);
                return joined == null ? find(region, works, start, target, onFoot) : joined;
            });
        search.thenRunAsync(() -> surveyor.survey(region, start.x(), start.z(), SURVEYED_CHUNKS, SURVEY_BUDGET));
        return search;
    }

    private static Found rejoin(Terrain region, Works works, PathFinder.Step start, PathFinder.Step target,
                                Tether.Rejoin rejoin) {
        Route link = new PathFinder(region, works).route(start, rejoin.goal(), 0);
        if (!link.complete()) {
            return null;
        }
        Route whole = link.splice(link.size(), rejoin.tail()).partial();
        return new Found(whole, Pilot.staged(whole.end(), target, whole));
    }

    private Found find(Terrain region, Works works, PathFinder.Step start, PathFinder.Step target, boolean onFoot) {
        Pilot.Leg leg = pilot.plan(region, start, target, onFoot);
        return new Found(leg.ready() != null ? leg.ready()
            : Race.run(region, works, start, leg.goal(), leg.haste()), leg);
    }

    void scar(PathFinder.Step step) {
        if (step != null && !Cover.buried(terrain, step.x(), step.y(), step.z())) {
            map.chart().scar(step.x(), step.z());
        }
    }
}
