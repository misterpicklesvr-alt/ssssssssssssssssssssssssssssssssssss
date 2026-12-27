package com.example.custompowers;

import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.AbstractSkeleton;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Phantom;
import org.bukkit.entity.Player;
import org.bukkit.entity.SkeletonHorse;
import org.bukkit.entity.Wither;
import org.bukkit.entity.Zombie;
import org.bukkit.entity.ZombieHorse;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;

/** Shared helpers for abilities. Damage and healing are measured in hearts (1 heart = 2 HP). */
final class Fx {
    private Fx() {}

    static boolean valid(Player src, Entity e) {
        if (!(e instanceof LivingEntity) || e.equals(src) || e instanceof ArmorStand) return false;
        // Trusted players can't be targeted, damaged or knocked back by your abilities
        if (e instanceof Player friend && CustomPowers.get().trusted(src).contains(friend.getUniqueId())) return false;
        return !(e instanceof Player pl && pl.getGameMode() == GameMode.SPECTATOR);
    }

    static boolean undead(Entity e) {
        return e instanceof Zombie || e instanceof AbstractSkeleton || e instanceof Phantom
                || e instanceof Wither || e instanceof SkeletonHorse || e instanceof ZombieHorse;
    }

    /** Shows a message on the action bar (held for a moment so the HUD doesn't overwrite it) and returns false. */
    static boolean fail(Player p, String message) {
        CustomPowers.get().flash(p, net.kyori.adventure.text.Component.text(message,
                net.kyori.adventure.text.format.NamedTextColor.RED));
        return false;
    }

    /**
     * Deals a FIXED amount of damage (in hearts) that ignores armour, armour toughness, enchantments
     * and the Resistance effect. Only absorption hearts (Solid Stone) can soak it up.
     * Lethal hits go through real damage so kill credit, drops and death messages still work.
     */
    static void damage(Player src, LivingEntity target, double hearts) {
        if (target.isDead() || !target.isValid()) return;
        if (target instanceof Player pl && pl.getGameMode() == GameMode.CREATIVE) return;

        Flair.impact(src, target);

        double amount = hearts * 2.0;
        double absorb = target.getAbsorptionAmount();
        double health = target.getHealth();

        if (health + absorb <= amount) {
            // Lethal: let the game handle the death properly (kill credit, drops, death message).
            DamageSource source = DamageSource.builder(DamageType.MAGIC)
                    .withCausingEntity(src).withDirectEntity(src).build();
            target.setNoDamageTicks(0);
            target.damage(100000.0, source);
            return;
        }

        double fromAbsorb = Math.min(absorb, amount);
        if (fromAbsorb > 0) target.setAbsorptionAmount(absorb - fromAbsorb);
        target.setHealth(health - (amount - fromAbsorb));

        target.playHurtAnimation(0f);
        Sound hurt = target.getHurtSound();
        if (hurt != null) target.getWorld().playSound(target.getLocation(), hurt, 1f, 1f);
        if (target instanceof Mob mob) mob.setTarget(src);
    }

    static void heal(LivingEntity e, double hearts) {
        AttributeInstance max = e.getAttribute(Attribute.MAX_HEALTH);
        double cap = max == null ? 20.0 : max.getValue();
        e.setHealth(Math.min(cap, e.getHealth() + hearts * 2.0));
    }

    static void effect(LivingEntity e, PotionEffectType type, double seconds, int amplifier) {
        e.addPotionEffect(new PotionEffect(type, (int) (seconds * 20), amplifier));
    }

    static Vector flat(Vector v) {
        Vector f = new Vector(v.getX(), 0, v.getZ());
        return f.lengthSquared() < 1.0E-4 ? new Vector(0, 0, 0) : f.normalize();
    }

    static void launch(Player p, Vector v) {
        p.setVelocity(v);
        p.setFallDistance(0f);
    }

    static void noFall(Player p, double seconds) {
        CustomPowers.get().noFallUntil.put(p.getUniqueId(), System.currentTimeMillis() + (long) (seconds * 1000));
    }

    static List<Player> nearbyPlayers(Player p, double r) {
        List<Player> out = new ArrayList<>();
        for (Entity e : p.getNearbyEntities(r, r, r)) {
            if (e instanceof Player o && o.getGameMode() != GameMode.SPECTATOR) out.add(o);
        }
        return out;
    }

    /** Living trusted players within the radius: the ones your healing reaches. */
    static List<Player> trustedNearby(Player p, double r) {
        List<Player> out = nearbyPlayers(p, r);
        java.util.Set<java.util.UUID> trusted = CustomPowers.get().trusted(p);
        out.removeIf(o -> o.isDead() || !trusted.contains(o.getUniqueId()));
        return out;
    }

