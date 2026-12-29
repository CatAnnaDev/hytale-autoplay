package fr.catanna.autoplay.items;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

public final class Ledger implements Supplies {
    private record Entry(String item, String resource, int tag, Set<String> excluded) {}

    private record Rank(String station, int tier) {}

    private final Supplies supplies;
    private final Map<Entry, Integer> counts = new HashMap<>();
    private final Map<String, Boolean> owned = new HashMap<>();
    private final Map<String, Boolean> placed = new HashMap<>();
    private final Map<String, Integer> levels = new HashMap<>();
    private final Map<Rank, Boolean> remote = new HashMap<>();
    private final Map<Rank, Boolean> served = new HashMap<>();

    public Ledger(Supplies supplies) {
        this.supplies = supplies;
    }

    @Override
    public int count(MaterialQuantity material) {
        return counts.computeIfAbsent(new Entry(material.getItemId(), material.getResourceTypeId(),
            material.getTagIndex(), material.getExcludedItemIds()), key -> supplies.count(material));
    }

    @Override
    public boolean owns(String item) {
        return owned.computeIfAbsent(item, supplies::owns);
    }

    @Override
    public boolean placed(String station) {
        return placed.computeIfAbsent(station, supplies::placed);
    }

    @Override
    public int level(String station) {
        return levels.computeIfAbsent(station, supplies::level);
    }

    @Override
    public boolean serves(Formula formula) {
        return served.computeIfAbsent(new Rank(formula.station(), formula.tier()), key -> supplies.serves(formula));
    }

    @Override
    public boolean home() {
        return supplies.home();
    }

    @Override
    public boolean remote(String station, int tier) {
        return remote.computeIfAbsent(new Rank(station, tier), key -> supplies.remote(station, tier));
    }
}
