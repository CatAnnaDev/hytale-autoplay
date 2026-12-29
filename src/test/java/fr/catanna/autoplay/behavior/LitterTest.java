package fr.catanna.autoplay.behavior;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

class LitterTest {
    @Test
    void rubbishIsForgivenOnceItIsWantedAgain() {
        Litter litter = new Litter();
        Vector3d heap = new Vector3d(0, 64, 0);
        litter.add("Ingredient_Stick", heap);
        litter.add("Rubble_Stone", heap);
        assertTrue(litter.contains("Ingredient_Stick", new Vector3d(4, 64, 0)));
        assertFalse(litter.contains("Ingredient_Stick", new Vector3d(20, 64, 0)));
        litter.forgive("Ingredient_Stick"::equals);
        assertFalse(litter.contains("Ingredient_Stick", heap));
        assertTrue(litter.contains("Rubble_Stone", heap));
    }
}
