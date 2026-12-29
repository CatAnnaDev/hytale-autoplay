package fr.catanna.autoplay.behavior;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import fr.catanna.autoplay.items.Step;
import java.util.List;
import org.junit.jupiter.api.Test;

class GroundTest {
    private static final long SECOND = 1_000_000_000L;
    private static final long THOUGHT = SECOND / 2;
    private static final String VENOM = "Ingredient_Sac_Venom";
    private static final String HEAVY = "Ingredient_Hide_Heavy";
    private static final String LIGHT = "Ingredient_Hide_Light";

    private final Ground ground = new Ground();
    private long now = -7 * SECOND;

    private static MaterialQuantity item(String id, int quantity) {
        return new MaterialQuantity(id, null, null, quantity, null);
    }

    private void settle() {
        ground.aim(item(VENOM, 10));
        ground.arrive(1240, 1400, now);
    }

    private boolean seek(int seconds, int missing) {
        boolean held = true;
        for (long end = now + seconds * SECOND; now < end && held; now += THOUGHT) {
            held = ground.holds(missing == 0 ? List.of() : List.of(item(VENOM, missing)), now);
        }
        return held;
    }

    @Test
    void replaysTheHourOfShuttlingAsASingleStay() {
        settle();
        int missing = 10;
        int voyages = 1;
        for (int kill = 0; kill < 10; kill++) {
            assertTrue(seek(100, missing));
            now += 77 * SECOND;
            assertTrue(seek(60, missing));
            now += 40 * SECOND;
            missing--;
            voyages += ground.settled() ? 0 : 1;
        }
        assertTrue(now > 36 * 60 * SECOND);
        assertEquals(1, voyages);
        assertFalse(seek(1, missing));
        assertFalse(ground.spent(VENOM, now));
    }

    @Test
    void healingAndFightingNeverCountAsSearching() {
        settle();
        assertTrue(seek(200, 3));
        now += 1000 * SECOND;
        assertTrue(seek(90, 3));
    }

    @Test
    void leavesOnlyAfterARealSearchThenLetsTheGroundRest() {
        settle();
        assertTrue(seek(295, 3));
        assertFalse(seek(10, 3));
        assertTrue(ground.spent(VENOM, now));
        assertFalse(ground.spent(HEAVY, now));
        assertFalse(ground.spent(VENOM, now + Ground.REST_NANOS));
    }

    @Test
    void nothingHoldsBeforeTheArrival() {
        ground.aim(item(VENOM, 3));
        assertFalse(ground.holds(List.of(item(VENOM, 3)), now));
    }

    @Test
    void oneTripCoversTheWholeTierAndWhatElseLivesThere() {
        Step.Hunt chase = new Step.Hunt(item(VENOM, 4), 3);
        List<MaterialQuantity> needs = List.of(item(VENOM, 9), item(HEAVY, 10), item(LIGHT, 24));
        MaterialQuantity goal = Quarry.total(chase, needs, 1);
        assertEquals(10, goal.getQuantity());
        List<MaterialQuantity> wanted = Quarry.wanted(goal, needs, 1, game -> LIGHT.equals(game.getItemId()));
        assertEquals(List.of(VENOM, LIGHT), wanted.stream().map(MaterialQuantity::getItemId).toList());
        assertEquals(9, wanted.getFirst().getQuantity());
        assertEquals(1, Quarry.wanted(goal, needs, 10, game -> LIGHT.equals(game.getItemId())).size());
    }
}
