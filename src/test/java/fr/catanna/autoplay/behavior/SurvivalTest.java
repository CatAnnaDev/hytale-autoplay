package fr.catanna.autoplay.behavior;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.hypixel.hytale.protocol.MovementStates;
import fr.catanna.autoplay.combat.Bite;
import fr.catanna.autoplay.combat.Awareness;
import fr.catanna.autoplay.combat.Foe;
import fr.catanna.autoplay.combat.Prowess;
import fr.catanna.autoplay.items.Plan;
import fr.catanna.autoplay.motion.Navigation;
import fr.catanna.autoplay.motion.PathFinder;
import fr.catanna.autoplay.world.Marker;
import fr.catanna.autoplay.world.Self;
import java.util.List;
import org.joml.Vector3d;
import org.joml.Vector3dc;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import org.joml.Vector3i;
import org.junit.jupiter.api.Test;

class SurvivalTest {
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

    private static final class FakeSenses implements Awareness {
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
        public void forget() {
            foes = List.of();
        }
    }

    private static final class SilentVoice implements Voice {
        @Override
        public void say(Self self, String next) {}

        @Override
        public void plan(Self self, Plan plan) {}

        @Override
        public void gauges(Self self, List<String> lines) {}

        @Override
        public void note(String text) {}
    }

    private final FakeNavigation legs = new FakeNavigation();
    private final FakeSenses senses = new FakeSenses();
    private final FakeCombat combat = new FakeCombat();
    private final Kit kit = new Kit(null, null, legs, null, null, senses, combat, new SilentVoice(), MARKER, null, null);
    private final Self self = new Self(null, null, null, null, new Vector3d(0, 64, 0), grounded());
    private final Survival survival = new Survival(kit, new Prowess());

    private static MovementStates grounded() {
        MovementStates states = new MovementStates();
        states.onGround = true;
        return states;
    }

    private static Foe foe(double distance, float health, boolean hunting) {
        return new Foe(null, "test", new Vector3d(distance, 64, 0), distance, health, health, new Bite(health * 0.15, 0.5), hunting);
    }

    @Test
    void leavesControlWhenCalm() {
        assertFalse(survival.act(0.03f, self));
    }

    @Test
    void runsAwayFromWhatItCannotBeat() {
        senses.foes = List.of(foe(10, 200, true));
        assertTrue(survival.act(0.03f, self));
        assertEquals(1, legs.avoided);
        assertFalse(legs.goal.test(new PathFinder.Step(0, 64, 0)));
        assertTrue(legs.goal.test(new PathFinder.Step(-20, 64, 0)));
    }

    @Test
    void chasesThenStrikes() {
        senses.foes = List.of(foe(8, 30, true));
        assertTrue(survival.act(0.03f, self));
        assertEquals(0, combat.strikes);
        assertTrue(legs.goal.test(new PathFinder.Step(7, 64, 0)));
        senses.foes = List.of(foe(2, 30, true));
        assertTrue(survival.act(0.03f, self));
        assertEquals(1, combat.strikes);
        assertTrue(legs.faced > 0);
    }

    @Test
    void wanderChangesHeadingWhenStuck() {
        legs.progress = Navigation.Progress.STUCK;
        assertTrue(new Wander(kit).act(0.03f, self));
        assertEquals(1, legs.roams);
        assertEquals(1, legs.avoided);
        assertEquals(1, legs.stops);
    }
}
