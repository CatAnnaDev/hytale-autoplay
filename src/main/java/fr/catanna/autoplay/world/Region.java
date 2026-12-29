package fr.catanna.autoplay.world;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.math.util.ChunkUtil;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.chunk.section.BlockSection;
import com.hypixel.hytale.server.core.universe.world.chunk.section.FluidSection;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkStore;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import org.joml.Vector3dc;

public final class Region implements Terrain, Narrows, Treads.Masonry {
    private static final int REACH = 5;
    private static final int WIDTH = 2 * REACH + 1;

    private final int originX;
    private final int originZ;
    private final BlockSection[] blocks = new BlockSection[WIDTH * WIDTH * ChunkUtil.HEIGHT_SECTIONS];
    private final FluidSection[] fluids = new FluidSection[blocks.length];
    private final Cells cells;
    private final LongOpenHashSet blocked;

    Region(World world, Vector3dc center, Cells cells, LongOpenHashSet blocked) {
        this.cells = cells;
        this.blocked = blocked;
        originX = ChunkUtil.chunkCoordinate(center.x()) - REACH;
        originZ = ChunkUtil.chunkCoordinate(center.z()) - REACH;
        ChunkStore chunks = world.getChunkStore();
        Store<ChunkStore> store = chunks.getStore();
        for (int index = 0; index < blocks.length; index++) {
            int column = index / ChunkUtil.HEIGHT_SECTIONS;
            Ref<ChunkStore> section = chunks.getChunkSectionReferenceAtBlock(
                (originX + column / WIDTH) * ChunkUtil.SIZE, index % ChunkUtil.HEIGHT_SECTIONS * ChunkUtil.SIZE,
                (originZ + column % WIDTH) * ChunkUtil.SIZE);
            if (section != null && section.isValid()) {
                blocks[index] = store.getComponent(section, BlockSection.getComponentType());
                fluids[index] = store.getComponent(section, FluidSection.getComponentType());
            }
        }
    }

    public void block(int x, int y, int z) {
        blocked.add(key(x, y, z));
    }

    @Override
    public Cell at(int x, int y, int z) {
        Cell cell = bare(x, y, z);
        return cell == Cell.OPEN && cells.low(blockAt(x, y, z)) && cramped(x, y, z) ? Cell.TALL : cell;
    }

    @Override
    public boolean tight(int x, int y, int z) {
        return flanked(x, y, z);
    }

    @Override
    public boolean gateway(int x, int y, int z) {
        return cells.gateway(blockAt(x, y, z));
    }

    @Override
    public Cell bare(int x, int y, int z) {
        int column = (x >> 5) - originX;
        int row = (z >> 5) - originZ;
        if (column < 0 || column >= WIDTH || row < 0 || row >= WIDTH || y < 0 || y >= ChunkUtil.HEIGHT) {
            return Cell.TALL;
        }
        int index = (column * WIDTH + row) * ChunkUtil.HEIGHT_SECTIONS + (y >> 5);
        BlockSection section = blocks[index];
        if (section == null || !blocked.isEmpty() && blocked.contains(key(x, y, z))) {
            return Cell.TALL;
        }
        FluidSection fluid = fluids[index];
        int liquid = fluid == null ? 0 : fluid.getFluidId(x, y, z);
        int block = section.get(x, y, z);
        if (cells.ajar(block) && !Treads.clear(this, x, y, z)) {
            return Cell.TALL;
        }
        return cells.turns(block) ? cells.of(liquid, block, section.getRotationIndex(x, y, z)) : cells.of(liquid, block);
    }

    public int material(int x, int y, int z) {
        return blocked.contains(key(x, y, z)) ? BlockType.EMPTY_ID : blockAt(x, y, z);
    }

    @Override
    public boolean ramp(int fromX, int fromY, int fromZ, int x, int y, int z) {
        return Treads.strolls(this, Treads.surface(this, fromX, fromY - 1, fromZ), x, y - 1, z, x - fromX, z - fromZ);
    }

    @Override
    public int blockAt(int x, int y, int z) {
        BlockSection section = section(x, y, z);
        return section == null ? BlockType.EMPTY_ID : section.get(x, y, z);
    }

    @Override
    public int rotationAt(int x, int y, int z) {
        BlockSection section = section(x, y, z);
        return section == null ? 0 : section.getRotationIndex(x, y, z);
    }

    @Override
    public int fillerAt(int x, int y, int z) {
        BlockSection section = section(x, y, z);
        return section == null ? 0 : section.getFiller(x, y, z);
    }

    private BlockSection section(int x, int y, int z) {
        int column = (x >> 5) - originX;
        int row = (z >> 5) - originZ;
        return column < 0 || column >= WIDTH || row < 0 || row >= WIDTH || y < 0 || y >= ChunkUtil.HEIGHT
            ? null : blocks[(column * WIDTH + row) * ChunkUtil.HEIGHT_SECTIONS + (y >> 5)];
    }

    static long key(int x, int y, int z) {
        return (x & 0x3FFFFFFL) << 38 | (z & 0x3FFFFFFL) << 12 | y & 0xFFFL;
    }
}
