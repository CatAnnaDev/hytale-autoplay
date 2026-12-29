package fr.catanna.autoplay.items;

import java.util.List;

final class Dosage {
    private static final double SAFE_THRESHOLD = 0.55;
    private static final double RISKY_THRESHOLD = 0.35;
    private static final double SICKENING = 10;
    private static final double WINDED = 0.3;
    private static final double SPENT = 0.6;
    private static final float QUICK_SECONDS = 0.5f;

    private Dosage() {}

    static boolean needy(Vitals vitals, Scene scene) {
        return vitals.vigor() < SAFE_THRESHOLD || sickened(vitals) || winded(vitals, scene) || spent(vitals, scene);
    }

    private static boolean sickened(Vitals vitals) {
        double venom = vitals.ailments().venom();
        return venom > 0 && venom >= Math.min(SICKENING, vitals.health());
    }

    static Flask choose(Vitals vitals, Scene scene, List<Flask> stock) {
        double venom = vitals.ailments().venom();
        Flask antidote = sickened(vitals) ? first(Flask.Kind.ANTIDOTE, vitals, scene, stock) : null;
        Flask cure = antidote != null && scene.harm(antidote.seconds()) < venom ? antidote : null;
        if (cure != null && (venom >= vitals.health() || vitals.vigor() >= RISKY_THRESHOLD)) {
            return cure;
        }
        Flask remedy = remedy(vitals, scene, stock);
        if (remedy != null) {
            return remedy;
        }
        if (cure != null) {
            return cure;
        }
        Flask tonic = winded(vitals, scene) ? first(Flask.Kind.STAMINA, vitals, scene, stock) : null;
        if (tonic != null) {
            return tonic;
        }
        Flask elixir = spent(vitals, scene) ? first(Flask.Kind.ENERGY, vitals, scene, stock) : null;
        return elixir != null && scene.harm(elixir.seconds()) == 0 ? elixir : null;
    }

    private static Flask remedy(Vitals vitals, Scene scene, List<Flask> stock) {
        Flask best = null;
        double most = 0;
        for (Flask flask : stock) {
            if (flask.kind() != Flask.Kind.HEALTH || !allowed(flask, vitals, scene)) {
                continue;
            }
            double harm = scene.harm(flask.seconds());
            double limit = scene.calm() || harm > 0 ? RISKY_THRESHOLD : SAFE_THRESHOLD;
            double gain = gain(flask, vitals, scene);
            if (vitals.vigor() < limit && gain > harm
                && (gain > most || gain == most && best != null && flask.rank() < best.rank())) {
                most = gain;
                best = flask;
            }
        }
        return best;
    }

    static double gain(Flask flask, Vitals vitals, Scene scene) {
        boolean undisturbed = scene.harm(flask.seconds() + Flask.SETTLING_SECONDS) == 0;
        return Math.min(vitals.ceiling() - vitals.health(),
            flask.flat() + vitals.ceiling() * (flask.now() + (undisturbed ? flask.later() : 0)));
    }

    private static Flask first(Flask.Kind kind, Vitals vitals, Scene scene, List<Flask> stock) {
        for (Flask flask : stock) {
            if (flask.kind() == kind && allowed(flask, vitals, scene)) {
                return flask;
            }
        }
        return null;
    }

    private static boolean allowed(Flask flask, Vitals vitals, Scene scene) {
        double harm = scene.harm(flask.seconds());
        boolean slowsEscape = scene.fleeing() && !scene.shot() && harm > 0 && flask.seconds() > QUICK_SECONDS;
        boolean outranked = flask.kind() == Flask.Kind.HEALTH && flask.rank() > 0
            && flask.rank() < vitals.ailments().mending();
        return harm < vitals.health() && !slowsEscape && !outranked;
    }

    private static boolean winded(Vitals vitals, Scene scene) {
        return scene.pressure() > 0 && !scene.fleeing() && vitals.stamina() < WINDED;
    }

    private static boolean spent(Vitals vitals, Scene scene) {
        return scene.formidable() && !scene.fleeing() && vitals.energy() < SPENT && !vitals.ailments().energized();
    }
}
