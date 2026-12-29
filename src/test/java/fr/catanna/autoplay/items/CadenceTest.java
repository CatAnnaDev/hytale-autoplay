package fr.catanna.autoplay.items;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class CadenceTest {
    @Test
    void aSwingLastsAtLeastAsLongAsTheGamePlaysIt() {
        assertEquals(0.35f, Cadence.rhythm(0.35f, 0.25, 1));
        assertEquals(0.683f, Cadence.rhythm(0.35f, 0.683, 1), 1e-6);
        assertEquals(0.4f, Cadence.rhythm(0.35f, 1.2, 3), 1e-6);
    }
}
