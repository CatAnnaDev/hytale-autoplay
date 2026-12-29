package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.items.Bunk;
import fr.catanna.autoplay.items.Masonry;
import fr.catanna.autoplay.items.Step;
import fr.catanna.autoplay.motion.Navigation;
import fr.catanna.autoplay.world.Chamber;
import fr.catanna.autoplay.world.Daylight;
import fr.catanna.autoplay.world.Self;
import org.joml.Vector3i;

final class Shelter implements Behavior {
    private static final float THINK_SECONDS = 1;
    private static final float REST_SECONDS = 4;
    private static final float BUILD_SECONDS = 90;
    private static final double DANGER_RANGE = 24;
    private static final double YARD = 12;
    private static final float SLOWEST_PACE = 2.5f;
    private static final int MAX_FAILURES = 3;
    private static final int MAX_NAPS = 2;

    private enum Task { NONE, HOME, BED, CAMP, BUILD }

    private final Kit kit;
    private final Bunk bunk;
    private final Camp camp;
    private final Refuge refuge;
    private final Workshop workshop;
    private final NightShift shift;
    private final Bedding bedding;
    private final Pursuit pursuit;
    private final Errand errand;
    private final Mason mason;
    private final Cot cot;
    private Task task = Task.NONE;
    private Vector3i bed;
    private boolean returned;
    private boolean bold;
    private int failures;
    private int naps;
    private int beds;
    private float untilThought;
    private float spent;
    private float limit;

    Shelter(Kit kit, Bunk bunk, Camp camp, Refuge refuge, Workshop workshop, NightShift shift, Bedding bedding) {
        this.kit = kit;
        this.bunk = bunk;
        this.camp = camp;
        this.refuge = refuge;
        this.workshop = workshop;
        this.shift = shift;
        this.bedding = bedding;
        pursuit = new Pursuit(kit);
        errand = new Errand(kit);
        mason = new Mason(kit, refuge);
        cot = new Cot(kit, bunk, camp);
    }

    @Override
    public boolean act(float delta, Self self) {
        untilThought -= delta;
        if (task == Task.NONE) {
            if (untilThought > 0 || !self.settled() || !kit.shared().almanac().isDone()) {
                return false;
            }
            untilThought = THINK_SECONDS;
            if (!Daylight.night(self)) {
                dawn();
                return !kit.threats().near(self.position(), DANGER_RANGE) && bedding.prepare(self, pursuit);
            }
            return wanted(self) && decide(self);
        }
        spent += delta;
        if (spent > limit) {
            fail(self);
            return false;
        }
        switch (task) {
            case HOME -> home(delta, self);
            case BED -> settle(cot.advance(delta, self), self);
            case CAMP -> settle(camp.advance(delta, self), self);
            case BUILD -> settle(mason.advance(delta, self), self);
            case NONE -> {}
        }
        return true;
    }

    @Override
    public void interrupt() {
        task = Task.NONE;
        camp.pause();
    }

    private void dawn() {
        failures = 0;
        naps = 0;
        beds = 0;
        returned = false;
        bold = false;
        shift.reset();
    }

    private boolean wanted(Self self) {
        bedding.reset();
        return failures < MAX_FAILURES && (camp.housed(self) || Daylight.outdoors(self, kit.legs().terrain()))
            && !kit.threats().near(self.position(), DANGER_RANGE);
    }

    private boolean decide(Self self) {
        double handicap = pursuit.handicap(self);
        if (handicap == 0) {
            return stay(self);
        }
        bed = naps >= MAX_NAPS ? null : camp.housed(self) ? camp.bed(self) : bunk.locate(self);
        Vector3i home = returned || naps >= MAX_NAPS ? null : bunk.home(self);
        boolean portable = naps < MAX_NAPS && beds < MAX_NAPS && bedding.craftable(self);
        int bricks = Masonry.bricks(self);
        double pitching = !portable ? Vesper.NEVER
            : Vesper.campSeconds(bricks, Chamber.MOST_BRICKS, bunk.supplants(self, self.position()));
        return switch (pursuit.choose(self, bed, home, pitching)) {
            case STAY -> stay(self);
            case BED -> board(self, bricks);
            case HOME -> travel(self, home, "La nuit tombe, rentre dormir dans son lit");
            case CAMP -> goBase(self, handicap) || pitch(self, bricks);
            case COCOON -> goBase(self, handicap) || cocoon(self, bricks);
        };
    }

