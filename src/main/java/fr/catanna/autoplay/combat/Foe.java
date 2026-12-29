package fr.catanna.autoplay.combat;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import org.joml.Vector3dc;

public record Foe(Ref<EntityStore> ref, String name, Vector3dc position, double distance, float health, float maxHealth,
           Bite bite, boolean hunting, double speed, boolean striking) {
    public Foe(Ref<EntityStore> ref, String name, Vector3dc position, double distance, float health, float maxHealth,
               Bite bite, boolean hunting) {
        this(ref, name, position, distance, health, maxHealth, bite, hunting, 0);
    }

    public Foe(Ref<EntityStore> ref, String name, Vector3dc position, double distance, float health, float maxHealth,
               Bite bite, boolean hunting, double speed) {
        this(ref, name, position, distance, health, maxHealth, bite, hunting, speed, false);
    }

    Foe paced(double times) {
        return new Foe(ref, name, position, distance, health, maxHealth, bite.paced(bite.seconds() * times), hunting, speed, striking);
    }

    boolean rushes() {
        return hunting && bite.shot() == null;
    }

    boolean shadows(double pace) {
        return hunting && speed > pace && bite.shot() != null && distance < Shot.RANGE;
    }

    boolean catches(double pace, double within) {
        return hunting && speed > pace && distance - Combat.REACH < within * (speed - pace);
    }
}
