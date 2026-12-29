package fr.catanna.autoplay.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class DishTest {
    private static final Dish COOKED = new Dish(1, 1, 0);
    private static final Dish KEBAB = new Dish(2, 2, 0);
    private static final Dish SALAD = new Dish(2, 0, 2);

    @Test
    void readsBuffsByFamily() {
        assertEquals(KEBAB, Dish.NONE.with("HealthRegen_Buff_T2").with("Meat_Buff_T2"));
        assertEquals(SALAD, Dish.NONE.with("HealthRegen_Buff_T2").with("FruitVeggie_Buff_T2"));
        assertEquals(Dish.NONE, Dish.NONE.with("Unknown_Buff_T3"));
    }

    @Test
    void healsWithTheCheapestMealUntilLifeIsAtStake() {
        assertTrue(COOKED.relief(Dish.NONE, 0.55) > KEBAB.relief(Dish.NONE, 0.55));
        assertTrue(KEBAB.relief(Dish.NONE, 0.3) > COOKED.relief(Dish.NONE, 0.3));
        assertTrue(COOKED.relief(Dish.NONE, 0.55) > Dish.NONE.relief(Dish.NONE, 0.55));
    }

    @Test
    void doesNotEatAgainWhileAlreadyRecovering() {
        assertEquals(Dish.INEDIBLE, COOKED.relief(COOKED, 0.7));
        assertEquals(Dish.INEDIBLE, KEBAB.relief(COOKED, 0.7));
        assertTrue(COOKED.relief(COOKED, 0.5) > KEBAB.relief(COOKED, 0.5));
        assertTrue(KEBAB.relief(COOKED, 0.3) > COOKED.relief(COOKED, 0.3));
    }

    @Test
    void feastsOnlyOnMissingBuffs() {
        assertEquals(2, KEBAB.zest(COOKED));
        assertEquals(0, KEBAB.zest(KEBAB));
        assertEquals(2, SALAD.zest(KEBAB));
        assertEquals(0, COOKED.zest(KEBAB));
        assertEquals(0, Dish.NONE.zest(Dish.NONE));
    }
}
