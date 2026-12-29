package fr.catanna.autoplay.behavior;

import com.hypixel.hytale.server.core.modules.entitystats.EntityStatMap;
import com.hypixel.hytale.server.core.modules.entitystats.EntityStatValue;
import com.hypixel.hytale.server.core.modules.entitystats.asset.DefaultEntityStatTypes;
import fr.catanna.autoplay.items.Ailments;
import fr.catanna.autoplay.motion.Outlet;
import fr.catanna.autoplay.motion.PathFinder;
import fr.catanna.autoplay.world.Self;
import fr.catanna.autoplay.world.Terrain;

final class Rescue implements Behavior {
    private static final double SHORT_OF_AIR = 60;
    private static final double FILLED = 95;
    private static final double SLOWED = 0.5;
    private static final double TOLERANCE = 0.1;
    private static final float ROUTE_SECONDS = 0.15f;
    private static final float RETREAT_SECONDS = 6;
    private static final int GAP = 4;

    private final Kit kit;
    private PathFinder.Step heading;
    private float untilRoute;
    private float retreat;
    private boolean active;

    Rescue(Kit kit) {
        this.kit = kit;
    }

    @Override
    public boolean act(float delta, Self self) {
        Terrain terrain = kit.legs().terrain();
        PathFinder.Step here = new PathFinder.Step((int) Math.floor(self.position().x()),
            (int) Math.floor(self.position().y() + TOLERANCE), (int) Math.floor(self.position().z()));
        Terrain.Cell head = terrain.at(here.x(), here.y() + 1, here.z());
        boolean scorched = Outlet.scorched(
            terrain, self.position().x(), self.position().y() + TOLERANCE, self.position().z());
        boolean ablaze = scorched && Ailments.of(self).blaze() > 0;
        retreat = ablaze ? RETREAT_SECONDS : retreat - delta;
        boolean burning = scorched || retreat > 0 && !Outlet.clearOf(terrain, here, GAP);
        boolean drowning = !burning && head == Terrain.Cell.WATER && air(self) < (active ? FILLED : SHORT_OF_AIR);
        if (!burning && !drowning) {
            active = false;
            return false;
        }
        if (!active) {
            active = true;
            untilRoute = 0;
            kit.legs().stop();
            kit.voice().say(self, ablaze ? "Sort de la lave" : burning ? "Sort du piege" : "Remonte respirer");
            kit.voice().note("Autoplay rescues itself at %d %d %d, air %.0f, health %.0f".formatted(
                here.x(), here.y(), here.z(), air(self), kit.threats().health(self)));
        }
        untilRoute -= delta;
        if (untilRoute <= 0) {
            untilRoute = ROUTE_SECONDS;
            heading = burning && retreat > 0 ? retreat(terrain, here)
                : burning ? Outlet.next(terrain, here, cell -> Outlet.harmless(terrain, cell))
                : Outlet.next(terrain, here, cell -> Outlet.breathes(terrain, cell));
        }
        if (heading == null) {
            kit.legs().surge(delta, self, 0, 1, 0, 1);
        } else {
            kit.legs().surge(delta, self, heading.x() + 0.5 - self.position().x(),
                heading.y() + TOLERANCE - self.position().y(), heading.z() + 0.5 - self.position().z(),
                scorched ? SLOWED : 1);
        }
        return true;
    }

    @Override
    public boolean essential() {
        return true;
    }

    @Override
    public void interrupt() {
        active = false;
    }

    private static PathFinder.Step retreat(Terrain terrain, PathFinder.Step here) {
        PathFinder.Step away = Outlet.next(terrain, here,
            cell -> Outlet.harmless(terrain, cell) && Outlet.clearOf(terrain, cell, GAP));
        return away != null ? away : Outlet.next(terrain, here, cell -> Outlet.harmless(terrain, cell));
    }

    private static double air(Self self) {
        EntityStatMap stats = self.commands().getComponent(self.ref(), EntityStatMap.getComponentType());
        EntityStatValue oxygen = stats == null ? null : stats.get(DefaultEntityStatTypes.getOxygen());
        return oxygen == null ? FILLED : oxygen.get();
    }
}
