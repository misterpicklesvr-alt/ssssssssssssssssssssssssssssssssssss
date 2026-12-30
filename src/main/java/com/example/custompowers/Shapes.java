package com.example.custompowers;

import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.function.IntConsumer;

/** Particle shapes that follow the way each ability strikes or moves. */
final class Shapes {
    private Shapes() {}

    /** Directions relative to where something is heading: forward, right and up. */
    private record Axes(Vector f, Vector r, Vector u) {
        static Axes of(Vector dir) {
            Vector f = dir.clone().normalize();
            Vector r = f.clone().crossProduct(new Vector(0, 1, 0));
            if (r.lengthSquared() < 1.0E-4) r = new Vector(1, 0, 0);
            r.normalize();
            return new Axes(f, r, r.clone().crossProduct(f).normalize());
        }

        Location at(Location o, double forward, double right, double up) {
            return o.clone().add(f.clone().multiply(forward)).add(r.clone().multiply(right)).add(u.clone().multiply(up));
        }
    }

    private static void dot(Location l, Particle particle, Object data) {
        ParticleSize.spawn(l.getWorld(), particle, l, 1, 0, 0, 0, 0, data);
    }

    private static Particle.DustOptions dust(int r, int g, int b, float size) {
        return new Particle.DustOptions(Color.fromRGB(r, g, b), size);
    }

    private static void animate(Player p, int ticks, IntConsumer frame) {
        new BukkitRunnable() {
            int t = 0;

            @Override
            public void run() {
                if (!p.isOnline() || p.isDead() || t >= ticks) {
                    cancel();
                    return;
                }
                frame.accept(t++);
            }
        }.runTaskTimer(CustomPowers.get(), 0L, 1L);
    }

    private static double reach(Player p, double max) {
        Location eye = p.getEyeLocation();
        RayTraceResult hit = p.getWorld().rayTraceBlocks(eye, eye.getDirection(), max, FluidCollisionMode.NEVER, true);
        return hit == null ? max : hit.getHitPosition().distance(eye.toVector());
    }

    /** Drawn around a flying projectile: a spinning fire orb, or a pointed ice spike. */
    static void projectile(Particle kind, Location at, Vector dir, double travelled) {
        Axes x = Axes.of(dir);
        double spin = travelled * 2;
        if (kind == Particle.FLAME) {
            for (int i = 0; i < 12; i++) {
                double a = i * Math.PI / 6;
                double c = Math.cos(a) * 0.55, s = Math.sin(a) * 0.55;
                dot(x.at(at, 0, c, s), Particle.FLAME, null);
                dot(x.at(at, s, c * Math.cos(spin), c * Math.sin(spin)), Particle.FLAME, null);
            }
        } else {
            Particle.DustOptions ice = dust(170, 235, 255, 0.9f);
            for (double back = 0; back <= 1.2; back += 0.2) {
                double w = back * 0.22; // narrow at the tip, wide at the base
                for (int k = 0; k < 4; k++) {
                    double a = k * Math.PI / 2 + Math.PI / 4;
                    dot(x.at(at, -back, Math.cos(a) * w, Math.sin(a) * w), Particle.DUST, ice);
                }
            }
        }
    }

