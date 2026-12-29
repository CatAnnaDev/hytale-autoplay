package fr.catanna.autoplay.world;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.math.util.ChunkUtil;
import com.hypixel.hytale.server.core.asset.type.gameplay.sleep.SleepConfig;
import com.hypixel.hytale.server.core.modules.time.WorldTimeResource;
import com.hypixel.hytale.server.core.universe.world.chunk.section.BlockSection;
import com.hypixel.hytale.server.core.universe.world.chunk.section.ChunkLightData;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkStore;
import org.joml.Vector3i;

public final class Daylight {
    public static final int UNKNOWN = -1;
    private static final int OUTDOORS = 6;
    private static final int OPEN_NIGHT = 13;
    private static final int SKY = 60;
    private static final int SHADE = 3;
    private static final int[][] SIDES = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
    private static final double DAY_HOURS = 24;
    private static final double SECONDS_PER_HOUR = 3600;

    private Daylight() {}

    public static boolean night(Self self) {
        return !self.world().getWorldConfig().isGameTimePaused()
            && self.world().getGameplayConfig().getWorldConfig().getSleepConfig().isWithinSleepHoursRange(
                self.commands().getResource(WorldTimeResource.getResourceType()).getGameDateTime());
    }

    public static double nightLeft(Self self) {
        double[] hours = hours(self);
        return (hours[1] - hour(self) + DAY_HOURS) % DAY_HOURS * SECONDS_PER_HOUR / WorldTimeResource.NIGHTTIME_SECONDS
            * self.world().getNighttimeDurationSeconds();
    }

    public static double untilDusk(Self self) {
        return self.world().getWorldConfig().isGameTimePaused() ? DAY_HOURS
            : (hours(self)[0] - hour(self) + DAY_HOURS) % DAY_HOURS;
    }

    public static double[] hours(Self self) {
        SleepConfig rules = self.world().getGameplayConfig().getWorldConfig().getSleepConfig();
        double[] allowed = rules.getAllowedSleepHoursRange();
        return new double[] {allowed == null ? rules.getWakeUpHour() : allowed[0], rules.getWakeUpHour()};
    }

    private static double hour(Self self) {
        return self.commands().getResource(WorldTimeResource.getResourceType())
            .getGameDateTime().toLocalTime().toSecondOfDay() / SECONDS_PER_HOUR;
    }

    public static boolean outdoors(Self self, Terrain terrain) {
        return bathed(self, terrain, OUTDOORS);
    }

    public static boolean lit(Self self, Terrain terrain) {
        return bathed(self, terrain, night(self) ? OPEN_NIGHT : OUTDOORS);
    }

    private static boolean bathed(Self self, Terrain terrain, int least) {
        int x = (int) Math.floor(self.position().x());
        int y = (int) Math.floor(self.position().y() + 0.2);
        int z = (int) Math.floor(self.position().z());
        ChunkLightData light = light(self, x, y + 1, z);
        return light == null ? underSky(terrain, x, y, z)
            : light.getSkyLight(ChunkUtil.indexBlock(x, y + 1, z)) >= least;
    }

    public static int lamps(Self self, int x, int y, int z) {
        ChunkLightData light = light(self, x, y, z);
        return light == null ? UNKNOWN : light.getBlockLightIntensity(ChunkUtil.indexBlock(x, y, z));
    }

    public static boolean sunlit(Self self, Vector3i block) {
        for (int[] side : SIDES) {
            int x = block.x + side[0];
            int z = block.z + side[1];
            ChunkLightData light = light(self, x, block.y, z);
            if (light != null && light.getSkyLight(ChunkUtil.indexBlock(x, block.y, z)) >= SHADE) {
                return true;
            }
        }
        return false;
    }

    public static boolean underSky(Terrain terrain, int x, int y, int z) {
        for (int height = 2; height < SKY; height++) {
            if (terrain.at(x, y + height, z).solid()) {
                return false;
            }
        }
        return true;
    }

    private static ChunkLightData light(Self self, int x, int y, int z) {
        ChunkStore chunks = self.world().getChunkStore();
        Ref<ChunkStore> reference = chunks.getChunkSectionReferenceAtBlock(x, y, z);
        BlockSection section = reference == null || !reference.isValid()
            ? null : chunks.getStore().getComponent(reference, BlockSection.getComponentType());
        return section == null || !section.hasGlobalLight() ? null : section.getGlobalLight();
    }
}
