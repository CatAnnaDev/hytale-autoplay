package fr.catanna.autoplay.items;

import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.universe.world.accessor.SectionReader;
import fr.catanna.autoplay.world.Landmarks;
import fr.catanna.autoplay.world.Self;
import fr.catanna.autoplay.world.Terrain;
import it.unimi.dsi.fastutil.ints.IntSet;
import java.util.ArrayList;
import java.util.List;
import org.joml.Vector3i;

public final class Coffers {
    public enum State { LOCKED, ACTIVE, GONE }

    public static final String KEY = "Coffer_Key";
    private static final String COFFER = "*Furniture_Goblin_Coffer_State_Definitions_";
    private static final String LOCKED = COFFER + "Locked";
    private static final String ACTIVE = COFFER + "Active";
    private static final int LIMIT = 8;

    private final Terrain terrain;
    private final SectionReader blocks;
    private final Atlas atlas = new Atlas();

    public Coffers(Terrain terrain, SectionReader blocks) {
        this.terrain = terrain;
        this.blocks = blocks;
    }

    public static boolean unlockable(Self self) {
        return !Satchel.lacks(self, KEY);
    }

    public List<Vector3i> known(Self self, double range) {
        int id = BlockType.getAssetMap().getIndex(LOCKED);
        List<Vector3i> found = new ArrayList<>(Landmarks.coffers(self.world()));
        found.removeIf(place -> self.position().distance(place.x, place.y, place.z) < range
            && state(place) != State.LOCKED);
        if (id > 0) {
            found.addAll(atlas.within(self, IntSet.of(id), range, LIMIT).stream()
            .filter(place -> blocks.getFiller(place.x, place.y, place.z) == 0
                && terrain.visible(self.position().x(), self.position().y() + Self.EYE_HEIGHT, self.position().z(),
                    place.x, place.y, place.z)).toList());
        }
        return found;
    }

    public State state(Vector3i place) {
        BlockType block = BlockType.getAssetMap().getAsset(blocks.getBlock(place.x, place.y, place.z));
        return block == null ? State.GONE : state(block.getId());
    }

    static boolean trial(String block) {
        return block.equals(LOCKED) || block.equals(ACTIVE);
    }

    static State state(String block) {
        return block.equals(LOCKED) ? State.LOCKED : block.startsWith(COFFER) ? State.ACTIVE : State.GONE;
    }

    public boolean unlock(Self self, Vector3i place) {
        return Lever.pull(self, blocks, place);
    }
}
