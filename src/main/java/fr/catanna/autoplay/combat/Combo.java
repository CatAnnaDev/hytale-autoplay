package fr.catanna.autoplay.combat;

import com.hypixel.hytale.server.core.modules.interaction.interaction.config.client.ChainingInteraction;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import java.lang.reflect.Field;

final class Combo {
    static final int UNKNOWN = -1;
    private static final Field UNNAMED = unnamed();

    private Combo() {}

    static int step(ChainingInteraction.Data chain) {
        return step(chain.getNamedMap(), unnamed(chain));
    }

    static int step(Object2IntMap<String> named, Object2IntMap<String> unnamed) {
        Object2IntMap<String> current = named.isEmpty() ? unnamed : named;
        return current.size() == 1 ? current.values().iterator().nextInt() : UNKNOWN;
    }

    @SuppressWarnings("unchecked")
    private static Object2IntMap<String> unnamed(ChainingInteraction.Data chain) {
        try {
            return (Object2IntMap<String>) UNNAMED.get(chain);
        } catch (IllegalAccessException denied) {
            throw new IllegalStateException(denied);
        }
    }

    private static Field unnamed() {
        try {
            Field field = ChainingInteraction.Data.class.getDeclaredField("map");
            field.setAccessible(true);
            return field;
        } catch (NoSuchFieldException missing) {
            throw new ExceptionInInitializerError(missing);
        }
    }
}
