package fr.catanna.autoplay.world;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import java.util.Collection;
import java.util.List;
import java.util.function.Supplier;
import org.joml.Vector3i;

public interface Marker {
    void block(Self self, Vector3i block);

    void entity(Self self, Ref<EntityStore> entity, boolean hostile);

    void creature(Self self, Ref<EntityStore> creature, String label);

    default void digs(Self self, Supplier<? extends Collection<Vector3i>> cells) {}

    default void builds(Self self, Supplier<? extends Collection<Vector3i>> cells) {}

    void deposits(Self self, List<Vector3i> places, float seconds);
}
