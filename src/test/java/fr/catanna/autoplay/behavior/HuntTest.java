package fr.catanna.autoplay.behavior;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.protocol.MovementStates;
import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import fr.catanna.autoplay.combat.Bite;
import fr.catanna.autoplay.combat.Awareness;
import fr.catanna.autoplay.combat.Fauna;
import fr.catanna.autoplay.combat.Foe;
import fr.catanna.autoplay.combat.Prey;
import fr.catanna.autoplay.combat.Prowess;
import fr.catanna.autoplay.items.Plan;
import fr.catanna.autoplay.items.Spoils;
import fr.catanna.autoplay.motion.Navigation;
import fr.catanna.autoplay.motion.PathFinder;
import fr.catanna.autoplay.world.Marker;
import fr.catanna.autoplay.world.Self;
import java.util.List;
import org.joml.Vector3d;
import org.joml.Vector3dc;
import org.joml.Vector3i;
import org.junit.jupiter.api.Test;

class HuntTest {
    private static final float TICK = 0.1f;

    private final Vector3d place = new Vector3d(8, 64, 0);
    private final FakeNavigation legs = new FakeNavigation();
    private final Self self = new Self(null, null, null, null, new Vector3d(0, 64, 0), new MovementStates());
    private List<Foe> foes = List.of();
    private Prey prey = prey(1, 40, false);
    private boolean alive = true;

