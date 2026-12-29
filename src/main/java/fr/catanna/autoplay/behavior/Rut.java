package fr.catanna.autoplay.behavior;

import java.util.ArrayDeque;
import java.util.Deque;
import org.joml.Vector3d;
import org.joml.Vector3dc;

final class Rut {
    private record Turn(int from, int to, double at, Vector3dc place) {}

    static final int REPEATS = 3;
    private static final double WINDOW_SECONDS = 45;
    private static final double RADIUS = 24;

    private final Deque<Turn> turns = new ArrayDeque<>();
    private double clock;
    private int owned;

    void pass(float delta, int belongings) {
        clock += delta;
        if (belongings != owned) {
            owned = belongings;
            turns.clear();
        }
    }

    boolean turn(int from, int to, Vector3dc place) {
        turns.removeIf(turn -> clock - turn.at > WINDOW_SECONDS || turn.place.distance(place) > RADIUS);
        turns.add(new Turn(from, to, clock, new Vector3d(place)));
        int there = 0;
        int back = 0;
        for (Turn turn : turns) {
            there += turn.from == from && turn.to == to ? 1 : 0;
            back += turn.from == to && turn.to == from ? 1 : 0;
        }
        boolean looping = there >= REPEATS && back >= REPEATS - 1;
        if (looping) {
            turns.clear();
        }
        return looping;
    }
}
