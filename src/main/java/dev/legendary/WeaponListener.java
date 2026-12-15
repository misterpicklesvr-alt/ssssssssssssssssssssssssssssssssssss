package dev.legendary;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.entity.AbstractSkeleton;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Phantom;
import org.bukkit.entity.Player;
import org.bukkit.entity.SkeletonHorse;
import org.bukkit.entity.Wither;
import org.bukkit.entity.Zoglin;
import org.bukkit.entity.Zombie;
import org.bukkit.entity.ZombieHorse;
import org.bukkit.event.EventHandler;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.event.Listener;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

public class WeaponListener implements Listener {

    private final LegendaryPlugin plugin;
    private final Random random = new Random();
    private final Map<String, Long> cooldowns = new HashMap<>();
    private boolean inShockwave = false;

    public WeaponListener(LegendaryPlugin plugin) {
        this.plugin = plugin;
    }

    private boolean onCooldown(UUID id, String key, long millis, Player notify) {
        String k = id + ":" + key;
        long now = System.currentTimeMillis();
        Long until = cooldowns.get(k);
        if (until != null && until > now) {
            if (notify != null) {
                notify.sendActionBar(net.kyori.adventure.text.Component.text(
                        "Ready in " + ((until - now) / 1000 + 1) + "s",
                        net.kyori.adventure.text.format.NamedTextColor.RED));
            }
            return true;
        }
        cooldowns.put(k, now + millis);
        return false;
    }

    private boolean isUndead(Entity e) {
        return e instanceof Zombie || e instanceof AbstractSkeleton || e instanceof Phantom
                || e instanceof Wither || e instanceof ZombieHorse || e instanceof SkeletonHorse
                || e instanceof Zoglin;
    }

    @EventHandler
    public void onHit(EntityDamageByEntityEvent event) {
        if (inShockwave) return;
        if (!(event.getDamager() instanceof Player player)) return;
        if (!(event.getEntity() instanceof LivingEntity victim)) return;

        Weapon weapon = Weapon.fromItem(player.getInventory().getItemInMainHand());
        if (weapon == null) return;
        Location loc = victim.getLocation().add(0, 1, 0);

        switch (weapon) {
            case DAWNBREAKER -> {
                if (isUndead(victim)) {
                    event.setDamage(event.getDamage() + 6);
                    victim.setFireTicks(120);
                    victim.getWorld().spawnParticle(Particle.FLAME, loc, 20, 0.3, 0.5, 0.3, 0.02);
                }
            }
            case STORMBRINGER -> {
                if (random.nextDouble() < 0.25) {
                    victim.getWorld().strikeLightningEffect(victim.getLocation());
                    event.setDamage(event.getDamage() + 6);
                    victim.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, loc, 30, 0.4, 0.6, 0.4, 0.1);
                }
            }
            case SOULREAPER -> {
                double heal = event.getFinalDamage() * 0.25;
                var attr = player.getAttribute(Attribute.MAX_HEALTH);
                double max = attr != null ? attr.getValue() : 20;
                player.setHealth(Math.min(max, player.getHealth() + heal));
                victim.addPotionEffect(new PotionEffect(PotionEffectType.WITHER, 100, 1));
                victim.getWorld().spawnParticle(Particle.SOUL, loc, 12, 0.3, 0.5, 0.3, 0.03);
            }
            case EARTHSHATTER -> {
                if (onCooldown(player.getUniqueId(), "shockwave", 2000, null)) return;
                victim.getWorld().spawnParticle(Particle.EXPLOSION, victim.getLocation(), 1);
                victim.getWorld().playSound(victim.getLocation(), Sound.ENTITY_GENERIC_EXPLODE, 0.8f, 0.7f);
                inShockwave = true;
                try {
                    for (Entity near : victim.getNearbyEntities(4, 2, 4)) {
                        if (near instanceof LivingEntity le && near != player) {
                            le.damage(5, player);
                            Vector away = le.getLocation().toVector()
                                    .subtract(victim.getLocation().toVector()).setY(0);
                            if (away.lengthSquared() > 0) away.normalize().multiply(0.8);
                            le.setVelocity(away.setY(0.6));
                        }
                    }
                } finally {
                    inShockwave = false;
                }
            }
        }
    }

    @EventHandler
    public void onUse(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) return;

        Player player = event.getPlayer();
        Weapon weapon = Weapon.fromItem(player.getInventory().getItemInMainHand());
        if (weapon == null) return;

        if (weapon == Weapon.DAWNBREAKER) {
            if (onCooldown(player.getUniqueId(), "burst", 20_000, player)) return;
            var attr = player.getAttribute(Attribute.MAX_HEALTH);
            double max = attr != null ? attr.getValue() : 20;
            player.setHealth(Math.min(max, player.getHealth() + 8));
            Location l = player.getLocation().add(0, 1, 0);
            player.getWorld().spawnParticle(Particle.END_ROD, l, 60, 1.2, 0.8, 1.2, 0.05);
            player.getWorld().playSound(l, Sound.BLOCK_BEACON_ACTIVATE, 1f, 1.5f);
            for (Entity e : player.getNearbyEntities(6, 4, 6)) {
                if (isUndead(e)) {
                    e.setFireTicks(160);
                    ((LivingEntity) e).damage(8, player);
                }
            }
        } else if (weapon == Weapon.STORMBRINGER) {
            if (onCooldown(player.getUniqueId(), "smite", 15_000, player)) return;
            RayTraceResult ray = player.rayTraceBlocks(40);
            Location target;
            if (ray != null && ray.getHitBlock() != null) {
                Block b = ray.getHitBlock();
                target = b.getLocation().add(0.5, 1, 0.5);
            } else {
                target = player.getEyeLocation().add(player.getEyeLocation().getDirection().multiply(20));
            }
            target.getWorld().strikeLightningEffect(target);
            for (Entity e : target.getWorld().getNearbyEntities(target, 3, 3, 3)) {
                if (e instanceof LivingEntity le && e != player) le.damage(10, player);
            }
        } else {
            return;
        }
        event.setCancelled(true);
    }
}
