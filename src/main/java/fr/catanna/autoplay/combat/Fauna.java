package fr.catanna.autoplay.combat;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import fr.catanna.autoplay.items.Spoils;
import fr.catanna.autoplay.world.Self;
import java.util.List;

public interface Fauna {
    List<Prey> graze(Self self, Spoils spoils, MaterialQuantity wanted, double range);

    List<Foe> spot(Self self, Spoils spoils, double range);

    boolean alive(Self self, Foe foe);
}
