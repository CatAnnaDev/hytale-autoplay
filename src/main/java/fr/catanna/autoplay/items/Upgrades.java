package fr.catanna.autoplay.items;

import com.hypixel.hytale.builtin.crafting.component.BenchBlock;
import com.hypixel.hytale.builtin.crafting.component.CraftingManager;
import com.hypixel.hytale.builtin.crafting.window.SimpleCraftingWindow;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.inventory.container.EmptyItemContainer;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkGrid;
import fr.catanna.autoplay.world.Self;
import org.joml.Vector3i;

final class Upgrades {
    private boolean running;

    boolean begin(Self self, ChunkGrid grid, Vector3i place, BlockType block, int rotation, BenchBlock bench) {
        CraftingManager crafting = manager(self);
        if (crafting == null || grid == null || bench == null || crafting.hasBenchSet()) {
            return false;
        }
        SimpleCraftingWindow window =
            new SimpleCraftingWindow(grid, place.x, place.y, place.z, rotation, block, bench);
        window.getExtraResourcesSection().setItemContainer(EmptyItemContainer.INSTANCE);
        window.getExtraResourcesSection().setValid(true);
        crafting.setBench(grid, place.x, place.y, place.z, block);
        running = crafting.startTierUpgrade(self.ref(), self.commands(), window);
        if (!running) {
            crafting.clearBench(self.ref(), self.commands());
        }
        return running;
    }

    void release(Self self) {
        CraftingManager crafting = manager(self);
        if (running && crafting != null) {
            crafting.clearBench(self.ref(), self.commands());
        }
        running = false;
    }

    private static CraftingManager manager(Self self) {
        return self.commands().getComponent(self.ref(), CraftingManager.getComponentType());
    }
}
