package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.combat.Foe;
import fr.catanna.autoplay.items.Bunk;
import fr.catanna.autoplay.motion.Navigation;
import fr.catanna.autoplay.world.Cocoon;
import fr.catanna.autoplay.world.Daylight;
import fr.catanna.autoplay.world.Self;
import fr.catanna.autoplay.world.Terrain;
import java.util.ArrayList;
import java.util.List;
import org.joml.Vector3i;

final class Refuge implements Behavior {
    private static final float LOOK_SECONDS = 0.5f;
    private static final float SLEEP_SECONDS = 30;
    private static final float SETTLE_SECONDS = 0.6f;
    private static final float OPENING_SECONDS = 60;
    private static final float SIEGE_SECONDS = 120;
    private static final float HURT = 5;
    private static final float WHOLE = 90;
    private static final double ALARM_RANGE = 10;
    private static final double OWN_RANGE = 6;
    private static final int WAY_OUT = 3;

    private final Kit kit;
    private final Bunk bunk;
    private final Camp camp;
    private final Workshop workshop;
    private final Burrow burrow;
    private final List<Vector3i> walls = new ArrayList<>();
    private boolean sealed;
    private boolean opening;
    private boolean breached;
    private boolean dreaming;
    private boolean sheltered;
    private float untilLook;
    private float spent;
    private float besieged;
    private float health;
    private double nightLeft;

    Refuge(Kit kit, Bunk bunk, Camp camp, Workshop workshop) {
        this.kit = kit;
        this.bunk = bunk;
        this.camp = camp;
        this.workshop = workshop;
        burrow = new Burrow(kit);
    }

    void leave() {
        opening = true;
        spent = 0;
    }

    void remember(Vector3i wall) {
        walls.add(new Vector3i(wall));
    }

    @Override
    public boolean act(float delta, Self self) {
        if (bunk.occupied(self)) {
            return sleep(delta, self);
        }
        if (dreaming) {
            wake(self);
        }
        if (camp.due(delta, self)) {
            return camp.leave(delta, self);
        }
        if (opening) {
            return open(delta, self);
        }
        untilLook -= delta;
        if (untilLook <= 0) {
            untilLook = LOOK_SECONDS;
            look(self);
        }
        return sealed && !breached && hold(delta, self);
    }

    @Override
    public boolean essential() {
        return true;
    }

    @Override
    public boolean patient() {
        return true;
    }

    @Override
    public void interrupt() {
        sealed = false;
        opening = false;
        untilLook = 0;
        walls.clear();
        burrow.drop();
    }

    private void look(Self self) {
        boolean before = sealed;
        walls.removeIf(wall -> self.position().distance(wall.x + 0.5, wall.y, wall.z + 0.5) > OWN_RANGE);
        sealed = self.settled() && !walls.isEmpty() && Cocoon.sealed(kit.legs().terrain(), (int) Math.floor(self.position().x()),
            (int) Math.floor(self.position().y() + 0.2), (int) Math.floor(self.position().z()));
        if (sealed && !before) {
            health = kit.threats().health(self);
            besieged = 0;
            kit.legs().stop();
        }
        breached &= sealed;
    }

    private boolean sleep(float delta, Self self) {
        if (!dreaming) {
            dreaming = true;
            spent = 0;
            health = kit.threats().health(self);
            nightLeft = Daylight.nightLeft(self);
            sheltered = camp.closed(self);
        }
        spent += delta;
        boolean alarmed = alarmed(delta, self);
        if (spent > SLEEP_SECONDS || spent > SETTLE_SECONDS && (hurt(self) || alarmed && !sheltered)) {
            bunk.rise(self);
        }
        return true;
    }

    private void wake(Self self) {
        dreaming = false;
        double left = Daylight.night(self) ? Daylight.nightLeft(self) : 0;
        workshop.slept(Vesper.skipped(nightLeft, left, spent));
        kit.voice().note("Autoplay slept, %.0f s of night before, %.0f s after".formatted(nightLeft, left));
    }

    private boolean hold(float delta, Self self) {
        boolean night = Daylight.night(self);
        boolean watched = alarmed(delta, self);
        besieged = night ? 0 : besieged + delta;
        if (hurt(self)) {
            return release(self, "Abri dangereux, sort");
        }
        if (!night && (!watched || besieged > SIEGE_SECONDS)) {
            return release(self, "Le jour se leve, ouvre l'abri");
        }
        health = Math.max(health, kit.threats().health(self));
        if (health >= WHOLE || !kit.hands().eat(delta, self)) {
            kit.legs().rest(self);
        }
        return true;
    }

    private boolean release(Self self, String thought) {
        opening = true;
        spent = 0;
        kit.voice().say(self, thought);
        return true;
    }

    private boolean open(float delta, Self self) {
        spent += delta;
        untilLook -= delta;
        if (untilLook <= 0) {
            untilLook = LOOK_SECONDS;
            look(self);
        }
        if (spent > OPENING_SECONDS || !sealed && alarmed(delta, self)) {
            breached = sealed;
            kit.legs().stop();
            interrupt();
            return false;
        }
        if (burrow.active()) {
            if (burrow.advance(delta, self) != Navigation.Progress.MOVING) {
                kit.legs().stop();
                interrupt();
            }
            return true;
        }
        while (!walls.isEmpty()) {
            Vector3i wall = walls.getLast();
            if (kit.legs().terrain().at(wall.x, wall.y, wall.z) != Terrain.Cell.OPEN
                && Poise.reaches(kit, self, wall)) {
                burrow.gather(delta, self, wall);
                return true;
            }
            walls.removeLast();
        }
        look(self);
        Vector3i here = Mason.cell(self);
        if (Cocoon.walled(kit.legs().terrain(), here.x, here.y, here.z) && burrow.outwards(self, WAY_OUT)) {
            return true;
        }
        breached = sealed;
        interrupt();
        return false;
    }

    private boolean hurt(Self self) {
        return kit.threats().health(self) < health - HURT;
    }

    private boolean alarmed(float delta, Self self) {
        for (Foe foe : kit.threats().watch(delta, self)) {
            if (foe.hunting() && foe.distance() < ALARM_RANGE) {
                return true;
            }
        }
        return false;
    }
}
