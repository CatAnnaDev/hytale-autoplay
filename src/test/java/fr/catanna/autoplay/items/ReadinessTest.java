package fr.catanna.autoplay.items;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class ReadinessTest {
    private static List<String> suit(String metal, String hands) {
        return List.of("Armor_" + metal + "_Chest", "Armor_" + metal + "_Legs", "Armor_" + metal + "_Head",
            "Armor_" + hands + "_Hands");
    }

    @Test
    void theWeakestPieceDecidesTheZone() {
        assertEquals(1, Readiness.zone(List.of()));
        assertEquals(1, Readiness.zone(List.of("Armor_Cobalt_Chest")));
        assertEquals(2, Readiness.zone(suit("Iron", "Iron")));
        assertEquals(2, Readiness.zone(suit("Thorium", "Iron")));
        assertEquals(3, Readiness.zone(suit("Thorium", "Thorium")));
    }
}
