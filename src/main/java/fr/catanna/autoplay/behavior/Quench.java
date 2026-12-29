package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.items.Ailments;
import fr.catanna.autoplay.motion.Outlet;
import fr.catanna.autoplay.motion.PathFinder;
import fr.catanna.autoplay.world.Self;
import fr.catanna.autoplay.world.Terrain;

final class Quench implements Behavior {
    private static final double SPEED = 5;
    private static final double WORTHWHILE = 10;
    private static final int SAFE_DROP = 3;
    private static final double TOLERANCE = 0.1;
    private static final float ROUTE_SECONDS = 0.15f;
    private static final float GIVE_UP_SECONDS = 1;

    private final Kit kit;
    private PathFinder.Step heading;
    private float untilRoute;
    private boolean active;

    Quench(Kit kit) {
        this.kit = kit;
    }

    static PathFinder.Step nearest(Terrain terrain, PathFinder.Step here, Ailments ailments) {
        Terrain walkable = (x, y, z) -> {
            Terrain.Cell cell = terrain.at(x, y, z);
            return cell == Terrain.Cell.DANGER ? Terrain.Cell.SOLID : cell;
        };
        return Outlet.next(walkable, here, cell -> terrain.at(cell.x(), cell.y(), cell.z()) == Terrain.Cell.WATER
            && here.y() - cell.y() <= SAFE_DROP
            && ailments.spared(Math.hypot(cell.x() - here.x(), cell.z() - here.z()), SPEED) >= WORTHWHILE);
    }

    @Override
    public boolean act(float delta, Self self) {
        untilRoute -= delta;
        if (!active && untilRoute > 0) {
            return false;
        }
        Ailments ailments = Ailments.of(self);
        if (ailments.blaze() <= 0) {
            active = false;
            return false;
        }
        if (untilRoute <= 0) {
            PathFinder.Step here = new PathFinder.Step((int) Math.floor(self.position().x()),
                (int) Math.floor(self.position().y() + TOLERANCE), (int) Math.floor(self.position().z()));
            PathFinder.Step found = ailments.spared(0, SPEED) >= WORTHWHILE
                ? nearest(kit.legs().terrain(), here, ailments) : null;
            heading = found == null && active ? heading : found;
            untilRoute = heading == null ? GIVE_UP_SECONDS : ROUTE_SECONDS;
        }
        if (heading == null) {
            return false;
        }
        if (!active) {
            active = true;
            kit.legs().stop();
            kit.voice().say(self, "S'eteint dans l'eau");
            kit.voice().note("Autoplay burns %.0f per second for %.1f s, runs to water, health %.0f".formatted(
                ailments.blaze(), ailments.burning(), kit.threats().health(self)));
        }
        kit.legs().surge(delta, self, heading.x() + 0.5 - self.position().x(),
            heading.y() + TOLERANCE - self.position().y(), heading.z() + 0.5 - self.position().z(), 1);
        return true;
    }

    @Override
    public boolean essential() {
        return true;
    }

    @Override
    public void interrupt() {
        active = false;
        heading = null;
        untilRoute = 0;
    }
}