    /** Draws the attack's shape. {@code target} is what was in the crosshair when it was cast (may be null). */
    static void attack(Player p, String id, LivingEntity target) {
        Location eye = p.getEyeLocation().add(0, -0.3, 0);
        Axes x = Axes.of(p.getEyeLocation().getDirection());
        switch (id) {
            case "stormcaller" -> { // jagged forked lightning to the target
                if (target == null) return;
                Location end = target.getLocation().add(0, 1, 0);
                Vector way = end.toVector().subtract(eye.toVector());
                double len = way.length();
                if (len < 0.5) return;
                Axes b = Axes.of(way);
                animate(p, 5, t -> {
                    Location last = eye;
                    int parts = (int) Math.max(3, len / 1.5);
                    for (int i = 1; i <= parts; i++) {
                        double jag = i == parts ? 0 : 0.7;
                        Location next = b.at(eye, len * i / parts,
                                (Math.random() - 0.5) * 2 * jag, (Math.random() - 0.5) * 2 * jag);
                        segment(last, next, Particle.ELECTRIC_SPARK, null);
                        if (i % 3 == 0) segment(next, b.at(next, 0.8, Math.random() - 0.5, -0.8), Particle.ELECTRIC_SPARK, null);
                        last = next;
                    }
                });
            }
            case "verdant" -> { // a thorny whip that unrolls and curls
                double len = reach(p, 6);
                animate(p, 8, t -> {
                    double out = len * (t + 1) / 8;
                    for (double d = 0.3; d <= out; d += 0.25) {
                        double wave = Math.sin(d * 1.6 - t * 0.9) * 0.6 * (d / len);
                        Location l = x.at(eye, d, wave, Math.cos(d * 1.1 - t) * 0.25);
                        dot(l, Particle.DUST, dust(40, 150, 50, 1.3f));
                        if (((int) (d * 4)) % 4 == 0) dot(x.at(l, 0, 0.2, 0.2), Particle.COMPOSTER, null);
                    }
                });
            }
            case "shadow" -> { // two crossing crescent slashes
                double len = reach(p, 5);
                animate(p, 6, t -> {
                    double side = t < 3 ? 1 : -1;
                    for (int i = 0; i <= (t % 3 + 1) * 8; i++) {
                        double a = -1.2 + i * 0.1;
                        for (double depth = 0; depth < 0.4; depth += 0.18) {
                            Location l = x.at(eye, Math.min(len, 2.6) * Math.cos(a * 0.6) - depth,
                                    Math.sin(a) * 2.0 * side, -Math.sin(a) * 1.0);
                            dot(l, Particle.DUST, dust(110, 0, 170, 1.4f));
                        }
                    }
                });
            }
            case "gale" -> animate(p, 12, t -> { // a cyclone that widens as it flies
                double d = 0.5 + t * 0.5;
                double radius = d * 0.55;
                for (int i = 0; i < 20; i++) {
                    double a = i * Math.PI / 10 + t * 0.9;
                    dot(x.at(eye, d + i * 0.02, Math.cos(a) * radius, Math.sin(a) * radius), Particle.CLOUD, null);
                }
            });
            case "terra" -> { // stone spikes punching up one after another
                Vector flat = Fx.flat(p.getEyeLocation().getDirection());
                Location origin = p.getLocation();
                animate(p, 8, t -> {
                    Location base = origin.clone().add(flat.clone().multiply(t + 1));
                    for (double y = 0; y < 2; y += 0.2) {
                        double w = (2 - y) * 0.25;
                        for (int k = 0; k < 4; k++) {
                            double a = k * Math.PI / 2;
                            dot(base.clone().add(Math.cos(a) * w, y, Math.sin(a) * w), Particle.BLOCK,
                                    Material.DEEPSLATE.createBlockData());
                        }
                    }
                });
            }
            case "aqua" -> { // a spear of water with an arrowhead, thrust forward
                double len = reach(p, 8);
                animate(p, 6, t -> {
                    double tip = len * (t + 1) / 6;
                    for (double d = Math.max(0.3, tip - 3); d <= tip; d += 0.2) dot(x.at(eye, d, 0, 0), Particle.DUST, dust(40, 130, 255, 1.6f));
                    for (double back = 0; back <= 1; back += 0.15) {
                        double w = back * 0.6;
                        dot(x.at(eye, tip - back, w, 0), Particle.DUST, dust(120, 210, 255, 1.4f));
                        dot(x.at(eye, tip - back, -w, 0), Particle.DUST, dust(120, 210, 255, 1.4f));
                        dot(x.at(eye, tip - back, 0, w), Particle.DUST, dust(120, 210, 255, 1.4f));
                        dot(x.at(eye, tip - back, 0, -w), Particle.DUST, dust(120, 210, 255, 1.4f));
                    }
                });
            }
            case "vampire" -> { // blood spiralling out of the target and into you
                if (target == null) return;
                Location from = target.getLocation().add(0, 1, 0);
                animate(p, 16, t -> {
                    Location to = p.getLocation().add(0, 1, 0);
                    Vector way = to.toVector().subtract(from.toVector());
                    double len = way.length();
                    if (len < 0.5) return;
                    Axes b = Axes.of(way);
                    double head = len * (t + 1) / 12;
                    for (double d = Math.max(0, head - 2.5); d <= Math.min(len, head); d += 0.15) {
                        for (int k = 0; k < 2; k++) {
                            double a = d * 2.5 + k * Math.PI;
                            dot(b.at(from, d, Math.cos(a) * 0.45, Math.sin(a) * 0.45), Particle.DUST, dust(180, 0, 30, 1.3f));
                        }
                    }
                });
            }
            case "lightbringer" -> { // sun rays bursting out in every direction
                Location centre = p.getLocation().add(0, 1, 0);
                animate(p, 8, t -> {
                    for (int i = 0; i < 12; i++) {
                        double a = i * Math.PI / 6;
                        for (double d = t; d < t + 1; d += 0.25) {
                            dot(centre.clone().add(Math.cos(a) * d, 0, Math.sin(a) * d), Particle.END_ROD, null);
                        }
                    }
                });
            }
            default -> { } // pyromancer and frostbinder are drawn on their projectiles
        }
    }

