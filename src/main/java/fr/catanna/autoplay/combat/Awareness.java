package fr.catanna.autoplay.combat;

import fr.catanna.autoplay.world.Self;
import java.util.List;
import org.joml.Vector3dc;

public interface Awareness {
    List<Foe> watch(float delta, Self self);

    boolean near(Vector3dc place, double range);

    default List<Vector3dc> perils() {
        return List.of();
    }

    Vector3dc locate(Self self, Foe foe);

    float health(Self self);

    float vigor(Self self);

    default float foreseen(Self self, double seconds) {
        return health(self);
    }

    default double prospect(Self self, double seconds) {
        return vigor(self) * foreseen(self, seconds) / Math.max(1, health(self));
    }

    default double pace(Self self) {
        return 1;
    }

    void forget();

    void mourn(Vector3dc place);

    default void shun(Foe foe) {}

    default void forgive(Vector3dc place) {}
}
