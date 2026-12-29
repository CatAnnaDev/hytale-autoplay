package fr.catanna.autoplay.items;

import com.hypixel.hytale.server.core.asset.type.item.config.CraftingRecipe;
import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import java.util.List;

public record Formula(String output, int quantity, String station, boolean smelts, List<MaterialQuantity> inputs,
                      CraftingRecipe recipe, int tier) {
    static final String HANDMADE = CraftingRecipe.FIELDCRAFT_REQUIREMENT;

    public Formula(String output, int quantity, String station, boolean smelts, List<MaterialQuantity> inputs,
                   CraftingRecipe recipe) {
        this(output, quantity, station, smelts, inputs, recipe, 1);
    }
}
