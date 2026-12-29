package fr.catanna.autoplay;

import com.hypixel.hytale.component.ComponentType;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.protocol.AnimationSlot;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.command.system.CommandContext;
import com.hypixel.hytale.server.core.command.system.basecommands.AbstractPlayerCommand;
import com.hypixel.hytale.server.core.entity.AnimationUtils;
import com.hypixel.hytale.server.core.modules.singleplayer.SingleplayerModule;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import fr.catanna.autoplay.behavior.PanelVoice;
import fr.catanna.autoplay.behavior.Shared;
import fr.catanna.autoplay.combat.Guard;

final class AutoplayCommand extends AbstractPlayerCommand {
    private final ComponentType<EntityStore, Autopilot> type;
    private final Shared shared;

    AutoplayCommand(ComponentType<EntityStore, Autopilot> type, Shared shared) {
        super("autoplay", "Toggles the autonomous player");
        this.type = type;
        this.shared = shared;
        requireNoPermission();
    }

    @Override
    protected void execute(CommandContext context, Store<EntityStore> store, Ref<EntityStore> ref,
                           PlayerRef player, World world) {
        if (!SingleplayerModule.isOwner(player)) {
            context.sendMessage(Message.raw("Autoplay : reserve au monde solo"));
            return;
        }
        if (store.getComponent(ref, type) == null) {
            store.addComponent(ref, type, new Autopilot(shared));
            context.sendMessage(Message.raw("Autoplay : actif"));
        } else {
            store.getComponent(ref, type).halt();
            store.removeComponent(ref, type);
            Guard.drop(store, ref);
            PanelVoice.hide(store, ref, player);
            AnimationUtils.stopAnimation(ref, AnimationSlot.Movement, true, store);
            context.sendMessage(Message.raw("Autoplay : arrete"));
        }
    }
}
