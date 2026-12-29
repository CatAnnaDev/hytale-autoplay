package fr.catanna.autoplay.items;

import fr.catanna.autoplay.world.Self;
import java.util.function.Predicate;
import org.joml.Vector3i;

public interface Workstations {
    Vector3i locate(Self self, String station, int tier);

    default Vector3i locate(Self self, String station) {
        return locate(self, station, 1);
    }

    boolean home(Self self);

    boolean place(Self self, String item, Vector3i target);

    boolean craft(Self self, Vector3i station, Formula formula);

    int level(Self self, String station);

    boolean upgrade(Self self, Vector3i station);

    void release(Self self);

    boolean load(Self self, Vector3i furnace, Formula formula, int times);

    Vector3i laden(Self self, String station, Predicate<Vector3i> suitable);

    boolean busy(Self self, Vector3i furnace);

    int skim(Self self, Vector3i furnace);

    int collect(Self self, Vector3i furnace);
}
