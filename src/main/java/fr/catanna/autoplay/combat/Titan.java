package fr.catanna.autoplay.combat;

import java.util.List;
import java.util.Set;
import org.joml.Vector3dc;

public record Titan(Foe foe, Phase phase, Set<Omen> omens, double facingX, double facingZ, boolean fallen,
                    List<Vector3dc> barrels) {}
