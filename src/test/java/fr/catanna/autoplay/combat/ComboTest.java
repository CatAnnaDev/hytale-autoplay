package fr.catanna.autoplay.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import org.junit.jupiter.api.Test;

class ComboTest {
    private static Object2IntMap<String> chain(int... steps) {
        Object2IntMap<String> chain = new Object2IntOpenHashMap<>();
        for (int index = 0; index < steps.length; index++) {
            chain.put("chain" + index, steps[index]);
        }
        return chain;
    }

    @Test
    void anUnnamedChainIsFollowedToo() {
        assertEquals(3, Combo.step(chain(), chain(3)));
        assertEquals(1, Combo.step(chain(1), chain(3)));
    }

    @Test
    void severalChainsAtOnceTellNothing() {
        assertEquals(Combo.UNKNOWN, Combo.step(chain(1, 2), chain()));
        assertEquals(Combo.UNKNOWN, Combo.step(chain(), chain()));
    }
}
