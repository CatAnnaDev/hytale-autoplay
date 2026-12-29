package fr.catanna.autoplay.items;

import com.hypixel.hytale.builtin.beds.respawn.RespawnPointPage;
import com.hypixel.hytale.builtin.beds.sleep.components.PlayerSleep;
import com.hypixel.hytale.builtin.beds.sleep.components.PlayerSomnolence;
import com.hypixel.hytale.builtin.mounts.BlockMountAPI;
import com.hypixel.hytale.builtin.mounts.MountedComponent;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.protocol.InteractionType;
import com.hypixel.hytale.protocol.MovementControllerType;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.asset.type.gameplay.RespawnConfig;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.entity.entities.player.data.PlayerRespawnPointData;
import com.hypixel.hytale.server.core.modules.block.BlockModule;
import com.hypixel.hytale.server.core.ui.builder.UICommandBuilder;
import com.hypixel.hytale.server.core.ui.builder.UIEventBuilder;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.meta.state.RespawnBlock;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkStore;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import fr.catanna.autoplay.world.Anchors;
import fr.catanna.autoplay.world.Self;
import it.unimi.dsi.fastutil.ints.IntSet;
import it.unimi.dsi.fastutil.ints.IntSets;
import java.util.Arrays;
import java.util.List;
import org.joml.Vector3d;
import org.joml.Vector3dc;
import org.joml.Vector3i;

public final class Bunk {
    public static final String ITEM = "Furniture_Crude_Bed";
    private static final double SEARCH_RADIUS = 30;
    private static final int LIMIT = 8;
    private static final String NAME = "Autoplay";
    private static final PlayerRespawnPointData[] NONE = {};

    private static final class Claim extends RespawnPointPage {
        Claim(PlayerRef player) {
            super(player, InteractionType.Use);
        }

        void sign(Ref<EntityStore> ref, Store<EntityStore> store, Vector3i place, Ref<ChunkStore> bed,
                  PlayerRespawnPointData[] replaced) {
            setRespawnPointForPlayer(ref, store, place, bed, NAME, replaced);
        }

        @Override
        public void build(Ref<EntityStore> ref, UICommandBuilder commands, UIEventBuilder events,
                          Store<EntityStore> store) {}
    }

    private final Atlas atlas = new Atlas();
    private IntSet blocks;

    public Vector3i locate(Self self) {
        if (blocks == null) {
            blocks = IntSets.singleton(BlockType.getAssetMap().getIndex(ITEM));
        }
        for (Vector3i place : atlas.within(self, blocks, SEARCH_RADIUS, LIMIT)) {
            if (owned(self, place) || unclaimed(self, place)) {
                return place;
            }
        }
        return null;
    }

    public Vector3i home(Self self) {
        Vector3i nearest = null;
        double closest = Double.POSITIVE_INFINITY;
        for (PlayerRespawnPointData point : points(self)) {
            Vector3i place = point.getBlockPosition();
            double distance = self.position().distanceSquared(place.x, place.y, place.z);
            if (distance < closest) {
                closest = distance;
                nearest = place;
            }
        }
        return nearest;
    }

    public boolean supplants(Self self, Vector3dc place) {
        double radius = rules(self).getRadiusLimitRespawnPoint();
        for (PlayerRespawnPointData point : points(self)) {
            if (point.getBlockPosition().distance((int) place.x(), (int) place.y(), (int) place.z()) < radius) {
                return true;
            }
        }
        return false;
    }

    private static PlayerRespawnPointData[] replaced(Self self, Vector3i place) {
        PlayerRespawnPointData[] points = points(self);
        RespawnConfig rules = rules(self);
        List<Vector3i> places = Arrays.stream(points).map(PlayerRespawnPointData::getBlockPosition).toList();
        return Anchors.replaced(places, place, rules.getRadiusLimitRespawnPoint(), rules.getMaxRespawnPointsPerPlayer())
            .stream().map(index -> points[index]).toArray(PlayerRespawnPointData[]::new);
    }

    private static PlayerRespawnPointData[] points(Self self) {
        Player player = self.commands().getComponent(self.ref(), Player.getComponentType());
        PlayerRespawnPointData[] points = player == null ? null
            : player.getPlayerConfigData().getPerWorldData(self.world().getName()).getRespawnPoints();
        return points == null ? NONE : points;
    }

    private static RespawnConfig rules(Self self) {
        return self.world().getGameplayConfig().getRespawnConfig();
    }

    public boolean stands(Self self, Vector3i place) {
        return bed(self, place) != null;
    }

    public boolean owned(Self self, Vector3i place) {
        RespawnBlock bed = bed(self, place);
        return bed != null && self.player().getUuid().equals(bed.getOwnerUUID());
    }

    public void claim(Self self, Vector3i place) {
        Ref<ChunkStore> bed = BlockModule.getBlockEntity(self.world(), place.x, place.y, place.z);
        if (bed != null) {
            PlayerRespawnPointData[] replaced = replaced(self, place);
            self.commands().run(store -> new Claim(self.player()).sign(self.ref(), store, place, bed, replaced));
        }
    }

    public boolean lie(Self self, Vector3i place) {
        if (!(BlockMountAPI.mountOnBlock(self.ref(), self.commands(), place,
            new Vector3d(place.x + 0.5, place.y + 0.5, place.z + 0.5)) instanceof BlockMountAPI.Mounted)) {
            return false;
        }
        self.commands().putComponent(self.ref(), PlayerSomnolence.getComponentType(),
            PlayerSleep.NoddingOff.createComponent());
        return true;
    }

    public boolean occupied(Self self) {
        MountedComponent mount = self.commands().getComponent(self.ref(), MountedComponent.getComponentType());
        return mount != null && mount.getMovementControllerType() == MovementControllerType.Bed;
    }

    public void rise(Self self) {
        self.commands().tryRemoveComponent(self.ref(), MountedComponent.getComponentType());
    }

    private static boolean unclaimed(Self self, Vector3i place) {
        RespawnBlock bed = bed(self, place);
        return bed != null && bed.getOwnerUUID() == null;
    }

    private static RespawnBlock bed(Self self, Vector3i place) {
        return BlockModule.getComponent(
            RespawnBlock.getComponentType(), self.world(), place.x, place.y, place.z);
    }
}
