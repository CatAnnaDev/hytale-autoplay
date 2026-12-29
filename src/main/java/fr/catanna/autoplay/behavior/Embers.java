package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.items.Formula;
import fr.catanna.autoplay.world.Hoard;
import java.util.List;

final class Embers {
    private static final double NANOS_PER_MILLI = 1e6;

    private Embers() {}

    static Kiln kindle(Kit kit) {
        return new Kiln(firings -> {
            long offset = System.currentTimeMillis() - (long) (System.nanoTime() / NANOS_PER_MILLI);
            kit.records().hoard().cook(firings.stream().map(firing -> new Hoard.Cooking(firing.site(),
                firing.formula().output(), firing.times(), offset + (long) (firing.readyAt() / NANOS_PER_MILLI))).toList());
        });
    }

    static void rekindle(Kit kit, Kiln kiln) {
        for (Hoard.Cooking cooking : List.copyOf(kit.records().hoard().cookings())) {
            Formula formula = kit.shared().almanac().join().formula(cooking.output());
            if (formula != null && formula.smelts() && !kiln.holds(cooking.site())) {
                kiln.fire(cooking.site(), formula, cooking.times(),
                    Math.max(0, (cooking.readyAt() - System.currentTimeMillis()) / 1000f), System.nanoTime());
            }
        }
    }
}
