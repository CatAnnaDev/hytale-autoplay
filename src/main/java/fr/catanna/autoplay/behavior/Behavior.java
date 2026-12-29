package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.world.Self;

public interface Behavior {
    boolean act(float delta, Self self);

    default void interrupt() {}

    default void mourn() {}

    default boolean brief() {
        return false;
    }

    default boolean patient() {
        return false;
    }

    default boolean relays() {
        return false;
    }

    default int progress() {
        return 0;
    }

    default boolean resolve(Self self) {
        return false;
    }

    default void abandon(Self self) {
        interrupt();
    }

    default boolean essential() {
        return false;
    }

    default String title() {
        return getClass().getSimpleName();
    }
}
