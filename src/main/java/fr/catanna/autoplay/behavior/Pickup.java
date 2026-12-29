package fr.catanna.autoplay.behavior;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.spatial.SpatialResource;
import com.hypixel.hytale.server.core.modules.entity.EntityModule;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.modules.entity.item.ItemComponent;
import com.hypixel.hytale.server.core.modules.entity.item.PickupItemComponent;
import com.hypixel.hytale.server.core.modules.entity.item.PreventPickup;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import fr.catanna.autoplay.items.Cargo;
import fr.catanna.autoplay.motion.Navigation;
import fr.catanna.autoplay.motion.Outlet;
import fr.catanna.autoplay.motion.PathFinder;
import fr.catanna.autoplay.world.Self;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import org.joml.Vector3dc;

final class Pickup implements Behavior, Scavenge.Sweep {
    private static final double RADIUS = 12;
    private static final double TOUCH = 0.9;
    private static final double UNDERFOOT = 0.3;
    private static final double SCATTER = 7;
    private static final long THINK_NANOS = 300_000_000L;
    private static final float PATIENCE_SECONDS = 1.5f;
    private static final long RETRY_NANOS = 3_000_000_000L;
    private static final int MAX_ATTEMPTS = 3;

    private static final class Miss {
        int attempts;
        long retryAt;
    }

    private final Kit kit;
    private final Litter litter;
    private final Caution caution;
    private final Map<Ref<EntityStore>, Miss> misses = new HashMap<>();
    private Ref<EntityStore> target;
    private long thoughtAt = System.nanoTime() - THINK_NANOS;
    private float waiting;
    private BooleanSupplier busy = () -> false;

    Pickup(Kit kit, Litter litter, Caution caution) {
        this.caution = caution;
        this.kit = kit;
        this.litter = litter;
    }

    void yield(BooleanSupplier absorbed) {
        busy = absorbed;
    }

    @Override
    public boolean act(float delta, Self self) {
        if (target == null || !available(self, target)) {
            target = null;
            if (System.nanoTime() - thoughtAt < THINK_NANOS || !self.settled() || busy.getAsBoolean()) {
                return false;
            }
            thoughtAt = System.nanoTime();
            if (!choose(self, self.position(), RADIUS)) {
                return false;
            }
        }
        fetch(delta, self);
        return true;
    }

    @Override
    public boolean collect(float delta, Self self, Vector3dc center) {
        if (target == null || !available(self, target)) {
            target = null;
            if (!self.settled()) {
                kit.legs().rest(self);
                return true;
            }
            misses.values().forEach(miss -> miss.retryAt = System.nanoTime());
            if (!choose(self, center, SCATTER)) {
                return false;
            }
        }
        fetch(delta, self);
        return true;
    }

    @Override
    public void drop() {
        interrupt();
    }

    @Override
    public void interrupt() {
        if (target != null) {
            miss(target);
            target = null;
        }
    }

    private boolean choose(Self self, Vector3dc center, double radius) {
        misses.keySet().removeIf(ref -> !ref.isValid());
        List<Ref<EntityStore>> nearby = SpatialResource.getThreadLocalReferenceList();
        self.commands().getResource(EntityModule.get().getItemSpatialResourceType())
            .getSpatialStructure().ordered(center, radius, nearby);
        for (Ref<EntityStore> item : List.copyOf(nearby)) {
            if (!available(self, item) || !Cargo.fits(self, stack(self, item))
                || !caution.clear(self, place(self, item))) {
                continue;
            }
            Vector3dc place = place(self, item);
            if (kit.legs().reach(self.position(), step -> touches(step, place)
                && Outlet.clearOf(kit.legs().terrain(), step, 1))) {
                target = item;
                waiting = 0;
                kit.voice().note("Autoplay: ramasse "
                    + stack(self, item).getItemId());
                return true;
            }
            miss(item);
        }
        return false;
    }

    private void fetch(float delta, Self self) {
        kit.marker().entity(self, target, false);
        Navigation.Progress progress = kit.legs().go(delta, self);
        if (progress == Navigation.Progress.MOVING) {
            return;
        }
        waiting += delta;
        if (progress != Navigation.Progress.ARRIVED || waiting > PATIENCE_SECONDS) {
            interrupt();
            kit.legs().stop();
            return;
        }
        Vector3dc place = place(self, target);
        double dx = place.x() - self.position().x();
        double dz = place.z() - self.position().z();
        if (Math.hypot(dx, dz) > UNDERFOOT) {
            kit.legs().nudge(delta, self, dx, dz);
        }
    }

    private void miss(Ref<EntityStore> item) {
        Miss miss = misses.computeIfAbsent(item, key -> new Miss());
        miss.attempts++;
        miss.retryAt = System.nanoTime() + RETRY_NANOS;
    }

    private boolean available(Self self, Ref<EntityStore> item) {
        if (!item.isValid()
            || self.commands().getComponent(item, ItemComponent.getComponentType()) == null
            || self.commands().getComponent(item, PickupItemComponent.getComponentType()) != null
            || self.commands().getComponent(item, PreventPickup.getComponentType()) != null
            || litter.contains(stack(self, item).getItemId(), place(self, item))) {
            return false;
        }
        Miss miss = misses.get(item);
        return miss == null || miss.attempts < MAX_ATTEMPTS && System.nanoTime() - miss.retryAt >= 0;
    }

    private static ItemStack stack(Self self, Ref<EntityStore> item) {
        return self.commands().getComponent(item, ItemComponent.getComponentType()).getItemStack();
    }

    private static Vector3dc place(Self self, Ref<EntityStore> item) {
        return self.commands().getComponent(item, TransformComponent.getComponentType()).getPosition();
    }

    private static boolean touches(PathFinder.Step step, Vector3dc place) {
        return Math.hypot(step.x() + 0.5 - place.x(), step.z() + 0.5 - place.z()) <= TOUCH
            && Math.abs(step.y() - place.y()) <= 1.2;
    }
}
