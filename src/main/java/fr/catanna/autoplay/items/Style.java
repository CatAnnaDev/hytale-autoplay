package fr.catanna.autoplay.items;

import com.hypixel.hytale.server.core.inventory.ItemStack;
import java.util.List;

public enum Style {
    DAGGERS("Weapon_Daggers_", "Weapon_Daggers_Primary_", 0.792, 2, true,
        "Swing_Left_Damage", "Swing_Right_Damage", "Stab_Left_Damage", "Stab_Right_Damage"),
    SWORD("Weapon_Sword_", "Weapon_Sword_Primary_", 1.261, 2.75, true,
        "Swing_Left_Damage", "Swing_Right_Damage", "Swing_Down_Damage"),
    BATTLEAXE("Weapon_Battleaxe_", "Weapon_Battleaxe_Primary_", 2.738, 3, true,
        "Swing_Down_Left_Damage", "Swing_Down_Right_Damage", "Swing_Down_Damage"),
    MACE("Weapon_Mace_", "Weapon_Mace_Primary_", 2.994, 3, true,
        "Swing_Left_Damage", "Swing_Right_Damage", "Swing_Up_Left_Damage"),
    LONGSWORD("Weapon_Longsword_", "", 1.56, 3, false,
        "Longsword_Swing_Left_Damage", "Longsword_Swing_Right_Damage", "Longsword_Swing_Up_Left_Damage"),
    AXE("Weapon_Axe_", "", 1.11, 2.5, false, "Axe_Swing_Down_Left_Damage", "Axe_Swing_Up_Right_Damage"),
    CLUB("Weapon_Club_", "", 1.202, 2.5, false, "Club_Swing_Left_Damage", "Club_Swing_Right_Damage"),
    FISTS("", "", 0.4, 2.5, false);

    private final String prefix;
    private final String standard;
    private final double seconds;
    private final double reach;
    private final boolean guards;
    private final List<String> blows;

    Style(String prefix, String standard, double seconds, double reach, boolean guards, String... blows) {
        this.prefix = prefix;
        this.standard = standard;
        this.seconds = seconds;
        this.reach = reach;
        this.guards = guards;
        this.blows = List.of(blows);
    }

    public static Style of(ItemStack stack) {
        return ItemStack.isEmpty(stack) || stack.isBroken() ? FISTS : of(stack.getItemId());
    }

    public static Style of(String item) {
        for (Style style : values()) {
            if (style != FISTS && item.startsWith(style.prefix)) {
                return style;
            }
        }
        return FISTS;
    }

    public double seconds() {
        return seconds;
    }

    public double reach() {
        return reach;
    }

    public boolean guards() {
        return guards;
    }

    public String stance() {
        return prefix + "Secondary_Guard_Wield";
    }

    public List<String> blows() {
        return blows;
    }

    String standard(String blow) {
        return standard + blow;
    }
}
