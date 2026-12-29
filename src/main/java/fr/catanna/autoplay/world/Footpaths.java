package fr.catanna.autoplay.world;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.BooleanSupplier;
import org.joml.Vector3dc;
import org.joml.Vector3i;

public final class Footpaths {
    static final int CAPACITY = 32_768;
    public static final int LINKS = 6;
    private static final int NONE = -1;
    private static final int CELL_BITS = 3;
    private static final double SPACING = 6;
    private static final double MERGE = 3.5;
    private static final double TORN = 14;
    private static final double SHEER = 4;
    private static final int KEPT = CAPACITY * 7 / 8;

    private final ReentrantLock lock = new ReentrantLock();
    private final Long2ObjectOpenHashMap<IntArrayList> cells = new Long2ObjectOpenHashMap<>();
    private int[] places = new int[3 * 256];
    private int[] links = new int[LINKS * 256];
    private int[] seen = new int[256];
    private boolean[] open = new boolean[256];
    private int count;
    private int clock;
    private int last = NONE;
    private volatile boolean changed;

    public void tread(Vector3dc position, BooleanSupplier outdoors) {
        if (last != NONE && away(last, position.x(), position.y(), position.z()) < SPACING || !lock.tryLock()) {
            return;
        }
        try {
            mark(position, outdoors);
        } finally {
            lock.unlock();
        }
    }

    private void mark(Vector3dc position, BooleanSupplier outdoors) {
        int here = nearest(position.x(), position.y(), position.z(), MERGE);
        if (here == NONE) {
            if (count == CAPACITY) {
                prune();
            }
            here = add((int) Math.floor(position.x()), (int) Math.floor(position.y() + 0.2),
                (int) Math.floor(position.z()), outdoors.getAsBoolean());
            changed = true;
        }
        seen[here] = ++clock;
        if (last != NONE && last != here && away(last, position.x(), position.y(), position.z()) <= TORN) {
            join(last, here);
            join(here, last);
        }
        last = here;
    }

    public int nearest(double x, double y, double z, double range) {
        int reach = (int) Math.ceil(range / (1 << CELL_BITS));
        int cellX = (int) Math.floor(x) >> CELL_BITS;
        int cellY = (int) Math.floor(y) >> CELL_BITS;
        int cellZ = (int) Math.floor(z) >> CELL_BITS;
        int best = NONE;
        double closest = range;
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dy = -reach; dy <= reach; dy++) {
                for (int dz = -reach; dz <= reach; dz++) {
                    IntArrayList near = cells.get(cell(cellX + dx, cellY + dy, cellZ + dz));
                    for (int index = 0; near != null && index < near.size(); index++) {
                        double distance = away(near.getInt(index), x, y, z);
                        if (distance <= closest) {
                            closest = distance;
                            best = near.getInt(index);
                        }
                    }
                }
            }
        }
        return best;
    }

    public void hold() {
        lock.lock();
    }

    public void release() {
        lock.unlock();
    }

    public int size() {
        return count;
    }

    public Vector3i place(int node) {
        return new Vector3i(places[3 * node], places[3 * node + 1], places[3 * node + 2]);
    }

    public boolean outdoors(int node) {
        return open[node];
    }

    public int link(int node, int slot) {
        return links[LINKS * node + slot];
    }

    public double span(int from, int to) {
        return Math.sqrt(square(places[3 * from] - places[3 * to]) + square(places[3 * from + 1] - places[3 * to + 1])
            + square(places[3 * from + 2] - places[3 * to + 2]));
    }

    private void join(int from, int to) {
        double drop = places[3 * to + 1] - places[3 * from + 1];
        double across = Math.hypot(places[3 * from] - places[3 * to], places[3 * from + 2] - places[3 * to + 2]);
        if (drop > SHEER && drop > across) {
            return;
        }
        int spare = NONE;
        int longest = NONE;
        for (int slot = LINKS * from; slot < LINKS * (from + 1); slot++) {
            if (links[slot] == to) {
                return;
            }
            if (links[slot] == NONE) {
                spare = spare == NONE ? slot : spare;
            } else if (longest == NONE || span(from, links[slot]) > span(from, links[longest])) {
                longest = slot;
            }
        }
        links[spare == NONE ? longest : spare] = to;
        changed = true;
    }

    private int add(int x, int y, int z, boolean outdoors) {
        if (count == seen.length) {
            places = Arrays.copyOf(places, places.length * 2);
            links = Arrays.copyOf(links, links.length * 2);
            seen = Arrays.copyOf(seen, seen.length * 2);
            open = Arrays.copyOf(open, open.length * 2);
        }
        int node = count++;
        places[3 * node] = x;
        places[3 * node + 1] = y;
        places[3 * node + 2] = z;
        open[node] = outdoors;
        Arrays.fill(links, LINKS * node, LINKS * (node + 1), NONE);
        cells.computeIfAbsent(cell(x >> CELL_BITS, y >> CELL_BITS, z >> CELL_BITS), key -> new IntArrayList(2)).add(node);
        return node;
    }

    private void prune() {
        int[] ages = Arrays.copyOf(seen, count);
        Arrays.sort(ages);
        int oldest = ages[count - KEPT];
        int[] moved = new int[count];
        int[] oldPlaces = places.clone();
        int[] oldLinks = links.clone();
        int[] oldSeen = seen.clone();
        boolean[] oldOpen = open.clone();
        int total = count;
        cells.clear();
        count = 0;
        for (int node = 0; node < total; node++) {
            moved[node] = NONE;
            if (oldSeen[node] >= oldest) {
                moved[node] = add(oldPlaces[3 * node], oldPlaces[3 * node + 1], oldPlaces[3 * node + 2], oldOpen[node]);
                seen[moved[node]] = oldSeen[node];
            }
        }
        for (int slot = 0; slot < LINKS * total; slot++) {
            if (moved[slot / LINKS] != NONE && oldLinks[slot] != NONE) {
                links[LINKS * moved[slot / LINKS] + slot % LINKS] = moved[oldLinks[slot]];
            }
        }
        last = last == NONE ? NONE : moved[last];
    }

    boolean settle() {
        boolean before = changed;
        changed = false;
        return before;
    }

    void write(DataOutputStream out) throws IOException {
        lock.lock();
        try {
            out.writeInt(count);
            for (int node = 0; node < count; node++) {
                out.writeInt(places[3 * node]);
                out.writeShort(places[3 * node + 1]);
                out.writeInt(places[3 * node + 2]);
                out.writeInt(seen[node]);
                out.writeBoolean(open[node]);
                for (int slot = 0; slot < LINKS; slot++) {
                    out.writeShort(link(node, slot));
                }
            }
        } finally {
            lock.unlock();
        }
    }

    void read(DataInputStream in) throws IOException {
        int total = in.readInt();
        for (int index = 0; index < total; index++) {
            int x = in.readInt();
            int y = in.readShort();
            int z = in.readInt();
            int age = in.readInt();
            int node = add(x, y, z, in.readBoolean());
            seen[node] = age;
            clock = Math.max(clock, age);
            for (int slot = 0; slot < LINKS; slot++) {
                links[LINKS * node + slot] = in.readShort();
            }
        }
    }

    private double away(int node, double x, double y, double z) {
        return Math.sqrt(square(places[3 * node] + 0.5 - x) + square(places[3 * node + 1] - y)
            + square(places[3 * node + 2] + 0.5 - z));
    }

    private static double square(double value) {
        return value * value;
    }

    private static long cell(int x, int y, int z) {
        return (x & 0x1FFFFFL) << 42 | (z & 0x1FFFFFL) << 21 | y & 0x1FFFFFL;
    }
}
