package fr.catanna.autoplay.world;

import com.hypixel.hytale.builtin.worldgen.cave.CaveNodeType;
import com.hypixel.hytale.builtin.worldgen.container.CoverContainer;
import com.hypixel.hytale.builtin.worldgen.container.LayerContainer;
import com.hypixel.hytale.builtin.worldgen.util.BlockFluidEntry;
import com.hypixel.hytale.common.map.IWeightedMap;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

final class Fillings {
    private static final Field CAVE = field(CaveNodeType.class, "fillings");
    private static final Field CAVE_COVER = field(CaveNodeType.CaveNodeCoverEntry.class, "entries");
    private static final Field COVER = field(CoverContainer.CoverContainerEntry.class, "entries");
    private static final Field LAYER = field(LayerContainer.Layer.class, "entries");

    private Fillings() {}

    static List<BlockFluidEntry> of(CaveNodeType node) {
        return listed(CAVE, node);
    }

    static List<CaveNodeType.CaveNodeCoverEntry.Entry> of(CaveNodeType.CaveNodeCoverEntry cover) {
        return listed(CAVE_COVER, cover);
    }

    static List<CoverContainer.CoverContainerEntry.CoverContainerEntryPart> of(CoverContainer.CoverContainerEntry cover) {
        return listed(COVER, cover);
    }

    static LayerContainer.LayerEntry[] of(LayerContainer.Layer<?> layer) {
        return (LayerContainer.LayerEntry[]) read(LAYER, layer);
    }

    @SuppressWarnings("unchecked")
    private static <T> List<T> listed(Field field, Object owner) {
        List<T> found = new ArrayList<>();
        IWeightedMap<T> weighted = (IWeightedMap<T>) read(field, owner);
        if (weighted != null) {
            weighted.forEach(found::add);
        }
        return found;
    }

    private static Object read(Field field, Object owner) {
        try {
            return field.get(owner);
        } catch (IllegalAccessException denied) {
            throw new IllegalStateException(denied);
        }
    }

    private static Field field(Class<?> owner, String name) {
        try {
            Field field = owner.getDeclaredField(name);
            field.setAccessible(true);
            return field;
        } catch (NoSuchFieldException missing) {
            throw new ExceptionInInitializerError(missing);
        }
    }
}
