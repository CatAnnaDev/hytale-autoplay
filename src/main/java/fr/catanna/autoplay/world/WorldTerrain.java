package fr.catanna.autoplay.world;

import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.accessor.SectionReader;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import org.joml.Vector3dc;
import org.joml.Vector3i;

public final class WorldTerrain implements Terrain, Narrows {
    private static final int FULL = 0;
    private static final double TOUCH = 0.35;

    private final World world;
    private final SectionReader reader;
    private final Treads.Masonry masonry;
    private final Cells cells = new Cells();
    private final LongOpenHashSet sealed = new LongOpenHashSet();

    public WorldTerrain(World world) {
        this.world = world;
        reader = new SectionReader(world.getChunkStore());
        masonry = Treads.of(reader);
    }

    @Override
    public Cell at(int x, int y, int z) {
        Cell cell = bare(x, y, z);
        return cell == Cell.OPEN && cells.low(reader.getBlock(x, y, z)) && cramped(x, y, z) ? Cell.TALL : cell;
    }

    @Override
    public boolean tight(int x, int y, int z) {
        return flanked(x, y, z);
    }

    @Override
    public boolean gateway(int x, int y, int z) {
        return cells.gateway(reader.getBlock(x, y, z));
    }

    public Vector3i litter(Vector3dc position) {
        int y = (int) Math.floor(position.y() + 0.01);
        for (int corner = 0; corner < 4; corner++) {
            int x = (int) Math.floor(position.x() + ((corner & 1) == 0 ? -TOUCH : TOUCH));
            int z = (int) Math.floor(position.z() + ((corner & 2) == 0 ? -TOUCH : TOUCH));
            if (cells.low(reader.getBlock(x, y, z)) && bare(x, y, z) == Cell.OPEN && cramped(x, y, z)) {
                return new Vector3i(x, y, z);
            }
        }
        return null;
    }

    @Override
    public int footing(double x, double y, double z) {
        int cellX = (int) Math.floor(x);
        int cellY = (int) Math.floor(y + 0.2);
        int cellZ = (int) Math.floor(z);
        return bare(cellX, cellY, cellZ).solid() && !bare(cellX, cellY + 1, cellZ).solid() ? cellY + 1 : cellY;
    }

    @Override
    public Cell bare(int x, int y, int z) {
        int fluid = reader.getFluidId(x, y, z);
        int block = reader.getBlock(x, y, z);
        Cell cell = cells.turns(block) ? cells.of(fluid, block, reader.getRotationIndex(x, y, z))
            : cells.of(fluid, block);
        if (cells.ajar(block) && !Treads.clear(masonry, x, y, z)) {
            return Cell.TALL;
        }
        return cell == Cell.DOOR && sealed.contains(Region.key(x, y, z)) ? Cell.TALL : cell;
    }

    @Override
    public boolean strolls(double feet, int x, int y, int z, double dx, double dz) {
        return y - feet <= Treads.STEP || Treads.strolls(masonry, feet, x, y - 1, z, dx, dz);
    }

    @Override
    public double stance(double x, double y, double z) {
        int cellX = (int) Math.floor(x);
        int cellZ = (int) Math.floor(z);
        int feet = footing(x, y, z);
        double low = Treads.surface(masonry, cellX, feet, cellZ);
        return Math.max(Terrain.super.stance(x, y, z), bare(cellX, feet, cellZ) == Cell.OPEN ? low : y);
    }

    @Override
    public double surface(int x, int y, int z) {
        return Treads.surface(masonry, x, y - 1, z);
    }

    @Override
    public void admit(boolean gates) {
        cells.admit(gates);
    }

    public String portray(int x, int y, int z) {
        StringBuilder text = new StringBuilder();
        StringBuilder odd = new StringBuilder();
        for (int height = -1; height <= 3; height++) {
            text.append(' ').append(height).append(':');
            for (int side = 0; side < 9; side++) {
                int east = side / 3 - 1;
                int south = side % 3 - 1;
                Cell cell = at(x + east, y + height, z + south);
                text.append(cell.name().charAt(0));
                BlockType block = BlockType.getAssetMap().getAsset(reader.getBlock(x + east, y + height, z + south));
                if (block != null && cell != Cell.OPEN && block.getHitboxTypeIndex() != FULL) {
                    odd.append(" %d,%d,%d=%s".formatted(east, height, south, block.getId()));
                }
            }
        }
        return text.append(odd).toString();
    }

    public Region around(Vector3dc center) {
        long start = System.nanoTime();
        Region region = new Region(world, center, cells, new LongOpenHashSet(sealed));
        Stopwatch.lap("region", start);
        return region;
    }

    public void seal(int x, int y, int z) {
        Vector3i door = Doors.origin(reader, x, y, z);
        for (int height = -1; height <= 1; height++) {
            sealed.add(Region.key(x, y + height, z));
            sealed.add(Region.key(door.x, door.y + height, door.z));
        }
    }
}
