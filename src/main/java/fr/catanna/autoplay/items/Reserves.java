package fr.catanna.autoplay.items;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;

public record Reserves(Supplies bag, ToIntFunction<MaterialQuantity> chest, ToIntFunction<MaterialQuantity> near)
    implements Supplies {
    public Reserves(Supplies bag, ToIntFunction<MaterialQuantity> chest) {
        this(bag, chest, chest);
    }

    @Override
    public int count(MaterialQuantity material) {
        return bag.count(material) + chest.applyAsInt(material);
    }

    @Override
    public boolean owns(String item) {
        return bag.owns(item);
    }

    @Override
    public boolean placed(String station) {
        return bag.placed(station);
    }

    @Override
    public int level(String station) {
        return bag.level(station);
    }

    @Override
    public boolean remote(String station, int tier) {
        return bag.remote(station, tier);
    }

    @Override
    public boolean serves(Formula formula) {
        return bag.serves(formula);
    }

    @Override
    public boolean home() {
        return bag.home();
    }

    public List<Step.Gather> lacking(Step step) {
        List<Step.Gather> lacking = new ArrayList<>();
        switch (step) {
            case Step.Craft craft ->
                craft.formula().inputs().forEach(input -> demand(input, input.getQuantity(), lacking));
            case Step.Smelt smelt -> {
                smelt.formula().inputs().forEach(
                    input -> demand(input, input.getQuantity() * smelt.times(), lacking));
                MaterialQuantity fuel = Stoking.fuel(smelt.formula(), smelt.times());
                demand(fuel, fuel.getQuantity(), lacking);
            }
            case Step.Gather gather -> {
                int stored = Math.min(gather.missing(), near.applyAsInt(gather.material()));
                if (stored > 0) {
                    lacking.add(new Step.Gather(gather.material(), stored));
                }
            }
            case Step.Upgrade upgrade -> upgrade.inputs().forEach(input -> demand(input, input.getQuantity(), lacking));
            case Step.Collect collect -> {}
            case Step.Hunt hunt -> {}
            case Step.Seek seek -> {}
            case Step.Return back -> {}
            case Step.Place place -> place.inputs().forEach(input -> demand(input, input.getQuantity(), lacking));
        }
        return lacking;
    }

    private void demand(MaterialQuantity material, int amount, List<Step.Gather> lacking) {
        int missing = amount - bag.count(material);
        if (missing > 0) {
            lacking.add(new Step.Gather(material, missing));
        }
    }
}
