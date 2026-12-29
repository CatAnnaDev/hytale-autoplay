package fr.catanna.autoplay.world;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.math.util.ChunkUtil;
import com.hypixel.hytale.server.core.asset.type.blockhitbox.BlockBoundingBoxes;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.chunk.section.BlockSection;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkStore;

public final class Column {
    private static final String ABSENT = "absent";

    private Column() {}

    public static String describe(World world, int x, int z) {
        StringBuilder text = new StringBuilder();
        String previous = null;
        for (int y = ChunkUtil.HEIGHT - 1; y >= 0; y--) {
            String name = name(world, x, y, z);
            if (!name.equals(previous)) {
                text.append(y).append(' ').append(name).append(", ");
                previous = name;
            }
        }
        return text.toString();
    }

    private static String name(World world, int x, int y, int z) {
        Ref<ChunkStore> reference = world.getChunkStore().getChunkSectionReferenceAtBlock(x, y, z);
        BlockSection section = reference == null || !reference.isValid() ? null
            : world.getChunkStore().getStore().getComponent(reference, BlockSection.getComponentType());
        if (section == null) {
            return ABSENT;
        }
        BlockType block = BlockType.getAssetMap().getAsset(section.get(x, y, z));
        if (block == null) {
            return "unknown";
        }
        int rotation = section.getRotationIndex(x, y, z);
        BlockBoundingBoxes shape = BlockBoundingBoxes.getAssetMap().getAsset(block.getHitboxTypeIndex());
        return rotation == 0 || shape == null ? block.getId()
            : block.getId() + " turned " + rotation + " " + shape.get(rotation).getBoundingBox();
    }
}
