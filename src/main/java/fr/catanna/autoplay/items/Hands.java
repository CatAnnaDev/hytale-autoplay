package fr.catanna.autoplay.items;

import com.hypixel.hytale.builtin.adventure.farming.FarmingUtil;
import com.hypixel.hytale.builtin.crafting.component.CraftingManager;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.asset.type.item.config.CraftingRecipe;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.modules.interaction.BlockHarvestUtils;
import com.hypixel.hytale.server.core.universe.world.accessor.SectionReader;
import com.hypixel.hytale.server.core.universe.world.chunk.section.BlockSection;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkStore;
import fr.catanna.autoplay.motion.Body;
import fr.catanna.autoplay.world.Self;
import org.joml.Vector3i;

public final class Hands implements Interaction {
    private static final double AIMED = Math.toRadians(12);

    private final Body body;
    private final Meals meals;
    private final Potions potions;
    private float cooldown;

    public Hands(Body body) {
        this.body = body;
        meals = new Meals(body);
        potions = new Potions(body);
    }

    @Override
    public boolean craft(Self self, CraftingRecipe recipe) {
        CraftingManager crafting = self.commands().getComponent(self.ref(), CraftingManager.getComponentType());
        return crafting != null && crafting.craftItem(self.ref(), self.commands(), recipe, 1, Satchel.of(self));
    }

    @Override
    public String dress(Self self) {
        Satchel.dress(self);
        Belt.arm(self);
        String mended = Mender.mend(self);
        String done = mended != null ? "Repare " + mended : Pack.open(self) ? "Agrandit son sac" : null;
        if (done == null) {
            String scroll = Scrolls.read(self);
            done = scroll == null ? null : "Apprend " + scroll;
        }
        if (done != null) {
            body.swing(self, null);
        }
        return done;
    }

    @Override
    public boolean eat(float delta, Self self) {
        return meals.eat(delta, self);
    }

    @Override
    public boolean feast(float delta, Self self, int reserve) {
        return meals.feast(delta, self, reserve);
    }

    @Override
    public boolean till(Self self, SectionReader blocks, Vector3i soil) {
        ItemStack hoe = Garden.till(self, blocks, soil);
        if (hoe != null) {
            body.act(self, hoe, "Till");
        }
        return hoe != null;
    }

    @Override
    public boolean sow(Self self, SectionReader blocks, Vector3i plot) {
        boolean sown = Garden.sow(self, blocks, plot);
        if (sown) {
            body.swing(self, null);
        }
        return sown;
    }

    @Override
    public String drink(float delta, Self self, Scene scene) {
        return potions.drink(delta, self, scene);
    }

    @Override
    public void gather(float delta, Self self, Vector3i block) {
        body.look(self, block.x + 0.5, block.y + 0.5, block.z + 0.5);
        cooldown -= delta;
        if (cooldown > 0 || !body.facing(self, block.x + 0.5, block.y + 0.5, block.z + 0.5, AIMED)) {
            return;
        }
        cooldown = Cadence.USUAL_SECONDS;
        Store<ChunkStore> chunks = self.world().getChunkStore().getStore();
        Ref<ChunkStore> sectionRef =
            self.world().getChunkStore().getChunkSectionReferenceAtBlock(block.x, block.y, block.z);
        if (sectionRef == null || !sectionRef.isValid()) {
            return;
        }
        BlockSection section = chunks.getComponent(sectionRef, BlockSection.getComponentType());
        if (Toolkit.bears(new SectionReader(self.world().getChunkStore()), block)) {
            return;
        }
        BlockType type = BlockType.getAssetMap().getAsset(section.get(block.x, block.y, block.z));
        if (Garden.regrows(type)) {
            body.swing(self, null);
            FarmingUtil.harvest(chunks, self.commands(), self.ref(), block);
            return;
        }
        if (BlockHarvestUtils.shouldPickupByInteraction(type)) {
            body.swing(self, null);
            BlockHarvestUtils.performPickupByInteraction(self.ref(), block, type,
                section.getFiller(block.x, block.y, block.z), sectionRef, section, self.commands(), chunks);
            return;
        }
        ItemStack held = Tools.hold(self, type);
        cooldown = Cadence.seconds(self, held);
        body.swing(self, held);
        BlockHarvestUtils.performBlockDamage(self.ref(), self.ref(), block, held, null, null, false, 1f, 0, false,
            sectionRef, self.commands(), chunks);
    }
}
