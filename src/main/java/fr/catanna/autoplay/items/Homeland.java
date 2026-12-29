package fr.catanna.autoplay.items;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import java.util.Comparator;
import java.util.Map;
import java.util.Set;

public final class Homeland {
    public static final int ANYWHERE = 0;
    static final Map<String, Integer> ZONES = Map.of(
        "Wood_Azure_Trunk", 1,
        "Ore_Thorium", 2,
        "Ingredient_Chitin_Sturdy", 2,
        "Ore_Cobalt", 3,
        "Ingredient_Fabric_Scrap_Shadoweave", 3,
        "Ingredient_Ice_Essence", 3,
        "Ingredient_Void_Essence", 3,
        "Ore_Adamantite", 4,
        "Ingredient_Fabric_Scrap_Cindercloth", 4);

    private static final Set<String> HEAVY = Set.of("Ingredient_Hide_Heavy", "Ingredient_Leather_Heavy");
    private static final int RARE_TIER = 3;
    private static final String SCARCEST = "Ingredient_Void_Essence";
    static final Comparator<MaterialQuantity> SCARCEST_FIRST =
        Comparator.comparing(material -> !SCARCEST.equals(material.getItemId()));

    private Homeland() {}

    public static boolean treasured(String item) {
        return ZONES.containsKey(item) || HEAVY.contains(item) || Goals.tier(item) >= RARE_TIER;
    }

    static int of(MaterialQuantity material) {
        return material.getItemId() == null ? ANYWHERE : ZONES.getOrDefault(material.getItemId(), ANYWHERE);
    }

    static boolean foreign(MaterialQuantity material, int zone) {
        return zone != ANYWHERE && of(material) != ANYWHERE && of(material) != zone;
    }

    static boolean foreign(Step step, int zone) {
        return switch (step) {
            case Step.Gather gather -> foreign(gather.material(), zone);
            case Step.Hunt hunt -> foreign(hunt.material(), zone);
            default -> false;
        };
    }
}
