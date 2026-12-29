package fr.catanna.autoplay.behavior;

import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import fr.catanna.autoplay.items.Cargo;
import fr.catanna.autoplay.items.Endurance;
import fr.catanna.autoplay.motion.Navigation;
import fr.catanna.autoplay.world.Self;
import it.unimi.dsi.fastutil.ints.IntSet;
import java.util.List;
import org.joml.Vector3i;

final class Expedition implements Behavior {
    static final double ANYWHERE = Double.POSITIVE_INFINITY;
    private static final double DIG_RANGE = 14;
    private static final double FAR_DIG_RANGE = 45;
    private static final double USEFUL_LEG = 4;
    private static final float LIMIT_SECONDS = 240;
    private static final float SECONDS_PER_STRIKE = 0.7f;
    private static final float DROP_SECONDS = 0.35f;
    private static final long RETRY_NANOS = 8_000_000_000L;
    private static final int MAX_REPLANS = 3;

    private final Kit kit;
    private final Prospector prospector;
    private final Burrow burrow;
    private final Hollow hollow;
    private final Lode lode = new Lode();
    private Vector3i deposit;
    private int depositBlock;
    private IntSet kinds;
    private int required;
    private double legStart;
    private float spent;
    private float allowance;
    private float untilDrops;
    private int replans;
    private long searchedAt = System.nanoTime() - RETRY_NANOS;

    Expedition(Kit kit, Prospector prospector) {
        this.kit = kit;
        this.prospector = prospector;
        burrow = new Burrow(kit);
        hollow = new Hollow(burrow);
    }

    boolean begin(Self self, IntSet able, double range) {
        if (System.nanoTime() - searchedAt < RETRY_NANOS) {
            return false;
        }
        Vector3i found = prospector.survey(self, able, range);
        if (found == null) {
            searchedAt = System.nanoTime();
            return false;
        }
        burrow.drop();
        claim(found, able, "heads for");
        if (away(self) > DIG_RANGE ? travel(self) : dig(self)) {
            return true;
        }
        if (deposit != null) {
            abandon("no way");
        }
        return false;
    }

    boolean closest(Self self, IntSet able, double range, double most) {
        List<Vector3i> near = prospector.deposits(self, able, range);
        Vector3i found = near.isEmpty() ? null : burrow.nearest(self, near, most);
        if (found == null) {
            return false;
        }
        claim(found, able, "digs %d strikes, cheapest of %d ores nearby, for".formatted(burrow.toll(), near.size()));
        return true;
    }

    @Override
    public boolean act(float delta, Self self) {
        if (untilDrops > 0) {
            untilDrops -= delta;
            kit.legs().rest(self);
            return true;
        }
        if (hollow.open()) {
            return collect(delta, self);
        }
        if (deposit == null) {
            return false;
        }
        spent += delta;
        kit.marker().block(self, deposit);
        if (prospector.blockAt(deposit) != depositBlock) {
            if (chain(self)) {
                return true;
            }
            hollow.dig(self, deposit);
            deposit = null;
            untilDrops = DROP_SECONDS;
            kit.legs().stop();
        } else if (spent > allowance) {
            abandon("too long");
        } else if (burrow.active() && burrow.toll() > 0
            && Endurance.strikes(self) < Endurance.wayBack(burrow.toll())) {
            postpone(Endurance.roundTrip(burrow.toll()));
        } else if (prospector.workable(self, deposit) || burrow.beside(self, deposit)) {
            burrow.gather(delta, self, deposit);
        } else if (!burrow.active()) {
            return journey(delta, self);
        } else {
            advance(delta, self);
        }
        return true;
    }

    @Override
    public void interrupt() {
        deposit = null;
        hollow.close();
        lode.clear();
        untilDrops = 0;
    }

    private boolean collect(float delta, Self self) {
        if (hollow.collects(delta, self)) {
            return true;
        }
        hollow.close();
        burrow.drop();
        kit.legs().stop();
        return follow(self);
    }

    private void target(Vector3i block) {
        aim(block);
        burrow.drop();
    }

    private void claim(Vector3i found, IntSet able, String manner) {
        aim(found);
        required = 0;
        kinds = able;
        lode.trace(found, block -> able.contains(prospector.blockAt(block)));
        kit.voice().note("Autoplay %s %s at %d %d %d".formatted(manner,
            BlockType.getAssetMap().getAsset(depositBlock).getId(), found.x, found.y, found.z));
    }

    private void aim(Vector3i block) {
        deposit = block;
        depositBlock = prospector.blockAt(block);
        spent = 0;
        allowance = LIMIT_SECONDS;
        replans = 0;
    }

    private boolean chain(Self self) {
        Vector3i next = lode.next(Prospector.cell(self), block -> kinds.contains(prospector.blockAt(block)) && prospector.safe(block)
            && prospector.workable(self, block));
        if (next != null) {
            target(next);
        }
        return next != null;
    }

    private boolean follow(Self self) {
        Vector3i next = Cargo.free(self) == 0 ? null
            : lode.next(Prospector.cell(self), block -> kinds.contains(prospector.blockAt(block)) && prospector.safe(block));
        if (next == null) {
            return false;
        }
        target(next);
        return prospector.workable(self, next) || dig(self);
    }

    boolean lacksTools(Self self) {
        if (required > 0 && Endurance.strikes(self) >= required) {
            required = 0;
        }
        return required > 0;
    }

    private boolean dig(Self self) {
        if (!burrow.towards(self, deposit)) {
            return false;
        }
        allowance = Math.max(allowance, LIMIT_SECONDS + burrow.toll() * SECONDS_PER_STRIKE);
        int budget = Endurance.roundTrip(burrow.toll());
        int strikes = Endurance.strikes(self);
        kit.voice().note("Budget pioche: %d coups pour %d requis".formatted(strikes, budget));
        if (burrow.toll() == 0 || strikes >= budget) {
            return true;
        }
        if (Endurance.laden(self)) {
            abandon("too deep for the tools");
        } else {
            postpone(budget);
        }
        return false;
    }

    private void postpone(int budget) {
        kit.voice().note("Pioche trop juste, une de secours d'abord");
        required = budget;
        deposit = null;
        burrow.drop();
        kit.legs().stop();
    }

    private boolean travel(Self self) {
        legStart = away(self);
        return kit.legs().head(self.position(), deposit.x, deposit.z);
    }

    private boolean journey(float delta, Self self) {
        if (kit.legs().go(delta, self) == Navigation.Progress.MOVING || !self.settled()) {
            return true;
        }
        double left = away(self);
        if (left <= DIG_RANGE) {
            deposit = null;
            kit.legs().stop();
            return false;
        }
        if (legStart - left > USEFUL_LEG && travel(self) || left < FAR_DIG_RANGE && dig(self)) {
            return true;
        }
        if (deposit != null) {
            abandon("cannot get closer");
        }
        return true;
    }

    private void advance(float delta, Self self) {
        Navigation.Progress progress = burrow.advance(delta, self);
        if (progress != Navigation.Progress.MOVING
            && (++replans > MAX_REPLANS || !burrow.towards(self, deposit))) {
            abandon(progress.name() + " " + burrow.whereabouts(self));
        }
    }

    private void abandon(String reason) {
        kit.voice().note("Autoplay gives up its expedition to %d %d %d, %s".formatted(
            deposit.x, deposit.y, deposit.z, reason));
        prospector.refuse(deposit);
        deposit = null;
        kit.legs().stop();
    }

    private double away(Self self) {
        return Math.hypot(deposit.x + 0.5 - self.position().x(), deposit.z + 0.5 - self.position().z());
    }
}
