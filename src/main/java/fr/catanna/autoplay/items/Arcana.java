package fr.catanna.autoplay.items;

import com.hypixel.hytale.server.core.asset.type.item.config.CraftingRecipe;
import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class Arcana implements Lore {
    static final String PAD = "Portal_Device";
    static final String KEY = "PortalKey_";

    private final Lore common;
    private final Map<String, Formula> gated;

    Arcana(Lore common, Map<String, Formula> gated) {
        this.common = common;
        this.gated = gated;
    }

    static Arcana compile(Lore common, int memories) {
        Map<String, Formula> gated = new HashMap<>();
        for (CraftingRecipe recipe : CraftingRecipe.getAssetMap().getAssetMap().values()) {
            Formula formula = Recipes.read(recipe, memories);
            if (formula != null && (formula.output().equals(PAD) || formula.output().startsWith(KEY))) {
                gated.put(formula.output(), formula);
            }
        }
        return new Arcana(common, gated);
    }

    @Override
    public Formula formula(String item) {
        Formula found = gated.get(item);
        return found == null ? common.formula(item) : found;
    }

    @Override
    public List<Formula> formulas(String item) {
        Formula found = gated.get(item);
        return found == null ? common.formulas(item) : List.of(found);
    }

    @Override
    public String stationItem(String station) {
        return common.stationItem(station);
    }

    @Override
    public String stationOf(String item) {
        return common.stationOf(item);
    }

    @Override
    public boolean gatherable(MaterialQuantity material) {
        return common.gatherable(material);
    }

    @Override
    public boolean shed(MaterialQuantity material) {
        return common.shed(material);
    }

    @Override
    public boolean huntable(MaterialQuantity material) {
        return common.huntable(material);
    }

    @Override
    public List<MaterialQuantity> upgrade(String station, int level) {
        return common.upgrade(station, level);
    }

    @Override
    public String tool(MaterialQuantity material) {
        return common.tool(material);
    }

    @Override
    public boolean fueled(String station) {
        return common.fueled(station);
    }
}
