package fr.catanna.autoplay.items;

import com.hypixel.hytale.builtin.adventure.memories.MemoriesPlugin;
import com.hypixel.hytale.builtin.adventure.teleporter.component.Teleporter;
import com.hypixel.hytale.builtin.adventure.teleporter.page.TeleporterSettingsPage;
import com.hypixel.hytale.builtin.teleport.TeleportPlugin;
import com.hypixel.hytale.builtin.teleport.Warp;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.modules.block.BlockModule;
import com.hypixel.hytale.server.core.modules.interaction.blocktrack.BlockCounter;
import com.hypixel.hytale.server.core.universe.world.accessor.SectionReader;
import fr.catanna.autoplay.world.Self;
import java.util.Locale;
import org.joml.Vector3dc;
import org.joml.Vector3i;

public final class Pads {
    public static final String ITEM = "Teleporter";
    public static final String BENCH = "Arcanebench";
    private static final int[] LIMITS = {2, 2, 3, 4, 6, 8};

    private Pads() {}

    public static int limit(int level) {
        return LIMITS[Math.clamp(level, 0, LIMITS.length - 1)];
    }

    public static boolean room(Self self, int wanted) {
        int placed = self.world().getChunkStore().getStore().getResource(BlockCounter.getResourceType())
            .getBlockPlacementCount(ITEM);
        return placed + wanted <= limit(MemoriesPlugin.get().getMemoriesLevel(self.world().getGameplayConfig()));
    }

    public static boolean gone(Self self, SectionReader blocks, Vector3i place) {
        return self.world().getChunkStore().getChunkSectionReferenceAtBlock(place.x, place.y, place.z) != null
            && blocks.getBlock(place.x, place.y, place.z) == BlockType.EMPTY_ID;
    }

    public static boolean near(Self self, Vector3i place) {
        return pad(self, place) != null;
    }

    public static Vector3i end(Self self, Vector3i place) {
        Teleporter pad = pad(self, place);
        Warp warp = pad == null || pad.getWarp() == null ? null
            : TeleportPlugin.get().getWarps().get(pad.getWarp().toLowerCase(Locale.ROOT));
        return warp == null || !self.world().getName().equals(warp.getWorld()) ? null : block(warp);
    }

    public static boolean open(Self self, SectionReader blocks, Vector3i place) {
        BlockType block = BlockType.getAssetMap().getAsset(blocks.getBlock(place.x, place.y, place.z));
        return block != null && Memoirs.touch(self, place, block);
    }

    public static boolean choose(Self self, Vector3i destination) {
        String warp = warp(self, destination);
        if (warp == null || !(self.commands().getComponent(self.ref(), Player.getComponentType())
            .getPageManager().getCustomPage() instanceof TeleporterSettingsPage page)) {
            return false;
        }
        TeleporterSettingsPage.PageEventData click = new TeleporterSettingsPage.PageEventData();
        click.destinationWarp = warp;
        self.commands().run(store -> page.handleDataEvent(self.ref(), store, click));
        return true;
    }

    private static String warp(Self self, Vector3i place) {
        for (Warp warp : TeleportPlugin.get().getWarps().values()) {
            if (Teleporter.CREATOR_IDENTIFIER.equals(warp.getCreator())
                && self.world().getName().equals(warp.getWorld()) && place.equals(block(warp))) {
                return warp.getId();
            }
        }
        return null;
    }

    private static Vector3i block(Warp warp) {
        Vector3dc position = warp.getTransform().getPosition();
        return new Vector3i((int) Math.floor(position.x()), (int) Math.floor(position.y()),
            (int) Math.floor(position.z()));
    }

    private static Teleporter pad(Self self, Vector3i place) {
        return BlockModule.getComponent(Teleporter.getComponentType(), self.world(), place.x, place.y, place.z);
    }
}
