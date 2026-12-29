package fr.catanna.autoplay.motion;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

final class Nodes {
    static final int NOBODY = -1;
    private static final int ROOM = 1024;

    private final Long2IntOpenHashMap indices = new Long2IntOpenHashMap();
    private int[] places = new int[3 * ROOM];
    double[] costs = new double[ROOM];
    double[] burdens = new double[ROOM];
    int[] parents = new int[ROOM];
    boolean[] closed = new boolean[ROOM];
    boolean[] built = new boolean[ROOM];
    int[] bricks = new int[ROOM];
    private int count;

    Nodes() {
        indices.defaultReturnValue(NOBODY);
    }

    void clear() {
        indices.clear();
        count = 0;
    }

    int find(int x, int y, int z) {
        return indices.get(key(x, y, z));
    }

    int add(int x, int y, int z, double burden) {
        if (count == costs.length) {
            widen(2 * count);
        }
        places[3 * count] = x;
        places[3 * count + 1] = y;
        places[3 * count + 2] = z;
        costs[count] = Double.POSITIVE_INFINITY;
        burdens[count] = burden;
        parents[count] = NOBODY;
        closed[count] = false;
        built[count] = false;
        bricks[count] = 0;
        indices.put(key(x, y, z), count);
        return count++;
    }

    int x(int node) {
        return places[3 * node];
    }

    int y(int node) {
        return places[3 * node + 1];
    }

    int z(int node) {
        return places[3 * node + 2];
    }

    PathFinder.Step step(int node) {
        return new PathFinder.Step(x(node), y(node), z(node));
    }

    List<PathFinder.Step> trace(int end) {
        List<PathFinder.Step> path = new ArrayList<>();
        for (int node = end; parents[node] != NOBODY; node = parents[node]) {
            path.add(step(node));
        }
        Collections.reverse(path);
        return path;
    }

    private void widen(int room) {
        places = Arrays.copyOf(places, 3 * room);
        costs = Arrays.copyOf(costs, room);
        burdens = Arrays.copyOf(burdens, room);
        parents = Arrays.copyOf(parents, room);
        closed = Arrays.copyOf(closed, room);
        built = Arrays.copyOf(built, room);
        bricks = Arrays.copyOf(bricks, room);
    }

    private static long key(int x, int y, int z) {
        return (x & 0x3FFFFFFL) << 38 | (z & 0x3FFFFFFL) << 12 | y & 0xFFFL;
    }
}