    private final Awareness senses = new Awareness() {
        @Override
        public List<Foe> watch(float delta, Self self) {
            return foes;
        }

        @Override
        public boolean near(Vector3dc spot, double range) {
            return false;
        }

        @Override
        public Vector3dc locate(Self self, Foe foe) {
            return place;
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
        public void forget() {}

        @Override
        public void mourn(Vector3dc spot) {}
    };

    private final FakeCombat combat = new FakeCombat();

    private final Fauna fauna = new Fauna() {
        @Override
        public List<Prey> graze(Self self, Spoils spoils, MaterialQuantity wanted, double range) {
            return List.of(prey);
        }

        @Override
        public List<Foe> spot(Self self, Spoils spoils, double range) {
            return List.of(prey.foe());
        }

        @Override
        public boolean alive(Self self, Foe foe) {
            return alive;
        }
    };

    private static final Voice SILENCE = new Voice() {
        @Override
        public void say(Self self, String now) {}

        @Override
        public void plan(Self self, Plan plan) {}

        @Override
        public void gauges(Self self, List<String> lines) {}

        @Override
        public void note(String text) {}
    };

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

    private final Kit kit =
        new Kit(null, null, legs, null, null, senses, combat, SILENCE, MARKER, null, null);
    private final Caution caution = new Caution(kit, new Prowess(), new Dread());
    private int leftovers = 3;
    private final Scavenge scavenge = new Scavenge(kit, caution, (delta, self, center) -> leftovers-- > 0);
    private final Hunt hunt = new Hunt(kit, fauna, caution, scavenge);

    private Prey prey(int id, float health, boolean armed) {
        return new Prey(new Foe(new Ref<>(null, id), "Pig", new Vector3d(place), 8, health, health, new Bite(health * 0.15, 0.5), false), armed);
    }

    private boolean begin() {
        return hunt.begin(self, null, null);
    }

    private int ticksUntilIdle(int limit) {
        int ticks = 0;
        while (ticks < limit && hunt.act(TICK, self)) {
            ticks++;
        }
        return ticks;
    }

    @Test
    void chasesStrikesAndWaitsForTheCorpse() {
        assertFalse(hunt.act(TICK, self));
        assertTrue(begin());
        assertTrue(hunt.act(TICK, self));
        assertEquals(0, combat.strikes);
        assertTrue(legs.goal.test(new PathFinder.Step(7, 64, 0)));
        place.set(2, 64, 0);
        assertTrue(hunt.act(TICK, self));
        assertEquals(1, combat.strikes);
        alive = false;
        assertTrue(hunt.act(TICK, self));
        assertFalse(hunt.act(TICK, self));
        assertTrue(scavenge.act(TICK, self));
    }

    private int ticksOfLooting() {
        int ticks = 0;
        while (ticks < 1000 && scavenge.act(TICK, self)) {
            ticks++;
        }
        return ticks;
    }

    private Foe gone(double x) {
        return new Foe(new Ref<>(null), "Rabbit", new Vector3d(x, 64, 0), x, 0, 49, new Bite(0, 1), false);
    }

    @Test
    void collectsEverythingBeforeMovingOn() {
        place.set(1, 64, 0);
        scavenge.expect(self, gone(1));
        int ticks = ticksOfLooting();
        assertTrue(leftovers < 0);
        assertTrue(ticks > 8 && ticks < 20);
        assertFalse(scavenge.act(TICK, self));
    }

    @Test
    void walksToWhatAnArrowKilledFarAway() {
        place.set(28, 64, 0);
        scavenge.expect(self, gone(28));
        assertTrue(scavenge.act(TICK, self));
        assertEquals(3, leftovers);
        self.states().onGround = true;
        legs.progress = Navigation.Progress.STUCK;
        int ticks = ticksOfLooting();
        assertTrue(ticks > 30 && ticks < 60);
    }

    @Test
    void leavesLootAloneWhileItWouldKillAndComesBackAfter() {
        place.set(10, 64, 0);
        scavenge.expect(self, gone(10));
        foes = List.of(new Foe(new Ref<>(null, 9), "Bear", new Vector3d(9, 64, 0), 9, 200, 200, new Bite(30, 0.5), false));
        assertFalse(scavenge.act(TICK, self));
        foes = List.of();
        assertTrue(scavenge.act(TICK, self));
    }

    @Test
    void anInterruptionDoesNotForgetTheLoot() {
        place.set(10, 64, 0);
        scavenge.expect(self, gone(10));
        assertTrue(scavenge.act(TICK, self));
        scavenge.interrupt();
        assertTrue(scavenge.act(TICK, self));
    }

    @Test
    void givesUpOnWhatItNeverCatchesAndRemembers() {
        assertTrue(begin());
        assertTrue(ticksUntilIdle(1000) < 200);
        assertTrue(begin());
        assertTrue(ticksUntilIdle(1000) < 200);
        assertFalse(begin());
        prey = prey(2, 40, false);
        assertTrue(begin());
    }

    @Test
    void keepsGoingWhileTheDetourMovesItForward() {
        place.set(40, 64, 0);
        assertTrue(begin());
        int ticks = ticksUntilIdle(1000);
        assertTrue(ticks > 400 && ticks < 700);
    }

    @Test
    void leavesAloneWhatItCannotBeat() {
        prey = prey(1, 200, true);
        assertFalse(begin());
        prey = prey(1, 200, false);
        assertTrue(begin());
    }

    @Test
    void avoidsPreySurroundedByMonsters() {
        foes = List.of(new Foe(new Ref<>(null, 9), "Bear", new Vector3d(9, 64, 0), 9, 200, 200, new Bite(30, 0.5), false));
        assertFalse(begin());
    }

    @Test
    void ignoresWhatNobodyCouldNotice() {
        prey = new Prey(new Foe(new Ref<>(null, 3), "Pig", new Vector3d(8, 60, 0), 9, 40, 40, new Bite(6, 0.5), false), false);
        assertFalse(begin());
    }

    @Test
    void losesInterestWhenThePreyVanishesFromSight() {
        assertTrue(begin());
        place.set(20, 50, 0);
        int ticks = ticksUntilIdle(1000);
        assertTrue(ticks >= 38 && ticks < 50);
        assertEquals(0, combat.strikes);
    }

    @Test
    void neverStrikesThroughTheGround() {
        assertTrue(begin());
        place.set(1, 62, 0);
        assertTrue(hunt.act(TICK, self));
        assertEquals(0, combat.strikes);
    }

    @Test
    void interruptionForgetsThePrey() {
        assertTrue(begin());
        hunt.interrupt();
        assertFalse(hunt.act(TICK, self));
    }
}
