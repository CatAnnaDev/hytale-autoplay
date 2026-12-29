package fr.catanna.autoplay.items;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.protocol.BlockRotation;
import com.hypixel.hytale.protocol.DrawType;
import com.hypixel.hytale.protocol.Rotation;
import com.hypixel.hytale.server.core.asset.type.blockhitbox.BlockBoundingBoxes;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockFace;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockSupportsRequiredForType;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.RotationTuple;
import com.hypixel.hytale.server.core.inventory.InventoryComponent;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.inventory.container.ItemContainer;
import com.hypixel.hytale.server.core.modules.interaction.BlockPlaceUtils;
import com.hypixel.hytale.server.core.universe.world.accessor.SectionReader;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkStore;
import com.hypixel.hytale.server.core.util.FillerBlockUtil;
import fr.catanna.autoplay.world.Self;
import java.util.function.Predicate;
import org.joml.Vector3i;

public final class Masonry {
    private static final String SOIL = "Soil_";
    private static final String ROCK = "Rock_";
    private static final Rotation[] YAWS =
        {Rotation.None, Rotation.Ninety, Rotation.OneEighty, Rotation.TwoSeventy};

    private Masonry() {}

    public static boolean hold(Self self, String item) {
        return grip(self, named(item)) >= 0;
    }

    public static boolean holdBrick(Self self) {
        return grip(self, stack -> builds(stack.getItemId())) >= 0;
    }

    public static boolean place(Self self, SectionReader blocks, String item, Vector3i target) {
        return place(self, blocks, item, target, 0);
    }

    public static boolean place(Self self, SectionReader blocks, String item, Vector3i target, int turn) {
        return place(self, blocks, grip(self, named(item)), null, target, YAWS[turn]);
    }

    public static boolean placeBrick(Self self, SectionReader blocks, Vector3i target) {
        return place(self, blocks, grip(self, stack -> builds(stack.getItemId())), null, target, Rotation.None);
    }

    static boolean plant(Self self, SectionReader blocks, String seed, String crop, Vector3i target) {
        return place(self, blocks, grip(self, named(seed)), crop, target, Rotation.None);
    }

    public static int bricks(Self self) {
        ItemContainer inventory = Satchel.of(self);
        int total = 0;
        for (short slot = 0; slot < inventory.getCapacity(); slot++) {
            ItemStack stack = inventory.getItemStack(slot);
            if (!ItemStack.isEmpty(stack) && builds(stack.getItemId())) {
                total += stack.getQuantity();
            }
        }
        return total;
    }

    public static boolean builds(String item) {
        if (!item.startsWith(SOIL) && !item.startsWith(ROCK)) {
            return false;
        }
        BlockType block = BlockType.getAssetMap().getAsset(item);
        return block != null && block.getDrawType() == DrawType.Cube && block.isFullySupportive()
            && (block.getSupport(0) == null || block.getSupport(0).isEmpty());
    }

    public static boolean supports(SectionReader blocks, int x, int y, int z) {
        BlockType block = BlockType.getAssetMap().getAsset(blocks.getBlock(x, y, z));
        return block != null && block.isFullySupportive();
    }

    private static Predicate<ItemStack> named(String item) {
        return stack -> stack.getItemId().equals(item);
    }

    static short grip(Self self, Predicate<ItemStack> wanted) {
        InventoryComponent.Hotbar hotbar =
            self.commands().getComponent(self.ref(), InventoryComponent.Hotbar.getComponentType());
        short slot = find(hotbar.getInventory(), wanted);
        if (slot < 0) {
            ItemContainer storage = Satchel.storage(self);
            short stored = find(storage, wanted);
            if (stored < 0) {
                return -1;
            }
            Belt.fetch(storage, stored, hotbar.getInventory());
            slot = find(hotbar.getInventory(), wanted);
        }
        if (slot >= 0 && slot != hotbar.getActiveSlot()) {
            Belt.select(self, hotbar, slot);
        }
        return slot;
    }

    private static short find(ItemContainer container, Predicate<ItemStack> wanted) {
        for (short slot = 0; slot < container.getCapacity(); slot++) {
            ItemStack stack = container.getItemStack(slot);
            if (!ItemStack.isEmpty(stack) && wanted.test(stack)) {
                return slot;
            }
        }
        return -1;
    }

    private static int quarterTurn(Rotation yaw) {
        var upright = com.hypixel.hytale.server.core.asset.type.blocktype.config.Rotation.None;
        return RotationTuple.of(
            com.hypixel.hytale.server.core.asset.type.blocktype.config.Rotation.valueOf(yaw), upright, upright).index();
    }

    private static boolean rests(SectionReader blocks, String item, Vector3i target, Rotation yaw) {
        BlockType block = BlockType.getAssetMap().getAsset(item);
        if (block == null || block.getSupport(0) == null || !block.getSupport(0).containsKey(BlockFace.DOWN)) {
            return block != null;
        }
        BlockBoundingBoxes shape = BlockBoundingBoxes.getAssetMap().getAsset(block.getHitboxTypeIndex());
        if (shape == null || !shape.protrudesUnitBox()
            || block.getBlockSupportsRequiredFor() != BlockSupportsRequiredForType.All) {
            return supports(blocks, target.x, target.y - 1, target.z);
        }
        return FillerBlockUtil.testFillerBlocks(
            shape.get(quarterTurn(yaw)),
            (dx, dy, dz) -> dy != 0 || supports(blocks, target.x + dx, target.y - 1, target.z + dz));
    }

    private static boolean place(Self self, SectionReader blocks, short slot, String crop, Vector3i target,
                                 Rotation yaw) {
        if (slot < 0) {
            return false;
        }
        ChunkStore chunks = self.world().getChunkStore();
        Ref<ChunkStore> section = chunks.getChunkSectionReferenceAtBlock(target.x, target.y, target.z);
        if (section == null || !section.isValid()) {
            return false;
        }
        int before = blocks.getBlock(target.x, target.y, target.z);
        ItemContainer inventory = Satchel.of(self);
        ItemStack stack = inventory.getItemStack(slot);
        if (crop == null && !rests(blocks, stack.getBlockKey(), target, yaw)) {
            return false;
        }
        BlockPlaceUtils.placeBlock(self.ref(), stack, crop == null ? stack.getBlockKey() : crop, inventory,
            new Vector3i(0, 1, 0), target,
            new BlockRotation(yaw, Rotation.None, Rotation.None), (byte) slot, true, section,
            chunks.getStore(), self.commands(), false, false, false);
        return blocks.getBlock(target.x, target.y, target.z) != before;
    }
}
