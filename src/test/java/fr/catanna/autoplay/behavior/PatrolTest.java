package fr.catanna.autoplay.behavior;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PatrolTest {
    @Test
    void alternatesBetweenPatrollingAndOtherWork() {
        Patrol patrol = new Patrol();
        long start = -5;
        assertTrue(patrol.due(start));
        assertTrue(patrol.due(start + Patrol.PATROL_NANOS - 1));
        assertFalse(patrol.due(start + Patrol.PATROL_NANOS));
        assertTrue(patrol.due(start + Patrol.PATROL_NANOS + Patrol.REST_NANOS));
    }
}
