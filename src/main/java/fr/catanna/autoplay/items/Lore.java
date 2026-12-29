package fr.catanna.autoplay.items;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import java.util.List;

public interface Lore {
    Formula formula(String item);

    String stationItem(String station);

    String stationOf(String item);

    boolean gatherable(MaterialQuantity material);

    default List<Formula> formulas(String item) {
        Formula formula = formula(item);
        return formula == null ? List.of() : List.of(formula);
    }

    default boolean shed(MaterialQuantity material) {
        return false;
    }

    default boolean huntable(MaterialQuantity material) {
        return false;
    }

    default boolean built(MaterialQuantity material) {
        return false;
    }

    default boolean stashed(MaterialQuantity material) {
        return false;
    }

    default List<MaterialQuantity> price(String item) {
        return List.of();
    }

    default String scroll(String item) {
        return null;
    }

    default List<MaterialQuantity> upgrade(String station, int level) {
        return List.of();
    }

    default String tool(MaterialQuantity material) {
        return null;
    }

    default boolean fueled(String station) {
        return true;
    }
}
