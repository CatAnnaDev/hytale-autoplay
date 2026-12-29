package fr.catanna.autoplay.items;

import com.hypixel.hytale.builtin.blockspawner.BlockSpawnerEntry;
import com.hypixel.hytale.builtin.blockspawner.BlockSpawnerTable;
import com.hypixel.hytale.component.Holder;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.asset.type.item.config.ItemDrop;
import com.hypixel.hytale.server.core.asset.type.item.config.ItemDropList;
import com.hypixel.hytale.server.core.modules.block.components.ItemContainerBlock;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkStore;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class Troves {
    private static final String PORTALS = "Portals_Goblin";

    private final Map<String, Set<String>> tablesByItem = new HashMap<>();
    private final Map<String, Set<String>> tablesByBlock = new HashMap<>();
    private final Map<String, Set<String>> chestsByItem = new HashMap<>();

    static Troves scan() {
        Troves troves = new Troves();
        BlockSpawnerTable.getAssetMap().getAssetMap().values().forEach(table -> {
            if (table.getEntries() != null) {
                table.getEntries().forEach(entry -> troves.learn(table.getId(), entry));
            }
        });
        for (BlockType block : BlockType.getAssetMap().getAssetMap().values()) {
            for (String item : contents(block.getBlockEntity())) {
                troves.chestsByItem.computeIfAbsent(item, key -> new HashSet<>()).add(block.getId());
            }
        }
        return troves;
    }

    Set<String> holding(String item) {
        return tablesByItem.getOrDefault(item, Set.of());
    }

    static boolean beyond(String table) {
        return table.startsWith(PORTALS);
    }

    Set<String> placing(String block) {
        return tablesByBlock.getOrDefault(block, Set.of());
    }

    Set<String> chests(String item) {
        return chestsByItem.getOrDefault(item, Set.of());
    }

    private void learn(String table, BlockSpawnerEntry entry) {
        tablesByBlock.computeIfAbsent(entry.getBlockName(), key -> new HashSet<>()).add(table);
        for (String item : contents(entry.getBlockComponents())) {
            tablesByItem.computeIfAbsent(item, key -> new HashSet<>()).add(table);
        }
    }

    private static List<String> contents(Holder<ChunkStore> components) {
        ItemContainerBlock chest =
            components == null ? null : components.getComponent(ItemContainerBlock.getComponentType());
        ItemDropList drops = chest == null || chest.getDroplist() == null
            ? null : ItemDropList.getAssetMap().getAsset(chest.getDroplist());
        return drops == null || drops.getContainer() == null ? List.of()
            : drops.getContainer().getAllDrops(new ArrayList<>()).stream().map(ItemDrop::getItemId)
                .filter(item -> item != null).toList();
    }
}
