package fr.catanna.autoplay.combat;

import fr.catanna.autoplay.items.Launcher;

final class Magazine {
    enum Act { WAIT, LOAD, FIRE }

    private float clock;
    private int loaded;
    private boolean firing;

    Act tick(float delta, int wanted, double window) {
        clock += delta;
        if (firing) {
            return clock >= Launcher.INTERVAL ? Act.FIRE : Act.WAIT;
        }
        int full = Math.min(Launcher.MAGAZINE, wanted);
        boolean pressed = loaded > 0 && window <= (loaded + 1) * Launcher.INTERVAL;
        if (loaded >= full || pressed) {
            firing = loaded > 0;
            clock = (float) Launcher.INTERVAL;
            return Act.WAIT;
        }
        if (clock < Launcher.PREPARE + (loaded + 1) * Launcher.LOAD) {
            return Act.WAIT;
        }
        loaded++;
        return Act.LOAD;
    }

    void fired() {
        clock = 0;
        loaded--;
        if (loaded <= 0) {
            empty();
        }
    }

    void pause() {
        firing = loaded > 0;
        clock = firing ? (float) Launcher.INTERVAL : 0;
    }

    void empty() {
        clock = 0;
        loaded = 0;
        firing = false;
    }

    boolean busy() {
        return loaded > 0 || clock > 0;
    }
}
