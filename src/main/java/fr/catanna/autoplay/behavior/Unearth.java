package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.world.Self;
import org.joml.Vector3i;

final class Unearth implements Behavior {
    private final Kit kit;
    private boolean buried;
    private boolean digging;
    private float health;

    Unearth(Kit kit) {
        this.kit = kit;
    }

    @Override
    public boolean act(float delta, Self self) {
        Vector3i head = head(self);
        if (!solid(head)) {
            interrupt();
            return false;
        }
        float now = kit.threats().health(self);
        boolean choking = buried && now < health;
        buried = true;
        health = now;
        if (!digging && !choking) {
            return false;
        }
        if (!digging) {
            digging = true;
            kit.voice().say(self, "Enseveli, se degage");
        }
        kit.legs().stop();
        kit.legs().rest(self);
        kit.marker().block(self, head);
        kit.hands().gather(delta, self, head);
        return true;
    }

    @Override
    public boolean essential() {
        return true;
    }

    @Override
    public boolean patient() {
        return digging;
    }

    @Override
    public void interrupt() {
        buried = false;
        digging = false;
    }

    private boolean solid(Vector3i cell) {
        return kit.legs().terrain().at(cell.x, cell.y, cell.z).solid();
    }

    private static Vector3i head(Self self) {
        return new Vector3i((int) Math.floor(self.position().x()), (int) Math.floor(self.position().y() + Self.EYE_HEIGHT),
            (int) Math.floor(self.position().z()));
    }
}
