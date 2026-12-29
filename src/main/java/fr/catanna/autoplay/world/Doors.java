package fr.catanna.autoplay.world;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.RotationTuple;
import com.hypixel.hytale.server.core.modules.interaction.DoorBlockUtils;
import com.hypixel.hytale.server.core.modules.interaction.DoorBlockUtils.DoorState;
import com.hypixel.hytale.server.core.universe.world.accessor.SectionReader;
import com.hypixel.hytale.server.core.universe.world.chunk.BlockOperations;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkStore;
import com.hypixel.hytale.server.core.util.FillerBlockUtil;
import org.joml.Vector3d;
import org.joml.Vector3i;

public final class Doors {
    private Doors() {}

    public static boolean isDoor(BlockType block) {
        return block.isDoor() && !DoorBlockUtils.isHorizontalDoor(block);
    }

    public static boolean isOpen(BlockType block) {
        return state(block) != DoorState.CLOSED;
    }

    public static Vector3i origin(SectionReader reader, int x, int y, int z) {
        int filler = reader.getFiller(x, y, z);
        return new Vector3i(x - FillerBlockUtil.unpackX(filler), y - FillerBlockUtil.unpackY(filler),
            z - FillerBlockUtil.unpackZ(filler));
    }

    public static boolean open(Self self, SectionReader reader, int x, int y, int z) {
        ChunkStore chunks = self.world().getChunkStore();
        Vector3i door = origin(reader, x, y, z);
        BlockType block = BlockType.getAssetMap().getAsset(reader.getBlock(door.x, door.y, door.z));
        Ref<ChunkStore> section = chunks.getChunkSectionReferenceAtBlock(door.x, door.y, door.z);
        if (block == null || !isDoor(block) || section == null || !section.isValid()) {
            return false;
        }
        boolean front = DoorBlockUtils.isInFrontOfDoor(door,
            RotationTuple.get(reader.getRotationIndex(door.x, door.y, door.z)).yaw(), new Vector3d(self.position()));
        DoorState preferred = front ? DoorState.OPENED_OUT : DoorState.OPENED_IN;
        return swing(chunks, section, door, block, preferred)
            || swing(chunks, section, door, block, DoorBlockUtils.getOppositeDoorState(preferred));
    }

    private static boolean swing(ChunkStore chunks, Ref<ChunkStore> section, Vector3i door, BlockType block,
                                 DoorState wanted) {
        String state = DoorBlockUtils.getInteractionState(DoorState.CLOSED, wanted);
        if (!DoorBlockUtils.canOpenDoor(chunks, door, state)) {
            return false;
        }
        BlockOperations.setBlockInteractionState(chunks, section, door.x, door.y, door.z, block, state, false);
        return true;
    }

    private static DoorState state(BlockType block) {
        return DoorState.fromBlockState(block.getStateForBlock(block));
    }
}
