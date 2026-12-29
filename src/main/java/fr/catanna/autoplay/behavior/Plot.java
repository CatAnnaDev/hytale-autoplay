package fr.catanna.autoplay.behavior;

import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import fr.catanna.autoplay.items.Masonry;
import fr.catanna.autoplay.world.Self;
import fr.catanna.autoplay.world.Terrain;
import org.joml.Vector3i;

final class Plot {
    private static final double HOME_RANGE = 350;
    private static final long SEARCH_NANOS = 5_000_000_000L;

    private final Kit kit;
    private final Refusals refusals = new Refusals();
    private Vector3i laid;
    private long searchedAt = System.nanoTime() - SEARCH_NANOS;

    Plot(Kit kit) {
        this.kit = kit;
    }

    boolean lay(Self self, String item, Vector3i place) {
        boolean stands = kit.stations().place(self, item, place);
        if (stands) {
            laid = new Vector3i(place);
        } else {
            refusals.add(place, System.nanoTime());
        }
        return stands;
    }

    Vector3i upgraded(Self self, String station) {
        int tier = kit.stations().level(self, station);
        Vector3i home = kit.records().home(station, tier, self.position(), HOME_RANGE);
        return home != null ? home : kit.stations().locate(self, station, tier);
    }

    Vector3i find(Self self) {
        if (System.nanoTime() - searchedAt < SEARCH_NANOS) {
            return null;
        }
        long now = System.nanoTime();
        if (laid != null && kit.blocks().getBlock(laid.x, laid.y, laid.z) == BlockType.EMPTY_ID) {
            refusals.add(laid, now);
        }
        laid = null;
        Vector3i[] chosen = new Vector3i[1];
        boolean reachable = kit.legs().stand(self.position(), cell -> {
            for (int side = 0; side < 4; side++) {
                int x = cell.x() + (side == 0 ? 2 : side == 1 ? -2 : 0);
                int z = cell.z() + (side == 2 ? 2 : side == 3 ? -2 : 0);
                if (!refusals.covers(x, cell.y(), z, now) && clear(x, cell.y(), z, cell.x(), cell.z())) {
                    chosen[0] = new Vector3i(x, cell.y(), z);
                    return true;
                }
            }
            return false;
        });
        if (!reachable) {
            searchedAt = System.nanoTime();
        }
        return reachable ? chosen[0] : null;
    }

    private boolean clear(int x, int y, int z, int ownX, int ownZ) {
        Terrain terrain = kit.legs().terrain();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (kit.records().deed().covers(x + dx, z + dz) || x + dx == ownX && z + dz == ownZ
                    || !Masonry.supports(kit.blocks(), x + dx, y - 1, z + dz)
                    || terrain.at(x + dx, y, z + dz) != Terrain.Cell.OPEN
                    || terrain.at(x + dx, y + 1, z + dz) != Terrain.Cell.OPEN) {
                    return false;
                }
            }
        }
        return true;
    }
}
