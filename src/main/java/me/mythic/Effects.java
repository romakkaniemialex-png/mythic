package me.mythic;

import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.function.Consumer;

/** Coloured shockwave, spiral and beams shown when an ability is used. */
final class Effects {
    private Effects() {}

    private static Color color(Weapon w) {
        return Color.fromRGB(switch (w) {
            case MJOLNIR -> 0x3F9BFF; case EXCALIBUR -> 0xFFE066; case GUNGNIR -> 0xFFB000;
            case TRIDENT -> 0x14D6C2; case ARTEMIS -> 0xC9B8FF; case LEVIATHAN -> 0x8FE8FF;
            case LAEVATEINN -> 0xFF4A10; case SCYTHE -> 0x8CFF4A; case SHADOWFANG -> 0x9B30FF;
            case RUYI -> 0xFF2F2F; case HERCULES -> 0xE8802A; case CHRONOS -> 0xD060FF;
        });
    }

    private static Particle accent(Weapon w) {
        return switch (w) {
            case MJOLNIR -> Particle.ELECTRIC_SPARK; case EXCALIBUR, ARTEMIS -> Particle.END_ROD;
            case GUNGNIR -> Particle.CRIT; case TRIDENT -> Particle.SPLASH; case LEVIATHAN -> Particle.SNOWFLAKE;
            case LAEVATEINN -> Particle.FLAME; case SCYTHE -> Particle.SOUL_FIRE_FLAME;
            case SHADOWFANG -> Particle.LARGE_SMOKE; case RUYI -> Particle.CLOUD;
            case HERCULES -> Particle.LAVA; case CHRONOS -> Particle.PORTAL;
        };
    }

    static void burst(MythicPlugin plugin, Player p, Weapon w) {
        Location c = p.getLocation();
        World world = c.getWorld();
        Particle.DustOptions dust = new Particle.DustOptions(color(w), 1.8f);
        world.playSound(c, Sound.ENTITY_EVOKER_CAST_SPELL, 1f, 1f);
        world.spawnParticle(accent(w), c.clone().add(0, 1, 0), 80, 0.6, 1, 0.6, 0.15);
        int[] tick = {0};
        Consumer<BukkitTask> step = task -> {
            int t = tick[0]++;
            if (t >= 16) { task.cancel(); return; }
            double radius = 0.8 + t * 0.45;
            for (int i = 0; i < 40; i++) { // expanding ring
                double a = Math.PI * 2 * i / 40;
                Location at = c.clone().add(Math.cos(a) * radius, 0.2, Math.sin(a) * radius);
                world.spawnParticle(Particle.DUST, at, 1, dust);
                if (i % 5 == 0) world.spawnParticle(accent(w), at, 2, 0.1, 0.2, 0.1, 0.02);
            }
            for (int i = 0; i < 3; i++) { // triple spiral that follows the player
                double a = t * 0.6 + Math.PI * 2 * i / 3;
                world.spawnParticle(Particle.DUST, p.getLocation().add(Math.cos(a) * 1.2, t * 0.2, Math.sin(a) * 1.2), 4, dust);
            }
        };
        plugin.getServer().getScheduler().runTaskTimer(plugin, step, 0L, 1L);
    }

    static void beam(Player p, Weapon w, double length) {
        Particle.DustOptions dust = new Particle.DustOptions(color(w), 2.2f);
        Location start = p.getEyeLocation();
        for (double d = 1.5; d <= length; d += 0.3) {
            Location at = start.clone().add(start.getDirection().multiply(d));
            at.getWorld().spawnParticle(Particle.DUST, at, 4, 0.15, 0.15, 0.15, 0, dust);
            at.getWorld().spawnParticle(accent(w), at, 1, 0.3, 0.3, 0.3, 0.02);
        }
    }
}
