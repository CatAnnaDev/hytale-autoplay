package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.items.Gates;
import fr.catanna.autoplay.items.Venture;
import fr.catanna.autoplay.motion.Navigation;
import fr.catanna.autoplay.world.Self;
import org.joml.Vector3i;

final class Summons implements Behavior {
    private static final double REACH = 4;
    private static final float HOLD_SECONDS = 0.6f;
    private static final float PROMPT_SECONDS = 4;
    private static final float READ_SECONDS = 1.2f;
    private static final float LIGHT_SECONDS = 20;
    private static final float OPEN_SECONDS = 3.5f;
    private static final int MAX_LEGS = 5;

    private enum Stage { WALK, HOLD, READ, LIGHT, ENTER }

    private final Kit kit;
    private final Gates gates;
    private final Doorway doorway;
    private Venture venture;
    private Vector3i pad;
    private Stage stage;
    private float clock;
    private float lit;
    private int legs;

    Summons(Kit kit) {
        this.kit = kit;
        gates = new Gates(kit.blocks());
        doorway = new Doorway(kit);
    }

    Vector3i pad(Self self) {
        return gates.pad(self);
    }

    void begin(Self self, Venture chosen, Vector3i place) {
        venture = chosen;
        pad = place;
        legs = 0;
        kit.voice().say(self, "Va ouvrir un portail avec " + Names.pretty(chosen.key()));
        turn(Stage.WALK);
        kit.legs().head(self.position(), pad.x, pad.y, pad.z);
    }

    @Override
    public boolean act(float delta, Self self) {
        if (venture == null) {
            return false;
        }
        clock += delta;
        kit.marker().block(self, pad);
        switch (stage) {
            case WALK -> walk(delta, self);
            case HOLD -> hold(self);
            case READ -> read(self);
            case LIGHT -> light(delta, self);
            case ENTER -> enter(delta, self);
        }
        return venture != null;
    }

    @Override
    public boolean patient() {
        return venture != null && stage != Stage.WALK;
    }

    @Override
    public void interrupt() {
        if (venture != null) {
            venture = null;
            kit.legs().terrain().admit(false);
        }
    }

    private void walk(float delta, Self self) {
        if (self.position().distance(pad.x + 0.5, pad.y, pad.z + 0.5) <= REACH && self.settled()) {
            kit.legs().stop();
            turn(gates.lit(pad) ? Stage.LIGHT : Stage.HOLD);
            return;
        }
        if (kit.legs().go(delta, self) == Navigation.Progress.MOVING || !self.settled()) {
            return;
        }
        if (++legs > MAX_LEGS) {
            drop(self, "Portail hors d'atteinte");
            return;
        }
        kit.legs().head(self.position(), pad.x, pad.y, pad.z);
    }

    private void hold(Self self) {
        ponder(self);
        if (clock < HOLD_SECONDS) {
            if (!Gates.hold(self, venture.key())) {
                drop(self, "Cle de portail introuvable");
            }
            return;
        }
        if (gates.touch(self, pad)) {
            turn(Stage.READ);
        } else {
            drop(self, "Le portail ne repond pas");
        }
    }

    private void read(Self self) {
        ponder(self);
        if (clock >= READ_SECONDS && Gates.confirm(self)) {
            kit.voice().say(self, "Invoque le portail");
            turn(Stage.LIGHT);
        } else if (clock > PROMPT_SECONDS) {
            drop(self, "Le portail refuse la cle");
        }
    }

    private void light(float delta, Self self) {
        ponder(self);
        lit = gates.lit(pad) ? lit + delta : 0;
        if (lit > OPEN_SECONDS) {
            kit.voice().say(self, "Entre dans le portail");
            doorway.begin(self, pad);
            turn(Stage.ENTER);
        } else if (clock > LIGHT_SECONDS) {
            drop(self, "Le portail ne s'ouvre pas");
        }
    }

    private void enter(float delta, Self self) {
        if (doorway.advance(delta, self) != Navigation.Progress.MOVING) {
            drop(self, "Portail infranchissable");
        }
    }

    private void ponder(Self self) {
        kit.legs().rest(self);
        kit.legs().face(self, pad.x + 0.5, pad.y + 0.5, pad.z + 0.5);
    }

    private void drop(Self self, String reason) {
        kit.voice().say(self, reason);
        kit.legs().stop();
        interrupt();
    }

    private void turn(Stage next) {
        stage = next;
        clock = 0;
        lit = 0;
    }
}