    private boolean stay(Self self) {
        untilThought = REST_SECONDS;
        if (!bold) {
            bold = true;
            kit.voice().say(self, "Nuit : bien arme, chasse les morts-vivants");
        }
        return false;
    }

    private boolean travel(Self self, Vector3i place, String thought) {
        returned = true;
        if (!errand.begin(self, place)) {
            return false;
        }
        start(self, Task.HOME, thought);
        limit += (float) self.position().distance(place.x, place.y, place.z) / SLOWEST_PACE;
        return true;
    }

    private boolean goBase(Self self, double handicap) {
        Vector3i bench = returned || handicap < Vesper.HELPLESS ? null : kit.stations().locate(self, Annex.WORKBENCH);
        return bench != null && self.position().distance(bench.x, bench.y, bench.z) > YARD
            && travel(self, bench, "La nuit tombe, rentre a la base");
    }

    private boolean board(Self self, int bricks) {
        int shortage = kit.records().deed().guards(bed) ? Chamber.UNFIT : camp.shortage(self, bed, bricks);
        if (shortage > 0 && shift.quarry(self)) {
            return true;
        }
        if (shortage == 0 && camp.board(self, bed)) {
            return start(self, Task.CAMP, "Va dormir a l'abri");
        }
        if (!cot.begin(self, bed)) {
            fail(self);
            return false;
        }
        return start(self, Task.BED, "Va dormir");
    }

    private boolean pitch(Self self, int bricks) {
        if (camp.pitch(self, bricks)) {
            return start(self, Task.CAMP, "Monte un abri autour d'un lit");
        }
        return bricks < Chamber.MOST_BRICKS && shift.quarry(self) || layBed(self) || cocoon(self, bricks);
    }

    private boolean cocoon(Self self, int bricks) {
        if (shift.mine(self)) {
            return true;
        }
        if (mason.begin(self, bricks)) {
            return start(self, Task.BUILD, "Construit un abri pour la nuit");
        }
        if (bricks < Mason.MAX_WALLS && shift.quarry(self)) {
            return true;
        }
        fail(self);
        return false;
    }

    private boolean start(Self self, Task next, String thought) {
        task = next;
        spent = 0;
        limit = BUILD_SECONDS;
        kit.voice().say(self, thought);
        return true;
    }

    private boolean layBed(Self self) {
        if (beds >= MAX_NAPS || !Handicraft.secure(kit, self, Bunk.ITEM)) {
            return false;
        }
        boolean begun = workshop.begin(self, new Step.Place(Bunk.ITEM, Bunk.ITEM));
        if (begun) {
            beds++;
            kit.voice().say(self, "Pose un lit");
        }
        return begun;
    }

    private void home(float delta, Self self) {
        if (errand.advance(delta, self) != Navigation.Progress.MOVING) {
            task = Task.NONE;
            untilThought = 0;
        }
    }

    private void settle(Navigation.Progress progress, Self self) {
        switch (progress) {
            case MOVING -> {}
            case ARRIVED -> {
                if (task == Task.BUILD) {
                    kit.voice().say(self, "A l'abri jusqu'au matin");
                } else {
                    naps++;
                }
                task = Task.NONE;
                untilThought = REST_SECONDS;
                camp.pause();
            }
            case STUCK, SHUT -> fail(self);
        }
    }

    private void fail(Self self) {
        if (task == Task.BUILD && mason.started()) {
            refuge.leave();
        }
        beds += task == Task.CAMP ? 1 : 0;
        task = Task.NONE;
        camp.pause();
        kit.legs().stop();
        if (++failures >= MAX_FAILURES) {
            kit.voice().say(self, "Pas d'abri possible, continue prudemment");
        }
    }
}
