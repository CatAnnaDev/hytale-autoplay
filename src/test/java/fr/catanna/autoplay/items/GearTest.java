package fr.catanna.autoplay.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.hypixel.hytale.server.core.asset.type.item.config.ItemToolSpec;
import org.junit.jupiter.api.Test;

class GearTest {
    private static final ItemToolSpec[] IRON = {new ItemToolSpec("Rocks", 0.5f, 3), new ItemToolSpec("OreIron", 0.25f, 0)};
    private static final ItemToolSpec[] ONYXIUM = {new ItemToolSpec("OreIron", 1, 0), new ItemToolSpec("Rocks", 1, 6)};

    @Test
    void aBetterToolReplacesAWeakerOneWhateverItsName() {
        assertTrue(Gear.covers(ONYXIUM, IRON));
        assertFalse(Gear.covers(IRON, ONYXIUM));
        assertFalse(Gear.covers(new ItemToolSpec[] {IRON[0]}, IRON));
        assertFalse(Gear.covers(ONYXIUM, new ItemToolSpec[0]));
    }

    @Test
    void healthAndResistanceBothCount() {
        assertTrue(Gear.endurance(17, 0.09) > Gear.endurance(9, 0.0648));
        assertTrue(Gear.endurance(24, 0.144) > Gear.endurance(17, 0.09));
    }

    @Test
    void comparesToolsOfTheSameFamily() {
        assertEquals("Tool_Pickaxe_", Gear.family("Tool_Pickaxe_Mithril"));
    }

    @Test
    void prefersTheHigherLevelOnlyBetweenEqualPieces() {
        double thorium = Gear.endurance(22, 0.1152);
        assertTrue(Gear.ranked(thorium, 35) > Gear.ranked(thorium, 30));
        assertTrue(Gear.ranked(Gear.endurance(24, 0.144), 1) > Gear.ranked(thorium, 60));
    }
}
