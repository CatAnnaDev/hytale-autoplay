package fr.catanna.autoplay.motion;

import com.hypixel.hytale.math.vector.Rotation3f;
import com.hypixel.hytale.protocol.AnimationSlot;
import com.hypixel.hytale.protocol.ChangeVelocityType;
import com.hypixel.hytale.protocol.FluidFXMovementSettings;
import com.hypixel.hytale.protocol.MovementSettings;
import com.hypixel.hytale.server.core.entity.AnimationUtils;
import com.hypixel.hytale.server.core.entity.entities.player.movement.MovementManager;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.modules.physics.component.Velocity;
import fr.catanna.autoplay.world.Condition;
import fr.catanna.autoplay.world.Self;
import java.util.Objects;
import java.util.concurrent.ScheduledExecutorService;
import org.joml.Vector3d;
import org.joml.Vector3dc;

public final class Body {
    private static final double HOIST_SPEED = 4.5;
    private static final double WALL_PRESS = 1;
    private static final double OVER_SPEED = 3;
    private static final double LEDGE_MARGIN = 0.05;
    private static final double GAZE_DISTANCE = 1.5;
    private static final double SIDEWAYS_PACE = 0.4;
    private static final double ALIGNED = 0.2;
    private static final double DRIFT = 0.8;
    private static final double MANTLE_REACH = 4.3;
    private static final long LAUNCH_NANOS = 150_000_000L;

    private final Gaze gaze;
    private final Stride stride = new Stride();
    private final Tread tread = new Tread();
    private final Glider glider = new Glider(stride);
    private String pose;
    private double burden = 1;
    private double takeoff;
    private long launchedAt = System.nanoTime() - LAUNCH_NANOS;

    public Body(ScheduledExecutorService timer) {
        gaze = new Gaze(timer);
    }

    public void burden(double share) {
        burden = share;
    }

    private static MovementSettings settings(Self self) {
        return self.commands().getComponent(self.ref(), MovementManager.getComponentType()).getSettings();
    }

    private double unburden() {
        double share = burden;
        burden = 1;
        return share;
    }

    public Vector3dc momentum(Self self) {
        return self.commands().getComponent(self.ref(), Velocity.getComponentType()).getClientVelocity();
    }

    double speed(Self self) {
        return Math.hypot(momentum(self).x(), momentum(self).z());
    }

    public void move(float delta, Self self, Motion motion) {
        Condition condition = Condition.of(self);
        double pace = motion.pace() * unburden() * condition.pace();
        boolean sprint = motion.sprint() && !condition.sprintless();
        if (Math.hypot(motion.lookX(), motion.lookZ()) > GAZE_DISTANCE) {
            gaze.aim(self.player(), motion.lookX(), motion.lookY(), motion.lookZ(), Gaze.RELAXED);
            pace *= Math.clamp(Math.cos(Gaze.gap(gaze.yaw(self.player()),
                Gaze.rotation(motion.dx(), 0, motion.dz()).yaw())), SIDEWAYS_PACE, 1);
        }
        if (launching(self) || held(condition, motion.jump())) {
            return;
        }
        Velocity velocity = self.commands().getComponent(self.ref(), Velocity.getComponentType());
        if (motion.climbs() && motion.ledge() - takeoff <= MANTLE_REACH && !self.settled()) {
            hoist(self, motion, velocity, motion.ledge());
            return;
        }
        pose(self, Gesture.gait(self, sprint));
        MovementSettings settings = settings(self);
        double vertical = 0;
        FluidFXMovementSettings water = self.states().inFluid ? Buoyancy.water() : null;
        if (water != null) {
            pace *= water.horizontalSpeedMultiplier;
            vertical = Buoyancy.thrust(self.states().onGround, velocity.getClientVelocity().y, motion, settings, water);
        } else if (!self.states().onGround) {
            if (glider.hangs(delta, motion, velocity.getClientVelocity())) {
                hoist(self, motion, velocity, self.position().y() + motion.rise());
            } else {
                glider.soar(delta, velocity, motion, settings.baseSpeed * settings.forwardRunSpeedMultiplier
                    * (motion.jump() ? 1 : pace), System.nanoTime() - launchedAt < LAUNCH_NANOS);
            }
            return;
        } else if (motion.jump()) {
            vertical = motion.climbs() ? settings.jumpForce : Flight.spring(motion.footing().crest(), settings.jumpForce);
            launchedAt = System.nanoTime();
        } else if (tread.blocks(delta, motion)) {
            vertical = settings.jumpForce * Tread.LIFT;
            launchedAt = System.nanoTime();
        }
        glider.ground();
        double speed = settings.baseSpeed * pace
            * (sprint ? settings.forwardSprintSpeedMultiplier : settings.forwardRunSpeedMultiplier);
        double scale = speed / Math.max(Math.hypot(motion.dx(), motion.dz()), 1e-6);
        stride.push(delta, motion.dx() * scale, motion.dz() * scale);
        push(velocity, stride.x(), vertical, stride.z());
    }

    private boolean held(Condition condition, boolean jumping) {
        if (!condition.rooted() && !(jumping && condition.jumpless())) {
            return false;
        }
        stride.adopt(0, 0);
        return true;
    }

    private boolean launching(Self self) {
        if (!self.settled()) {
            return false;
        }
        takeoff = self.position().y();
        return self.states().onGround && System.nanoTime() - launchedAt < LAUNCH_NANOS;
    }

