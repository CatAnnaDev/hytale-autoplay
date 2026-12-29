package fr.catanna.autoplay.behavior;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.hypixel.hytale.protocol.MovementStates;
import com.hypixel.hytale.server.core.asset.type.item.config.CraftingRecipe;
import fr.catanna.autoplay.combat.Awareness;
import fr.catanna.autoplay.items.Interaction;
import fr.catanna.autoplay.world.Marker;
import fr.catanna.autoplay.world.Self;
import fr.catanna.autoplay.world.Terrain;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import org.joml.Vector3d;
import org.joml.Vector3i;
import org.junit.jupiter.api.Test;

class UnearthTest {
    private static final float TICK = 0.1f;

    private final Self self = new Self(null, null, null, null, new Vector3d(0.5, 64, 0.5), new MovementStates());
    private final List<Vector3i> dug = new ArrayList<>();
    private boolean buried = true;
    private float health = 100;
    private final Awareness senses = (Awareness) Proxy.newProxyInstance(Awareness.class.getClassLoader(),
        new Class<?>[] {Awareness.class}, (proxy, method, arguments) -> health);
    private final FakeNavigation legs = new FakeNavigation() {
        @Override
        public Terrain terrain() {
            return (x, y, z) -> buried || y < 64 ? Terrain.Cell.SOLID : Terrain.Cell.OPEN;
        }
    };
    private final Interaction hands = new Interaction() {
        @Override
        public boolean craft(Self self, CraftingRecipe recipe) {
            return false;
        }

        @Override
        public String dress(Self self) {
            return null;
        }

        @Override
        public boolean eat(float delta, Self self) {
            return false;
        }

        @Override
        public void gather(float delta, Self self, Vector3i block) {
            dug.add(block);
        }
    };
    private final Unearth unearth =
        new Unearth(new Kit(null, null, legs, hands, null, senses, null, silent(Voice.class),
            silent(Marker.class), null, null));

    @Test
    void digsAtItsOwnHeadWhenBuried() {
        assertFalse(unearth.act(TICK, self));
        health -= 20;
        assertTrue(unearth.act(TICK, self));
        assertTrue(unearth.act(TICK, self));
        assertEquals(new Vector3i(0, 65, 0), dug.getFirst());
        buried = false;
        assertFalse(unearth.act(TICK, self));
    }

    @Test
    void ignoresABlockItOnlyBrushes() {
        for (int tick = 0; tick < 50; tick++) {
            assertFalse(unearth.act(TICK, self));
        }
        assertTrue(dug.isEmpty());
    }

    private static <T> T silent(Class<T> type) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, (proxy, method, arguments) -> null));
    }
}
