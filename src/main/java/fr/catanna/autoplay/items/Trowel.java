package fr.catanna.autoplay.items;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.protocol.BlockRotation;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockFace;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.RotationTuple;
import com.hypixel.hytale.server.core.inventory.InventoryComponent;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.inventory.container.ItemContainer;
import com.hypixel.hytale.server.core.modules.interaction.BlockPlaceUtils;
import com.hypixel.hytale.server.core.universe.world.accessor.SectionReader;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkStore;
import fr.catanna.autoplay.world.Blueprint;
import fr.catanna.autoplay.world.Self;
import org.joml.Vector3i;

public final class Trowel {
    private static final String SOIL = "Soil_";

    private Trowel() {}

    public static int count(Self self, String item) {
        ItemContainer inventory = Satchel.of(self);
        int total = 0;
        for (short slot = 0; slot < inventory.getCapacity(); slot++) {
            ItemStack stack = inventory.getItemStack(slot);
            total += !ItemStack.isEmpty(stack) && stack.getItemId().equals(item) ? stack.getQuantity() : 0;
        }
        return total;
    }

    public static boolean rests(SectionReader blocks, String item, Vector3i target) {
        BlockType block = BlockType.getAssetMap().getAsset(item);
        return block != null && (block.getSupport(0) == null || !block.getSupport(0).containsKey(BlockFace.DOWN)
            || Masonry.supports(blocks, target.x, target.y - 1, target.z));
    }

    public static boolean lay(Self self, SectionReader blocks, String item, Vector3i target, int rotation,
                              Vector3i normal) {
        if (!(item.equals(Blueprint.ANY) ? holdFiller(self) : Masonry.hold(self, item))) {
            return false;
        }
        ChunkStore chunks = self.world().getChunkStore();
        Ref<ChunkStore> section = chunks.getChunkSectionReferenceAtBlock(target.x, target.y, target.z);
        if (section == null || !section.isValid()) {
            return false;
        }
        InventoryComponent.Hotbar hotbar =
            self.commands().getComponent(self.ref(), InventoryComponent.Hotbar.getComponentType());
        byte slot = hotbar.getActiveSlot();
        ItemStack stack = hotbar.getInventory().getItemStack(slot);
        if (ItemStack.isEmpty(stack) || !rests(blocks, stack.getBlockKey(), target)) {
            return false;
        }
        int before = blocks.getBlock(target.x, target.y, target.z);
        RotationTuple turn = RotationTuple.get(rotation);
        BlockPlaceUtils.placeBlock(self.ref(), stack, stack.getBlockKey(), hotbar.getInventory(), normal, target,
            new BlockRotation(turn.yaw().toPacket(), turn.pitch().toPacket(), turn.roll().toPacket()), slot, true,
            section, chunks.getStore(), self.commands(), false, false, false);
        return blocks.getBlock(target.x, target.y, target.z) != before;
    }

    private static boolean holdFiller(Self self) {
        ItemContainer inventory = Satchel.of(self);
        for (short slot = 0; slot < inventory.getCapacity(); slot++) {
            ItemStack stack = inventory.getItemStack(slot);
            if (!ItemStack.isEmpty(stack) && stack.getItemId().startsWith(SOIL) && Masonry.builds(stack.getItemId())) {
                return Masonry.hold(self, stack.getItemId());
            }
        }
        return Masonry.holdBrick(self);
    }
}
