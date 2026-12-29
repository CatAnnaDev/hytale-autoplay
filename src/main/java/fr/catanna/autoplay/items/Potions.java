package fr.catanna.autoplay.items;

import com.hypixel.hytale.protocol.InteractionType;
import com.hypixel.hytale.server.core.entity.InteractionContext;
import com.hypixel.hytale.server.core.entity.InteractionManager;
import com.hypixel.hytale.server.core.inventory.InventoryComponent;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.inventory.container.ItemContainer;
import com.hypixel.hytale.server.core.modules.interaction.InteractionModule;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.RootInteraction;
import fr.catanna.autoplay.motion.Body;
import fr.catanna.autoplay.world.Self;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

final class Potions {
    private static final long LAPSE_NANOS = 250_000_000L;
    private static final double NANOS = 1e9;
    private static final double SLOWDOWN = 0.75;
    private static final String COOLDOWN = "ConsumeCooldown";
    private static final String EFFECT = "Effect";

    private final Body body;
    private final Map<Flask.Kind, Long> rested = new EnumMap<>(Flask.Kind.class);
    private Flask current;
    private float swallowed;
    private long touchedAt;

    Potions(Body body) {
        this.body = body;
    }

    String drink(float delta, Self self, Scene scene) {
        long now = System.nanoTime();
        if (current != null && now - touchedAt > LAPSE_NANOS) {
            current = null;
        }
        InventoryComponent.Hotbar hotbar =
            self.commands().getComponent(self.ref(), InventoryComponent.Hotbar.getComponentType());
        ItemContainer belt = hotbar.getInventory();
        boolean opening = current == null;
        if (opening && !open(self, scene, belt, now)) {
            return null;
        }
        short slot = Satchel.slotOf(belt, current.item());
        if (slot < 0) {
            current = null;
            return null;
        }
        touchedAt = now;
        if (slot != hotbar.getActiveSlot()) {
            Belt.select(self, hotbar, slot);
        }
        if (opening) {
            body.chew(self, belt.getItemStack(slot));
        }
        body.burden(SLOWDOWN);
        swallowed += delta;
        String item = current.item();
        if (swallowed >= current.seconds()) {
            swallow(self, belt, slot, now);
        }
        return item;
    }

    private boolean open(Self self, Scene scene, ItemContainer belt, long now) {
        Vitals vitals = Vitals.of(self);
        if (!Dosage.needy(vitals, scene)) {
            return false;
        }
        Flask chosen = Dosage.choose(vitals, scene, stock(self, now));
        if (chosen == null) {
            return false;
        }
        if (Satchel.slotOf(belt, chosen.item()) < 0) {
            ItemContainer storage = Satchel.storage(self);
            Belt.fetch(storage, Satchel.slotOf(storage, chosen.item()), belt);
        }
        current = chosen;
        swallowed = 0;
        return true;
    }

    private List<Flask> stock(Self self, long now) {
        List<Flask> stock = new ArrayList<>();
        for (Flask flask : Flask.ALL) {
            Long ready = flask.rest() > 0 ? rested.get(flask.kind()) : null;
            if ((ready == null || now - ready >= 0) && !Satchel.lacks(self, flask.item())) {
                stock.add(flask);
            }
        }
        return stock;
    }

    private void swallow(Self self, ItemContainer belt, short slot, long now) {
        Flask flask = current;
        current = null;
        ItemStack drunk = belt.getItemStack(slot);
        if (!belt.removeItemStackFromSlot(slot, 1).succeeded()) {
            return;
        }
        if (flask.rest() > 0) {
            rested.put(flask.kind(), now + (long) (flask.rest() * NANOS));
        }
        Map<String, String> outcomes = drunk.getItem().getInteractionVars();
        run(self, outcomes.get(COOLDOWN));
        run(self, outcomes.get(EFFECT));
    }

    private static void run(Self self, String root) {
        InteractionManager manager = self.commands().getComponent(
            self.ref(), InteractionModule.get().getInteractionManagerComponent());
        if (root == null || manager == null) {
            return;
        }
        InteractionContext context =
            InteractionContext.forInteraction(manager, self.ref(), InteractionType.ProjectileHit, self.commands());
        manager.startChain(self.ref(), self.commands(), InteractionType.ProjectileHit, context,
            RootInteraction.getRootInteractionOrUnknown(root));
    }
}
