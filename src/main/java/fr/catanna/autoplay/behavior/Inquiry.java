package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.motion.Itinerary;
import fr.catanna.autoplay.world.Survey;
import java.util.List;
import java.util.concurrent.CompletableFuture;

final class Inquiry {
    private static final int BATCH = 4096;

    private final long startedAt = System.nanoTime();
    private final CompletableFuture<List<Itinerary.Waypoint>> route;

    private Inquiry(CompletableFuture<List<Itinerary.Waypoint>> route) {
        this.route = route;
    }

    static Inquiry about(Survey survey, Quest quest, int ready, double x, double z) {
        return new Inquiry(CompletableFuture.supplyAsync(() -> {
            List<Itinerary.Waypoint> near = solve(new Itinerary(survey, quest.wanted(), ready, ready, x, z));
            return near.isEmpty() ? solve(new Itinerary(survey, quest.wanted(), ready, Integer.MAX_VALUE, x, z)) : near;
        }));
    }

    static Inquiry about(Survey survey, Itinerary.Waypoint place, double x, double z) {
        return new Inquiry(CompletableFuture.supplyAsync(() -> solve(new Itinerary(survey, place, x, z))));
    }

    boolean answered() {
        return route.isDone();
    }

    List<Itinerary.Waypoint> route() {
        return route.exceptionally(failure -> List.of()).join();
    }

    long millis() {
        return (System.nanoTime() - startedAt) / 1_000_000;
    }

    private static List<Itinerary.Waypoint> solve(Itinerary search) {
        boolean finished = false;
        while (!finished) {
            finished = search.search(BATCH);
        }
        return search.route();
    }
}
