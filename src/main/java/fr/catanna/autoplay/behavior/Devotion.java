package fr.catanna.autoplay.behavior;

import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import fr.catanna.autoplay.items.Atlas;
import fr.catanna.autoplay.items.Memoirs;
import fr.catanna.autoplay.motion.Navigation;
import fr.catanna.autoplay.world.Self;
import it.unimi.dsi.fastutil.ints.IntSet;
import org.joml.Vector3i;

final class Devotion implements Behavior {
    private static final String HEART = "Bench_Memories";
    private static final String EXIT = "Forgotten_Temple_Portal_Exit";
    private static final double REACH = 4.5;
    private static final float LOOK_SECONDS = 1;
    private static final float READ_SECONDS = 3;
    private static final float SEARCH_SECONDS = 2;
    private static final int MAX_FAILURES = 8;

    private enum Stage { SEEK, WALK, TOUCH, READ, LEAVE }

    private final Kit kit;
    private final Doorway doorway;
    private final Atlas atlas = new Atlas();
    private Stage stage = Stage.SEEK;
    private Vector3i heart;
    private float clock;
    private boolean recorded;
    private boolean wandering;
    private boolean finished;
    private int failures;

    Devotion(Kit kit) {
        this.kit = kit;
        doorway = new Doorway(kit);
    }

    @Override
    public boolean act(float delta, Self self) {
        clock += delta;
        return switch (stage) {
            case SEEK -> seek(self);
            case WALK -> walk(delta, self);
            case TOUCH -> touch(self);
            case READ -> read(self);
            case LEAVE -> leave(delta, self);
        };
    }

    @Override
    public boolean patient() {
        return stage == Stage.READ || stage == Stage.TOUCH;
    }

    private boolean seek(Self self) {
        if (clock < SEARCH_SECONDS || !self.settled()) {
            if (!wandering) {
                kit.legs().rest(self);
            }
            return !wandering;
        }
        clock = 0;
        wandering = false;
        Vector3i found = find(self, finished ? EXIT : HEART);
        if (found == null) {
            kit.voice().say(self, finished ? "Cherche la sortie du temple" : "Cherche le Coeur d'Orbis");
            wandering = true;
            return false;
        }
        kit.voice().note("Autoplay sees %s at %d %d %d".formatted(finished ? EXIT : HEART, found.x, found.y, found.z));
        if (finished) {
            kit.voice().say(self, "Quitte le temple");
            doorway.begin(self, found);
            stage = Stage.LEAVE;
        } else {
            kit.voice().say(self, "Marche vers le Coeur d'Orbis");
            heart = found;
            kit.legs().head(self.position(), heart.x, heart.y, heart.z);
            stage = Stage.WALK;
        }
        return true;
    }

    private boolean walk(float delta, Self self) {
        kit.marker().block(self, heart);
        if (near(self)) {
            kit.legs().stop();
            turn(Stage.TOUCH);
            return true;
        }
        if (kit.legs().go(delta, self) == Navigation.Progress.MOVING || !self.settled()) {
            return true;
        }
        if (++failures > MAX_FAILURES) {
            kit.voice().say(self, "Coeur d'Orbis inaccessible, repart");
            finished = true;
        }
        turn(Stage.SEEK);
        return true;
    }

    private boolean touch(Self self) {
        kit.legs().rest(self);
        kit.legs().face(self, heart.x + 0.5, heart.y + 1, heart.z + 0.5);
        if (clock >= LOOK_SECONDS) {
            boolean known = Memoirs.awakened(self);
            boolean started = Memoirs.touch(self, heart,
                BlockType.getAssetMap().getAsset(kit.blocks().getBlock(heart.x, heart.y, heart.z)));
            kit.voice().say(self, !started ? "Le Coeur ne repond pas" : known ? "Grave ses souvenirs" : "Eveille ses souvenirs");
            recorded = false;
            turn(Stage.READ);
        }
        return true;
    }

    private boolean read(Self self) {
        kit.legs().rest(self);
        if (clock >= LOOK_SECONDS && !recorded) {
            recorded = true;
            Memoirs.record(self);
        }
        if (clock < READ_SECONDS) {
            return true;
        }
        Memoirs.close(self);
        kit.voice().note("Autoplay memories: awakened %s, carried %d, recorded %d".formatted(
            Memoirs.awakened(self), Memoirs.carried(self), Memoirs.recorded()));
        finished = !Memoirs.due(self) && Memoirs.carried(self) == 0 || ++failures > MAX_FAILURES;
        turn(finished ? Stage.SEEK : Stage.TOUCH);
        return true;
    }

    private boolean leave(float delta, Self self) {
        if (doorway.advance(delta, self) != Navigation.Progress.MOVING) {
            kit.legs().stop();
            turn(Stage.SEEK);
        }
        return true;
    }

    private void turn(Stage next) {
        stage = next;
        clock = 0;
    }

    private boolean near(Self self) {
        return self.position().distance(heart.x + 0.5, heart.y, heart.z + 0.5) <= REACH;
    }

    private Vector3i find(Self self, String block) {
        return atlas.nearest(self, IntSet.of(BlockType.getAssetMap().getIndex(block)),
            place -> kit.blocks().getFiller(place.x, place.y, place.z) == 0);
    }
}
