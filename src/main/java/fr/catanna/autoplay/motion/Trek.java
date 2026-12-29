package fr.catanna.autoplay.motion;

import fr.catanna.autoplay.world.Footpaths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.IntPredicate;
import org.joml.Vector3dc;
import org.joml.Vector3i;

public record Trek(List<Vector3i> places, double length) {
    private static final int NONE = -1;
    private static final double JOIN = 12;

    public static Trek between(Footpaths paths, Vector3dc from, Vector3dc to, double limit) {
        paths.hold();
        try {
            int end = paths.nearest(to.x(), to.y(), to.z(), JOIN);
            return end == NONE ? null : search(paths, from, node -> node == end, limit);
        } finally {
            paths.release();
        }
    }

    public static Trek outside(Footpaths paths, Vector3dc from, double limit) {
        paths.hold();
        try {
            return search(paths, from, paths::outdoors, limit);
        } finally {
            paths.release();
        }
    }

    private static Trek search(Footpaths paths, Vector3dc from, IntPredicate wanted, double limit) {
        int start = paths.nearest(from.x(), from.y(), from.z(), JOIN);
        if (start == NONE) {
            return null;
        }
        double[] costs = new double[paths.size()];
        int[] origins = new int[paths.size()];
        boolean[] closed = new boolean[paths.size()];
        Arrays.fill(costs, Double.POSITIVE_INFINITY);
        Arrays.fill(origins, NONE);
        costs[start] = 0;
        Frontier open = new Frontier();
        open.offer(start, 0);
        while (!open.isEmpty()) {
            int node = open.poll();
            if (closed[node]) {
                continue;
            }
            closed[node] = true;
            if (costs[node] > limit) {
                return null;
            }
            if (wanted.test(node)) {
                return trace(paths, origins, node, costs[node]);
            }
            for (int slot = 0; slot < Footpaths.LINKS; slot++) {
                int next = paths.link(node, slot);
                double cost = next == NONE ? Double.POSITIVE_INFINITY : costs[node] + paths.span(node, next);
                if (next != NONE && !closed[next] && cost < costs[next]) {
                    costs[next] = cost;
                    origins[next] = node;
                    open.offer(next, cost);
                }
            }
        }
        return null;
    }

    private static Trek trace(Footpaths paths, int[] origins, int end, double length) {
        List<Vector3i> places = new ArrayList<>();
        for (int node = end; node != NONE; node = origins[node]) {
            places.add(paths.place(node));
        }
        Collections.reverse(places);
        return new Trek(places, length);
    }
}
