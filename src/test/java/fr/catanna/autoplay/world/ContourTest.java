package fr.catanna.autoplay.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import org.joml.Vector3i;
import org.junit.jupiter.api.Test;

class ContourTest {
    private static int length(List<Contour.Edge> edges) {
        return edges.stream().mapToInt(edge -> edge.to().x - edge.from().x + edge.to().y - edge.from().y
            + edge.to().z - edge.from().z).sum();
    }

    @Test
    void aSingleBlockIsACube() {
        List<Contour.Edge> edges = Contour.of(Set.of(new Vector3i(3, 4, -5)));
        assertEquals(12, edges.size());
        assertEquals(12, length(edges));
    }

    @Test
    void aWallIsOneBoxWithoutInnerLines() {
        List<Contour.Edge> edges = Contour.of(Set.of(new Vector3i(0, 0, 0), new Vector3i(1, 0, 0),
            new Vector3i(0, 1, 0), new Vector3i(1, 1, 0)));
        assertEquals(12, edges.size());
        assertEquals(20, length(edges));
    }

    @Test
    void anInnerCornerIsDrawn() {
        List<Contour.Edge> edges = Contour.of(Set.of(new Vector3i(0, 0, 0), new Vector3i(1, 0, 0), new Vector3i(0, 0, 1)));
        assertTrue(edges.contains(new Contour.Edge(new Vector3i(1, 0, 1), new Vector3i(1, 1, 1))));
    }

    @Test
    void nothingHasNoOutline() {
        assertTrue(Contour.of(List.of()).isEmpty());
    }
}
