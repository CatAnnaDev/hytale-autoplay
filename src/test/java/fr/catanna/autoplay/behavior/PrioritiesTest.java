package fr.catanna.autoplay.behavior;

import static org.junit.jupiter.api.Assertions.assertEquals;

import fr.catanna.autoplay.world.Self;
import java.util.List;
import fr.catanna.autoplay.world.Self;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

class PrioritiesTest {
    private static final Self SELF = new Self(null, null, null, null, new Vector3d(), null);

    private static final class Probe implements Behavior {
        boolean willing;
        int acted;
        int interrupted;
        boolean patient;
        boolean brief;

        @Override
        public boolean brief() {
            return brief;
        }

        @Override
        public boolean patient() {
            return patient;
        }

        @Override
        public boolean act(float delta, Self self) {
            acted += willing ? 1 : 0;
            return willing;
        }

        @Override
        public void interrupt() {
            interrupted++;
        }
    }

    private final Probe urgent = new Probe();
    private final Probe routine = new Probe();
    private final Priorities priorities = new Priorities(List.of(urgent, routine), self -> 0, null);

    @Test
    void urgentBehaviorPreemptsRoutine() {
        routine.willing = true;
        priorities.act(0.03f, SELF);
        urgent.willing = true;
        priorities.act(0.03f, SELF);
        assertEquals(1, routine.acted);
        assertEquals(1, urgent.acted);
        assertEquals(1, routine.interrupted);
    }

    @Test
    void finishedBehaviorIsNotInterrupted() {
        urgent.willing = true;
        priorities.act(0.03f, SELF);
        urgent.willing = false;
        routine.willing = true;
        priorities.act(0.03f, SELF);
        assertEquals(1, routine.acted);
        assertEquals(0, urgent.interrupted);
    }

    @Test
    void patientBehaviorIsNeverCalledStalled() {
        urgent.willing = true;
        urgent.patient = true;
        for (int second = 0; second < 200; second++) {
            priorities.act(1, SELF);
        }
        assertEquals(200, urgent.acted);
        assertEquals(0, urgent.interrupted);
    }

    @Test
    void briefBehaviorPausesWithoutInterrupting() {
        routine.willing = true;
        priorities.act(0.03f, SELF);
        urgent.brief = true;
        urgent.willing = true;
        priorities.act(0.03f, SELF);
        urgent.willing = false;
        priorities.act(0.03f, SELF);
        assertEquals(1, urgent.acted);
        assertEquals(2, routine.acted);
        assertEquals(0, routine.interrupted);
    }
}
