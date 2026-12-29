package fr.catanna.autoplay.world;

import com.hypixel.hytale.builtin.portals.resources.PortalWorld;
import com.hypixel.hytale.builtin.portals.ui.LeavePortalButtonUI;

public final class Lease {
    private Lease() {}

    public static double remaining(Self self) {
        PortalWorld portal = portal(self);
        return portal == null || !portal.exists() || !portal.hasTimeLimit()
            ? Double.POSITIVE_INFINITY : portal.getRemainingSeconds(self.world());
    }

    public static boolean leave(Self self) {
        PortalWorld portal = portal(self);
        if (portal == null || !portal.exists() || !portal.isAllowPlayersToLeaveViaMap()) {
            return false;
        }
        self.commands().run(store -> LeavePortalButtonUI.executeLeavePortal(self.player(), self.ref(), store));
        return true;
    }

    private static PortalWorld portal(Self self) {
        return self.commands().getResource(PortalWorld.getResourceType());
    }
}
