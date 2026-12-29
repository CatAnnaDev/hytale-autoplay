package fr.catanna.autoplay.world;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.hypixel.hytale.math.shape.Box;
import org.joml.Vector3i;
import org.junit.jupiter.api.Test;

class TreadsTest {
    private static final Vector3i HERE = new Vector3i();
    private static final Box[] CUBE = {new Box(0, 0, 0, 1, 1, 1)};
    private static final Box[] SLAB = {new Box(0, 0, 0, 1, 0.5, 1)};
    private static final Box[] STAIRS = {new Box(0, 0, 0, 1, 0.5, 1), new Box(0, 0.5, 0, 1, 1, 0.5)};

    @Test
    void aSlabIsWalkedOnto() {
        assertTrue(Treads.strolls(SLAB, HERE, 0, 1, 0));
    }

    @Test
    void aCubeIsJumped() {
        assertFalse(Treads.strolls(CUBE, HERE, 0, 1, 0));
    }

    @Test
    void aCubeIsWalkedOntoFromASlab() {
        assertTrue(Treads.strolls(CUBE, HERE, 0.5, 1, 0));
    }

    @Test
    void stairsAreWalkedFromTheirFootOnly() {
        assertTrue(Treads.strolls(STAIRS, HERE, 0, 0, -1));
        assertFalse(Treads.strolls(STAIRS, HERE, 0, 0, 1));
        assertFalse(Treads.strolls(STAIRS, HERE, 0, 1, 0));
    }

    @Test
    void theNextFlightStartsFromTheTopOfTheLast() {
        assertTrue(Treads.strolls(STAIRS, HERE, 0, 0.1, -1));
        assertFalse(Treads.strolls(STAIRS, HERE, -0.5, 0, -1));
    }

    @Test
    void aThinLeafLeavesTheWayClear() {
        Box[] leaf = {new Box(0, 0, -0.5, 0.1, 2, 0.5)};
        assertTrue(Treads.clear(leaf, HERE));
        assertTrue(Treads.clear(leaf, new Vector3i(0, 1, -1)));
    }

    @Test
    void aLargeDoorIsCrossedOnItsFreeSide() {
        Box[] leaf = {new Box(0, 0, 0.5, 0.3, 4, 2.5)};
        assertFalse(Treads.clear(leaf, HERE));
        assertFalse(Treads.clear(leaf, new Vector3i(0, 1, 1)));
        assertTrue(Treads.clear(leaf, new Vector3i(1, 0, 0)));
    }

    @Test
    void aSillIsSteppedOverButALintelBlocks() {
        Box[] frame = {new Box(0.4, 0, 0.25, 2.6, 0.4, 0.75), new Box(0, 1.5, 0.25, 1, 2, 0.75)};
        assertTrue(Treads.clear(frame, HERE));
        assertFalse(Treads.clear(frame, new Vector3i(0, 1, 0)));
    }

    @Test
    void onlyAWideTopCarriesThePlayer() {
        Box ladder = new Box(0, 0, 0, 1, 1, 0.15);
        Box table = new Box(-0.9, 0, 0, 0.9, 1, 0.95);
        assertTrue(Treads.carries(CUBE, CUBE[0]));
        assertTrue(Treads.carries(STAIRS, CUBE[0]));
        assertTrue(Treads.carries(new Box[] {table}, table));
        assertFalse(Treads.carries(new Box[] {ladder}, ladder));
    }
}
