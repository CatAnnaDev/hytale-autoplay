package fr.catanna.autoplay.motion;

import java.util.ArrayList;
import java.util.List;
import org.joml.Vector3d;
import org.joml.Vector3dc;

final class Trail {
    static final int SHOWN_STEPS = 48;
    private static final double TRAIL_HEIGHT = 0.08;

    private Trail() {}

    static List<Vector3dc> points(Vector3dc position, List<PathFinder.Step> steps) {
        List<Vector3dc> points = new ArrayList<>(steps.size() + 1);
        points.add(new Vector3d(position.x(), position.y() + TRAIL_HEIGHT, position.z()));
        for (int index = 0; index < steps.size(); index++) {
            PathFinder.Step step = steps.get(index);
            if (index > 0 && index < steps.size() - 1 && aligned(steps.get(index - 1), step, steps.get(index + 1))) {
                continue;
            }
            points.add(new Vector3d(step.x() + 0.5, step.y() + TRAIL_HEIGHT, step.z() + 0.5));
        }
        return points;
    }

    private static boolean aligned(PathFinder.Step before, PathFinder.Step step, PathFinder.Step after) {
        return step.x() - before.x() == after.x() - step.x() && step.y() - before.y() == after.y() - step.y()
            && step.z() - before.z() == after.z() - step.z();
    }
}
