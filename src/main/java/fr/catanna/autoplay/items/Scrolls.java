package fr.catanna.autoplay.items;

import com.hypixel.hytale.protocol.InteractionType;
import com.hypixel.hytale.server.core.entity.InteractionContext;
import com.hypixel.hytale.server.core.entity.InteractionManager;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.inventory.InventoryComponent;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.inventory.container.ItemContainer;
import com.hypixel.hytale.server.core.modules.interaction.InteractionModule;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.RootInteraction;
import fr.catanna.autoplay.world.Self;
import java.util.Set;

public final class Scrolls {
    private Scrolls() {}

    public static Set<String> known(Self self) {
        Player player = self.commands().getComponent(self.ref(), Player.getComponentType());
        return player == null ? Set.of() : player.getPlayerConfigData().getKnownRecipes();
    }

    static String read(Self self) {
        ItemContainer inventory = Satchel.of(self);
        for (short slot = 0; slot < inventory.getCapacity(); slot++) {
            ItemStack stack = inventory.getItemStack(slot);
            if (!ItemStack.isEmpty(stack) && stack.getItemId().startsWith(Codex.SCROLL)
                && stack.getItem().getInteractions().containsKey(InteractionType.Secondary)
                && !known(self).contains(stack.getItemId().substring(Codex.SCROLL.length()))) {
                return study(self, stack.getItemId()) ? stack.getItemId() : null;
            }
        }
        return null;
    }

    private static boolean study(Self self, String scroll) {
        InventoryComponent.Hotbar hotbar =
            self.commands().getComponent(self.ref(), InventoryComponent.Hotbar.getComponentType());
        ItemContainer belt = hotbar.getInventory();
        if (Satchel.slotOf(belt, scroll) < 0) {
            ItemContainer storage = Satchel.storage(self);
            Belt.fetch(storage, Satchel.slotOf(storage, scroll), belt);
        }
        short slot = Satchel.slotOf(belt, scroll);
        InteractionManager manager = self.commands().getComponent(
            self.ref(), InteractionModule.get().getInteractionManagerComponent());
        if (slot < 0 || manager == null) {
            return false;
        }
        Belt.select(self, hotbar, slot);
        InteractionContext context =
            InteractionContext.forInteraction(manager, self.ref(), InteractionType.Secondary, self.commands());
        return manager.tryStartChain(self.ref(), self.commands(), InteractionType.Secondary, context,
            RootInteraction.getRootInteractionOrUnknown(
                belt.getItemStack(slot).getItem().getInteractions().get(InteractionType.Secondary)));
    }
}
