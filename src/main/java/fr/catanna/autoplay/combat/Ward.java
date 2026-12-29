package fr.catanna.autoplay.combat;

import com.hypixel.hytale.server.core.entity.effect.EffectControllerComponent;
import fr.catanna.autoplay.world.Self;

public final class Ward {
    private Ward() {}

    public static boolean release(Self self) {
        EffectControllerComponent effects =
            self.commands().getComponent(self.ref(), EffectControllerComponent.getComponentType());
        if (effects == null || !effects.isInvulnerable() || !effects.getActiveEffects().isEmpty()) {
            return false;
        }
        effects.setInvulnerable(false);
        return true;
    }
}
