package fr.catanna.autoplay.world;

import com.hypixel.hytale.math.shape.Box;
import com.hypixel.hytale.protocol.BlockMaterial;
import com.hypixel.hytale.server.core.asset.type.blockhitbox.BlockBoundingBoxes;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.universe.world.accessor.SectionReader;
import com.hypixel.hytale.server.core.util.FillerBlockUtil;
import org.joml.Vector3i;

final class Treads {
    static final double STEP = 0.6;
    private static final double SAMPLE = 0.1;
    private static final double HALF_WIDTH = 0.3;
    private static final double BODY = 0.325;
    private static final double SPILL = 0.15;
    private static final double SOLE = 0.2;
    static final double FLAT = 0.3;
    private static final Box[] NOTHING = {};

    private Treads() {}

    interface Masonry {
        int blockAt(int x, int y, int z);

        int rotationAt(int x, int y, int z);

        int fillerAt(int x, int y, int z);
    }

    static Masonry of(SectionReader reader) {
        return new Masonry() {
            @Override
            public int blockAt(int x, int y, int z) {
                return reader.getBlock(x, y, z);
            }

            @Override
            public int rotationAt(int x, int y, int z) {
                return reader.getRotationIndex(x, y, z);
            }

            @Override
            public int fillerAt(int x, int y, int z) {
                return reader.getFiller(x, y, z);
            }
        };
    }

    static boolean strolls(Masonry masonry, double feet, int x, int y, int z, double dx, double dz) {
        Vector3i cell = part(masonry, x, y, z);
        Box[] boxes = boxes(masonry, x, y, z, cell);
        return boxes.length > 0 && strolls(boxes, cell, feet - y + cell.y, dx, dz);
    }

    static boolean carries(Box[] boxes, Box bounds) {
        for (int x = (int) Math.floor(bounds.min.x + SPILL); x < Math.max(1, bounds.max.x - SPILL); x++) {
            for (int z = (int) Math.floor(bounds.min.z + SPILL); z < Math.max(1, bounds.max.z - SPILL); z++) {
                if (!bears(boxes, x + 0.5, z + 0.5)) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean bears(Box[] boxes, double x, double z) {
        for (int corner = 0; corner < 4; corner++) {
            double footX = x + ((corner & 1) == 0 ? -SOLE : SOLE);
            double footZ = z + ((corner & 2) == 0 ? -SOLE : SOLE);
            if (height(boxes, footX, footX, footZ, footZ) <= FLAT) {
                return false;
            }
        }
        return true;
    }

    static double surface(Masonry masonry, int x, int y, int z) {
        Vector3i cell = part(masonry, x, y, z);
        double top = height(boxes(masonry, x, y, z, cell), cell.x + 0.5, cell.x + 0.5, cell.z + 0.5, cell.z + 0.5);
        return y - cell.y + Math.clamp(top, cell.y, cell.y + 1);
    }

    static boolean clear(Masonry masonry, int x, int y, int z) {
        Vector3i cell = part(masonry, x, y, z);
        return clear(boxes(masonry, x, y, z, cell), cell);
    }

    static boolean clear(Box[] boxes, Vector3i cell) {
        double sill = cell.y == 0 ? STEP : cell.y;
        for (Box box : boxes) {
            if (box.max.y > sill && box.min.y < cell.y + 1
                && box.max.x > cell.x + 0.5 - BODY && box.min.x < cell.x + 0.5 + BODY
                && box.max.z > cell.z + 0.5 - BODY && box.min.z < cell.z + 0.5 + BODY) {
                return false;
            }
        }
        return true;
    }

    private static Vector3i part(Masonry masonry, int x, int y, int z) {
        int filler = masonry.fillerAt(x, y, z);
        return new Vector3i(FillerBlockUtil.unpackX(filler), FillerBlockUtil.unpackY(filler),
            FillerBlockUtil.unpackZ(filler));
    }

    private static Box[] boxes(Masonry masonry, int x, int y, int z, Vector3i part) {
        BlockType block = BlockType.getAssetMap().getAsset(masonry.blockAt(x, y, z));
        BlockBoundingBoxes shape = block == null ? null
            : BlockBoundingBoxes.getAssetMap().getAsset(block.getHitboxTypeIndex());
        if (shape == null || block.getMaterial() == BlockMaterial.Empty) {
            return NOTHING;
        }
        BlockBoundingBoxes.RotatedVariantBoxes turned =
            shape.get(masonry.rotationAt(x - part.x, y - part.y, z - part.z));
        return details(turned);
    }

    static Box[] details(BlockBoundingBoxes.RotatedVariantBoxes shape) {
        return shape.hasDetailBoxes() ? shape.getDetailBoxes() : new Box[] {shape.getBoundingBox()};
    }

    static boolean strolls(Box[] boxes, Vector3i cell, double feet, double dx, double dz) {
        boolean lengthwise = Math.abs(dx) >= Math.abs(dz);
        boolean forward = (lengthwise ? dx : dz) >= 0;
        double level = feet;
        for (double along = SAMPLE / 2; along < 1 - HALF_WIDTH / 2; along += SAMPLE) {
            double front = forward ? along : 1 - along;
            double tread = lengthwise
                ? height(boxes, cell.x + front, cell.x + front, cell.z + 0.5 - HALF_WIDTH, cell.z + 0.5 + HALF_WIDTH)
                : height(boxes, cell.x + 0.5 - HALF_WIDTH, cell.x + 0.5 + HALF_WIDTH, cell.z + front, cell.z + front);
            if (tread - level > STEP) {
                return false;
            }
            level = Math.max(level, tread);
        }
        return true;
    }

    private static double height(Box[] boxes, double fromX, double toX, double fromZ, double toZ) {
        double top = Double.NEGATIVE_INFINITY;
        for (Box box : boxes) {
            if (box.min.x < toX + 1e-6 && box.max.x > fromX - 1e-6 && box.min.z < toZ + 1e-6 && box.max.z > fromZ - 1e-6) {
                top = Math.max(top, box.max.y);
            }
        }
        return top;
    }
}