    /** First living entity under the crosshair, or null (blocks in the way count). */
    static LivingEntity target(Player p, double range) {
        Location eye = p.getEyeLocation();
        Vector dir = eye.getDirection();
        World w = p.getWorld();
        RayTraceResult er = w.rayTraceEntities(eye, dir, range, 0.6, e -> valid(p, e));
        if (er == null || er.getHitEntity() == null) return null;
        RayTraceResult br = w.rayTraceBlocks(eye, dir, range, FluidCollisionMode.NEVER, true);
        if (br != null && br.getHitPosition().distance(eye.toVector()) < er.getHitPosition().distance(eye.toVector())) {
            return null;
        }
        return (LivingEntity) er.getHitEntity();
    }

    /** Draws a line in front of the player and returns everything it touches (stops at walls). */
    static Set<LivingEntity> line(Player p, double length, double radius, Particle particle, Object data) {
        return line(p, length, radius, particle, data, null);
    }

    /** Same as above, with an optional second "accent" particle drawn along the beam for extra visibility. */
    static Set<LivingEntity> line(Player p, double length, double radius, Particle particle, Object data, Particle accent) {
        Location eye = p.getEyeLocation();
        Vector dir = eye.getDirection();
        World w = p.getWorld();
        double len = length;
        RayTraceResult br = w.rayTraceBlocks(eye, dir, length, FluidCollisionMode.NEVER, true);
        if (br != null) len = br.getHitPosition().distance(eye.toVector());
        Set<LivingEntity> hits = new LinkedHashSet<>();
        Location start = eye.clone().add(0, -0.3, 0);
        for (double d = 0.5; d <= len; d += 0.4) {
            Location l = start.clone().add(dir.clone().multiply(d));
            w.spawnParticle(particle, l, 1, 0.05, 0.05, 0.05, 0, data); // thin, so the attack shape stands out
            if (accent != null) w.spawnParticle(accent, l, 1, 0.18, 0.18, 0.18, 0.02);
            for (Entity e : w.getNearbyEntities(l, radius, radius, radius)) {
                if (valid(p, e)) hits.add((LivingEntity) e);
            }
        }
        return hits;
    }

    /**
     * A simple moving projectile. onImpact gets the impact location and the entity hit
     * (null if it hit a block or ran out of range).
     */
    static void projectile(Player p, Vector dir, double range, double speed, Particle particle, Object data,
                           double hitRadius, BiConsumer<Location, LivingEntity> onImpact) {
        Vector unit = dir.clone().normalize();
        Vector step = unit.clone().multiply(speed / 2);
        Location loc = p.getEyeLocation().add(unit.clone().multiply(0.6)).add(0, -0.2, 0);
        new BukkitRunnable() {
            double travelled = 0;

            @Override
            public void run() {
                for (int i = 0; i < 2; i++) {
                    loc.add(step);
                    travelled += speed / 2;
                    World w = loc.getWorld();
                    w.spawnParticle(particle, loc, 6, 0.15, 0.15, 0.15, 0, data);
                    Shapes.projectile(particle, loc, unit, travelled);
                    if (!loc.getBlock().isPassable()) {
                        onImpact.accept(loc.clone().subtract(step), null);
                        cancel();
                        return;
                    }
                    for (Entity e : w.getNearbyEntities(loc, hitRadius, hitRadius, hitRadius)) {
                        if (valid(p, e)) {
                            onImpact.accept(loc.clone(), (LivingEntity) e);
                            cancel();
                            return;
                        }
                    }
                    if (travelled >= range) {
                        onImpact.accept(loc.clone(), null);
                        cancel();
                        return;
                    }
                }
            }
        }.runTaskTimer(CustomPowers.get(), 0L, 1L);
    }

    /** Teleports up to dist blocks along the look direction, stopping before walls. */
    static boolean blink(Player p, double dist, Particle trail) {
        Location eye = p.getEyeLocation();
        Vector dir = eye.getDirection();
        RayTraceResult r = p.getWorld().rayTraceBlocks(eye, dir, dist, FluidCollisionMode.NEVER, true);
        double d = r == null ? dist : Math.max(0, r.getHitPosition().distance(eye.toVector()) - 0.8);
        if (d < 1) return fail(p, "Something is in the way");

        Location dest = eye.clone().add(dir.clone().multiply(d)).subtract(0, p.getEyeHeight(), 0);
        dest.setYaw(p.getLocation().getYaw());
        dest.setPitch(p.getLocation().getPitch());
        for (int tries = 0; tries < 3 && !fits(dest); tries++) dest.add(0, 1, 0);
        if (!fits(dest)) return fail(p, "No room to land there");

        Location from = p.getLocation();
        Vector way = dest.toVector().subtract(from.toVector());
        double len = way.length();
        Vector unit = way.clone().normalize();
        for (double t = 0; t < len; t += 0.5) {
            from.getWorld().spawnParticle(trail, from.clone().add(unit.clone().multiply(t)).add(0, 1, 0), 8, 0.3, 0.4, 0.3, 0.02);
        }
        p.teleport(dest);
        p.setFallDistance(0f);
        return true;
    }

    private static boolean fits(Location l) {
        return l.getBlock().isPassable() && l.clone().add(0, 1, 0).getBlock().isPassable();
    }
}
