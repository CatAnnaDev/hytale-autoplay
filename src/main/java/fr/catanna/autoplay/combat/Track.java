package fr.catanna.autoplay.combat;

import org.joml.Vector3d;
import org.joml.Vector3dc;

final class Track {
    private static final int SAMPLES = 32;
    private static final double RECENT = 0.08;
    private static final double HABIT = 0.25;
    private static final double STRAY = 0.15;

    private final double[] times = new double[SAMPLES];
    private final double[] xs = new double[SAMPLES];
    private final double[] zs = new double[SAMPLES];
    private double clock;
    private int count;

    void clear() {
        count = 0;
        clock = 0;
    }

    void add(double delta, Vector3dc place) {
        clock += delta;
        int slot = count++ % SAMPLES;
        times[slot] = clock;
        xs[slot] = place.x();
        zs[slot] = place.z();
    }

    Vector3d velocity() {
        return between(before(clock - RECENT), count - 1);
    }

    boolean steady() {
        Vector3d velocity = velocity();
        int past = slot(before(clock - HABIT));
        int now = slot(count - 1);
        double seconds = times[now] - times[past];
        return Math.hypot(xs[now] - velocity.x * seconds - xs[past], zs[now] - velocity.z * seconds - zs[past]) <= STRAY;
    }

    private Vector3d between(int from, int to) {
        double seconds = count < 2 ? 0 : times[slot(to)] - times[slot(from)];
        return seconds <= 0 ? new Vector3d()
            : new Vector3d((xs[slot(to)] - xs[slot(from)]) / seconds, 0, (zs[slot(to)] - zs[slot(from)]) / seconds);
    }

    private int before(double time) {
        int index = count - 1;
        int oldest = Math.max(0, count - SAMPLES);
        while (index > oldest && times[slot(index)] > time) {
            index--;
        }
        return Math.max(oldest, index);
    }

    private static int slot(int index) {
        return Math.max(0, index) % SAMPLES;
    }
}
