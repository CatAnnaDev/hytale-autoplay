package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.combat.Fauna;
import fr.catanna.autoplay.items.Quiver;
import fr.catanna.autoplay.motion.Itinerary;
import fr.catanna.autoplay.world.Dens;
import fr.catanna.autoplay.world.Self;
import fr.catanna.autoplay.world.Survey;
import java.util.List;
import org.joml.Vector3d;
import org.joml.Vector3dc;

final class Foray implements Behavior {
    private static final double GROUNDS = 128;
    private static final double DEPTHS = 280;
    private static final double DOORSTEP = 24;
    private static final double FRESH = 0.9;
    private static final int MAX_SEARCHES = 3;
    private static final int MAX_DEATHS = 3;

    private final Kit kit;
    private final Voyage voyage;
    private final Scavenge scavenge;
    private final Stakeout stakeout;
    private final Prowl prowl;
    private String order;
    private String clan;
    private Lair lair;
    private Vector3dc camp;
    private boolean healing;
    private int searches;
    private int deaths;
    private int before;

    Foray(Kit kit, Fauna fauna, Voyage voyage, Scavenge scavenge) {
        this.kit = kit;
        this.voyage = voyage;
        this.scavenge = scavenge;
        prowl = new Prowl(kit);
        stakeout = new Stakeout(kit, fauna);
    }

    @Override
    public boolean act(float delta, Self self) {
        String ordered = kit.shared().behest().raid();
        if (ordered == null || !kit.shared().almanac().isDone()) {
            clan = null;
            order = null;
            return false;
        }
        if (!ordered.equals(order)) {
            open(self, ordered);
        }
        if (camp == null && !voyage.active() && searches == 0
            && !kit.shared().behest().armed(Quiver.arrows(self))) {
            return false;
        }
        if (camp == null || away(self, camp.x(), camp.z()) > (lair == null ? GROUNDS : DEPTHS)) {
            return travel(self);
        }
        if (recover(delta, self)) {
            return true;
        }
        if (stakeout.act(delta, self, clan)) {
            return true;
        }
        if (!prowl.sweep(delta, self)) {
            close("camp nettoye");
            return false;
        }
        return true;
    }

    @Override
    public boolean patient() {
        return stakeout.posted() || healing;
    }

    @Override
    public void interrupt() {
        healing = false;
        prowl.pause();
        stakeout.reset();
    }

    @Override
    public void abandon(Self self) {
        if (clan != null) {
            close("abandonne, tournait en rond");
        }
    }

    @Override
    public void mourn() {
        if (clan != null && camp != null && ++deaths >= MAX_DEATHS) {
            close("abandonne apres " + deaths + " morts");
        }
    }

    private void open(Self self, String ordered) {
        order = ordered;
        clan = Lair.clan(ordered);
        lair = Lair.names(ordered) ? new Lair(self.world(), ordered, self) : null;
        camp = null;
        searches = 0;
        deaths = 0;
        before = scavenge.slain(clan);
        prowl.open(List.of());
        interrupt();
    }

    private boolean descend(Self self) {
        if (!lair.answered()) {
            return false;
        }
        Dens.Den den = lair.nearest();
        if (den == null) {
            close("aucun repaire connu");
            return false;
        }
        if (away(self, den.x(), den.z()) < DOORSTEP || Lair.inside(den, self)) {
            camp = new Vector3d(den.x(), self.position().y(), den.z());
            prowl.open(Lair.beats(den));
            kit.voice().say(self, "Repaire " + clan + " en vue, " + den.rooms().size() + " salles");
            return true;
        }
        if (!voyage.active()) {
            voyage.travel(self, new Itinerary.Waypoint(den.x(), den.z()), "repaire " + clan);
        }
        return voyage.resume(self);
    }

    private boolean travel(Self self) {
        if (lair != null) {
            return descend(self);
        }
        if (camp == null && !voyage.active()) {
            prowl.open(Beat.around(self.position(), this::site));
        }
        if (camp == null && (!prowl.searched() || site(self.position().x(), self.position().z()))) {
            camp = new Vector3d(self.position());
            if (prowl.searched()) {
                prowl.open(Beat.around(camp, this::site));
            }
            kit.voice().say(self, "Camp " + clan + " en vue, commence l'assaut");
            return true;
        }
        if (voyage.active()) {
            return voyage.resume(self);
        }
        if (!self.settled()) {
            return false;
        }
        if (++searches > MAX_SEARCHES) {
            close("camp introuvable");
            return false;
        }
        voyage.begin(self, Quest.raiding(clan));
        return true;
    }

    private boolean site(double x, double z) {
        Survey.Site site = kit.shared().behest().inhabited(kit.survey()).at((int) Math.floor(x), (int) Math.floor(z));
        return Quest.raiding(clan).wanted().test(site);
    }

    private boolean recover(float delta, Self self) {
        healing = kit.threats().vigor(self) < FRESH && kit.hands().eat(delta, self);
        if (healing) {
            kit.legs().stop();
            kit.legs().rest(self);
        }
        return healing;
    }

    private void close(String outcome) {
        kit.voice().note("Autoplay raid on %s: %s, %d slain, %d deaths".formatted(
            order, outcome, scavenge.slain(clan) - before, deaths));
        kit.shared().behest().raided(lair == null && prowl.searched() ? camp : null);
        clan = null;
        order = null;
        kit.legs().stop();
    }

    private static double away(Self self, double x, double z) {
        return Math.hypot(x - self.position().x(), z - self.position().z());
    }
}
