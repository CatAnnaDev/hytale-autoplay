package fr.catanna.autoplay.motion;

import java.util.List;
import org.joml.Vector3d;
import org.joml.Vector3dc;

final class Outlook {
    private static final double GAZE_DISTANCE = 5;

    private Outlook() {}

    static Vector3d along(List<PathFinder.Step> path, int index, Vector3dc position) {
        Vector3d from = new Vector3d(position);
        Vector3d to = new Vector3d();
        double left = GAZE_DISTANCE;
        for (int candidate = index; candidate < path.size(); candidate++) {
            PathFinder.Step step = path.get(candidate);
            to.set(step.x() + 0.5, step.y(), step.z() + 0.5);
            double length = from.distance(to);
            if (length >= left) {
                from.lerp(to, left / length);
                break;
            }
            left -= length;
            from.set(to);
        }
        return from.sub(position);
    }
}
