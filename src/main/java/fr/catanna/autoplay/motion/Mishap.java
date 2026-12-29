package fr.catanna.autoplay.motion;

import fr.catanna.autoplay.world.WorldTerrain;
import java.util.List;
import org.joml.Vector3d;
import org.joml.Vector3dc;

final class Mishap {
    private static final int SHOWN = 3;

    private final WorldTerrain terrain;
    private final Walker walker;
    private final Vector3d position = new Vector3d();
    private String last;
    private String previous;

    Mishap(WorldTerrain terrain, Walker walker) {
        this.terrain = terrain;
        this.walker = walker;
    }

    void at(Vector3dc place) {
        position.set(place);
    }

    String take() {
        String taken = last;
        last = null;
        return taken;
    }

    void record(String reason) {
        List<PathFinder.Step> steps = walker.route().steps();
        int index = Math.min(walker.index(), steps.size());
        StringBuilder text = new StringBuilder("%s at %.2f %.2f %.2f, steps".formatted(
            reason, position.x, position.y, position.z));
        for (PathFinder.Step step : steps.subList(Math.max(0, index - 1), Math.min(steps.size(), index + SHOWN))) {
            text.append(" %d,%d,%d".formatted(step.x(), step.y(), step.z()));
        }
        String told = text.append(" amid").append(terrain.portray((int) Math.floor(position.x),
            (int) Math.floor(position.y + 0.2), (int) Math.floor(position.z))).toString();
        last = told.equals(previous) ? null : told;
        previous = told;
    }
}
