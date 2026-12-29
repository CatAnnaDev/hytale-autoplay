package fr.catanna.autoplay.behavior;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Set;
import org.junit.jupiter.api.Test;

class ShortagesTest {
    @Test
    void aFittingIsOmittedAndAMaterialIsReplaced() {
        Shortages shortages = new Shortages();
        for (int miss = 0; miss < 2; miss++) {
            assertEquals(Shortages.Remedy.WAIT, shortages.miss("Furniture_Crude_Torch", true));
        }
        assertEquals(Shortages.Remedy.OMIT, shortages.miss("Furniture_Crude_Torch", true));
        assertEquals(Set.of("Furniture_Crude_Torch"), shortages.barred());
        for (int miss = 0; miss < 7; miss++) {
            assertEquals(Shortages.Remedy.WAIT, shortages.miss("Wood_Hardwood_Roof", false));
        }
        assertEquals(Shortages.Remedy.REPLACE, shortages.miss("Wood_Hardwood_Roof", false));
        assertEquals(Shortages.Remedy.WAIT, shortages.miss("Wood_Hardwood_Roof", false));
    }

    @Test
    void aDeliveryForgetsTheMisses() {
        Shortages shortages = new Shortages();
        shortages.miss("Door", true);
        shortages.miss("Door", true);
        shortages.met("Door");
        assertEquals(Shortages.Remedy.WAIT, shortages.miss("Door", true));
    }
}
