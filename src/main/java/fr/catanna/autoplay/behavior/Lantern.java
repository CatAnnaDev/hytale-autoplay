package fr.catanna.autoplay.behavior;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import fr.catanna.autoplay.items.Almanac;
import fr.catanna.autoplay.items.Formula;
import fr.catanna.autoplay.items.Masonry;
import fr.catanna.autoplay.items.Satchel;
import fr.catanna.autoplay.items.Step;
import fr.catanna.autoplay.items.Tools;
import fr.catanna.autoplay.world.Daylight;
import fr.catanna.autoplay.world.Self;
import fr.catanna.autoplay.world.Terrain;
import it.unimi.dsi.fastutil.ints.IntSet;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import org.joml.Vector3i;

final class Lantern implements Behavior {
    static final String TORCH = "Furniture_Crude_Torch";
    private static final float PERIOD_SECONDS = 0.5f;
    private static final float PLACE_SECONDS = 0.4f;
    private static final float LIMIT_SECONDS = 3;
    private static final int DIM = 3;
    private static final double SPACING = 7;
    private static final double BLIND_SPACING = 10;
    private static final int REMEMBERED = 32;
    private static final int PROVISION = 8;
    private static final int MAX_SEARCHES = 16;
    private static final long SEARCH_PAUSE_NANOS = 300_000_000_000L;
    private static final long GLANCE_PAUSE_NANOS = 15_000_000_000L;
    private static final MaterialQuantity LIGHT = new MaterialQuantity(TORCH, null, null, 1, null);
    private static final int[][] SIDES = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    private final Kit kit;
    private final Harvest harvest;
    private final Deque<Vector3i> placed = new ArrayDeque<>();
    private final Poise poise;
    private Vector3i spot;
    private float spent;
    private float untilLook;
    private int searches;
    private long searchAt = System.nanoTime();

    Lantern(Kit kit, Harvest harvest) {
        this.kit = kit;
        this.harvest = harvest;
        poise = new Poise(kit, PLACE_SECONDS);
    }

    static boolean due(int lamps, double nearest) {
        return lamps == Daylight.UNKNOWN ? nearest >= BLIND_SPACING : lamps <= DIM && nearest >= SPACING;
    }

    @Override
    public boolean act(float delta, Self self) {
        if (spot != null) {
            return light(delta, self);
        }
        untilLook -= delta;
        if (untilLook > 0 || !self.settled()) {
            return false;
        }
        untilLook = PERIOD_SECONDS;
        choose(self);
        return spot != null;
    }

    @Override
    public boolean brief() {
        return true;
    }

    @Override
    public void interrupt() {
        spot = null;
    }

    boolean stock(Self self, Almanac almanac) {
        Formula formula = almanac.formula(TORCH);
        if (new Satchel(self, kit.stations()).count(LIGHT) >= PROVISION || formula == null || formula.station() != null) {
            return false;
        }
        List<Step.Gather> lacking = Handicraft.lacking(kit, self, formula);
        if (lacking.isEmpty()) {
            boolean made = Handicraft.make(kit, self, TORCH);
            if (made) {
                searches = 0;
                kit.voice().say(self, "Fabrique des torches");
            }
            return made;
        }
        long now = System.nanoTime();
        if (now < searchAt) {
            return false;
        }
        for (Step.Gather wanted : lacking) {
            IntSet able = Prospector.breakable(
                self, almanac.sources().blocksFor(wanted.material()), Tools.QUICK_HITS);
            if (!able.isEmpty() && harvest.begin(self, able)) {
                if (++searches >= MAX_SEARCHES) {
                    searches = 0;
                    searchAt = now + SEARCH_PAUSE_NANOS;
                }
                kit.voice().say(self, "Prepare des torches avant de descendre");
                return true;
            }
        }
        searchAt = now + GLANCE_PAUSE_NANOS;
        return false;
    }

    private void choose(Self self) {
        Vector3i here = Mason.cell(self);
        if (!due(Daylight.lamps(self, here.x, here.y + 1, here.z), nearest(self))
            || Daylight.lit(self, kit.legs().terrain()) || !Handicraft.secure(kit, self, TORCH)) {
            return;
        }
        spot = spot(here.x, here.y, here.z);
        spent = 0;
        poise.reset();
    }

    private boolean light(float delta, Self self) {
        spent += delta;
        if (spent > LIMIT_SECONDS || !self.settled() || !Poise.reaches(kit, self, spot)
            || !Masonry.hold(self, TORCH)) {
            spot = null;
            untilLook = LIMIT_SECONDS;
            return false;
        }
        if (poise.ready(delta, self, spot)) {
            if (Masonry.place(self, kit.blocks(), TORCH, spot)) {
                placed.addLast(spot);
                if (placed.size() > REMEMBERED) {
                    placed.removeFirst();
                }
                kit.voice().note("Autoplay lights %d %d %d".formatted(spot.x, spot.y, spot.z));
            } else {
                untilLook = LIMIT_SECONDS;
            }
            spot = null;
        }
        return true;
    }

    private Vector3i spot(int x, int y, int z) {
        for (int[] side : SIDES) {
            if (suits(x + side[0], y, z + side[1])) {
                return new Vector3i(x + side[0], y, z + side[1]);
            }
        }
        return suits(x, y, z) ? new Vector3i(x, y, z) : null;
    }

    private boolean suits(int x, int y, int z) {
        return kit.blocks().getBlock(x, y, z) == 0 && kit.legs().terrain().at(x, y, z) == Terrain.Cell.OPEN
            && Masonry.supports(kit.blocks(), x, y - 1, z);
    }

    private double nearest(Self self) {
        double nearest = Double.POSITIVE_INFINITY;
        for (Vector3i torch : placed) {
            nearest = Math.min(nearest, self.position().distance(torch.x + 0.5, torch.y, torch.z + 0.5));
        }
        return nearest;
    }
}
