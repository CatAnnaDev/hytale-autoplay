package fr.catanna.autoplay.behavior;

import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.universe.world.accessor.SectionReader;
import fr.catanna.autoplay.items.Garden;
import fr.catanna.autoplay.items.Lot;
import fr.catanna.autoplay.items.Masonry;
import fr.catanna.autoplay.items.Toolkit;
import fr.catanna.autoplay.items.Trowel;
import fr.catanna.autoplay.world.Blueprint;
import fr.catanna.autoplay.world.Blueprint.Piece;
import fr.catanna.autoplay.world.Self;
import fr.catanna.autoplay.world.Terrain;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import org.joml.Vector3i;

final class WorldSite implements Grounds, Lot.Land {
    private final Terrain terrain;
    private final SectionReader blocks;
    private final Set<Vector3i> props;
    private final Map<Vector3i, String> relics;
    private final Map<String, Boolean> carried = new HashMap<>();
    private int bricks;

    WorldSite(Kit kit) {
        this(kit, Set.of(), Map.of());
    }

    WorldSite(Kit kit, Set<Vector3i> props, Map<Vector3i, String> relics) {
        terrain = kit.legs().terrain();
        blocks = kit.blocks();
        this.props = props;
        this.relics = relics;
    }

    void count(Self self, Blueprint plan) {
        bricks = Masonry.bricks(self);
        carried.clear();
        plan.bill().keySet().forEach(item -> carried.put(item, Trowel.count(self, item) > 0));
        carried.put(Blueprint.ANY, bricks > 0);
    }

    @Override
    public Ground at(Vector3i cell) {
        if (relic(cell)) {
            return Ground.LOOSE;
        }
        Terrain.Cell content = terrain.at(cell.x, cell.y, cell.z);
        if (content == Terrain.Cell.OPEN || content == Terrain.Cell.WATER) {
            return blocks.getFiller(cell.x, cell.y, cell.z) != 0 || furnished(cell) ? Ground.FOREIGN : Ground.FREE;
        }
        return content.solid() && (props.contains(cell) || Toolkit.natural(name(cell.x, cell.y, cell.z)))
            ? Ground.LOOSE : Ground.FOREIGN;
    }

    @Override
    public boolean relic(Vector3i cell) {
        String item = relics.get(cell);
        return item != null && item.equals(label(cell));
    }

    String label(Vector3i cell) {
        return Blueprint.base(name(cell.x, cell.y, cell.z));
    }

    @Override
    public boolean bears(Vector3i cell) {
        return Toolkit.bears(blocks, cell);
    }

    @Override
    public boolean matches(Piece piece) {
        Vector3i cell = piece.cell();
        return piece.loose() || piece.item().equals(Garden.DIRT) && Garden.soil(blocks.getBlock(cell.x, cell.y, cell.z))
            ? terrain.at(cell.x, cell.y, cell.z).solid()
            : label(cell).equals(piece.item())
                && blocks.getFiller(cell.x, cell.y, cell.z) == 0;
    }

    @Override
    public boolean rests(Piece piece) {
        return piece.loose() || Trowel.rests(blocks, piece.item(), piece.cell());
    }

    @Override
    public boolean supplied(String item) {
        return carried.getOrDefault(item, false);
    }

    @Override
    public int bricks() {
        return bricks;
    }

    @Override
    public Lot.Kind at(int x, int y, int z) {
        Terrain.Cell content = terrain.at(x, y, z);
        if (content == Terrain.Cell.WATER || content == Terrain.Cell.DANGER) {
            return Lot.Kind.FLUID;
        }
        String name = name(x, y, z);
        if (!content.solid()) {
            return content == Terrain.Cell.DOOR || Toolkit.owned(name) ? Lot.Kind.BUILT : Lot.Kind.OPEN;
        }
        if (!Toolkit.natural(name)) {
            return Lot.Kind.BUILT;
        }
        return name.startsWith("Wood_") || name.startsWith("Plant_") ? Lot.Kind.GROWTH : Lot.Kind.GROUND;
    }

    private boolean furnished(Vector3i cell) {
        return Toolkit.owned(name(cell.x, cell.y, cell.z));
    }

    private String name(int x, int y, int z) {
        BlockType block = BlockType.getAssetMap().getAsset(blocks.getBlock(x, y, z));
        return block == null ? "" : block.getId();
    }
}