    private static void segment(Location a, Location b, Particle particle, Object data) {
        Vector way = b.toVector().subtract(a.toVector());
        double len = way.length();
        if (len < 0.01) return;
        way.normalize();
        for (double d = 0; d < len; d += 0.2) dot(a.clone().add(way.clone().multiply(d)), particle, data);
    }

    /** Draws the shape of a movement or healing ability. */
    static void utility(Player p, String id) {
        switch (id) {
            case "pyromancer" -> wedge(p, 12, Particle.FLAME, null); // arrowhead of fire cutting ahead
            case "aqua" -> wedge(p, 20, Particle.DUST, dust(120, 210, 255, 1.4f)); // bow wave
            case "frostbinder" -> animate(p, 100, t -> { // two skate blade tracks
                Axes x = Axes.of(Fx.flat(p.getLocation().getDirection()).add(new Vector(0, 1.0E-3, 0)));
                for (double d = 0; d < 0.8; d += 0.2) {
                    dot(x.at(p.getLocation(), -d, 0.3, 0.1), Particle.DUST, dust(190, 240, 255, 1f));
                    dot(x.at(p.getLocation(), -d, -0.3, 0.1), Particle.DUST, dust(190, 240, 255, 1f));
                }
            });
            case "vampire" -> animate(p, 14, t -> { // flapping bat wings on your back
                Axes x = Axes.of(Fx.flat(p.getLocation().getDirection()).add(new Vector(0, 1.0E-3, 0)));
                Location back = x.at(p.getLocation().add(0, 1.2, 0), -0.4, 0, 0);
                double flap = Math.sin(t * 0.9) * 0.5;
                for (double s = 0.2; s <= 2; s += 0.15) {
                    double top = 0.7 * Math.sin(s * 1.4) + flap * s * 0.5;
                    double bottom = top - 0.9 * (1 - s / 2) - Math.abs(Math.sin(s * 5)) * 0.25;
                    for (int side = -1; side <= 1; side += 2) {
                        dot(x.at(back, 0, s * side, top), Particle.DUST, dust(120, 0, 30, 1.2f));
                        dot(x.at(back, 0, s * side, bottom), Particle.DUST, dust(40, 0, 10, 1.2f));
                    }
                }
            });
            case "verdant" -> animate(p, 30, t -> { // vines climbing around you
                for (int k = 0; k < 4; k++) {
                    double a = k * Math.PI / 2 + t * 0.2;
                    double y = t * 0.08;
                    dot(p.getLocation().add(Math.cos(a) * 1.2, y, Math.sin(a) * 1.2), Particle.DUST, dust(50, 180, 60, 1.5f));
                    dot(p.getLocation().add(Math.cos(a) * 1.2, y + 0.2, Math.sin(a) * 1.2), Particle.COMPOSTER, null);
                }
            });
            default -> { } // the other utilities already have shaped effects
        }
    }

    /** A V-shaped front that travels with a dashing player. */
    private static void wedge(Player p, int ticks, Particle particle, Object data) {
        animate(p, ticks, t -> {
            Axes x = Axes.of(p.getEyeLocation().getDirection());
            Location tip = x.at(p.getLocation().add(0, 1, 0), 1.6, 0, 0);
            for (double s = 0; s <= 1.4; s += 0.2) {
                dot(x.at(tip, -s, s, 0), particle, data);
                dot(x.at(tip, -s, -s, 0), particle, data);
                dot(x.at(tip, -s, 0, s * 0.6), particle, data);
                dot(x.at(tip, -s, 0, -s * 0.6), particle, data);
            }
        });
    }
}
