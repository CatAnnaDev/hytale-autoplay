package fr.catanna.autoplay.world;

import com.hypixel.hytale.protocol.BlockMaterial;
import com.hypixel.hytale.server.core.asset.type.blockhitbox.BlockBoundingBoxes;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.RotationTuple;
import com.hypixel.hytale.server.core.asset.type.fluid.Fluid;
import fr.catanna.autoplay.world.Terrain.Cell;
import java.util.Arrays;
import java.util.Set;
import org.joml.Vector3i;

final class Cells {
    private static final double JUMPABLE = 1.05;
    private static final double SPARE_HEADROOM = 0.2;
    private static final byte AJAR = 1;
    private static final byte LOW = 2;
    private static final byte GATEWAY = 4;

    private static final Set<String> GATES = Set.of(
        "Forgotten_Temple_Portal_Enter", "Goblin_Breach_Portal", "*Portal_Device_State_Definitions_Active");

    private static final String WATER = "Water";

    private volatile Cell[] blocks = new Cell[4096];
    private volatile Cell[][] turns = new Cell[4096][];
    private volatile byte[] marks = new byte[4096];
    private volatile Cell[] fluids = new Cell[64];
    private volatile int[] gates = {};
    private volatile boolean admitted;

    boolean turns(int blockId) {
        return blockId != BlockType.EMPTY_ID && block(blockId) != null && blockId < turns.length
            && turns[blockId] != null;
    }

    boolean ajar(int blockId) {
        return marked(blockId, AJAR);
    }

    boolean low(int blockId) {
        return marked(blockId, LOW);
    }

    boolean gateway(int blockId) {
        return marked(blockId, GATEWAY);
    }

    private boolean marked(int blockId, byte mark) {
        return blockId != BlockType.EMPTY_ID && block(blockId) != null && blockId < marks.length
            && (marks[blockId] & mark) != 0;
    }

    Cell of(int fluidId, int blockId, int rotation) {
        Cell turned = turns[blockId][rotation];
        return turned.solid() ? turned : of(fluidId, turned == block(blockId) ? blockId : BlockType.EMPTY_ID);
    }

    Cell of(int fluidId, int blockId) {
        if (fluidId != 0) {
            Cell fluid = fluidId < fluids.length ? fluids[fluidId] : null;
            fluid = fluid == null ? pour(fluidId) : fluid;
            return fluid == Cell.DANGER || blockId == BlockType.EMPTY_ID || !block(blockId).solid() ? fluid : block(blockId);
        }
        if (blockId == BlockType.EMPTY_ID) {
            return Cell.OPEN;
        }
        Cell cell = block(blockId);
        return !admitted && gated(blockId) ? Cell.DANGER : cell;
    }

    private Cell block(int blockId) {
        Cell cell = blockId < blocks.length ? blocks[blockId] : null;
        return cell == null ? store(blockId, learn(blockId)) : cell;
    }

    private synchronized Cell store(int blockId, Cell cell) {
        blocks = with(blocks, blockId, cell);
        return cell;
    }

    private synchronized Cell pour(int fluidId) {
        Fluid fluid = Fluid.getAssetMap().getAsset(fluidId);
        Cell cell = fluid != null && fluid.getId().contains(WATER) ? Cell.WATER : Cell.DANGER;
        fluids = with(fluids, fluidId, cell);
        return cell;
    }

    private static Cell[] with(Cell[] cells, int id, Cell cell) {
        Cell[] wide = id < cells.length ? cells : Arrays.copyOf(cells, Math.max(id + 1, cells.length * 2));
        wide[id] = cell;
        return wide;
    }

    private boolean gated(int blockId) {
        for (int gate : gates) {
            if (gate == blockId) {
                return true;
            }
        }
        return false;
    }

    void admit(boolean open) {
        admitted = open;
    }

    private synchronized Cell learn(int blockId) {
        BlockType block = BlockType.getAssetMap().getAsset(blockId);
        if (block != null && GATES.contains(block.getId())) {
            int[] wide = Arrays.copyOf(gates, gates.length + 1);
            wide[gates.length] = blockId;
            gates = wide;
        }
        Cell upright = classify(blockId, 0);
        byte mark = mark(block, upright);
        if (mark != 0) {
            byte[] wide = blockId < marks.length ? marks : Arrays.copyOf(marks, Math.max(blockId + 1, marks.length * 2));
            wide[blockId] = mark;
            marks = wide;
        }
        Cell[] turned = new Cell[RotationTuple.VALUES.length];
        Arrays.setAll(turned, rotation -> classify(blockId, rotation));
        if (!gated(blockId) && Arrays.stream(turned).anyMatch(cell -> cell != upright)) {
            Cell[][] wide = blockId < turns.length ? turns
                : Arrays.copyOf(turns, Math.max(blockId + 1, turns.length * 2));
            wide[blockId] = turned;
            turns = wide;
        }
        return upright;
    }

    private static byte mark(BlockType block, Cell upright) {
        if (block == null) {
            return 0;
        }
        if (Doors.isDoor(block)) {
            return Doors.isOpen(block) ? AJAR | GATEWAY : GATEWAY;
        }
        BlockBoundingBoxes shape = BlockBoundingBoxes.getAssetMap().getAsset(block.getHitboxTypeIndex());
        return upright == Cell.OPEN && block.getMaterial() != BlockMaterial.Empty && shape != null
            && shape.get(0).getBoundingBox().getMax().y() > SPARE_HEADROOM ? LOW : 0;
    }

    private static boolean climbable(BlockType block) {
        return block.getMovementSettings() != null && block.getMovementSettings().isClimbable();
    }

    private static Cell classify(int blockId, int rotation) {
        BlockType block = BlockType.getAssetMap().getAsset(blockId);
        if (block == null) {
            return Cell.SOLID;
        }
        if (Hazards.hurts(block)) {
            return Cell.DANGER;
        }
        if (Doors.isDoor(block)) {
            return Doors.isOpen(block) ? Cell.OPEN : Cell.DOOR;
        }
        BlockBoundingBoxes shape = BlockBoundingBoxes.getAssetMap().getAsset(block.getHitboxTypeIndex());
        if (block.getMaterial() == BlockMaterial.Empty) {
            return climbable(block) && (shape == null || !Treads.clear(Treads.details(shape.get(rotation)), new Vector3i()))
                ? Cell.TALL : Cell.OPEN;
        }
        if (shape == null) {
            return Cell.SOLID;
        }
        BlockBoundingBoxes.RotatedVariantBoxes turned = shape.get(rotation);
        double height = turned.getBoundingBox().getMax().y();
        return height <= Treads.FLAT ? Cell.OPEN
            : height <= JUMPABLE && Treads.carries(Treads.details(turned), turned.getBoundingBox()) ? Cell.SOLID : Cell.TALL;
    }
}
