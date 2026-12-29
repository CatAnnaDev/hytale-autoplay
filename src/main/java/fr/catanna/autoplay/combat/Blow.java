package fr.catanna.autoplay.combat;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.protocol.InteractionType;
import com.hypixel.hytale.server.core.asset.type.item.config.Item;
import com.hypixel.hytale.server.core.entity.InteractionContext;
import com.hypixel.hytale.server.core.entity.InteractionManager;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.modules.entity.damage.Damage;
import com.hypixel.hytale.server.core.modules.entity.damage.DamageCause;
import com.hypixel.hytale.server.core.modules.entity.damage.DamageSystems;
import com.hypixel.hytale.server.core.modules.interaction.InteractionModule;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.Interaction;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.RootInteraction;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import fr.catanna.autoplay.items.Blades;
import fr.catanna.autoplay.world.Self;
import java.util.Map;

final class Blow {
    private static final String DONOR = "Weapon_Crossbow_Iron";

    private Blow() {}

    private static String shove(Map<String, String> moves) {
        String own = moves == null ? null : moves.get(Moves.SHOVING);
        Item donor = own == null ? Item.getAssetMap().getAsset(DONOR) : null;
        return donor == null ? own : donor.getInteractionVars().get(Moves.SHOVING);
    }

    static void land(Self self, Ref<EntityStore> target, ItemStack held, String name, int combo) {
        Map<String, String> moves = ItemStack.isEmpty(held) ? null : held.getItem().getInteractionVars();
        String root = Moves.SHOVING.equals(name) ? shove(moves) : moves == null ? null : moves.get(name);
        InteractionManager manager = self.commands().getComponent(
            self.ref(), InteractionModule.get().getInteractionManagerComponent());
        if (Moves.SHOVING.equals(name) && root == null) {
            return;
        }
        if (root == null || manager == null) {
            float[] swings = Blades.swings(held);
            DamageSystems.executeDamage(target, self.commands(), new Damage(
                new Damage.EntitySource(self.ref()), DamageCause.PHYSICAL, swings[combo % swings.length]));
            return;
        }
        InteractionContext context =
            InteractionContext.forInteraction(manager, self.ref(), InteractionType.ProjectileHit, self.commands());
        context.getMetaStore().putMetaObject(Interaction.TARGET_ENTITY, target);
        manager.startChain(self.ref(), self.commands(), InteractionType.ProjectileHit, context,
            RootInteraction.getRootInteractionOrUnknown(root));
    }
}
