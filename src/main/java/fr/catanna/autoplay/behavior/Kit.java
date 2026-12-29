package fr.catanna.autoplay.behavior;

import com.hypixel.hytale.server.core.universe.world.accessor.SectionReader;
import fr.catanna.autoplay.combat.Awareness;
import fr.catanna.autoplay.combat.Combat;
import fr.catanna.autoplay.items.Interaction;
import fr.catanna.autoplay.items.Workstations;
import fr.catanna.autoplay.motion.Navigation;
import fr.catanna.autoplay.world.Chronicle;
import fr.catanna.autoplay.world.Marker;
import fr.catanna.autoplay.world.Survey;

record Kit(Shared shared, SectionReader blocks, Navigation legs, Interaction hands, Workstations stations,
           Awareness threats, Combat weapons, Voice voice, Marker marker, Survey survey,
           Chronicle records) {}
