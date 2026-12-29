package me.mythic;

import net.kyori.adventure.text.Component;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.*;

public class Abilities implements Listener {
    private final MythicPlugin plugin;
    private final Map<String, Long> ready = new HashMap<>();
    private boolean casting; // stops ability damage from triggering on-hit effects

    public Abilities(MythicPlugin plugin) { this.plugin = plugin; }

    @EventHandler
    public void onSwap(PlayerSwapHandItemsEvent e) {
        Player p = e.getPlayer();
        Weapon w = plugin.weaponOf(p.getInventory().getItemInMainHand());
        if (w == null) return;
        e.setCancelled(true);
        String key = p.getUniqueId() + w.id();
        long now = System.currentTimeMillis();
        long left = ready.getOrDefault(key, 0L) - now;
        if (left > 0) {
            p.sendActionBar(Component.text(w.title + " ready in " + (left / 1000 + 1) + "s"));
            return;
        }
        casting = true;
        boolean used;
        try { used = cast(p, w); }
        finally { casting = false; }
        if (used) ready.put(key, now + (long) (w.cooldown * 1000 * plugin.getConfig().getDouble("cooldown-multiplier", 1)));
    }

    private List<LivingEntity> near(Player p, Location at, double r) {
        List<LivingEntity> out = new ArrayList<>(at.getWorld().getNearbyLivingEntities(at, r));
        out.removeIf(t -> t.equals(p) || t instanceof ArmorStand);
        return out;
    }

    private void hit(Player p, LivingEntity t, double damage) { t.damage(damage, p); }

    private void effect(LivingEntity t, PotionEffectType type, int seconds, int level) {
        t.addPotionEffect(new PotionEffect(type, seconds * 20, level - 1));
    }

    private void heal(Player p, double amount) {
        double max = p.getAttribute(Attribute.MAX_HEALTH).getValue();
        p.setHealth(Math.min(max, p.getHealth() + amount));
    }

    private void burst(Location l, Particle particle, int count, double spread) {
        l.getWorld().spawnParticle(particle, l, count, spread, 0.5, spread, 0.05);
    }

    private void sound(Player p, Sound s) { p.getWorld().playSound(p.getLocation(), s, 1f, 1f); }

    private void push(LivingEntity t, Location from, double power, double up) {
        Vector v = t.getLocation().toVector().subtract(from.toVector()).setY(0);
        if (v.lengthSquared() < 0.01) v = new Vector(1, 0, 0);
        t.setVelocity(v.normalize().multiply(power).setY(up));
    }

