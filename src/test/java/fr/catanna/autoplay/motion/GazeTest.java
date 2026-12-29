package fr.catanna.autoplay.motion;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class GazeTest {
    @Test
    void measuresTheAngleBetweenTwoViews() {
        assertEquals(0, Gaze.between(1, 0.3, 1, 0.3), 1e-6);
        assertEquals(Math.PI / 2, Gaze.between(0, 0, Math.PI / 2, 0), 1e-6);
        assertEquals(0, Gaze.between(0, -Math.PI / 2, 2, -Math.PI / 2), 1e-6);
    }
}
