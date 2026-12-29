package fr.catanna.autoplay.items;

import com.hypixel.hytale.builtin.crafting.component.ProcessingBenchBlock;
import com.hypixel.hytale.component.query.Query;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.modules.block.BlockModule;
import com.hypixel.hytale.server.core.modules.block.components.ItemContainerBlock;
import com.hypixel.hytale.server.core.modules.interaction.components.PlacedByInteractionComponent;
import com.hypixel.hytale.server.core.universe.world.accessor.SectionReader;
import fr.catanna.autoplay.world.Chronicle;
import fr.catanna.autoplay.world.Self;
import java.util.UUID;
import java.util.function.Consumer;
import org.joml.Vector3i;

public final class Estate {
    private static final long SURVEY_NANOS = 5_000_000_000L;

    private final Chronicle records;
    private long surveyedAt = System.nanoTime() - SURVEY_NANOS;

    Estate(Chronicle records) {
        this.records = records;
    }

    void survey(Self self, Consumer<Vector3i> chest) {
        if (System.nanoTime() - surveyedAt < SURVEY_NANOS) {
            return;
        }
        surveyedAt = System.nanoTime();
        UUID owner = self.player().getUuid();
        SectionReader blocks = new SectionReader(self.world().getChunkStore());
        self.world().getChunkStore().getStore().forEachChunk(
            Query.and(PlacedByInteractionComponent.getComponentType(), BlockModule.BlockStateInfo.getComponentType()),
            (chunk, commands) -> {
                for (int index = 0; index < chunk.size(); index++) {
                    Vector3i place = new Vector3i();
                    if (owner.equals(chunk.getComponent(index, PlacedByInteractionComponent.getComponentType())
                            .getWhoPlacedUuid())
                        && chunk.getComponent(index, BlockModule.BlockStateInfo.getComponentType())
                            .fillWorldPos(place)) {
                        String kind = kind(blocks, place,
                            chunk.getComponent(index, ItemContainerBlock.getComponentType()) != null);
                        ProcessingBenchBlock oven =
                            chunk.getComponent(index, ProcessingBenchBlock.getComponentType());
                        if (oven != null) {
                            records.hoard().note(place, Inventory.of(oven));
                        }
                        if (kind != null) {
                            records.remember(kind, place);
                            if (kind.equals(Chests.ITEM)) {
                                chest.accept(place);
                            }
                        }
                    }
                }
            });
    }

    public static boolean mine(Self self, Vector3i place) {
        PlacedByInteractionComponent origin = BlockModule.getComponent(
            PlacedByInteractionComponent.getComponentType(), self.world(), place.x, place.y, place.z);
        return origin != null && self.player().getUuid().equals(origin.getWhoPlacedUuid());
    }

    private static String kind(SectionReader blocks, Vector3i place, boolean container) {
        BlockType block = BlockType.getAssetMap().getAsset(blocks.getBlock(place.x, place.y, place.z));
        return block != null && block.getBench() != null ? block.getBench().getId() : container ? Chests.ITEM : null;
    }
}
