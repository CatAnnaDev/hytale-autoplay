package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.motion.Crew;
import fr.catanna.autoplay.motion.Navigation;
import fr.catanna.autoplay.motion.PathFinder;
import fr.catanna.autoplay.world.Self;
import fr.catanna.autoplay.world.Terrain;
import java.util.List;
import java.util.function.Predicate;
import org.joml.Vector3dc;

class FakeNavigation implements Navigation {
    Progress progress = Progress.MOVING;
    boolean arrived = true;
    Predicate<PathFinder.Step> goal;
    int roams;
    int stops;
    int avoided;
    int faced;

    @Override
    public Terrain terrain() {
        return (x, y, z) -> y < 64 ? Terrain.Cell.SOLID : Terrain.Cell.OPEN;
    }

    @Override
    public void hire(Crew crew) {}

    @Override
    public boolean reach(Vector3dc position, Predicate<PathFinder.Step> wanted) {
        goal = wanted;
        return true;
    }

    @Override
    public boolean stand(Vector3dc position, Predicate<PathFinder.Step> wanted) {
        return reach(position, wanted);
    }

    @Override
    public void roam(Vector3dc position) {
        roams++;
    }

    @Override
    public void avoidHeading() {
        avoided++;
    }

    @Override
    public Progress go(float delta, Self self) {
        return progress;
    }

    @Override
    public void nudge(float delta, Self self, double dx, double dz) {}

    @Override
    public void sidle(float delta, Self self, double dx, double dz) {}

    @Override
    public void hop(Self self) {}

    @Override
    public void face(Self self, double x, double y, double z) {
        faced++;
    }

    @Override
    public void rest(Self self) {}

    @Override
    public boolean arrived() {
        return arrived;
    }

    @Override
    public void stop() {
        stops++;
    }

    @Override
    public boolean head(Vector3dc position, int x, int z) {
        return true;
    }

    @Override
    public boolean head(Vector3dc position, int x, int y, int z) {
        return true;
    }

    @Override
    public String status() {
        return "";
    }

    @Override
    public void follow(List<PathFinder.Step> steps) {}
}