    /** Returns false if nothing happened, so no cooldown is used. */
    private boolean cast(Player p, Weapon w) {
        Location here = p.getLocation();
        Vector look = p.getEyeLocation().getDirection();
        switch (w) {
            case MJOLNIR -> {
                var block = p.getTargetBlockExact(40);
                Entity aimed = p.getTargetEntity(40);
                if (aimed == null && block == null) return false;
                Location at = aimed != null ? aimed.getLocation() : block.getLocation().add(0.5, 1, 0.5);
                at.getWorld().strikeLightningEffect(at);
                near(p, at, 4).forEach(t -> hit(p, t, 10));
                burst(at, Particle.ELECTRIC_SPARK, 80, 2);
            }
            case EXCALIBUR -> {
                near(p, here, 6).forEach(t -> { hit(p, t, 9); effect(t, PotionEffectType.GLOWING, 6, 1); });
                heal(p, 8);
                effect(p, PotionEffectType.RESISTANCE, 6, 2);
                burst(here.clone().add(0, 1, 0), Particle.END_ROD, 150, 3);
                sound(p, Sound.BLOCK_BEACON_ACTIVATE);
            }
            case GUNGNIR -> {
                p.setVelocity(look.clone().multiply(1.8).setY(Math.max(0.2, look.getY())));
                Set<LivingEntity> pierced = new HashSet<>();
                for (int i = 1; i <= 8; i++) {
                    Location at = p.getEyeLocation().add(look.clone().multiply(i));
                    if (at.getBlock().getType().isSolid()) break;
                    pierced.addAll(near(p, at, 1.5));
                    burst(at, Particle.CRIT, 8, 0.2);
                }
                pierced.forEach(t -> hit(p, t, 11));
                sound(p, Sound.ITEM_TRIDENT_RIPTIDE_3);
            }
            case TRIDENT -> {
                near(p, here, 7).forEach(t -> { hit(p, t, 7); push(t, here, 1.8, 0.7); t.setFireTicks(0); });
                p.setFireTicks(0);
                effect(p, PotionEffectType.DOLPHINS_GRACE, 10, 1);
                effect(p, PotionEffectType.WATER_BREATHING, 30, 1);
                burst(here, Particle.SPLASH, 500, 4);
                sound(p, Sound.ENTITY_GENERIC_SPLASH);
            }
            case ARTEMIS -> {
                for (int i = -2; i <= 2; i++) {
                    Arrow a = p.launchProjectile(Arrow.class, look.clone().rotateAroundY(i * 0.09).multiply(2.8));
                    a.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
                    a.addScoreboardTag("mythic_moon");
                }
                sound(p, Sound.ENTITY_ARROW_SHOOT);
            }
            case LEVIATHAN -> {
                near(p, here, 6).forEach(t -> {
                    hit(p, t, 6);
                    t.setFreezeTicks(300);
                    effect(t, PotionEffectType.SLOWNESS, 5, 4);
                });
                burst(here.clone().add(0, 1, 0), Particle.SNOWFLAKE, 250, 3);
                sound(p, Sound.BLOCK_GLASS_BREAK);
            }
            case LAEVATEINN -> {
                Set<LivingEntity> burned = new HashSet<>();
                for (int i = 2; i <= 10; i++) {
                    Location at = p.getEyeLocation().add(look.clone().multiply(i));
                    burst(at, Particle.FLAME, 30, i * 0.15);
                    burned.addAll(near(p, at, 1 + i * 0.2));
                }
                burned.forEach(t -> { hit(p, t, 8); t.setFireTicks(120); });
                effect(p, PotionEffectType.FIRE_RESISTANCE, 10, 1);
                sound(p, Sound.ITEM_FIRECHARGE_USE);
            }
            case SCYTHE -> {
                List<LivingEntity> foes = near(p, here, 6);
                if (foes.isEmpty()) return false;
                foes.forEach(t -> { hit(p, t, 6); effect(t, PotionEffectType.WITHER, 5, 2); });
                heal(p, Math.min(10, foes.size() * 3));
                burst(here.clone().add(0, 1, 0), Particle.SOUL, 80, 3);
                sound(p, Sound.ENTITY_WITHER_SHOOT);
            }
            case SHADOWFANG -> {
                if (!(p.getTargetEntity(20) instanceof LivingEntity t)) return false;
                Vector back = t.getLocation().getDirection().setY(0).normalize().multiply(-1.5);
                Location dest = t.getLocation().add(back);
                if (!dest.getBlock().isPassable() || !dest.clone().add(0, 1, 0).getBlock().isPassable())
                    dest = t.getLocation();
                dest.setDirection(t.getLocation().toVector().subtract(dest.toVector()).setY(0));
                burst(here, Particle.LARGE_SMOKE, 40, 0.5);
                p.teleport(dest);
                effect(p, PotionEffectType.STRENGTH, 3, 2);
                sound(p, Sound.ENTITY_ENDERMAN_TELEPORT);
            }
            case RUYI -> {
                near(p, here, 5).forEach(t -> { hit(p, t, 8); push(t, here, 0.8, 1.1); });
                p.setVelocity(look.clone().multiply(0.8).setY(1.2));
                effect(p, PotionEffectType.SLOW_FALLING, 5, 1);
                burst(here.clone().add(0, 1, 0), Particle.SWEEP_ATTACK, 30, 2.5);
                sound(p, Sound.ENTITY_BREEZE_JUMP);
            }
            case HERCULES -> {
                near(p, here, 6).forEach(t -> { hit(p, t, 13); push(t, here, 1.0, 0.5); });
                effect(p, PotionEffectType.STRENGTH, 6, 1);
                burst(here, Particle.EXPLOSION, 15, 3);
                sound(p, Sound.ENTITY_GENERIC_EXPLODE);
            }
            case CHRONOS -> {
                List<LivingEntity> foes = near(p, here, 8);
                if (foes.isEmpty()) return false;
                foes.forEach(t -> {
                    t.setVelocity(new Vector());
                    effect(t, PotionEffectType.SLOWNESS, 4, 7);
                    effect(t, PotionEffectType.MINING_FATIGUE, 4, 4);
                    effect(t, PotionEffectType.WEAKNESS, 4, 3);
                });
                effect(p, PotionEffectType.SPEED, 4, 2);
                burst(here.clone().add(0, 1, 0), Particle.PORTAL, 300, 4);
                sound(p, Sound.BLOCK_BELL_RESONATE);
            }
        }
        return true;
    }

    @EventHandler(ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent e) {
        if (e.getDamager() instanceof Arrow a && a.getScoreboardTags().contains("mythic_moon")
                && e.getEntity() instanceof LivingEntity t) {
            effect(t, PotionEffectType.GLOWING, 8, 1);
            return;
        }
        if (casting || !(e.getDamager() instanceof Player p) || !(e.getEntity() instanceof LivingEntity t)) return;
        Weapon w = plugin.weaponOf(p.getInventory().getItemInMainHand());
        if (w == null) return;
        switch (w) {
            case SCYTHE -> heal(p, e.getFinalDamage() * 0.2);
            case LAEVATEINN -> t.setFireTicks(80);
            case LEVIATHAN -> effect(t, PotionEffectType.SLOWNESS, 2, 2);
            case HERCULES -> e.setDamage(e.getDamage() + 2);
            default -> {}
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onShoot(EntityShootBowEvent e) {
        if (plugin.weaponOf(e.getBow()) == Weapon.ARTEMIS) e.getProjectile().addScoreboardTag("mythic_moon");
    }
}
