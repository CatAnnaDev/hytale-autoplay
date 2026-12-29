package fr.catanna.autoplay.items;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class Scarcity {
    private record Miss(MaterialQuantity material, long since, long at) {}

    private static final long MEMORY_NANOS = 300_000_000_000L;
    private static final long ELUSIVE_NANOS = 60_000_000_000L;
    private static final long HOPELESS_NANOS = 900_000_000_000L;
    private static final double SEARCH_SECONDS = 180;

    private final Map<String, Miss> missed = new HashMap<>();

    public void miss(MaterialQuantity material) {
        miss(material, System.nanoTime());
    }

    void miss(MaterialQuantity material, long now) {
        missed.merge(Sources.key(material), new Miss(material, now, now), (known, found) ->
            new Miss(material, now - known.at <= MEMORY_NANOS ? known.since : now, now));
    }

    public void find(MaterialQuantity material) {
        missed.remove(Sources.key(material));
    }

    public double of(MaterialQuantity material) {
        return since(material, MEMORY_NANOS) ? SEARCH_SECONDS : 0;
    }

    public boolean elusive(MaterialQuantity material) {
        return since(material, ELUSIVE_NANOS);
    }

    public boolean hopeless(MaterialQuantity material) {
        return hopeless(material, System.nanoTime());
    }

    boolean hopeless(MaterialQuantity material, long now) {
        Miss miss = missed.get(Sources.key(material));
        return miss != null && now - miss.at <= MEMORY_NANOS && miss.at - miss.since >= HOPELESS_NANOS;
    }

    public List<MaterialQuantity> sought() {
        return missed.values().stream().map(Miss::material).filter(this::elusive).toList();
    }

    private boolean since(MaterialQuantity material, long window) {
        Miss miss = missed.get(Sources.key(material));
        return miss != null && System.nanoTime() - miss.at <= window;
    }
}
