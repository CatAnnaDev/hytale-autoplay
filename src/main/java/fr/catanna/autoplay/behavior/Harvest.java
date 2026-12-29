package fr.catanna.autoplay.behavior;

import com.hypixel.hytale.builtin.crafting.component.CraftingManager;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import fr.catanna.autoplay.items.Cargo;
import fr.catanna.autoplay.items.Satchel;
import fr.catanna.autoplay.items.Step;
import fr.catanna.autoplay.items.Tools;
import fr.catanna.autoplay.motion.Navigation;
import fr.catanna.autoplay.world.Self;
import it.unimi.dsi.fastutil.ints.IntSet;
import org.joml.Vector3i;

final class Harvest implements Behavior {
    private static final int MAX_REPLANS = 2;
    private static final float LIMIT_SECONDS = 25;
    private static final float DROP_SECONDS = 0.35f;
    private static final float FALL_SECONDS = 1.4f;
    private static final int TRIES = 6;
    private static final int LARGEST_BATCH = 24;
    private static final double BATCH_RANGE = 8;

    private final Kit kit;
    private final Prospector prospector;
    private final Litter litter;
    private final Lode lode = new Lode();
    private Vector3i quarry;
    private IntSet kinds;
    private int quarryBlock;
    private float spent;
    private float untilDrops;
    private int replans;
    private boolean working;
    private boolean posted;
    private boolean crowned;

    Harvest(Kit kit, Prospector prospector, Litter litter) {
        this.kit = kit;
        this.prospector = prospector;
        this.litter = litter;
    }

    boolean begin(Self self, IntSet able) {
        return begin(self, able, 1);
    }

    boolean begin(Self self, IntSet able, Step.Gather gather) {
        if (!begin(self, able, gather.missing())) {
            return false;
        }
        litter.forgive(item -> CraftingManager.matches(gather.material(), new ItemStack(item)));
        return true;
    }

    private boolean begin(Self self, IntSet able, int wanted) {
        Vector3i found = prospector.approach(self, Prospector.breakable(self, able, Tools.QUICK_HITS));
        if (found == null) {
            found = prospector.approach(self, able);
        }
        if (found == null) {
            return false;
        }
        target(found);
        kinds = able;
        if (Prospector.ore(quarryBlock)) {
            lode.trace(found, block -> able.contains(prospector.blockAt(block)));
        } else if (Prospector.trunk(quarryBlock)) {
            lode.descend(found, block -> Prospector.trunk(prospector.blockAt(block)));
        } else {
            lode.hold(prospector.cluster(self, able, found, Math.min(LARGEST_BATCH, wanted) - 1, BATCH_RANGE));
        }
        return true;
    }

    @Override
    public boolean act(float delta, Self self) {
        if (untilDrops > 0) {
            untilDrops -= delta;
            kit.legs().rest(self);
            return true;
        }
        if (quarry == null) {
            return false;
        }
        if (prospector.blockAt(quarry) != quarryBlock) {
            boolean felled = Prospector.trunk(quarryBlock) && crowned;
            kit.legs().stop();
            follow(self);
            untilDrops = quarry != null ? 0 : felled ? FALL_SECONDS : DROP_SECONDS;
            return true;
        }
        spent += delta;
        kit.marker().block(self, quarry);
        kit.marker().digs(self, () -> lode.with(quarry));
        if (spent > LIMIT_SECONDS) {
            abandon(self, "too long");
        } else if (prospector.workable(self, quarry) || posted && prospector.within(self, quarry)) {
            work(delta, self);
        } else {
            approach(delta, self);
        }
        return true;
    }

    @Override
    public void interrupt() {
        quarry = null;
        lode.clear();
        untilDrops = 0;
    }

    private void target(Vector3i block) {
        quarry = block;
        quarryBlock = prospector.blockAt(block);
        crowned = kit.blocks().getBlock(block.x, block.y + 1, block.z) != BlockType.EMPTY_ID;
        spent = 0;
        replans = 0;
        working = false;
        posted = false;
    }

    private void follow(Self self) {
        Vector3i done = quarry;
        quarry = null;
        if (Cargo.free(self) == 0) {
            return;
        }
        int tries = 0;
        for (Vector3i next : lode.around(done)) {
            if (!kinds.contains(prospector.blockAt(next))) {
                lode.take(next);
            } else if (prospector.safe(next) && prospector.exposed(next)) {
                if (prospector.approachAgain(self, next)) {
                    lode.take(next);
                    target(next);
                    return;
                }
                if (++tries >= TRIES) {
                    return;
                }
            }
        }
    }

    private void work(float delta, Self self) {
        kit.legs().stop();
        kit.legs().rest(self);
        if (!working) {
            working = true;
            spent = 0;
            report(self);
        }
        kit.hands().gather(delta, self, quarry);
    }

    private void approach(float delta, Self self) {
        Navigation.Progress progress = kit.legs().go(delta, self);
        if (progress == Navigation.Progress.MOVING || progress == Navigation.Progress.ARRIVED && !self.settled()) {
            return;
        }
        posted = progress == Navigation.Progress.ARRIVED && prospector.within(self, quarry);
        if (posted) {
            return;
        }
        if (++replans > MAX_REPLANS || !prospector.approachAgain(self, quarry)) {
            abandon(self, progress.name());
        }
    }

    private void report(Self self) {
        BlockType block = BlockType.getAssetMap().getAsset(quarryBlock);
        ItemStack held = Tools.hold(self, block);
        kit.voice().note("Autoplay works on %s at %d %d %d with %s, %d hits, %.2f s, bag %d".formatted(block.getId(),
            quarry.x, quarry.y, quarry.z,
            ItemStack.isEmpty(held) ? "bare hands" : held.getItemId(), Tools.hits(self, block), Tools.seconds(self, block), Satchel.weigh(self)));
    }

    private void abandon(Self self, String reason) {
        kit.voice().note("Autoplay gives up on block %d %d %d from %.1f %.1f %.1f, %s, %d replans".formatted(
            quarry.x, quarry.y, quarry.z, self.position().x(), self.position().y(), self.position().z(),
            reason, replans));
        prospector.refuse(quarry);
        quarry = null;
        kit.legs().stop();
    }
}
