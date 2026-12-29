package fr.catanna.autoplay.combat;

import static fr.catanna.autoplay.combat.Flourish.hit;
import static fr.catanna.autoplay.combat.Flourish.leap;
import static fr.catanna.autoplay.combat.Flourish.pose;
import static fr.catanna.autoplay.combat.Flourish.swing;

import fr.catanna.autoplay.items.Style;
import java.util.ArrayList;
import java.util.List;

record Moves(List<Flourish> combo, float memory, Flourish opener, float openerBreath, Flourish finisher) {
    static final String SHOVING = "Guard_Bash_Damage";
    static final float SHOVE_BREATH = 2;
    static final double SHOVE_REACH = 2.5;
    static final Flourish SHOVE = new Flourish("GuardBash", List.of(
        hit(0.145, null, SHOVING, stab(SHOVE_REACH, 0.5))), 0.507);

    private static final Moves DAGGERS = daggers();
    private static final Moves SWORD = sword();
    private static final Moves BATTLEAXE = battleaxe();
    private static final Moves MACE = mace();
    private static final Moves LONGSWORD = longsword();
    private static final Moves AXE = axe();
    private static final Moves CLUB = club();
    private static final Moves FISTS =
        new Moves(List.of(swing("Chop", "", arc(2.5, 90), 0.111, 0.4)), 1, null, 0, null);

    static Moves of(Style style) {
        return switch (style) {
            case DAGGERS -> DAGGERS;
            case SWORD -> SWORD;
            case BATTLEAXE -> BATTLEAXE;
            case MACE -> MACE;
            case LONGSWORD -> LONGSWORD;
            case AXE -> AXE;
            case CLUB -> CLUB;
            case FISTS -> FISTS;
        };
    }

    private static Moves daggers() {
        Sweep stab = stab(2, 0.5);
        Flourish pounce = new Flourish("PounceStabCharging", List.of(
            leap(0.7, "Pounce", new Flourish.Leap(15, 2, 3, false, 4))), 0.8f,
            swing("PounceSweep", "Pounce_Sweep_Damage", stab(2.5, 2.25), 0.133, 0.399));
        Flourish razor = new Flourish("RazorstrikeCharging", List.of(
            leap(0.29, null, new Flourish.Leap(5, 0, 1, false, 0)),
            hit(0.291, "RazorstrikeSlash", "Razorstrike_Slash_Damage", stab(2.25, 0.75)),
            pose(0.42, "RazorstrikeSweep"),
            leap(0.55, null, new Flourish.Leap(5, 0, 1, false, 0)),
            hit(0.551, null, "Razorstrike_Sweep_Damage", stab(2.25, 1.5)),
            pose(0.724, "RazorstrikeLunge"),
            leap(0.857, null, new Flourish.Leap(15, 1, 5, false, 0)),
            hit(0.92, null, "Razorstrike_Lunge_Damage", stab(2.5, 0.75))), 1.168);
        return new Moves(List.of(
            swing("SwingLeft", "Swing_Left_Damage", stab, 0.066, 0.198),
            swing("SwingRight", "Swing_Right_Damage", stab, 0.066, 0.198),
            swing("StabLeft", "Stab_Left_Damage", stab, 0.066, 0.198),
            swing("StabRight", "Stab_Right_Damage", stab, 0.066, 0.198)), 1.2f, pounce, 4, razor);
    }

    private static Moves sword() {
        Sweep arc = arc(2.75, 90);
        Flourish thrust = new Flourish("StabDashCharging", List.of(
            leap(0.782, "StabDashCharged", new Flourish.Leap(20, 0, 1, false, 4)),
            hit(0.88, null, "Thrust_Damage", stab(2.25, 0.5))), 1.1);
        Flourish vortex = new Flourish("SpinRightCharging", List.of(
            hit(0.435, "SpinRightCharged", "Vortexstrike_Spin_Damage", arc(3, 360)),
            pose(0.565, "SpinRightStabDashCharging"),
            leap(1.13, "SpinRightStabDashCharged", new Flourish.Leap(8, 0, 1, false, 0)),
            hit(1.2, null, "Vortexstrike_Stab_Damage", stab(2.5, 0.5))), 1.53);
        return new Moves(List.of(
            swing("SwingLeft", "Swing_Left_Damage", arc, 0.111, 0.318),
            swing("SwingRight", "Swing_Right_Damage", arc, 0.111, 0.318),
            swing("SwingDownStrong", "Swing_Down_Damage", arc, 0.361, 0.625)), 2, thrust, 4, vortex);
    }

