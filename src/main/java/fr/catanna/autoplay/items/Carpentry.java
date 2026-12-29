package fr.catanna.autoplay.items;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import java.util.List;
import java.util.function.BiPredicate;

public record Carpentry(Lore lore, List<String> stock, BiPredicate<MaterialQuantity, String> fits) implements Lore {
    private Formula specify(Formula formula) {
        return formula == null || formula.inputs().stream().allMatch(input -> input == precise(input)) ? formula
            : new Formula(formula.output(), formula.quantity(), formula.station(), formula.smelts(),
                formula.inputs().stream().map(this::precise).toList(), formula.recipe(), formula.tier());
    }

    private MaterialQuantity precise(MaterialQuantity input) {
        if (input.getItemId() != null || Goals.WOOD.equals(input.getResourceTypeId())) {
            return input;
        }
        for (String item : stock) {
            if (fits.test(input, item)) {
                return new MaterialQuantity(item, null, null, input.getQuantity(), null);
            }
        }
        return input;
    }

    @Override
    public Formula formula(String item) {
        return specify(lore.formula(item));
    }

    @Override
    public List<Formula> formulas(String item) {
        return lore.formulas(item).stream().map(this::specify).toList();
    }

    @Override
    public String stationItem(String station) {
        return lore.stationItem(station);
    }

    @Override
    public String stationOf(String item) {
        return lore.stationOf(item);
    }

    @Override
    public boolean gatherable(MaterialQuantity material) {
        return lore.gatherable(material);
    }

    @Override
    public boolean shed(MaterialQuantity material) {
        return lore.shed(material);
    }

    @Override
    public boolean huntable(MaterialQuantity material) {
        return lore.huntable(material);
    }

    @Override
    public List<MaterialQuantity> upgrade(String station, int level) {
        return lore.upgrade(station, level);
    }

    @Override
    public String tool(MaterialQuantity material) {
        return lore.tool(material);
    }

    @Override
    public boolean fueled(String station) {
        return lore.fueled(station);
    }
}
