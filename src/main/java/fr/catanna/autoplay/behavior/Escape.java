package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.motion.Navigation;
import fr.catanna.autoplay.world.Self;

final class Escape implements Behavior {
    private static final float PATIENCE_SECONDS = 5;
    private static final int[] DISTANCES = {6, 3, 1};

    private final Kit kit;
    private final Burrow burrow;
    private final Vigil vigil = new Vigil(PATIENCE_SECONDS);

    Escape(Kit kit) {
        this.kit = kit;
        burrow = new Burrow(kit);
    }

    @Override
    public boolean act(float delta, Self self) {
        if (!burrow.active() && (!vigil.stalled(delta, self.position(), 0) || !self.settled() || !plan(self))) {
            return false;
        }
        if (burrow.advance(delta, self) != Navigation.Progress.MOVING) {
            interrupt();
            kit.legs().stop();
        }
        return true;
    }

    @Override
    public boolean essential() {
        return true;
    }

    @Override
    public void interrupt() {
        burrow.drop();
    }

    private boolean plan(Self self) {
        for (int distance : DISTANCES) {
            if (burrow.outwards(self, distance)) {
                kit.voice().say(self, "Coince, se fraie une sortie");
                return true;
            }
        }
        kit.voice().note("Autoplay finds no way out at %.1f %.1f %.1f, %s".formatted(
            self.position().x(), self.position().y(), self.position().z(), surroundings(self)));
        return false;
    }

    private String surroundings(Self self) {
        int x = (int) Math.floor(self.position().x());
        int y = (int) Math.floor(self.position().y() + 0.2);
        int z = (int) Math.floor(self.position().z());
        StringBuilder text = new StringBuilder();
        for (int height = -1; height <= 2; height++) {
            text.append(height).append(':');
            for (int side = 0; side < 9; side++) {
                text.append(kit.legs().terrain().at(x + side / 3 - 1, y + height, z + side % 3 - 1).name().charAt(0));
            }
            text.append(' ');
        }
        return text.toString();
    }
}