    private static Moves battleaxe() {
        Sweep arc = arc(3, 90);
        Flourish downstrike = new Flourish("DownstrikeCharging", List.of(
            leap(0.789, "DownstrikeLeap", new Flourish.Leap(12, 1, 2, true, 3))), 0.85f,
            swing("DownstrikeCharged", "Downstrike_Damage", stab(4, 0.5), 0.03, 0.245));
        List<Flourish.Beat> spins = new ArrayList<>();
        for (int spin = 0; spin < 10; spin++) {
            spins.add(hit(0.145 + 0.087 * spin, "WhirlwindChargedSpin", "Signature_Whirlwind_Damage", arc(3, 360)));
        }
        spins.add(hit(1.015, "WhirlwindCharged", "Signature_Whirlwind_Damage", arc(3, 210)));
        return new Moves(List.of(
            swing("SwingDownLeft", "Swing_Down_Left_Damage", arc, 0.348, 0.869),
            swing("SwingDownRight", "Swing_Down_Right_Damage", arc, 0.348, 0.869),
            swing("SwingDown", "Swing_Down_Damage", stab(3, 0.5), 0.4, 1)), 2.9f, downstrike, 3,
            new Flourish("WhirlwindCharging", List.copyOf(spins), 1.16));
    }

    private static Moves mace() {
        Sweep arc = arc(3, 120);
        Flourish slam = new Flourish("SwingDownCharging", List.of(
            leap(0.02, null, new Flourish.Leap(20, 4, 1, true, 0))), 0.25f,
            swing("SwingDownCharged", "Groundslam_Damage", arc(2.5, 360), 0.043, 0.652));
        return new Moves(List.of(
            swing("SwingLeft", "Swing_Left_Damage", arc, 0.536, 0.998),
            swing("SwingRight", "Swing_Right_Damage", arc, 0.536, 0.998),
            swing("SwingUpLeft", "Swing_Up_Left_Damage", arc, 0.536, 0.998)), 2.1f,
            new Flourish("SwingLeftCharging", List.of(
                pose(1.877, "SwingLeftCharged"),
                hit(1.949, null, "Swing_Left_Charged_Damage", arc(3, 180))), 2.383), 2, slam);
    }

    private static Moves longsword() {
        Sweep arc = arc(3, 60);
        return new Moves(List.of(
            swing("SwingLeft", "Longsword_Swing_Left_Damage", arc, 0.229, 0.52),
            swing("SwingRight", "Longsword_Swing_Right_Damage", arc, 0.229, 0.52),
            swing("SwingUpLeft", "Longsword_Swing_Up_Left_Damage", arc, 0.229, 0.52)), 1.25f, null, 0, null);
    }

    private static Moves axe() {
        Sweep arc = arc(2.5, 60);
        return new Moves(List.of(
            swing("SwingDownLeft", "Axe_Swing_Down_Left_Damage", arc, 0.244, 0.555),
            swing("SwingUpRight", "Axe_Swing_Up_Right_Damage", arc, 0.244, 0.555)), 1.25f, null, 0, null);
    }

    private static Moves club() {
        Sweep arc = arc(2.5, 90);
        return new Moves(List.of(
            swing("SwingLeft", "Club_Swing_Left_Damage", arc, 0.267, 0.601),
            swing("SwingRight", "Club_Swing_Right_Damage", arc, 0.267, 0.601)), 1.25f, null, 0, null);
    }

    private static Sweep arc(double reach, double degrees) {
        return new Sweep(reach, Math.toRadians(degrees / 2));
    }

    private static Sweep stab(double reach, double side) {
        return new Sweep(reach, Math.atan2(side, reach));
    }
}
