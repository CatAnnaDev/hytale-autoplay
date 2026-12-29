package fr.catanna.autoplay.combat;

import fr.catanna.autoplay.world.Self;
import fr.catanna.autoplay.world.Terrain;
import java.util.List;
import org.joml.Vector2d;
import org.joml.Vector3dc;

public interface Combat {
    double REACH = 2.5;

    enum Defense { NONE, GUARDING, DODGING }

    double damagePerSecond(Self self);

    double reach(Self self);

    void ready(Self self);

    default void observe(Self self) {}

    Defense defend(float delta, Self self, Terrain terrain, List<Foe> foes);

    void lower(Self self);

    boolean charge(Self self, Foe foe, double distance);

    default boolean shoot(float delta, Self self, Terrain terrain, Foe foe, double distance, boolean cornered) {
        return false;
    }

    default boolean outshoots(Self self, Foe foe, double distance) {
        return false;
    }

    default boolean shoots(Self self) {
        return false;
    }

    default Vector3dc assailant() {
        return null;
    }

    default Vector2d weaving() {
        return null;
    }

    void strike(float delta, Self self, Foe foe, List<Foe> foes);

    boolean committed();

    boolean dashing();

    String tell();

    default void note(String event) {}
}
