package fr.catanna.autoplay.motion;

import com.hypixel.hytale.protocol.AnimationSlot;
import com.hypixel.hytale.server.core.asset.type.itemanimation.config.ItemPlayerAnimations;
import com.hypixel.hytale.server.core.entity.AnimationUtils;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import fr.catanna.autoplay.world.Self;

final class Gesture {
    private static final String BARE_HANDS = "Default";
    private static final String[] BITES = {"Consume", "ConsumeSide", "Interact"};
    private static final String[] SWINGS = {"Chop", "Mine", "SwingLeft", "SwingDown", "Interact"};

    private Gesture() {}

    static void swing(Self self, ItemStack held) {
        play(self, held, SWINGS);
    }

    static void act(Self self, ItemStack held, String gesture) {
        play(self, held, new String[] {gesture, SWINGS[0], SWINGS[2]});
    }

    static void chew(Self self, ItemStack food) {
        play(self, food, BITES);
    }

    private static void play(Self self, ItemStack held, String[] choices) {
        String set = ItemStack.isEmpty(held) ? BARE_HANDS : held.getItem().getPlayerAnimationsId();
        ItemPlayerAnimations animations = ItemPlayerAnimations.getAssetMap().getAsset(set);
        if (animations == null) {
            return;
        }
        for (String choice : choices) {
            if (animations.getAnimations().containsKey(choice)) {
                AnimationUtils.playAnimation(self.ref(), AnimationSlot.Action, set, choice, true, self.commands());
                return;
            }
        }
    }

    static String gait(Self self, boolean sprint) {
        if (self.states().inFluid) {
            return sprint ? "SwimFast" : "Swim";
        }
        if (!self.states().onGround) {
            return sprint ? "JumpSprint" : "JumpRun";
        }
        return sprint ? "Sprint" : "Run";
    }
}
