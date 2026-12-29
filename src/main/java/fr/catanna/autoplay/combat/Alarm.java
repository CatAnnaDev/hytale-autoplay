package fr.catanna.autoplay.combat;

import org.joml.Vector3dc;

record Alarm(Foe foe, Bite bite, Vector3dc place, double distance, float seen) {
    private static final double HASTE = 0.5;
    private static final double FLASH = 1e6;
    private static final double PAST = 1000;

    static Alarm incoming(Foe foe, Dart dart, Vector3dc own) {
        double left = dart.arrival(own);
        Shot shot = new Shot(foe.bite().shot() == null ? 0 : foe.bite().shot().blow(), 1, 1 + left, FLASH, 0);
        return new Alarm(foe, Bite.of(shot), dart.place(), dart.place().distance(own), 1);
    }

    boolean imminent() {
        return seen > 0 && !Reflex.spent(seen, bite, distance) && Reflex.threatens(bite, distance);
    }

    double left() {
        return Reflex.left(seen, bite, distance);
    }

    boolean worth(double health, double most, double breath, boolean crowded) {
        return Thrift.answers(bite.danger(distance), health, most, breath, crowded, bite.flies(distance));
    }

    boolean graver(Alarm other) {
        return other == null || urgency() > other.urgency();
    }

    boolean weaves(double pace) {
        return Weave.clears(bite, distance, pace);
    }

    boolean due() {
        return Weave.due(seen, bite, distance);
    }

    private double urgency() {
        double left = left();
        return bite.danger(distance) / (left < -Reflex.LATE ? PAST : HASTE + Math.max(0, left));
    }
}
