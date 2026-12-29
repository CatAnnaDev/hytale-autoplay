package fr.catanna.autoplay.motion;

import fr.catanna.autoplay.world.Blueprint;
import fr.catanna.autoplay.world.Self;
import java.util.List;
import org.joml.Vector3dc;

public interface Crew {
    double HOME_TOLL = 80;

    interface Labor {
        double effort(int block);

        default boolean burdens(int block) {
            return false;
        }

        int bricks();

        List<Vector3dc> perils();

        Blueprint.Box home();

        default double toll(int x, int y, int z) {
            return home() != null && home().contains(x, y, z, 0) ? HOME_TOLL : 0;
        }
    }

    Labor appraise(Self self);

    boolean work(float delta, Self self, Passage task);
}
