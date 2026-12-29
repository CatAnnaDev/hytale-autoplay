package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.world.Self;
import java.util.function.Predicate;

final class Sideline implements Behavior {
    private final Behavior chore;
    private final Predicate<Self> occupied;
    private boolean running;
    private float owed;

    Sideline(Behavior chore, Predicate<Self> occupied) {
        this.chore = chore;
        this.occupied = occupied;
    }

    @Override
    public boolean act(float delta, Self self) {
        if (!running && occupied.test(self)) {
            owed += delta;
            return false;
        }
        running = chore.act(delta + owed, self);
        owed = 0;
        return running;
    }

    @Override
    public void interrupt() {
        running = false;
        chore.interrupt();
    }

    @Override
    public void mourn() {
        chore.mourn();
    }

    @Override
    public boolean brief() {
        return chore.brief();
    }

    @Override
    public boolean patient() {
        return chore.patient();
    }

    @Override
    public boolean essential() {
        return chore.essential();
    }

    @Override
    public String title() {
        return chore.title();
    }
}
