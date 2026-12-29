package fr.catanna.autoplay.motion;

import fr.catanna.autoplay.world.Terrain;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

final class Race {
    private record Lane(PathFinder finder, Route route) {
        boolean decisive() {
            return route.complete() || finder.exhausted();
        }
    }

    private static final long HEAD_START_MILLIS = 15;

    private final Terrain terrain;
    private final Works works;
    private final PathFinder.Step start;
    private final PathFinder.Step goal;
    private volatile boolean decided;

    private Race(Terrain terrain, Works works, PathFinder.Step start, PathFinder.Step goal) {
        this.terrain = terrain;
        this.works = works;
        this.start = start;
        this.goal = goal;
    }

    static Route run(Terrain terrain, Works works, PathFinder.Step start, PathFinder.Step goal, int haste) {
        return new Race(terrain, works, start, goal).run(haste);
    }

    private Route run(int haste) {
        List<CompletableFuture<Lane>> lanes = new ArrayList<>();
        lanes.add(enter(haste));
        if (!early(lanes.getFirst())) {
            for (int attempt = haste + 1; attempt < PathFinder.attempts(); attempt++) {
                lanes.add(enter(attempt));
            }
        }
        try {
            Route best = null;
            for (int lane = 0; lane < PathFinder.attempts() - haste; lane++) {
                Lane done = (lane < lanes.size() ? lanes.get(lane) : enter(haste + lane)).join();
                best = done.finder.nearer(best, done.route);
                if (done.decisive()) {
                    break;
                }
            }
            return best;
        } finally {
            decided = true;
        }
    }

    private CompletableFuture<Lane> enter(int attempt) {
        return CompletableFuture.supplyAsync(() -> {
            PathFinder finder = new PathFinder(terrain, works);
            return new Lane(finder, finder.attempt(start, goal, attempt, () -> decided));
        });
    }

    private static boolean early(CompletableFuture<Lane> lane) {
        try {
            lane.get(HEAD_START_MILLIS, TimeUnit.MILLISECONDS);
            return true;
        } catch (TimeoutException slow) {
            return false;
        } catch (InterruptedException stopped) {
            Thread.currentThread().interrupt();
            return false;
        } catch (ExecutionException failure) {
            return true;
        }
    }
}
