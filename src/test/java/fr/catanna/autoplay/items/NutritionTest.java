package fr.catanna.autoplay.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class NutritionTest {
    @Test
    void readsTheBuffBehindATierCheck() {
        assertEquals("HealthRegen_Buff_T1", Nutrition.buff("HealthRegen_TierCheck_T1"));
        assertEquals("Meat_Buff_T2", Nutrition.buff("Meat_TierCheck_T2"));
        assertNull(Nutrition.buff("HealthRegen_TierCheck_Raw"));
        assertNull(Nutrition.buff("Food_Instant_Heal_T1"));
    }
}
