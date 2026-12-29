package fr.catanna.autoplay.combat;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.server.core.modules.entity.component.BoundingBox;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import fr.catanna.autoplay.world.Self;

final class Girth {
    private Girth() {}

    static double of(Self self, Ref<EntityStore> ref) {
        BoundingBox body = ref == null || !ref.isValid() ? null
            : self.commands().getComponent(ref, BoundingBox.getComponentType());
        return body == null ? Sweep.BODY : Math.max(Sweep.BODY, body.getBoundingBox().getMax().x());
    }
}
