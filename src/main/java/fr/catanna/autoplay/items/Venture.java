package fr.catanna.autoplay.items;

import fr.catanna.autoplay.world.Dimension;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;

public enum Venture {
    BREACH(null, Dimension.BREACH, 2, 4, 24, 6, 10),
    WINDSURF("PortalKey_Windsurf_Valley", Dimension.FRAGMENT, 3, 5, 32, 8, 120),
    TAIGA("PortalKey_Taiga", Dimension.FRAGMENT, 4, 6, 32, 8, 120),
    INCURSION("PortalKey_Goblin_Breach", Dimension.BREACH, 4, 6, 48, 8, 120),
    DEEPWORKS("PortalKey_The_Deepworks", Dimension.DEEPWORKS, 4, 10, 120, 8, 180),
    HEDERA("PortalKey_Hederas_Lair", Dimension.FRAGMENT, 5, 8, 48, 8, 120);

    private static final List<Venture> KEYED = List.of(WINDSURF, TAIGA, INCURSION, DEEPWORKS, HEDERA);
    private static final double FIT = 0.85;

    private final String key;
    private final Dimension dimension;
    private final int tier;
    private final int meals;
    private final int arrows;
    private final int free;
    private final long restNanos;

    Venture(String key, Dimension dimension, int tier, int meals, int arrows, int free, int restMinutes) {
        this.key = key;
        this.dimension = dimension;
        this.tier = tier;
        this.meals = meals;
        this.arrows = arrows;
        this.free = free;
        restNanos = TimeUnit.MINUTES.toNanos(restMinutes);
    }

    public static Venture choose(int worn, Predicate<Venture> available) {
        for (Venture venture : KEYED) {
            if (venture.tier <= worn && available.test(venture)) {
                return venture;
            }
        }
        return null;
    }

    public String key() {
        return key;
    }

    public Dimension dimension() {
        return dimension;
    }

    public int tier() {
        return tier;
    }

    public int meals() {
        return meals;
    }

    public int arrows() {
        return arrows;
    }

    public long restNanos() {
        return restNanos;
    }

    public String lacking(Muster muster) {
        if (muster.tier() < tier) {
            return "une armure plus solide";
        }
        if (muster.vigor() < FIT) {
            return "des forces";
        }
        if (muster.meals() < meals) {
            return (meals - muster.meals()) + " repas";
        }
        if (!muster.bow()) {
            return "un arc";
        }
        if (muster.arrows() < arrows) {
            return (arrows - muster.arrows()) + " fleches";
        }
        return muster.free() < free ? "de la place dans le sac" : null;
    }
}
