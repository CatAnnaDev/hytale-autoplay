package fr.catanna.autoplay.trial;

import com.hypixel.hytale.component.ArchetypeChunk;
import com.hypixel.hytale.component.CommandBuffer;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.inventory.InventoryComponent;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.inventory.container.ItemContainer;
import com.hypixel.hytale.server.core.modules.block.BlockModule;
import com.hypixel.hytale.server.core.modules.block.components.ItemContainerBlock;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.modules.entity.damage.DeathComponent;
import com.hypixel.hytale.server.core.modules.entity.item.ItemComponent;
import com.hypixel.hytale.server.core.modules.entitystats.EntityStatMap;
import com.hypixel.hytale.server.core.modules.entitystats.asset.DefaultEntityStatTypes;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.accessor.SectionReader;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import com.hypixel.hytale.server.npc.components.NPCComponent;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Predicate;
import org.joml.Vector3dc;
import org.joml.Vector3i;

record Witnessing(World world, Ref<EntityStore> actor, String mode, float clock) {
    private static final String ANY = "*";

    double measure(Check check) {
        return switch (check.probe()) {
            case "have" -> carried(check.detail(0));
            case "stored" -> stored(Props.at(check.details(), 0), check.detail(3));
            case "blocks" -> blocks(Props.at(check.details(), 1), Props.at(check.details(), 4), check.detail(0));
            case "distance" -> position().distance(check.number(0) + 0.5, Props.GROUND + check.number(1),
                check.number(2) + 0.5);
            case "height" -> position().y() - Props.GROUND;
            case "alive" -> alive(check.detail(0));
            case "litter" -> litter();
            case "seconds" -> clock;
            case "health" -> store().getComponent(actor, EntityStatMap.getComponentType())
                .get(DefaultEntityStatTypes.getHealth()).get();
            case "mode" -> mode.equals(check.detail(0)) ? 1 : 0;
            case "death" -> store().getComponent(actor, DeathComponent.getComponentType()) == null ? 0 : 1;
            default -> throw new IllegalArgumentException("unknown probe " + check.probe());
        };
    }

    private Store<EntityStore> store() {
        return world.getEntityStore().getStore();
    }

    private Vector3dc position() {
        return store().getComponent(actor, TransformComponent.getComponentType()).getPosition();
    }

    static Predicate<String> like(String pattern) {
        return pattern.endsWith(ANY) ? name -> name.startsWith(pattern.substring(0, pattern.length() - 1))
            : pattern::equals;
    }

    private static int count(ItemContainer container, String pattern) {
        Predicate<String> wanted = like(pattern);
        int total = 0;
        for (short slot = 0; slot < container.getCapacity(); slot++) {
            ItemStack stack = container.getItemStack(slot);
            total += !ItemStack.isEmpty(stack) && wanted.test(stack.getItemId()) ? stack.getQuantity() : 0;
        }
        return total;
    }

    private int carried(String pattern) {
        return count(InventoryComponent.getCombined(store(), actor, InventoryComponent.EVERYTHING), pattern);
    }

    private int stored(Vector3i place, String pattern) {
        ItemContainerBlock chest = BlockModule.getComponent(
            ItemContainerBlock.getComponentType(), world, place.x, place.y, place.z);
        return chest == null ? 0 : count(chest.getItemContainer(), pattern);
    }

    private int blocks(Vector3i from, Vector3i to, String pattern) {
        Predicate<String> wanted = like(pattern);
        SectionReader reader = new SectionReader(world.getChunkStore());
        Vector3i low = new Vector3i(from).min(to);
        Vector3i high = new Vector3i(from).max(to);
        int total = 0;
        for (int y = low.y; y <= high.y; y++) {
            for (int x = low.x; x <= high.x; x++) {
                for (int z = low.z; z <= high.z; z++) {
                    BlockType block = BlockType.getAssetMap().getAsset(reader.getBlock(x, y, z));
                    total += block != null && wanted.test(block.getId()) ? 1 : 0;
                }
            }
        }
        return total;
    }

    private int alive(String pattern) {
        Predicate<String> wanted = like(pattern);
        int[] total = new int[1];
        BiConsumer<ArchetypeChunk<EntityStore>, CommandBuffer<EntityStore>> census = (chunk, commands) -> {
            for (int index = 0; index < chunk.size(); index++) {
                String role = chunk.getComponent(index, NPCComponent.getComponentType()).getRoleName();
                total[0] += role != null && wanted.test(role)
                    && chunk.getComponent(index, DeathComponent.getComponentType()) == null ? 1 : 0;
            }
        };
        store().forEachChunk(NPCComponent.getComponentType(), census);
        return total[0];
    }

    private int litter() {
        int[] total = new int[1];
        BiConsumer<ArchetypeChunk<EntityStore>, CommandBuffer<EntityStore>> census =
            (chunk, commands) -> total[0] += chunk.size();
        store().forEachChunk(ItemComponent.getComponentType(), census);
        return total[0];
    }
}
