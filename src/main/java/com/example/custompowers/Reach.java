package com.example.custompowers;

import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Works out exactly who an attack will damage. The attack then damages that same set, so it can only
 * be used when damage is guaranteed. Keep the ranges here.
 */
final class Reach {
    private Reach() {}

    static boolean canHit(Player p, String id) {
        return !targets(p, id).isEmpty();
    }

    static Set<LivingEntity> targets(Player p, String id) {
        return switch (id) {
            case "pyromancer" -> one(aimed(p, 40));
            case "frostbinder" -> one(aimed(p, 20));
            case "stormcaller" -> one(pick(p, 20));
            case "vampire" -> one(pick(p, 6));
            case "verdant" -> line(p, 6, 0.8);
            case "shadow" -> line(p, 5, 1.0);
            case "aqua" -> line(p, 8, 0.9);
            case "gale" -> cone(p);
            case "terra" -> tremor(p);
            case "lightbringer" -> around(p, 8);
            default -> Set.of();
        };
    }

    private static Set<LivingEntity> one(LivingEntity e) {
        return e == null ? Set.of() : Set.of(e);
    }

    /** Closest thing within the radius that can be damaged and isn't behind a wall, or null. */
    static LivingEntity nearest(Player p, double radius) {
        LivingEntity best = null;
        double bestDistance = radius * radius;
        for (Entity e : p.getNearbyEntities(radius, radius, radius)) {
            double d = e.getLocation().distanceSquared(p.getLocation());
            if (d <= bestDistance && hittable(p, e) && p.hasLineOfSight(e)) {
                best = (LivingEntity) e;
                bestDistance = d;
            }
        }
        return best;
    }

    /** What's in the crosshair, otherwise the closest thing within 7 blocks. */
    static LivingEntity pick(Player p, double range) {
        LivingEntity t = aimed(p, range);
        return t != null ? t : nearest(p, 7);
    }

    static boolean hittable(Player p, Entity e) {
        if (!Fx.valid(p, e) || e.isInvulnerable() || e.isDead()) return false;
        return !(e instanceof Player pl && pl.getGameMode() == GameMode.CREATIVE);
    }

    private static LivingEntity aimed(Player p, double range) {
        LivingEntity target = Fx.target(p, range);
        return target != null && hittable(p, target) ? target : null;
    }

    private static Set<LivingEntity> line(Player p, double length, double radius) {
        Location eye = p.getEyeLocation();
        Vector dir = eye.getDirection();
        RayTraceResult wall = p.getWorld().rayTraceBlocks(eye, dir, length, FluidCollisionMode.NEVER, true);
        double reach = wall == null ? length : wall.getHitPosition().distance(eye.toVector());
        Location start = eye.clone().add(0, -0.3, 0);
        Set<LivingEntity> hits = new LinkedHashSet<>();
        for (double d = 0.5; d <= reach; d += 0.4) {
            Location l = start.clone().add(dir.clone().multiply(d));
            for (Entity e : p.getWorld().getNearbyEntities(l, radius, radius, radius)) {
                if (hittable(p, e)) hits.add((LivingEntity) e);
            }
        }
        return hits;
    }

    private static Set<LivingEntity> cone(Player p) {
        Location eye = p.getEyeLocation();
        Vector dir = eye.getDirection();
        Set<LivingEntity> hits = new LinkedHashSet<>();
        for (Entity e : p.getNearbyEntities(6, 6, 6)) {
            if (!hittable(p, e)) continue;
            Vector to = ((LivingEntity) e).getEyeLocation().toVector().subtract(eye.toVector());
            if (to.length() <= 6 && to.normalize().dot(dir) >= 0.82) hits.add((LivingEntity) e); // ~35 degree cone
        }
        return hits;
    }

    private static Set<LivingEntity> tremor(Player p) {
        Set<LivingEntity> hits = new LinkedHashSet<>();
        Vector dir = Fx.flat(p.getEyeLocation().getDirection());
        if (dir.lengthSquared() == 0) return hits;
        for (int step = 1; step <= 8; step++) {
            Location l = p.getLocation().add(dir.clone().multiply(step));
            for (int k = 0; k <= 3; k++) {
                Block ground = l.getBlock().getRelative(0, -k, 0);
                if (ground.isPassable()) continue;
                Location at = ground.getLocation().add(0.5, 1, 0.5);
                for (Entity e : p.getWorld().getNearbyEntities(at, 1.5, 2, 1.5)) {
                    if (hittable(p, e)) hits.add((LivingEntity) e);
                }
                break;
            }
        }
        return hits;
    }

    private static Set<LivingEntity> around(Player p, double radius) {
        Set<LivingEntity> hits = new LinkedHashSet<>();
        for (Entity e : p.getNearbyEntities(radius, radius, radius)) {
            if (hittable(p, e) && e.getLocation().distanceSquared(p.getLocation()) <= radius * radius
                    && p.hasLineOfSight(e)) hits.add((LivingEntity) e);
        }
        return hits;
    }
}
