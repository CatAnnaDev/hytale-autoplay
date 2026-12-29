package fr.catanna.autoplay.motion;

import fr.catanna.autoplay.world.Self;
import fr.catanna.autoplay.world.WorldTerrain;
import org.joml.Vector3i;

final class Sweeper {
    private final WorldTerrain terrain;
    private Vector3i spared;

    Sweeper(WorldTerrain terrain) {
        this.terrain = terrain;
    }

    boolean busy(float delta, Self self, Crew crew) {
        Vector3i cell = crew == null || !self.settled() ? null : terrain.litter(self.position());
        if (cell == null || cell.equals(spared)) {
            return false;
        }
        if (crew.work(delta, self, new Passage(Passage.Kind.DIG, cell))) {
            return true;
        }
        spared = cell;
        return false;
    }
}
