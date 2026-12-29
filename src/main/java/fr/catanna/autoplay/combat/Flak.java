package fr.catanna.autoplay.combat;

import com.hypixel.hytale.component.ArchetypeChunk;
import com.hypixel.hytale.component.CommandBuffer;
import com.hypixel.hytale.component.ComponentType;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.server.core.entity.entities.ProjectileComponent;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.modules.projectile.config.StandardPhysicsProvider;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import fr.catanna.autoplay.world.Self;
import fr.catanna.autoplay.world.Terrain;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import org.joml.Vector2d;
import org.joml.Vector3d;
import org.joml.Vector3dc;

final class Flak {
    private static final double SIGHT = 30;
    private static final double UNDECIDED = 0.15;

    private Map<Ref<EntityStore>, Dart> darts = new HashMap<>();
    private Dart nearest;
    private Dart last;
    private int side = 1;

    void watch(float delta, Self self) {
        Map<Ref<EntityStore>, Dart> seen = new HashMap<>();
        UUID own = self.player().getUuid();
        gather(ProjectileComponent.getComponentType(), delta, self, seen, own);
        gather(StandardPhysicsProvider.getComponentType(), delta, self, seen, own);
        darts = seen;
        last = nearest == null ? last : nearest;
        nearest = null;
        for (Dart dart : darts.values()) {
            if (dart.threatens(self.position())
                && (nearest == null || dart.arrival(self.position()) < nearest.arrival(self.position()))) {
                nearest = dart;
            }
        }
    }

    String recall(Vector3dc own) {
        return last == null ? "" : " dart age %.2f aside %.2f left %.2f speed %.0f".formatted(last.age(), last.aside(own),
            last.arrival(own), last.velocity().length());
    }

    Dart nearest() {
        return nearest;
    }

    Vector2d slip(Terrain terrain, Vector3dc own) {
        double aside = nearest.aside(own);
        if (Math.abs(aside) > UNDECIDED) {
            side = aside > 0 ? 1 : -1;
        }
        for (int attempt = 0; attempt < 2; attempt++) {
            Vector2d way = nearest.away(side);
            if (Sidestep.room(terrain, own, way.x, way.y) > 0) {
                return way;
            }
            side = -side;
        }
        return null;
    }

    private void gather(ComponentType<EntityStore, ?> type, float delta, Self self, Map<Ref<EntityStore>, Dart> seen,
                        UUID own) {
        BiConsumer<ArchetypeChunk<EntityStore>, CommandBuffer<EntityStore>> each =
            (chunk, commands) -> follow(chunk, delta, self, seen, type, own);
        self.ref().getStore().forEachChunk(type, each);
    }

    private void follow(ArchetypeChunk<EntityStore> chunk, float delta, Self self, Map<Ref<EntityStore>, Dart> seen,
                        ComponentType<EntityStore, ?> type, UUID own) {
        for (int index = 0; index < chunk.size(); index++) {
            TransformComponent body = chunk.getComponent(index, TransformComponent.getComponentType());
            if (body == null || own.equals(creator(chunk.getComponent(index, type)))
                || body.getPosition().distance(self.position()) > SIGHT) {
                continue;
            }
            Ref<EntityStore> ref = chunk.getReferenceTo(index);
            Vector3d place = new Vector3d(body.getPosition());
            Dart before = darts.get(ref);
            seen.put(ref, before == null ? new Dart(place, new Vector3d(), 0) : advance(before, place, delta));
        }
    }

    static Dart advance(Dart before, Vector3dc place, float delta) {
        boolean still = place.distanceSquared(before.place()) < 1e-9;
        return new Dart(place, still ? before.velocity() : new Vector3d(place).sub(before.place()).div(delta),
            before.age() + delta);
    }

    private static UUID creator(Object projectile) {
        return projectile instanceof ProjectileComponent thrown ? thrown.getCreatorUuid()
            : projectile instanceof StandardPhysicsProvider shot ? shot.getCreatorUuid() : null;
    }
}
