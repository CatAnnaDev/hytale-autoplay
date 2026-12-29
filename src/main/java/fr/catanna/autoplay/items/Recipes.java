package fr.catanna.autoplay.items;

import com.hypixel.hytale.protocol.BenchRequirement;
import com.hypixel.hytale.protocol.BenchType;
import com.hypixel.hytale.server.core.asset.type.item.config.CraftingRecipe;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

final class Recipes {
    static final String SALVAGE = "Salvage";

    private Recipes() {}

    static List<Formula> salvages(CraftingRecipe recipe) {
        if (recipe.getInput() == null || recipe.getInput().length == 0 || recipe.getOutputs() == null
            || recipe.getBenchRequirement() == null) {
            return List.of();
        }
        for (BenchRequirement bench : recipe.getBenchRequirement()) {
            if (bench.id.contains(SALVAGE)) {
                return Arrays.stream(recipe.getOutputs()).filter(output -> output.getItemId() != null)
                    .map(output -> new Formula(output.getItemId(), Math.max(1, output.getQuantity()), bench.id, true,
                        List.of(recipe.getInput()), recipe, Math.max(1, bench.requiredTierLevel))).toList();
            }
        }
        return List.of();
    }

    static Formula read(CraftingRecipe recipe, int memories) {
        return read(recipe, memories, Set.of());
    }

    static Formula read(CraftingRecipe recipe, int memories, Set<String> scrolls) {
        if (recipe.getPrimaryOutput() == null || recipe.getPrimaryOutput().getItemId() == null
            || recipe.getInput() == null || recipe.getInput().length == 0
            || recipe.getBenchRequirement() == null
            || recipe.isKnowledgeRequired() && !scrolls.contains(recipe.getPrimaryOutput().getItemId())
            || recipe.getRequiredMemoriesLevel() > memories) {
            return null;
        }
        BenchRequirement chosen = null;
        for (BenchRequirement bench : recipe.getBenchRequirement()) {
            if (CraftingRecipe.FIELDCRAFT_REQUIREMENT.equals(bench.id)) {
                chosen = bench;
                break;
            }
            if ((chosen == null || bench.requiredTierLevel < chosen.requiredTierLevel) && !bench.id.contains(SALVAGE)
                && (bench.type == BenchType.Crafting || bench.type == BenchType.Processing
                || bench.type == BenchType.StructuralCrafting)) {
                chosen = bench;
            }
        }
        if (chosen == null) {
            return null;
        }
        boolean handmade = CraftingRecipe.FIELDCRAFT_REQUIREMENT.equals(chosen.id);
        return new Formula(recipe.getPrimaryOutput().getItemId(),
            Math.max(1, recipe.getPrimaryOutput().getQuantity()), handmade ? null : chosen.id,
            chosen.type == BenchType.Processing, List.of(recipe.getInput()), recipe,
            Math.max(1, chosen.requiredTierLevel));
    }
}
