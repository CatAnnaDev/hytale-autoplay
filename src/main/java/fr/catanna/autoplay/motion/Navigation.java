package fr.catanna.autoplay.motion;

import fr.catanna.autoplay.world.Self;
import fr.catanna.autoplay.world.Terrain;
import java.util.List;
import java.util.function.Predicate;
import org.joml.Vector3dc;

public interface Navigation {
    enum Progress { MOVING, ARRIVED, STUCK, SHUT }

    Terrain terrain();

    void hire(Crew crew);

    boolean reach(Vector3dc position, Predicate<PathFinder.Step> goal);

    boolean stand(Vector3dc position, Predicate<PathFinder.Step> goal);

    void roam(Vector3dc position);

    boolean head(Vector3dc position, int x, int y, int z);

    boolean head(Vector3dc position, int x, int z);

    String status();

    void follow(List<PathFinder.Step> steps);

    void avoidHeading();

    Progress go(float delta, Self self);

    void nudge(float delta, Self self, double dx, double dz);

    void sidle(float delta, Self self, double dx, double dz);

    default void strafe(float delta, Self self, double dx, double dz, double pace) {
        sidle(delta, self, dx, dz);
    }

    void hop(Self self);

    default void surge(float delta, Self self, double dx, double dy, double dz, double pace) {}

    void face(Self self, double x, double y, double z);

    void rest(Self self);

    boolean arrived();

    void stop();
}
