package fr.catanna.autoplay.motion;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.math.vector.Rotation3f;
import com.hypixel.hytale.server.core.modules.entity.teleport.TeleportSystems;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import org.joml.Vector3d;

final class Gaze {
    static final double RELAXED = Math.toRadians(9);
    static final double PRECISE = Math.toRadians(3);
    private static final long PERIOD_MILLIS = 4;
    private static final double MAX_STEP_SECONDS = 0.05;
    private static final double VISIBLE_CHANGE = Math.toRadians(0.05);
    private static final long ABANDONED_NANOS = TimeUnit.MILLISECONDS.toNanos(500);

    private final ScheduledExecutorService timer;
    private final Swivel yaw = new Swivel();
    private final Swivel pitch = new Swivel();
    private ScheduledFuture<?> turning;
    private PlayerRef player;
    private Ref<EntityStore> presence;
    private Swivel.Pace pace = Swivel.CALM;
    private double targetYaw;
    private double targetPitch;
    private double shownYaw;
    private double shownPitch;
    private long fedAt;
    private long steppedAt;

    Gaze(ScheduledExecutorService timer) {
        this.timer = timer;
    }

    synchronized void aim(PlayerRef owner, double dx, double dy, double dz, double tolerance) {
        Rotation3f wanted = rotation(dx, dy, dz);
        fedAt = System.nanoTime();
        pace = tolerance == PRECISE ? Swivel.BRISK : Swivel.CALM;
        if (turning != null) {
            targetYaw = wanted.yaw();
            targetPitch = wanted.pitch();
            return;
        }
        Rotation3f head = owner.getHeadRotation();
        if (gap(wanted.yaw(), head.yaw()) < tolerance && gap(wanted.pitch(), head.pitch()) < tolerance) {
            return;
        }
        player = owner;
        presence = owner.getReference();
        targetYaw = wanted.yaw();
        targetPitch = wanted.pitch();
        shownYaw = head.yaw();
        shownPitch = head.pitch();
        yaw.reset(shownYaw);
        pitch.reset(shownPitch);
        steppedAt = fedAt;
        turning = timer.scheduleAtFixedRate(this::step, 0, PERIOD_MILLIS, TimeUnit.MILLISECONDS);
    }

    synchronized double yaw(PlayerRef owner) {
        return turning == null ? owner.getHeadRotation().yaw() : shownYaw;
    }

    synchronized void release() {
        if (turning != null) {
            turning.cancel(false);
            turning = null;
        }
    }

    private synchronized void step() {
        if (turning == null) {
            return;
        }
        long now = System.nanoTime();
        if (now - fedAt > ABANDONED_NANOS || !present()) {
            release();
            return;
        }
        double delta = Math.min((now - steppedAt) * 1e-9, MAX_STEP_SECONDS);
        steppedAt = now;
        yaw.turn(delta, targetYaw, pace);
        pitch.turn(delta, targetPitch, pace);
        if (!player.getTeleportAckTracker().isEmpty()) {
            return;
        }
        if (gap(yaw.angle(), shownYaw) > VISIBLE_CHANGE || gap(pitch.angle(), shownPitch) > VISIBLE_CHANGE) {
            shownYaw = yaw.angle();
            shownPitch = pitch.angle();
            TeleportSystems.queueAndSendClientTeleport(player, new Vector3d(Double.NaN),
                new Rotation3f(0, (float) shownYaw, 0), new Rotation3f((float) shownPitch, (float) shownYaw, 0),
                false, false);
        }
        if (yaw.settled(targetYaw) && pitch.settled(targetPitch)) {
            release();
        }
    }

    private boolean present() {
        return presence != null && presence.isValid() && presence == player.getReference();
    }

    static Rotation3f rotation(double dx, double dy, double dz) {
        return Rotation3f.lookAt(dx, dy, dz);
    }

    static double between(double firstYaw, double firstPitch, double secondYaw, double secondPitch) {
        return Math.acos(Math.clamp(Math.sin(firstPitch) * Math.sin(secondPitch)
            + Math.cos(firstPitch) * Math.cos(secondPitch) * Math.cos(firstYaw - secondYaw), -1, 1));
    }

    static double gap(double first, double second) {
        return Math.abs(Math.IEEEremainder(first - second, 2 * Math.PI));
    }
}
