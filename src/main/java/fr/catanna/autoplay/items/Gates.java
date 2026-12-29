package fr.catanna.autoplay.items;

import com.hypixel.hytale.builtin.portals.ui.PortalPrompt;
import com.hypixel.hytale.builtin.portals.ui.PortalSummonPrompt;
import com.hypixel.hytale.protocol.packets.interface_.PortalSummonPageResult;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.inventory.InventoryComponent;
import com.hypixel.hytale.server.core.universe.world.accessor.SectionReader;
import fr.catanna.autoplay.world.Self;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import java.lang.reflect.Field;
import java.util.List;
import org.joml.Vector3i;

public final class Gates {
    private static final String ACTIVE = "_State_Definitions_Active";
    private static final String LAB = "*GoblinLab_Fragment_Portal";
    private static final List<String> PADS = List.of(
        Arcana.PAD, "*" + Arcana.PAD + ACTIVE, LAB + "_State_Definitions_Fixed", LAB + ACTIVE);
    private static final List<String> EXITS = List.of("Portal_Return");
    private static final List<String> BREACHES = List.of("Goblin_Breach_Portal");
    private static final Field PROMPT = prompt();

    private final SectionReader blocks;
    private final Atlas atlas = new Atlas();

    public Gates(SectionReader blocks) {
        this.blocks = blocks;
    }

    public Vector3i pad(Self self) {
        return nearest(self, PADS);
    }

    public Vector3i exit(Self self) {
        return nearest(self, EXITS);
    }

    public Vector3i breach(Self self) {
        return nearest(self, BREACHES);
    }

    public boolean lit(Vector3i pad) {
        BlockType block = block(pad);
        return block != null && block.getId().endsWith(ACTIVE);
    }

    public boolean touch(Self self, Vector3i pad) {
        BlockType block = block(pad);
        return block != null && Memoirs.touch(self, pad, block);
    }

    public static boolean hold(Self self, String key) {
        InventoryComponent.Hotbar hotbar =
            self.commands().getComponent(self.ref(), InventoryComponent.Hotbar.getComponentType());
        short slot = Satchel.slotOf(hotbar.getInventory(), key);
        if (slot < 0) {
            short stored = Satchel.slotOf(Satchel.storage(self), key);
            if (stored < 0) {
                return false;
            }
            Belt.fetch(Satchel.storage(self), stored, hotbar.getInventory());
            slot = Satchel.slotOf(hotbar.getInventory(), key);
        }
        Belt.select(self, hotbar, slot);
        return true;
    }

    public static boolean confirm(Self self) {
        PortalSummonPrompt prompt =
            self.commands().getComponent(self.ref(), PortalSummonPrompt.getComponentType());
        if (prompt == null) {
            return false;
        }
        try {
            self.player().getPacketHandler().handle(new PortalSummonPageResult(PROMPT.getInt(prompt), true));
            return true;
        } catch (IllegalAccessException denied) {
            throw new IllegalStateException(denied);
        }
    }

    private BlockType block(Vector3i place) {
        return BlockType.getAssetMap().getAsset(blocks.getBlock(place.x, place.y, place.z));
    }

    private Vector3i nearest(Self self, List<String> names) {
        IntSet wanted = new IntOpenHashSet();
        for (String name : names) {
            int id = BlockType.getAssetMap().getIndex(name);
            if (id > 0) {
                wanted.add(id);
            }
        }
        return wanted.isEmpty() ? null : atlas.nearest(self, wanted,
            place -> blocks.getFiller(place.x, place.y, place.z) == 0);
    }

    private static Field prompt() {
        try {
            Field field = PortalPrompt.class.getDeclaredField("id");
            field.setAccessible(true);
            return field;
        } catch (NoSuchFieldException missing) {
            throw new ExceptionInInitializerError(missing);
        }
    }
}
