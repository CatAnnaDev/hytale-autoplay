package fr.catanna.autoplay.behavior;

import static org.junit.jupiter.api.Assertions.assertEquals;

import fr.catanna.autoplay.world.Blueprint;
import fr.catanna.autoplay.world.Blueprint.Piece;
import fr.catanna.autoplay.world.Terrain;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.joml.Vector3i;
import org.junit.jupiter.api.Test;

class DraftTest {
    private static final Vector3i LAID = new Vector3i(0, 0, 0);
    private static final Vector3i BURIED = new Vector3i(1, 0, 0);
    private static final Vector3i EMPTY = new Vector3i(2, 0, 0);
    private static final Vector3i INSIDE = new Vector3i(1, 1, 0);
    private static final Vector3i PROP = new Vector3i(5, 0, 0);

    private final Set<Vector3i> solid = Set.of(LAID, BURIED, INSIDE, PROP);
    private final Terrain terrain =
        (x, y, z) -> solid.contains(new Vector3i(x, y, z)) ? Terrain.Cell.SOLID : Terrain.Cell.OPEN;
    private final Grounds site = new Grounds() {
        @Override
        public Ground at(Vector3i cell) {
            return solid.contains(cell) ? Ground.LOOSE : Ground.FREE;
        }

        @Override
        public boolean matches(Piece piece) {
            return piece.cell().equals(LAID);
        }

        @Override
        public boolean relic(Vector3i cell) {
            return false;
        }

        @Override
        public boolean bears(Vector3i cell) {
            return false;
        }

        @Override
        public boolean rests(Piece piece) {
            return true;
        }

        @Override
        public boolean supplied(String item) {
            return true;
        }

        @Override
        public int bricks() {
            return 0;
        }
    };
    private final Blueprint plan = new Blueprint("hut",
        List.of(piece(LAID), piece(BURIED), piece(EMPTY)), Set.of(INSIDE), List.of());

    private static Piece piece(Vector3i cell) {
        return new Piece(cell, "Rock_Stone", 0, List.of());
    }

    private Draft draft(boolean repairing) {
        return new Draft(terrain, site, plan, Set.of(PROP), repairing);
    }

    private Foreman foreman(boolean repairing) {
        return new Foreman(terrain, site, plan, Set.of(PROP), repairing);
    }

    @Test
    void onlyWhatIsNotLaidIsShown() {
        assertEquals(Set.of(BURIED, EMPTY), new HashSet<>(draft(false).missing(foreman(false))));
    }

    @Test
    void theGroundInTheWayAndTheScaffoldingAreDug() {
        assertEquals(Set.of(BURIED, INSIDE, PROP), draft(false).clearing(foreman(false)));
    }

    @Test
    void aFinishedHouseKeepsItsFurnishedInside() {
        assertEquals(Set.of(BURIED, PROP), draft(true).clearing(foreman(true)));
    }
}
