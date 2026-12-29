package fr.catanna.autoplay.items;

import com.hypixel.hytale.builtin.crafting.component.BenchBlock;
import com.hypixel.hytale.builtin.crafting.component.CraftingManager;
import com.hypixel.hytale.builtin.crafting.component.ProcessingBenchBlock;
import com.hypixel.hytale.component.Component;
import com.hypixel.hytale.component.ComponentType;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import com.hypixel.hytale.server.core.inventory.container.ItemContainer;
import com.hypixel.hytale.server.core.modules.block.BlockModule;
import com.hypixel.hytale.server.core.universe.world.accessor.SectionReader;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkGrid;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkStore;
import fr.catanna.autoplay.world.Chronicle;
import fr.catanna.autoplay.world.Self;
import java.util.Set;
import java.util.function.Predicate;
import org.joml.RoundingMode;
import org.joml.Vector3i;

public final class Benches implements Workstations {
    private static final int SCAN_RADIUS = 20;
    private static final int SCAN_HEIGHT = 6;
    private static final double USEFUL_RANGE = 200;
    private static final String HEARTH = "Campfire";
    private static final double HEARTH_RANGE = 24;
    private static final double PRECIOUS_RANGE = 350;
    private static final double HOMING_RANGE = 800;
    private static final long RESCAN_NANOS = 5_000_000_000L;
    private static final long GRADING_NANOS = 1_000_000_000L;

    private final SectionReader blocks;
    private final Upgrades upgrades = new Upgrades();
    private final Chronicle records;
    private final Estate estate;
    private long scannedAt = System.nanoTime() - RESCAN_NANOS;
    private long gradedAt = System.nanoTime() - GRADING_NANOS;

    public Benches(SectionReader blocks, Chronicle records) {
        this.blocks = blocks;
        this.records = records;
        estate = new Estate(records);
    }

    @Override
    public Vector3i locate(Self self, String station, int tier) {
        refresh(self, station);
        return records.nearest(station, tier, self.position(), range(station, tier),
            place -> records.based(place)
            || tier <= 1 && self.position().distance(place.x, place.y, place.z) <= Satchel.ASTRAY);
    }

    static double range(String station, int tier) {
        return tier > 1 ? Double.POSITIVE_INFINITY : Apothecary.STATION.equals(station) ? PRECIOUS_RANGE
            : HEARTH.equals(station) ? HEARTH_RANGE : Step.PORTABLE.contains(station) ? USEFUL_RANGE : HOMING_RANGE;
    }

    @Override
    public boolean home(Self self) {
        return records.based(new Vector3i(self.position(), RoundingMode.FLOOR));
    }

    private void refresh(Self self, String station) {
        if (System.nanoTime() - scannedAt >= RESCAN_NANOS) {
            scan(self);
        }
        estate.survey(self, place -> {});
        records.prune(station, place -> grid(self, place) != null
            && !station.equals(stationAt(place.x, place.y, place.z)));
        if (System.nanoTime() - gradedAt >= GRADING_NANOS) {
            grade(self);
        }
    }

    private void grade(Self self) {
        gradedAt = System.nanoTime();
        for (String kind : records.kinds()) {
            for (Vector3i place : records.places(kind)) {
                BenchBlock bench = component(self, place, BenchBlock.getComponentType());
                if (bench != null) {
                    records.grade(place, Math.max(1, bench.getTierLevel()));
                }
            }
        }
    }

    @Override
    public boolean place(Self self, String item, Vector3i target) {
        if (!Masonry.place(self, blocks, item, target)) {
            return false;
        }
        scan(self);
        return true;
    }

    @Override
    public boolean craft(Self self, Vector3i station, Formula formula) {
        upgrades.release(self);
        CraftingManager crafting = self.commands().getComponent(self.ref(), CraftingManager.getComponentType());
        ChunkGrid grid = grid(self, station);
        if (crafting == null || grid == null || crafting.hasBenchSet()) {
            return false;
        }
        crafting.setBench(grid, station.x, station.y, station.z, blockAt(station));
        try {
            return crafting.craftItem(self.ref(), self.commands(), formula.recipe(), 1, Satchel.of(self));
        } finally {
            crafting.clearBench(self.ref(), self.commands());
        }
    }

    @Override
    public int level(Self self, String station) {
        refresh(self, station);
        return records.rank(station);
    }

    @Override
    public boolean upgrade(Self self, Vector3i station) {
        return upgrades.begin(self, grid(self, station), station, blockAt(station),
            blocks.getRotationIndex(station.x, station.y, station.z),
            component(self, station, BenchBlock.getComponentType()));
    }

    @Override
    public void release(Self self) {
        upgrades.release(self);
    }

