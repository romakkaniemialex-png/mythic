package me.mythic;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import java.util.Locale;


/** Every weapon: base item, name, ability text, cooldown (seconds) and altar cost. Edit costs here. */
public enum Weapon {
    MJOLNIR(Material.MACE, "Mjolnir", "Thunder Call: lightning strikes where you aim", 12,
            "LDL/LHL/.B.", "L:LIGHTNING_ROD:2 D:DIAMOND:16 H:HEAVY_CORE:1 B:BREEZE_ROD:4"),
    EXCALIBUR(Material.DIAMOND_SWORD, "Excalibur", "Holy Radiance: burst that hurts foes and heals you", 25,
            ".G./GNG/.S.", "G:GOLD_BLOCK:4 N:NETHER_STAR:1 S:DIAMOND_SWORD:1"),
    GUNGNIR(Material.DIAMOND_SWORD, "Gungnir", "Odin's Charge: dash and pierce everything ahead", 10,
            "..D/.BE/R..", "D:DIAMOND:24 B:BLAZE_ROD:8 E:ENDER_PEARL:16 R:STICK:16"),
    TRIDENT(Material.TRIDENT, "Poseidon's Wrath", "Tidal Wave: blast enemies away", 14,
            "PTP/PHP/.P.", "P:PRISMARINE_SHARD:16 T:TRIDENT:1 H:HEART_OF_THE_SEA:1"),
    ARTEMIS(Material.BOW, "Bow of Artemis", "Dragon Breath: shots are dragon breath; F fires 5", 10,
            ".QM/QBM/.QM", "Q:QUARTZ_BLOCK:10 B:BOW:1 M:PHANTOM_MEMBRANE:3"),
    LEVIATHAN(Material.DIAMOND_AXE, "Leviathan Axe", "Frost Nova: freeze everything nearby", 18,
            "II./IA./.D.", "I:BLUE_ICE:16 A:DIAMOND_AXE:1 D:DIAMOND:8"),
    LAEVATEINN(Material.NETHERITE_SWORD, "Laevateinn", "Ragnarok Flame: a wave of fire", 15,
            ".N./MNM/.B.", "N:NETHERITE_INGOT:1 M:MAGMA_BLOCK:32 B:BLAZE_ROD:16"),
    SCYTHE(Material.NETHERITE_SWORD, "Reaper's Scythe", "Soul Harvest: wither nearby foes and steal life. Hits heal you", 22,
            "WWW/.NS/.S.", "W:WITHER_SKELETON_SKULL:1 N:NETHERITE_INGOT:1 S:SOUL_SAND:16"),
    SHADOWFANG(Material.IRON_SWORD, "Shadowfang", "Shadow Step: teleport behind your target", 8,
            ".E./OEO/.P.", "E:ECHO_SHARD:2 O:OBSIDIAN:16 P:ENDER_PEARL:16"),
    RUYI(Material.NETHERITE_SHOVEL, "Ruyi Jingu Bang", "Monkey King Spin: launch foes and leap", 12,
            "..G/.I./G..", "G:GOLD_BLOCK:6 I:IRON_BLOCK:16"),
    HERCULES(Material.NETHERITE_AXE, "Club of Hercules", "Titan Slam: crushing shockwave", 16,
            ".OO/.NO/A..", "O:OAK_LOG:32 N:NETHERITE_INGOT:2 A:ANCIENT_DEBRIS:4"),
    CHRONOS(Material.DIAMOND_SWORD, "Chronos Edge", "Time Lock: nearly stop nearby foes", 35,
            "ACA/CNC/ACA", "A:AMETHYST_SHARD:8 C:CLOCK:2 N:NETHER_STAR:1");

    public final Material base;
    public final String title, ability;
    public final int cooldown;
    /** 9 slots, row by row; null = empty. */
    public final ItemStack[] recipe = new ItemStack[9];

    Weapon(Material base, String title, String ability, int cooldown, String shape, String keys) {
        this.base = base; this.title = title; this.ability = ability; this.cooldown = cooldown;
        String slots = shape.replace("/", "");
        for (String k : keys.split(" ")) {
            String[] part = k.split(":");
            for (int i = 0; i < 9; i++)
                if (slots.charAt(i) == part[0].charAt(0))
                    recipe[i] = new ItemStack(Material.valueOf(part[1]), Integer.parseInt(part[2]));
        }
    }

    public String id() { return name().toLowerCase(Locale.ROOT); }

    public static Weapon byId(String id) {
        for (Weapon w : values()) if (w.id().equalsIgnoreCase(id)) return w;
        return null;
    }
}