    private void drift(Velocity velocity, double dx, double dz) {
        double share = DRIFT / Math.max(Math.hypot(dx, dz), 1e-6);
        velocity.addInstruction(new Vector3d(dx * share, 0, dz * share), null, ChangeVelocityType.Add);
    }

    private static void push(Velocity velocity, double x, double y, double z) {
        velocity.addInstruction(new Vector3d(x, y, z), null, ChangeVelocityType.Set);
    }

    private void hoist(Self self, Motion motion, Velocity velocity, double ledge) {
        boolean above = self.position().y() >= ledge + LEDGE_MARGIN;
        double rising = velocity.getClientVelocity().y;
        double length = Math.max(Math.hypot(motion.dx(), motion.dz()), 1e-6);
        double push = above ? OVER_SPEED : WALL_PRESS;
        if (!above && rising <= HOIST_SPEED) {
            pose(self, "MantleUp");
        }
        stride.adopt(motion.dx() / length * push, motion.dz() / length * push);
        push(velocity, stride.x(), above ? Math.min(rising, 0) : Math.max(rising, HOIST_SPEED), stride.z());
    }

    public void surge(float delta, Self self, double dx, double dy, double dz, double pace) {
        Condition condition = Condition.of(self);
        if (launching(self) || held(condition, false)) {
            return;
        }
        MovementSettings settings = settings(self);
        Velocity velocity = self.commands().getComponent(self.ref(), Velocity.getComponentType());
        FluidFXMovementSettings water = self.states().inFluid ? Buoyancy.water() : null;
        double length = Math.hypot(dx, dz);
        double scale = length < ALIGNED ? 0
            : settings.baseSpeed * settings.forwardSprintSpeedMultiplier * pace * condition.pace()
                * (water == null ? 1 : water.horizontalSpeedMultiplier) / length;
        boolean leaps = water == null && self.states().onGround && dy > ALIGNED && !condition.jumpless();
        double vertical = water != null ? Buoyancy.lift(dy, water) : leaps ? settings.jumpForce : 0;
        if (length > ALIGNED) {
            gaze.aim(self.player(), dx, dy, dz, Gaze.RELAXED);
        }
        pose(self, Gesture.gait(self, true));
        if (!self.settled()) {
            drift(velocity, dx, dz);
            return;
        }
        launchedAt = leaps ? System.nanoTime() : launchedAt;
        stride.push(delta, dx * scale, dz * scale);
        push(velocity, stride.x(), vertical, stride.z());
    }

    public void hop(Self self) {
        if (!self.states().onGround || launching(self) || held(Condition.of(self), true)) {
            return;
        }
        launchedAt = System.nanoTime();
        stride.adopt(0, 0);
        pose(self, "JumpRun");
        push(self.commands().getComponent(self.ref(), Velocity.getComponentType()), 0,
            settings(self).jumpForce, 0);
    }

    public void rest(Self self) {
        burden = 1;
        stride.adopt(0, 0);
        pose(self, null);
    }

    public void look(Self self, double x, double y, double z) {
        gaze.aim(self.player(), x - self.position().x(),
            y - self.position().y() - Self.EYE_HEIGHT, z - self.position().z(), Gaze.PRECISE);
    }

    public boolean facing(Self self, double x, double y, double z, double tolerance) {
        Rotation3f head = self.player().getHeadRotation();
        Rotation3f wanted = Gaze.rotation(x - self.position().x(),
            y - self.position().y() - Self.EYE_HEIGHT, z - self.position().z());
        return Gaze.between(head.yaw(), head.pitch(), wanted.yaw(), wanted.pitch()) <= tolerance;
    }

    public void release() {
        gaze.release();
        pose = null;
    }

    public void swing(Self self, ItemStack held) {
        Gesture.swing(self, held);
    }

    public void act(Self self, ItemStack held, String gesture) {
        Gesture.act(self, held, gesture);
    }

    public void sidle(float delta, Self self, double dx, double dz, double pace) {
        Condition condition = Condition.of(self);
        if (!self.states().onGround || launching(self) || held(condition, false)) {
            return;
        }
        MovementSettings settings = settings(self);
        double gap = Gaze.gap(gaze.yaw(self.player()), Gaze.rotation(dx, 0, dz).yaw());
        float share = gap < Math.PI / 4 ? settings.forwardRunSpeedMultiplier
            : gap > 3 * Math.PI / 4 ? settings.backwardRunSpeedMultiplier : settings.strafeRunSpeedMultiplier;
        double scale = settings.baseSpeed * share * pace * unburden() * condition.pace() / Math.max(Math.hypot(dx, dz), 1e-6);
        pose(self, gap > 3 * Math.PI / 4 ? "RunBackward" : "Run");
        stride.push(delta, dx * scale, dz * scale);
        push(self.commands().getComponent(self.ref(), Velocity.getComponentType()), stride.x(), 0, stride.z());
    }

    public void chew(Self self, ItemStack food) {
        Gesture.chew(self, food);
    }

    private void pose(Self self, String wanted) {
        if (Objects.equals(pose, wanted)) {
            return;
        }
        pose = wanted;
        if (wanted == null) {
            AnimationUtils.stopAnimation(self.ref(), AnimationSlot.Movement, true, self.commands());
        } else {
            AnimationUtils.playAnimation(self.ref(), AnimationSlot.Movement, wanted, true, self.commands());
        }
    }
}
