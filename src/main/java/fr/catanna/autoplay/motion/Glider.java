package fr.catanna.autoplay.motion;

import com.hypixel.hytale.protocol.ChangeVelocityType;
import com.hypixel.hytale.protocol.VelocityThresholdStyle;
import com.hypixel.hytale.server.core.modules.physics.component.Velocity;
import com.hypixel.hytale.server.core.modules.splitvelocity.VelocityConfig;
import org.joml.Vector3d;
import org.joml.Vector3dc;

final class Glider {
    private static final double TOUCHDOWN = 0.3;
    private static final double FORESIGHT_SECONDS = 0.07;
    private static final double SUSPENDED = 0.7;
    private static final float HANGING_SECONDS = 0.15f;

    private final Stride stride;
    private final VelocityConfig drag = new VelocityConfig();
    private float hung;
    private boolean steered;

    Glider(Stride stride) {
        this.stride = stride;
        drag.setAirResistance(0.97f);
        drag.setAirResistanceMax(0.96f);
        drag.setGroundResistance(0.94f);
        drag.setGroundResistanceMax(0.3f);
        drag.setThreshold(3);
        drag.setStyle(VelocityThresholdStyle.Exp);
    }

    void ground() {
        steered = false;
    }

    boolean hangs(float delta, Motion motion, Vector3dc velocity) {
        boolean still = motion.rise() > 0 && Math.abs(velocity.y()) < SUSPENDED;
        hung = still ? hung + delta : 0;
        return hung > HANGING_SECONDS;
    }

    void soar(float delta, Velocity velocity, Motion motion, double pace, boolean launched) {
        Vector3dc now = velocity.getClientVelocity();
        if (!launched && !steered && lands(motion.footing().height(), now.y())) {
            double scale = pace / Math.max(Math.hypot(motion.dx(), motion.dz()), 1e-6);
            stride.push(delta, motion.dx() * scale, motion.dz() * scale);
            velocity.addInstruction(new Vector3d(stride.x(), now.y() - Flight.GRAVITY * delta, stride.z()), null,
                ChangeVelocityType.Set);
            return;
        }
        steered = true;
        stride.adopt(now.x(), now.z());
        velocity.addInstruction(Flight.steer(now, motion.dx(), motion.dz(), motion.footing().carry(), motion.rise(),
            pace), drag, ChangeVelocityType.Add);
    }

    static boolean lands(double height, double climbing) {
        return climbing <= 0 && height < Math.max(TOUCHDOWN, -climbing * FORESIGHT_SECONDS);
    }
}