    @Override
    public boolean load(Self self, Vector3i furnace, Formula formula, int times) {
        ProcessingBenchBlock oven = oven(self, furnace);
        if (oven == null || oven.getInputContainer() == null) {
            return false;
        }
        ItemContainer inventory = Satchel.of(self);
        for (MaterialQuantity input : formula.inputs()) {
            Satchel.transfer(inventory, oven.getInputContainer(), input.getQuantity() * times,
                stack -> CraftingManager.matches(input, stack));
        }
        if (oven.getProcessingBench().getFuel() != null) {
            Satchel.stoke(inventory, oven.getFuelContainer(), formula.recipe().getTimeSeconds() * times);
        }
        oven.setActive(true, component(self, furnace, BenchBlock.getComponentType()),
            component(self, furnace, BlockModule.BlockStateInfo.getComponentType()));
        records.hoard().note(furnace, Inventory.of(oven));
        return oven.isActive();
    }

    @Override
    public Vector3i laden(Self self, String station, Predicate<Vector3i> suitable) {
        Vector3i nearest = null;
        double closest = Double.POSITIVE_INFINITY;
        for (Vector3i place : records.places(station)) {
            double distance = self.position().distanceSquared(place.x, place.y, place.z);
            if (distance < closest && suitable.test(place) && stocked(self, place)) {
                nearest = place;
                closest = distance;
            }
        }
        return nearest;
    }

    private boolean stocked(Self self, Vector3i furnace) {
        ProcessingBenchBlock oven = oven(self, furnace);
        return oven != null && oven.getInputContainer() != null
            && (!oven.getInputContainer().isEmpty() || !oven.getOutputContainer().isEmpty());
    }

    @Override
    public boolean busy(Self self, Vector3i furnace) {
        ProcessingBenchBlock oven = oven(self, furnace);
        return oven != null && oven.isActive() && !oven.getInputContainer().isEmpty();
    }

    @Override
    public int skim(Self self, Vector3i furnace) {
        ProcessingBenchBlock oven = oven(self, furnace);
        if (oven == null) {
            return 0;
        }
        int moved = Satchel.transfer(oven.getOutputContainer(), Satchel.of(self), Integer.MAX_VALUE, stack -> true);
        records.hoard().note(furnace, Inventory.of(oven));
        return moved;
    }

    @Override
    public int collect(Self self, Vector3i furnace) {
        ProcessingBenchBlock oven = oven(self, furnace);
        if (oven == null) {
            return 0;
        }
        ItemContainer inventory = Satchel.of(self);
        Satchel.transfer(oven.getFuelContainer(), inventory, Integer.MAX_VALUE, stack -> true);
        int moved = Satchel.transfer(oven.getOutputContainer(), inventory, Integer.MAX_VALUE, stack -> true)
            + Satchel.transfer(oven.getInputContainer(), inventory, Integer.MAX_VALUE, stack -> true);
        records.hoard().note(furnace, Inventory.of(oven));
        return moved;
    }

    private void scan(Self self) {
        scannedAt = System.nanoTime();
        int x = (int) Math.floor(self.position().x());
        int y = (int) Math.floor(self.position().y());
        int z = (int) Math.floor(self.position().z());
        for (int dx = -SCAN_RADIUS; dx <= SCAN_RADIUS; dx++) {
            for (int dz = -SCAN_RADIUS; dz <= SCAN_RADIUS; dz++) {
                for (int dy = -SCAN_HEIGHT; dy <= SCAN_HEIGHT; dy++) {
                    String station = stationAt(x + dx, y + dy, z + dz);
                    if (station != null) {
                        records.remember(station, new Vector3i(x + dx, y + dy, z + dz));
                    }
                }
            }
        }
    }

    private String stationAt(int x, int y, int z) {
        int id = blocks.getBlock(x, y, z);
        if (id == BlockType.EMPTY_ID) {
            return null;
        }
        BlockType block = BlockType.getAssetMap().getAsset(id);
        return block == null || block.getBench() == null || blocks.getFiller(x, y, z) != 0
            ? null : block.getBench().getId();
    }

    private BlockType blockAt(Vector3i place) {
        return BlockType.getAssetMap().getAsset(blocks.getBlock(place.x, place.y, place.z));
    }

    private static ChunkGrid grid(Self self, Vector3i place) {
        ChunkStore chunks = self.world().getChunkStore();
        Ref<ChunkStore> section = chunks.getChunkSectionReferenceAtBlock(place.x, place.y, place.z);
        return section == null || !section.isValid() ? null : ChunkGrid.getParentChunkGrid(chunks.getStore(), section);
    }

    private static ProcessingBenchBlock oven(Self self, Vector3i place) {
        return component(self, place, ProcessingBenchBlock.getComponentType());
    }

    private static <T extends Component<ChunkStore>> T component(
        Self self, Vector3i place, ComponentType<ChunkStore, T> type) {
        return BlockModule.getComponent(type, self.world(), place.x, place.y, place.z);
    }
}
