package fr.catanna.autoplay.items;

import com.hypixel.hytale.assetstore.map.BlockTypeAssetMap;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.inventory.container.ItemContainer;
import com.hypixel.hytale.server.core.modules.block.BlockModule;
import com.hypixel.hytale.server.core.modules.block.components.ItemContainerBlock;
import com.hypixel.hytale.server.core.modules.interaction.components.PlacedByInteractionComponent;
import com.hypixel.hytale.server.core.universe.world.accessor.SectionReader;
import com.hypixel.hytale.server.core.universe.world.chunk.BlockOperations;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkStore;
import fr.catanna.autoplay.world.Chronicle;
import fr.catanna.autoplay.world.Hoard;
import fr.catanna.autoplay.world.Self;
import fr.catanna.autoplay.world.Terrain;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.joml.Vector3i;

public final class Caches {
    private static final int LIMIT = 24;
    private static final long SHUN_NANOS = 180_000_000_000L;
    private static final String OPEN = "OpenWindow";
    private static final String CLOSED = "CloseWindow";

    private final Terrain terrain;
    private final Chronicle records;
    private final Atlas atlas = new Atlas();
    private final Map<Vector3i, Long> shunned = new HashMap<>();
    private IntSet containers;

    public Caches(Terrain terrain, Chronicle records) {
        this.terrain = terrain;
        this.records = records;
    }

    public List<Vector3i> visible(Self self, double range) {
        if (containers == null) {
            containers = containers();
        }
        shunned.values().removeIf(since -> System.nanoTime() - since > SHUN_NANOS);
        return atlas.within(self, containers, range, LIMIT).stream()
            .filter(place -> !shunned.containsKey(place) && !records.knows(Chronicle.LOOTED, place)
                && terrain.visible(self.position().x(), self.position().y() + Self.EYE_HEIGHT, self.position().z(),
                    place.x, place.y, place.z)
                && foreign(self, place)).toList();
    }

    public short richest(Self self, Vector3i place) {
        ItemContainer content = content(self, place);
        for (short slot = 0; content != null && slot < content.getCapacity(); slot++) {
            ItemStack stack = content.getItemStack(slot);
            if (Cargo.valuable(stack) && Cargo.fits(self, stack)) {
                return slot;
            }
        }
        return -1;
    }

    public String take(Self self, Vector3i place, short slot) {
        ItemContainer content = content(self, place);
        ItemStack stack = content.getItemStack(slot);
        content.moveItemStackFromSlot(slot, Satchel.of(self));
        BlockModule.BlockStateInfo info = BlockModule.getComponent(
            BlockModule.BlockStateInfo.getComponentType(), self.world(), place.x, place.y, place.z);
        if (info != null) {
            info.markNeedsSaving();
        }
        note(place, content);
        return stack.getQuantity() + " " + stack.getItemId();
    }

    public void leave(Self self, Vector3i place) {
        ItemContainer content = content(self, place);
        boolean remains = false;
        for (short slot = 0; content != null && slot < content.getCapacity(); slot++) {
            remains |= Cargo.valuable(content.getItemStack(slot));
        }
        if (content != null) {
            note(place, content);
        }
        if (remains) {
            shun(place);
        } else {
            records.remember(Chronicle.LOOTED, place);
        }
        ItemContainerBlock cache = cache(self, place);
        if (cache != null && !(cache.isStayOpenWhenEmpty() && content.isEmpty())) {
            swing(self, place, CLOSED);
        }
    }

    public void open(Self self, Vector3i place) {
        swing(self, place, OPEN);
        ItemContainer content = content(self, place);
        if (content != null) {
            note(place, content);
        }
    }

    private void note(Vector3i place, ItemContainer content) {
        if (content.isEmpty()) {
            records.hoard().forget(place);
        } else {
            records.hoard().note(place, Inventory.of(Hoard.Kind.CACHE, content));
        }
    }

    public void shun(Vector3i place) {
        shunned.put(place, System.nanoTime());
    }

    private static void swing(Self self, Vector3i place, String state) {
        ChunkStore chunks = self.world().getChunkStore();
        Ref<ChunkStore> section = chunks.getChunkSectionReferenceAtBlock(place.x, place.y, place.z);
        BlockType block = BlockType.getAssetMap().getAsset(
            new SectionReader(chunks).getBlock(place.x, place.y, place.z));
        if (section != null && section.isValid() && block != null && block.getBlockForState(state) != null) {
            BlockOperations.setBlockInteractionState(chunks, section, place.x, place.y, place.z, block, state, true);
        }
    }

    private static boolean foreign(Self self, Vector3i place) {
        PlacedByInteractionComponent placed = BlockModule.getComponent(
            PlacedByInteractionComponent.getComponentType(), self.world(), place.x, place.y, place.z);
        return cache(self, place) != null && content(self, place) != null
            && (placed == null || placed.getWhoPlacedUuid() == null);
    }

    private static ItemContainer content(Self self, Vector3i place) {
        ItemContainerBlock cache = cache(self, place);
        return cache == null ? null : cache.getItemContainer();
    }

    private static ItemContainerBlock cache(Self self, Vector3i place) {
        return BlockModule.getComponent(
            ItemContainerBlock.getComponentType(), self.world(), place.x, place.y, place.z);
    }

    private static IntSet containers() {
        BlockTypeAssetMap<String, BlockType> blocks = BlockType.getAssetMap();
        IntSet found = new IntOpenHashSet();
        for (int id = 1; id < blocks.getNextIndex(); id++) {
            BlockType block = blocks.getAsset(id);
            if (block != null && block.getBlockEntity() != null && !Coffers.trial(block.getId())
                && block.getBlockEntity().getComponent(ItemContainerBlock.getComponentType()) != null) {
                found.add(id);
            }
        }
        return found;
    }
}
