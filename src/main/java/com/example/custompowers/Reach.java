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

/** Checks whether an attack would reach something right now. Keep the numbers in step with Powers. */
final class Reach {
    private Reach() {}

    static boolean canHit(Player p, String id) {
        if (nearest(p, 7) != null) return true; // anyone within 7 blocks unlocks the attack
        return switch (id) {
            case "pyromancer" -> aimed(p, 40);
            case "stormcaller", "frostbinder" -> aimed(p, 20);
            case "verdant" -> line(p, 6, 0.8);
            case "shadow" -> line(p, 5, 1.0);
            case "gale" -> cone(p);
            case "terra" -> tremor(p);
            case "aqua" -> line(p, 8, 0.9);
            case "vampire" -> aimed(p, 6);
            case "lightbringer" -> around(p, 8);
            default -> true;
        };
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
        LivingEntity t = Fx.target(p, range);
        return t != null ? t : nearest(p, 7);
    }

    private static boolean hittable(Player p, Entity e) {
        if (!Fx.valid(p, e) || e.isInvulnerable() || e.isDead()) return false;
        return !(e instanceof Player pl && pl.getGameMode() == GameMode.CREATIVE);
    }

    private static boolean aimed(Player p, double range) {
        LivingEntity target = Fx.target(p, range);
        return target != null && hittable(p, target);
    }

    private static boolean line(Player p, double length, double radius) {
        Location eye = p.getEyeLocation();
        Vector dir = eye.getDirection();
        RayTraceResult wall = p.getWorld().rayTraceBlocks(eye, dir, length, FluidCollisionMode.NEVER, true);
        double reach = wall == null ? length : wall.getHitPosition().distance(eye.toVector());
        Location start = eye.clone().add(0, -0.3, 0);
        for (double d = 0.5; d <= reach; d += 0.4) {
            Location l = start.clone().add(dir.clone().multiply(d));
            for (Entity e : p.getWorld().getNearbyEntities(l, radius, radius, radius)) {
                if (hittable(p, e)) return true;
            }
        }
        return false;
    }

    private static boolean cone(Player p) {
        Location eye = p.getEyeLocation();
        Vector dir = eye.getDirection();
        for (Entity e : p.getNearbyEntities(6, 6, 6)) {
            if (!hittable(p, e)) continue;
            Vector to = ((LivingEntity) e).getEyeLocation().toVector().subtract(eye.toVector());
            if (to.length() <= 6 && to.normalize().dot(dir) >= 0.82) return true;
        }
        return false;
    }

    private static boolean tremor(Player p) {
        Vector dir = Fx.flat(p.getEyeLocation().getDirection());
        if (dir.lengthSquared() == 0) return false;
        for (int step = 1; step <= 8; step++) {
            Location l = p.getLocation().add(dir.clone().multiply(step));
            for (int k = 0; k <= 3; k++) {
                Block ground = l.getBlock().getRelative(0, -k, 0);
                if (ground.isPassable()) continue;
                Location at = ground.getLocation().add(0.5, 1, 0.5);
                for (Entity e : p.getWorld().getNearbyEntities(at, 1.5, 2, 1.5)) {
                    if (hittable(p, e)) return true;
                }
                break;
            }
        }
        return false;
    }

    private static boolean around(Player p, double radius) {
        for (Entity e : p.getNearbyEntities(radius, radius, radius)) {
            if (hittable(p, e) && e.getLocation().distanceSquared(p.getLocation()) <= radius * radius
                    && p.hasLineOfSight(e)) return true;
        }
        return false;
    }
}
