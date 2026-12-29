package fr.catanna.autoplay.motion;

import com.hypixel.hytale.server.core.universe.world.accessor.SectionReader;
import fr.catanna.autoplay.world.Doors;
import fr.catanna.autoplay.world.Self;
import fr.catanna.autoplay.world.Terrain;
import fr.catanna.autoplay.world.WorldTerrain;

record Usher(WorldTerrain terrain, SectionReader blocks, Body body) {
    private static final int DOOR_STEPS = 2;

    boolean opens(Self self, Walker walker) {
        for (PathFinder.Step step : walker.ahead(DOOR_STEPS)) {
            for (int height = 0; height < 2; height++) {
                int y = step.y() + height;
                if (terrain.at(step.x(), y, step.z()) != Terrain.Cell.DOOR) {
                    continue;
                }
                if (Doors.open(self, blocks, step.x(), y, step.z())) {
                    body.swing(self, null);
                    return true;
                }
                terrain.seal(step.x(), y, step.z());
                return false;
            }
        }
        return true;
    }
}
