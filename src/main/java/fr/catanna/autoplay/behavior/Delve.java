package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.items.Lever;
import fr.catanna.autoplay.motion.Navigation;
import fr.catanna.autoplay.world.Descent;
import fr.catanna.autoplay.world.Descent.Stop;
import fr.catanna.autoplay.world.Lease;
import fr.catanna.autoplay.world.Self;
import java.util.List;
import org.joml.Vector3i;

final class Delve implements Behavior {
    private static final double REACHED = 3;
    private static final double GRASP = 4.5;
    private static final double SHAFT_DEPTH = 40;
    private static final float HANDLE_SECONDS = 0.6f;
    private static final float POWER_SECONDS = 4;
    private static final float LOOT_SECONDS = 25;
    private static final float WAIT_SECONDS = 60;
    private static final float LEAVE_SECONDS = 10;
    private static final int MAX_FAILURES = 12;
    private static final int MAX_DEATHS_PER_STOP = 3;
    private static final int MAX_DEATHS = 8;

    private final Kit kit;
    private final Siege siege;
    private final Poise poise;
    private final List<Stop> route = Descent.DEEPWORKS;
    private int cursor = -1;
    private int farthest;
    private boolean walking;
    private boolean leaving;
    private float waited;
    private float untilLeave;
    private int failures;
    private int deaths;
    private int deathsHere;

    Delve(Kit kit, Siege siege) {
        this.kit = kit;
        this.siege = siege;
        poise = new Poise(kit, HANDLE_SECONDS);
    }

    @Override
    public boolean act(float delta, Self self) {
        if (leaving) {
            return leave(delta, self);
        }
        if (siege.won()) {
            waited += delta;
            if (waited > LOOT_SECONDS) {
                quit(self, "Donjon termine, rentre");
            }
            kit.legs().rest(self);
            return true;
        }
        if (cursor < 0) {
            if (!self.settled()) {
                return false;
            }
            if (deathsHere >= MAX_DEATHS_PER_STOP || deaths >= MAX_DEATHS) {
                quit(self, "Trop de morts, abandonne le donjon");
                return true;
            }
            cursor = Descent.resume(route, self.position(), farthest == 0 ? route.size() - 1 : farthest);
            farthest = Math.max(farthest, cursor);
        }
        Stop stop = route.get(cursor);
        return switch (stop.kind()) {
            case WALK -> walk(delta, self, stop);
            case PLUNGE -> plunge(delta, self, stop);
            case SWITCH -> pull(delta, self, stop);
            case ARENA -> challenge(delta, self, stop);
        };
    }

    @Override
    public boolean patient() {
        return leaving || siege.won() || cursor >= 0 && route.get(cursor).kind() == Descent.Kind.ARENA && waited > 0;
    }

    @Override
    public void interrupt() {
        walking = false;
        poise.reset();
    }

    @Override
    public void mourn() {
        cursor = -1;
        deaths++;
        deathsHere++;
        waited = 0;
    }

    private boolean walk(float delta, Self self, Stop stop) {
        if (stop.distance(self.position()) <= REACHED) {
            advance(self);
            return true;
        }
        travel(delta, self, stop);
        return true;
    }

    private boolean plunge(float delta, Self self, Stop stop) {
        double drop = self.position().y() - stop.place().y;
        if (drop < SHAFT_DEPTH) {
            if (self.settled()) {
                advance(self);
            }
            return true;
        }
        if (self.settled()) {
            waited += delta;
            kit.legs().nudge(delta, self, stop.place().x + 0.5 - self.position().x(),
                stop.place().z + 0.5 - self.position().z());
            if (waited > POWER_SECONDS) {
                waited = 0;
                retry(self);
                cursor--;
            }
        }
        return true;
    }

    private boolean pull(float delta, Self self, Stop stop) {
        Vector3i lever = stop.place();
        if (stop.distance(self.position()) > GRASP || !self.settled()) {
            travel(delta, self, stop);
            return true;
        }
        kit.legs().stop();
        walking = false;
        if (!Lever.idle(kit.blocks(), lever)) {
            kit.legs().rest(self);
            advance(self);
            return true;
        }
        kit.marker().block(self, lever);
        kit.legs().rest(self);
        kit.legs().face(self, lever.x + 0.5, lever.y + 0.5, lever.z + 0.5);
        waited += delta;
        if (waited < HANDLE_SECONDS) {
            return true;
        }
        waited = 0;
        boolean pulled = Lever.pull(self, kit.blocks(), lever);
        kit.voice().say(self, pulled ? "Active " + stop.name() : "Le generateur ne repond pas");
        if (pulled) {
            advance(self);
        } else {
            retry(self);
        }
        return true;
    }

    private boolean challenge(float delta, Self self, Stop stop) {
        if (stop.distance(self.position()) > REACHED && waited == 0) {
            travel(delta, self, stop);
            return true;
        }
        waited += delta;
        if (!Heal.fit(kit, self) && kit.hands().eat(delta, self)) {
            return true;
        }
        kit.weapons().ready(self);
        kit.legs().rest(self);
        if (waited > WAIT_SECONDS) {
            waited = 0;
            retry(self);
            cursor--;
            walking = false;
        }
        return true;
    }

    private void travel(float delta, Self self, Stop stop) {
        if (!walking) {
            Vector3i place = stop.place();
            walking = kit.legs().head(self.position(), place.x, place.y, place.z);
            kit.voice().say(self, "Avance vers " + stop.name());
        }
        if (kit.legs().go(delta, self) == Navigation.Progress.MOVING || !self.settled()) {
            return;
        }
        walking = false;
        if (stop.distance(self.position()) > (stop.kind() == Descent.Kind.SWITCH ? GRASP : REACHED)) {
            retry(self);
        }
    }

    private void retry(Self self) {
        if (++failures > MAX_FAILURES) {
            quit(self, "Donjon bloque, abandonne");
        }
    }

    private void advance(Self self) {
        walking = false;
        waited = 0;
        failures = 0;
        kit.legs().stop();
        cursor = Math.min(cursor + 1, route.size() - 1);
        if (cursor > farthest) {
            farthest = cursor;
            deathsHere = 0;
        }
    }

    private void quit(Self self, String reason) {
        kit.voice().say(self, reason);
        kit.legs().stop();
        leaving = true;
        untilLeave = 0;
    }

    private boolean leave(float delta, Self self) {
        untilLeave -= delta;
        kit.legs().rest(self);
        if (untilLeave <= 0) {
            untilLeave = LEAVE_SECONDS;
            if (!Lease.leave(self)) {
                kit.voice().say(self, "La sortie du donjon refuse");
            }
        }
        return true;
    }
}
