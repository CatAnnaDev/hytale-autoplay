package fr.catanna.autoplay.items;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;

public interface Supplies {
    int count(MaterialQuantity material);

    boolean owns(String item);

    boolean placed(String station);

    default int level(String station) {
        return 1;
    }

    default boolean remote(String station, int tier) {
        return false;
    }

    default boolean serves(Formula formula) {
        return formula.tier() > 1 ? level(formula.station()) >= formula.tier() : placed(formula.station());
    }

    default boolean home() {
        return true;
    }

    default boolean settled(String station) {
        return placed(station) || level(station) > 1;
    }
}
