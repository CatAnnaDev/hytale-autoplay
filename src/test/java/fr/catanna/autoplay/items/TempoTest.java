package fr.catanna.autoplay.items;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class TempoTest {
    @Test
    void parallelBranchesOverlapInsteadOfAddingUp() {
        Tempo toad = new Tempo();
        toad.enter(true, 0);
        toad.branch("leap");
        toad.pass(0.417);
        toad.leap();
        toad.pass(0.8);
        toad.branch("horns");
        assertEquals(Tempo.NEVER, toad.leapt());
        toad.pass(0.417);
        toad.pass(0.417);
        toad.enter(false, 0.417);
        assertEquals(0.537, toad.blow(), 1e-9);
        toad.leave();
        toad.leave();
        assertEquals(1.217, toad.seconds(), 1e-9);
    }

    @Test
    void stepsOfOneBranchFollowEachOther() {
        Tempo serial = new Tempo();
        serial.enter(true, 0);
        serial.branch("only");
        serial.pass(1);
        serial.branch("only");
        serial.pass(0.5);
        serial.leave();
        assertEquals(1.5, serial.seconds(), 1e-9);
        assertEquals(1.5, serial.blow(), 1e-9);
    }
}
