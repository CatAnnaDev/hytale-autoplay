package fr.catanna.autoplay.behavior;

import com.hypixel.hytale.math.vector.Rotation3f;
import com.hypixel.hytale.math.vector.Transform;
import fr.catanna.autoplay.world.Self;
import org.joml.Vector3d;
import org.joml.Vector3i;

final class Poise {
    static final double REACH = 4;
    private static final double AIMED = Math.cos(Math.toRadians(12));

    private final Kit kit;
    private final float seconds;
    private float wait;

    Poise(Kit kit, float seconds) {
        this.kit = kit;
        this.seconds = seconds;
        wait = seconds;
    }

    void reset() {
        wait = seconds;
    }

    boolean ready(float delta, Self self, Vector3i target) {
        return ready(delta, self, target, reaches(kit, self, target));
    }

    boolean ready(float delta, Self self, Vector3i target, boolean reached) {
        kit.legs().rest(self);
        kit.legs().face(self, target.x + 0.5, target.y + 0.5, target.z + 0.5);
        wait -= delta;
        if (wait > 0 || !aimed(self, target) || !reached) {
            return false;
        }
        wait = seconds;
        return true;
    }

    static boolean reaches(Kit kit, Self self, Vector3i target) {
        return reaches(kit, self.position().x(), self.position().y(), self.position().z(), target, REACH);
    }

    static boolean reaches(Kit kit, double x, double y, double z, Vector3i target, double limit) {
        return reaches(kit, x, y, z, target, limit, 0);
    }

    static boolean reaches(Kit kit, double x, double y, double z, Vector3i target, double limit, double bulk) {
        double eyeY = y + Self.EYE_HEIGHT;
        double dx = target.x + 0.5 - x;
        double dy = target.y + 0.5 - eyeY;
        double dz = target.z + 0.5 - z;
        double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
        double share = distance <= bulk ? 0 : 1 - bulk / distance;
        return distance <= limit && kit.legs().terrain().visible(x, eyeY, z, (int) Math.floor(x + dx * share),
            (int) Math.floor(eyeY + dy * share), (int) Math.floor(z + dz * share));
    }

    private static boolean aimed(Self self, Vector3i target) {
        return aimed(self, new Vector3d(target).add(0.5, 0.5, 0.5));
    }

    static boolean aimed(Self self, Vector3d point) {
        Rotation3f head = self.player().getHeadRotation();
        double dx = point.x - self.position().x();
        double dy = point.y - self.position().y() - Self.EYE_HEIGHT;
        double dz = point.z - self.position().z();
        return Transform.getDirection(head.pitch(), head.yaw()).dot(dx, dy, dz)
            >= AIMED * Math.sqrt(dx * dx + dy * dy + dz * dz);
    }
}
