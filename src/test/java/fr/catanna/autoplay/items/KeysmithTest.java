package fr.catanna.autoplay.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class KeysmithTest {
    private static final String KEY = Venture.WINDSURF.key();
    private static final Muster READY = new Muster(3, 5, 32, true, 8, 1);

    private final Map<String, Integer> bag = new HashMap<>();
    private final Supplies supplies = new Supplies() {
        @Override
        public int count(MaterialQuantity material) {
            return bag.getOrDefault(material.getItemId(), 0);
        }

        @Override
        public boolean owns(String item) {
            return bag.containsKey(item);
        }

        @Override
        public boolean placed(String station) {
            return true;
        }
    };
    private final Lore common = new Lore() {
        @Override
        public Formula formula(String item) {
            return item.equals(Quiver.ARROW) ? craft(item, "Ingredient_Stick") : null;
        }

        @Override
        public String stationItem(String station) {
            return null;
        }

        @Override
        public String stationOf(String item) {
            return null;
        }

        @Override
        public boolean gatherable(MaterialQuantity material) {
            return true;
        }
    };
    private final Keysmith smith = new Keysmith(new Arcana(common, Map.of(
        KEY, craft(KEY, "Ingredient_Bar_Thorium"), Arcana.PAD, craft(Arcana.PAD, "Ingredient_Bar_Thorium"))), supplies);

    private static Formula craft(String output, String input) {
        return new Formula(output, 1, "Arcanebench", false, List.of(new MaterialQuantity(input, null, null, 1, null)),
            null);
    }

    private static Plan routine(String goal) {
        return new Plan(null, List.of(goal), List.of(), List.of());
    }

    @Test
    void ordinaryProgressComesFirst() {
        Plan routine = routine("Armor_Thorium_Chest");
        assertSame(routine, smith.next(routine, READY, true, venture -> true));
        assertSame(routine, smith.next(routine, new Muster(1, 5, 32, true, 8, 1), true, venture -> true));
    }

    @Test
    void padIsForgedThenPlacedThenTheKeyIsMade() {
        bag.put("Ingredient_Bar_Thorium", 40);
        Plan pad = smith.next(null, READY, false, venture -> true);
        assertEquals(Arcana.PAD, assertInstanceOf(Step.Craft.class, pad.step()).formula().output());
        bag.put(Arcana.PAD, 1);
        Plan placing = smith.next(null, READY, false, venture -> true);
        assertEquals(Arcana.PAD, assertInstanceOf(Step.Place.class, placing.step()).item());
        Plan key = smith.next(routine("Armor_Cobalt_Chest"), READY, true, venture -> true);
        assertEquals(KEY, assertInstanceOf(Step.Craft.class, key.step()).formula().output());
    }

    @Test
    void ownedKeyWithoutPadAsksForThePad() {
        bag.put(KEY, 1);
        bag.put("Ingredient_Bar_Thorium", 40);
        Plan pad = smith.next(null, READY, false, venture -> true);
        assertEquals(Arcana.PAD, assertInstanceOf(Step.Craft.class, pad.step()).formula().output());
    }

    @Test
    void ownedKeyAsksForArrowsThenNothing() {
        bag.put(KEY, 1);
        bag.put("Ingredient_Stick", 64);
        Plan arrows = smith.next(null, new Muster(3, 5, 4, true, 8, 1), true, venture -> true);
        assertEquals(Quiver.ARROW, assertInstanceOf(Step.Craft.class, arrows.step()).formula().output());
        assertSame(null, smith.next(null, READY, true, venture -> true));
    }

    @Test
    void unknownRecipesAreNeverPursued() {
        Keysmith ignorant = new Keysmith(new Arcana(common, Map.of()), supplies);
        assertSame(null, ignorant.next(null, READY, true, venture -> true));
    }
}
