package fr.catanna.autoplay.behavior;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.protocol.MovementStates;
import com.hypixel.hytale.server.core.asset.type.item.config.CraftingRecipe;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import fr.catanna.autoplay.combat.Awareness;
import fr.catanna.autoplay.combat.Bite;
import fr.catanna.autoplay.combat.Foe;
import fr.catanna.autoplay.combat.Prowess;
import fr.catanna.autoplay.items.Ailments;
import fr.catanna.autoplay.items.Interaction;
import fr.catanna.autoplay.items.Plan;
import fr.catanna.autoplay.items.Scene;
import fr.catanna.autoplay.motion.PathFinder;
import fr.catanna.autoplay.world.Marker;
import fr.catanna.autoplay.world.Self;
import fr.catanna.autoplay.world.Terrain;
import java.util.ArrayList;
import java.util.List;
import org.joml.Vector3d;
import org.joml.Vector3dc;
import org.joml.Vector3i;
import org.junit.jupiter.api.Test;

class DramTest {
    private static final class Senses implements Awareness {
        List<Foe> foes = List.of();

        @Override
        public List<Foe> watch(float delta, Self self) {
            return foes;
        }

        @Override
        public boolean near(Vector3dc place, double range) {
            return foes.stream().anyMatch(foe -> foe.position().distance(place) < range);
        }

        @Override
        public Vector3dc locate(Self self, Foe foe) {
            return foe.position();
        }

        @Override
        public float health(Self self) {
            return 100;
        }

        @Override
        public float vigor(Self self) {
            return 1;
        }

        @Override
        public void mourn(Vector3dc place) {}

        @Override
        public void forget() {}
    }

    private static final class Pocket implements Interaction {
        String flask;
        Scene seen;

        @Override
        public boolean craft(Self self, CraftingRecipe recipe) {
            return false;
        }

        @Override
        public String dress(Self self) {
            return null;
        }

        @Override
        public boolean eat(float delta, Self self) {
            return false;
        }

        @Override
        public String drink(float delta, Self self, Scene scene) {
            seen = scene;
            return flask;
        }

        @Override
        public void gather(float delta, Self self, Vector3i block) {}
    }

    private static final class Diary implements Voice {
        final List<String> said = new ArrayList<>();

        @Override
        public void say(Self self, String now) {
            said.add(now);
        }

        @Override
        public void plan(Self self, Plan plan) {}

        @Override
        public void gauges(Self self, List<String> lines) {}

        @Override
        public void note(String text) {}
    }

    private static final Marker MARKER = new Marker() {
        @Override
        public void block(Self self, Vector3i block) {}

        @Override
        public void entity(Self self, Ref<EntityStore> entity, boolean hostile) {}

        @Override
        public void creature(Self self, Ref<EntityStore> creature, String label) {}

        @Override
        public void deposits(Self self, List<Vector3i> places, float seconds) {}
    };

    private final FakeNavigation legs = new FakeNavigation();
    private final FakeCombat combat = new FakeCombat();
    private final Senses senses = new Senses();
    private final Pocket pocket = new Pocket();
    private final Diary diary = new Diary();
    private final Kit kit = new Kit(null, null, legs, pocket, null, senses, combat, diary, MARKER, null, null);
    private final Self self = new Self(null, null, null, null, new Vector3d(0, 64, 0), new MovementStates());
    private final Survival survival = new Survival(kit, new Prowess());

    private static Foe foe(double distance, float health, double reach) {
        return new Foe(null, "test", new Vector3d(distance, 64, 0), distance, health, health,
            new Bite(health * 0.15, 0.5, 0, reach), true);
    }

    @Test
    void drinkingNeverStopsAnEscape() {
        senses.foes = List.of(foe(10, 200, 2.5));
        survival.act(0.03f, self);
        int stops = legs.stops;
        pocket.flask = "Potion_Health";
        assertTrue(survival.act(0.03f, self));
        assertEquals(stops, legs.stops);
        assertNotNull(legs.goal);
        assertTrue(pocket.seen.fleeing());
    }

    @Test
    void drinkingReplacesBlowsInAFight() {
        senses.foes = List.of(foe(2, 30, 2.5));
        pocket.flask = "Potion_Health_Lesser";
        survival.act(0.03f, self);
        survival.act(0.03f, self);
        assertEquals(0, combat.strikes);
        assertEquals(1, diary.said.stream().filter("Boit Potion Health Lesser"::equals).count());
        pocket.flask = null;
        survival.act(0.03f, self);
        assertEquals(1, combat.strikes);
    }

    @Test
    void sceneSumsOnlyWhatHunts() {
        Foe idle = new Foe(null, "idle", new Vector3d(1, 64, 0), 1, 500, 500, new Bite(50, 1), false);
        Scene scene = new Dram(kit).scene(self, List.of(idle, foe(8, 100, 2.5), foe(12, 100, 20)), false);
        assertEquals(8, scene.gap(), 1e-9);
        assertEquals(60, scene.pressure(), 1e-9);
        assertTrue(scene.shot());
        assertTrue(scene.formidable());
    }

    @Test
    void runsToWaterOnlyWhenItSavesEnough() {
        Terrain pond = (x, y, z) -> y < 0 ? Terrain.Cell.SOLID : x == 4 && y == 0 ? Terrain.Cell.WATER : Terrain.Cell.OPEN;
        PathFinder.Step here = new PathFinder.Step(0, 0, 0);
        assertEquals(new PathFinder.Step(1, 0, 0), Quench.nearest(pond, here, burning("Lava_Burn", 5)));
        assertNull(Quench.nearest(pond, here, burning("Burn", 2)));
    }

    @Test
    void neverCrossesLavaToReachWater() {
        Terrain moat = (x, y, z) -> y < 0 ? Terrain.Cell.SOLID : x == 4 && y == 0 ? Terrain.Cell.WATER
            : x == 2 ? Terrain.Cell.DANGER : Terrain.Cell.OPEN;
        assertNull(Quench.nearest(moat, new PathFinder.Step(0, 0, 0), burning("Lava_Burn", 5)));
        assertFalse(Quench.nearest((x, y, z) -> y < 0 ? Terrain.Cell.SOLID : Terrain.Cell.WATER,
            new PathFinder.Step(0, 0, 0), burning("Lava_Burn", 5)) == null);
    }

    private static Ailments burning(String effect, double seconds) {
        double blaze = effect.equals("Burn") ? 5 : 10;
        return new Ailments(0, blaze, seconds, 0, false);
    }
}
