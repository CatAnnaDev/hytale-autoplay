package fr.catanna.autoplay.behavior;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import fr.catanna.autoplay.items.Almanac;
import fr.catanna.autoplay.items.Keysmith;
import fr.catanna.autoplay.items.Lore;
import fr.catanna.autoplay.items.Memoirs;
import fr.catanna.autoplay.items.Muster;
import fr.catanna.autoplay.items.Plan;
import fr.catanna.autoplay.items.Supplies;
import fr.catanna.autoplay.items.Venture;
import fr.catanna.autoplay.world.Self;
import java.util.EnumMap;
import java.util.Map;
import org.joml.Vector3i;

final class Adventures {
    private static final long SURVEY_NANOS = 15_000_000_000L;

    private final Kit kit;
    private final Breach breach;
    private final Summons summons;
    private final Map<Venture, Long> visited = new EnumMap<>(Venture.class);
    private Lore lore;
    private int memories;
    private Vector3i pad;
    private long surveyedAt = System.nanoTime() - SURVEY_NANOS;

    Adventures(Kit kit, Breach breach, Summons summons) {
        this.kit = kit;
        this.breach = breach;
        this.summons = summons;
    }

    Plan consider(Self self, Almanac almanac, Supplies supplies, Plan routine) {
        int level = Memoirs.level(self);
        if (lore == null || memories != level) {
            lore = Keysmith.lore(almanac, level);
            memories = level;
        }
        return new Keysmith(lore, supplies).next(routine, muster(self), pad(self) != null, this::rested);
    }

    boolean depart(Self self, Supplies bag) {
        Muster muster = muster(self);
        Venture venture = Venture.choose(muster.tier(), choice -> rested(choice)
            && bag.count(new MaterialQuantity(choice.key(), null, null, 1, null)) > 0);
        if (venture == null || pad(self) == null || venture.lacking(muster) != null) {
            return false;
        }
        visited.put(venture, System.nanoTime());
        summons.begin(self, venture, pad);
        return true;
    }

    boolean raid(Self self) {
        return breach.begin(self);
    }

    private boolean rested(Venture venture) {
        Long last = visited.get(venture);
        return last == null || System.nanoTime() - last > venture.restNanos();
    }

    private Muster muster(Self self) {
        return Muster.of(self, kit.threats().vigor(self));
    }

    private Vector3i pad(Self self) {
        long now = System.nanoTime();
        if (now - surveyedAt > SURVEY_NANOS) {
            surveyedAt = now;
            pad = summons.pad(self);
        }
        return pad;
    }
}
