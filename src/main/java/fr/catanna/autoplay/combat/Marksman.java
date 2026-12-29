package fr.catanna.autoplay.combat;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.math.shape.Box;
import com.hypixel.hytale.server.core.asset.type.model.config.DetailBox;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.modules.entity.component.BoundingBox;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.Interaction;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.RootInteraction;
import com.hypixel.hytale.server.core.modules.physics.util.PhysicsMath;
import com.hypixel.hytale.server.core.modules.projectile.ProjectileModule;
import com.hypixel.hytale.server.core.modules.projectile.config.ProjectileConfig;
import com.hypixel.hytale.server.core.modules.projectile.interaction.ProjectileInteraction;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import fr.catanna.autoplay.motion.Body;
import fr.catanna.autoplay.world.Self;
import fr.catanna.autoplay.world.Terrain;
import java.util.Map;
import org.joml.Vector3d;
import org.joml.Vector3dc;

final class Marksman {
    static final double CHEST = 0.7;

    private static final double AIMED = Math.toRadians(4);
    private static final double LATENCY = 0.035;
    private static final double GAZE_LAG = 0.13;
    private static final double STEADY = 2.5;
    private static final double SURE = 18;
    private static final String HEAD = "Head";

    private final Body body;
    private final Vector3d last = new Vector3d();
    private final Track track = new Track();
    private final Tracer tracer = new Tracer();
    private double flight;

    Marksman(Body body) {
        this.body = body;
    }

    void notice(Vector3dc place) {
        last.set(place);
        track.clear();
        track.add(0, place);
    }

    void follow(float delta, Vector3dc place) {
        last.set(place);
        track.add(delta, place);
    }

    boolean blocked(Ref<EntityStore> target) {
        return tracer.blocked(target);
    }

    boolean open(Self self, Terrain terrain, Ref<EntityStore> target) {
        return terrain.flies(eyes(self), new Vector3d(last).add(0, height(self, target), 0));
    }

    boolean steady() {
        return track.steady();
    }

    void judge(Self self) {
        tracer.judge(self);
    }

    void fired(Self self, Ref<EntityStore> target, String name, float waited) {
        tracer.fired(self, target, last, track, flight, name, waited);
    }

    double closing(Vector3dc own) {
        Vector3d toward = new Vector3d(own).sub(last).mul(1, 0, 1);
        double length = toward.length();
        return length < 1e-6 ? 0 : track.velocity().dot(toward) / length;
    }

    boolean aim(Self self, Ref<EntityStore> target, ProjectileConfig arrow, Vector3d heading) {
        Vector3d muzzle = eyes(self).add(0, arrow.getSpawnOffset().y, 0);
        Vector3d mark = new Vector3d(last).add(0, height(self, target), 0);
        Vector3d aim = ballistics(arrow).aim(muzzle, mark, track.velocity(), LATENCY);
        flight = ballistics(arrow).flight(aim.distance(muzzle)) + LATENCY;
        Vector3d glance = track.velocity().mul(GAZE_LAG).add(aim);
        body.look(self, glance.x, glance.y, glance.z);
        heading.set(aim).sub(muzzle);
        return body.facing(self, aim.x, aim.y, aim.z, AIMED);
    }

    static void loose(Self self, ProjectileConfig arrow, Vector3dc heading, double fan) {
        float yaw = PhysicsMath.headingFromDirection(heading.x(), heading.z()) - arrow.getSpawnRotationOffset().yaw;
        float pitch = PhysicsMath.pitchFromDirection(heading.x(), heading.y(), heading.z())
            - arrow.getSpawnRotationOffset().pitch;
        ProjectileModule.get().spawnProjectile(self.ref(), self.commands(), arrow, eyes(self),
            PhysicsMath.vectorFromAngles((float) (yaw + fan), pitch, new Vector3d()));
    }

    static ProjectileConfig projectile(ItemStack held, String shot, String standard) {
        Map<String, String> own = held.getItem().getInteractionVars();
        String root = own == null ? null : own.get(shot);
        String[] shots = root == null ? new String[] {standard}
            : RootInteraction.getRootInteractionOrUnknown(root).getInteractionIds();
        for (String id : shots) {
            if (Interaction.getInteractionOrUnknown(id) instanceof ProjectileInteraction launch) {
                return launch.getConfig();
            }
        }
        return null;
    }

    private double height(Self self, Ref<EntityStore> target) {
        BoundingBox bounds = self.commands().getComponent(target, BoundingBox.getComponentType());
        DetailBox[] heads = bounds == null || bounds.getDetailBoxes() == null ? null : bounds.getDetailBoxes().get(HEAD);
        double chest = bounds == null ? CHEST : chest(bounds.getBoundingBox().getMax().y());
        if (heads == null || heads.length == 0) {
            return chest;
        }
        Box box = heads[0].getBox();
        double aside = Math.hypot(heads[0].getOffset().x, heads[0].getOffset().z);
        return height(heads[0].getOffset().y + (box.getMin().y() + box.getMax().y()) / 2, aside, track.velocity().length(),
            last.distance(self.position()), chest);
    }

    static double chest(double tall) {
        return Math.min(CHEST, tall / 2);
    }

    static double height(double head, double aside, double speed, double distance, double chest) {
        return aside < 0.1 && speed <= STEADY && distance <= SURE ? head : chest;
    }

    private static Vector3d eyes(Self self) {
        return new Vector3d(self.position()).add(0, Self.EYE_HEIGHT, 0);
    }

    private static Ballistics ballistics(ProjectileConfig arrow) {
        return new Ballistics(arrow.getLaunchForce(), arrow.getPhysicsConfig().getGravity(),
            arrow.getPhysicsConfig().toPacket().terminalVelocityAir);
    }
}
