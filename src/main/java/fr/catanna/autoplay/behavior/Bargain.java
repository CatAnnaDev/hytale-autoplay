package fr.catanna.autoplay.behavior;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.spatial.SpatialResource;
import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import com.hypixel.hytale.server.npc.NPCPlugin;
import com.hypixel.hytale.server.npc.components.NPCComponent;
import fr.catanna.autoplay.items.Market;
import fr.catanna.autoplay.items.Satchel;
import fr.catanna.autoplay.items.Stall;
import fr.catanna.autoplay.motion.Navigation;
import fr.catanna.autoplay.world.Self;
import java.util.List;
import org.joml.Vector3dc;

final class Bargain implements Behavior {
    private static final double SIGHT = 60;
    private static final double REACH = 3;
    private static final double EYES = 1.2;
    private static final double DRIFT = 2;
    private static final float CLICK_SECONDS = 0.6f;
    private static final float PATIENCE_SECONDS = 45;

    private final Kit kit;
    private Market.Offer offer;
    private Ref<EntityStore> merchant;
    private int wanted;
    private float spent;
    private float untilClick;
    private boolean open;

    Bargain(Kit kit) {
        this.kit = kit;
    }

    boolean begin(Self self, Market market, MaterialQuantity material, int missing) {
        for (Market.Offer candidate : market.offers(material.getItemId())) {
            Ref<EntityStore> seller =
                Stall.stocked(self, candidate.shop(), candidate.item()) < 0 ? null : seller(self, candidate.shop());
            if (seller != null) {
                offer = candidate;
                merchant = seller;
                wanted = count(self) + missing;
                spent = 0;
                untilClick = CLICK_SECONDS;
                kit.voice().say(self, "Va marchander " + Names.pretty(offer.item()));
                head(self);
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean act(float delta, Self self) {
        if (offer == null) {
            return false;
        }
        spent += delta;
        if (!merchant.isValid() || spent > PATIENCE_SECONDS) {
            leave(self);
            return false;
        }
        Vector3dc place = place(self, merchant);
        if (place.distance(self.position()) > (open ? REACH + DRIFT : REACH)) {
            if (kit.legs().go(delta, self) != Navigation.Progress.MOVING && self.settled()) {
                head(self);
            }
            return true;
        }
        kit.legs().rest(self);
        kit.legs().face(self, place.x(), place.y() + EYES, place.z());
        untilClick -= delta;
        if (untilClick > 0) {
            return true;
        }
        untilClick = CLICK_SECONDS;
        if (!open) {
            Stall.open(self, offer.shop());
            open = true;
            return true;
        }
        int trade = count(self) >= wanted ? -1 : Stall.stocked(self, offer.shop(), offer.item());
        if (trade < 0 || !Stall.buy(self, trade)) {
            leave(self);
            return false;
        }
        kit.voice().say(self, "Echange contre " + offer.quantity() + " " + Names.pretty(offer.item()));
        return true;
    }

    @Override
    public void interrupt() {
        offer = null;
        open = false;
    }

    private void leave(Self self) {
        if (open) {
            Stall.close(self);
        }
        interrupt();
        kit.legs().stop();
    }

    private void head(Self self) {
        Vector3dc place = place(self, merchant);
        kit.legs().head(self.position(), (int) Math.floor(place.x()), (int) Math.floor(place.y()),
            (int) Math.floor(place.z()));
    }

    private int count(Self self) {
        return new Satchel(self, kit.stations()).count(new MaterialQuantity(offer.item(), null, null, 1, null));
    }

    private static Ref<EntityStore> seller(Self self, String shop) {
        List<Ref<EntityStore>> nearby = SpatialResource.getThreadLocalReferenceList();
        self.commands().getResource(NPCPlugin.get().getNpcSpatialResource())
            .getSpatialStructure().ordered(self.position(), SIGHT, nearby);
        for (Ref<EntityStore> ref : nearby) {
            NPCComponent creature = ref.isValid()
                ? self.commands().getComponent(ref, NPCComponent.getComponentType()) : null;
            if (creature != null && creature.getRoleName() != null && creature.getRoleName().startsWith(shop)) {
                return ref;
            }
        }
        return null;
    }

    private static Vector3dc place(Self self, Ref<EntityStore> ref) {
        return self.commands().getComponent(ref, TransformComponent.getComponentType()).getPosition();
    }
}
