package fr.catanna.autoplay.combat;

import java.util.List;

record Flourish(String opening, List<Beat> beats, float seconds, Flourish landing) {
    record Leap(float force, double lift, double forward, boolean resets, float breath) {}

    record Beat(float at, String pose, String blow, Sweep sweep, Leap leap) {}

    Flourish(String opening, List<Beat> beats, double seconds) {
        this(opening, beats, (float) seconds, null);
    }

    static Flourish swing(String pose, String blow, Sweep sweep, double windup, double seconds) {
        return new Flourish(pose, List.of(hit(windup, null, blow, sweep)), seconds);
    }

    static Beat hit(double at, String pose, String blow, Sweep sweep) {
        return new Beat((float) at, pose, blow, sweep, null);
    }

    static Beat pose(double at, String pose) {
        return new Beat((float) at, pose, null, null, null);
    }

    static Beat leap(double at, String pose, Leap leap) {
        return new Beat((float) at, pose, null, null, leap);
    }
}
