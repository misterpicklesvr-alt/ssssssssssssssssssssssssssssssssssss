package com.example.custompowers;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Levelled;
import org.bukkit.entity.Bat;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BiConsumer;

/**
 * All 10 powers. Tweak cooldowns and damage here (damage values are in hearts).
 * Every attack deals a FIXED amount between 1.5 and 3 hearts (different for each power) and ignores
 * armour completely (see Fx.damage).
 * Ability 1 (offhand key) = damage, Ability 2 (Sneak + offhand key) = movement / healing / teleport.
 */
final class Powers {
    private static final Map<String, Power> ALL = new LinkedHashMap<>();

    private Powers() {}

    /** A permanent (infinite) potion effect that comes with a power. amplifier 0 = level I. */
    record Passive(PotionEffectType type, int amplifier, String label) {}

    /** Passive effects per power id. Edit here to add/remove/change them. */
    private static final Map<String, List<Passive>> PASSIVES = Map.of(
            "pyromancer", List.of(new Passive(PotionEffectType.FIRE_RESISTANCE, 0, "Fire Resistance")),
            "frostbinder", List.of(new Passive(PotionEffectType.SPEED, 0, "Speed I")),
            "aqua", List.of(new Passive(PotionEffectType.WATER_BREATHING, 0, "Water Breathing")),
            "vampire", List.of(new Passive(PotionEffectType.WEAVING, 0, "Weaving")),
            "lightbringer", List.of(new Passive(PotionEffectType.STRENGTH, 0, "Strength I"))
    );

    static List<Passive> passives(String id) {
        return PASSIVES.getOrDefault(id.toLowerCase(Locale.ROOT), List.of());
    }

    static Power get(String id) {
        return ALL.get(id.toLowerCase(Locale.ROOT));
    }

    // ---------------------------------------------------------------- effect helpers

    /** The single target of an aimed attack, or null. */
    private static LivingEntity first(Player p, String id) {
        return Reach.targets(p, id).stream().findFirst().orElse(null);
    }

    /** Runs `each(tickIndex, playerLocation)` every tick for `ticks` ticks (stops early if the player leaves/dies). */
    private static void repeat(Player p, int ticks, BiConsumer<Integer, Location> each) {
        new BukkitRunnable() {
            int t = 0;

            @Override
            public void run() {
                if (!p.isOnline() || p.isDead() || t >= ticks) {
                    cancel();
                    return;
                }
                each.accept(t++, p.getLocation());
            }
        }.runTaskTimer(CustomPowers.get(), 0L, 1L);
    }

    private static Particle.DustOptions dust(int r, int g, int b, float size) {
        return new Particle.DustOptions(Color.fromRGB(r, g, b), size);
    }

    /** A flat ring of particles around a centre point. */
    private static void ring(Location c, Particle pt, double radius, int points, Object data) {
        World w = c.getWorld();
        for (int i = 0; i < points; i++) {
            double a = i * 2 * Math.PI / points;
            ParticleSize.spawn(w, pt, c.clone().add(Math.cos(a) * radius, 0, Math.sin(a) * radius), 1, 0, 0, 0, 0, data);
        }
    }

    /** A vertical pillar of particles. */
    private static void column(Location base, Particle pt, double height, int perStep, double spread, Object data) {
        for (double y = 0; y <= height; y += 0.5) {
            ParticleSize.spawn(base.getWorld(), pt, base.clone().add(0, y, 0), perStep, spread, 0.1, spread, 0.02, data);
        }
    }

    static Collection<Power> all() {
        return ALL.values();
    }

    private static void add(Power p) {
        ALL.put(p.id(), p);
    }

    static {
        add(pyromancer());
        add(stormcaller());
        add(frostbinder());
        add(verdant());
        add(shadow());
        add(gale());
        add(terra());
        add(aqua());
        add(vampire());
        add(lightbringer());
    }

    // ---------------------------------------------------------------- 1. Pyromancer  (attack 2.5 hearts)
    private static Power pyromancer() {
        return new Power("pyromancer", "Pyromancer",
                new Ability("Inferno Orb", 45, p -> {
                    LivingEntity locked = first(p, "pyromancer");
                    if (locked == null) return false;
                    Fx.homing(p, locked, 0, 1.2, Particle.FLAME, null, (loc, hit) -> {
                        World w = loc.getWorld();
                        ParticleSize.spawn(w, Particle.EXPLOSION, loc, 3, 0.8, 0.5, 0.8, 0);
                        ParticleSize.spawn(w, Particle.FLAME, loc, 120, 1.2, 0.8, 1.2, 0.08);
                        ParticleSize.spawn(w, Particle.LAVA, loc, 30, 1.2, 0.6, 1.2, 0);
                        ParticleSize.spawn(w, Particle.LARGE_SMOKE, loc, 20, 1, 0.8, 1, 0.03);
                        ring(loc.clone().add(0, 0.3, 0), Particle.FLAME, 2.0, 28, null);
                        w.playSound(loc, Sound.ENTITY_GENERIC_EXPLODE, 0.8f, 1.3f);
                        Fx.damage(p, hit, 2.5); // the locked target is always hit
                        for (Entity e : w.getNearbyEntities(loc, 2, 2, 2)) {
                            if (!e.equals(hit) && Reach.hittable(p, e)) { // splash on anyone beside them
                                LivingEntity le = (LivingEntity) e;
                                Fx.damage(p, le, 2.5);
                            }
                        }
                    });
                    p.getWorld().playSound(p.getLocation(), Sound.ENTITY_BLAZE_SHOOT, 1f, 1f);
                    return true;
                }),
                new Ability("Flame Dash", 40, p -> {
                    // Keeps pushing you forward for 7 ticks instead of one single shove, so it goes much further
                    Vector dash = p.getEyeLocation().getDirection().multiply(1.17); // 1.17 blocks/tick x 7 ticks = ~8 blocks
                    dash.setY(Math.max(dash.getY() * 0.5, 0.1));
                    Fx.launch(p, dash);
                    Fx.noFall(p, 5); // no fall damage after the dash
                    Fx.effect(p, PotionEffectType.FIRE_RESISTANCE, 5, 0);
                    Location start = p.getLocation();
                    ParticleSize.spawn(start.getWorld(), Particle.FLAME, start, 60, 0.4, 0.3, 0.4, 0.1);
                    ParticleSize.spawn(start.getWorld(), Particle.EXPLOSION, start, 1);
                    ring(start.clone().add(0, 0.2, 0), Particle.FLAME, 1.6, 20, null);
                    // Look: a thick blazing trail of flames, lava sparks and smoke behind you
                    repeat(p, 9, (t, l) -> {
                        if (t < 7) {
                            p.setVelocity(dash);
                            p.setFallDistance(0f);
                        }
                        Location c = l.clone().add(0, 0.6, 0);
                        ParticleSize.spawn(l.getWorld(), Particle.FLAME, c, 25, 0.4, 0.4, 0.4, 0.03);
                        ParticleSize.spawn(l.getWorld(), Particle.LAVA, c, 4, 0.4, 0.4, 0.4, 0);
                        ParticleSize.spawn(l.getWorld(), Particle.LARGE_SMOKE, c, 3, 0.3, 0.3, 0.3, 0.01);
                    });
                    p.getWorld().playSound(p.getLocation(), Sound.ENTITY_BLAZE_SHOOT, 1f, 1.5f);
                    return true;
                }));
    }

    // ---------------------------------------------------------------- 2. Stormcaller  (attack 2.75 hearts)
    private static Power stormcaller() {
        return new Power("stormcaller", "Stormcaller",
                new Ability("Skybolt", 45, p -> {
                    LivingEntity t = Reach.pick(p, 20);
                    if (t == null) return Fx.fail(p, "No target in sight");
                    World w = t.getWorld();
                    Location tl = t.getLocation();
                    w.strikeLightningEffect(tl);
                    // Look: a crackling arc from you to the target, a pillar of sparks from the sky and a shock ring
                    Location from = p.getEyeLocation().add(0, -0.3, 0);
                    Vector way = t.getEyeLocation().toVector().subtract(from.toVector());
                    double len = way.length();
                    if (len > 0.1) {
                        Vector unit = way.clone().normalize();
                        for (double d = 0; d < len; d += 0.4) {
                            ParticleSize.spawn(w, Particle.ELECTRIC_SPARK, from.clone().add(unit.clone().multiply(d)), 4, 0.1, 0.1, 0.1, 0.05);
                        }
                    }
                    column(tl, Particle.ELECTRIC_SPARK, 14, 6, 0.25, null);
                    ParticleSize.spawn(w, Particle.ELECTRIC_SPARK, tl.clone().add(0, 1, 0), 100, 0.6, 1, 0.6, 0.3);
                    ring(tl.clone().add(0, 0.1, 0), Particle.ELECTRIC_SPARK, 2.5, 32, null);
                    Fx.damage(p, t, 2.75);
                    Fx.effect(t, PotionEffectType.SLOWNESS, 1, 0);
                    return true;
                }),
                new Ability("Thunder Blink", 40, p -> {
                    // TELEPORT: a lightning flash where you vanish and where you land
                    Location from = p.getLocation();
                    if (!Fx.blink(p, 9, Particle.ELECTRIC_SPARK)) return false;
                    Fx.noFall(p, 6); // no fall damage after teleporting
                    World w = p.getWorld();
                    Location to = p.getLocation();
                    w.strikeLightningEffect(from);
                    w.strikeLightningEffect(to);
                    for (Location spot : new Location[]{from, to}) {
                        ring(spot.clone().add(0, 0.2, 0), Particle.ELECTRIC_SPARK, 1.8, 28, null);
                        column(spot, Particle.ELECTRIC_SPARK, 3, 8, 0.3, null);
                        ParticleSize.spawn(w, Particle.ELECTRIC_SPARK, spot.clone().add(0, 1, 0), 70, 0.5, 0.9, 0.5, 0.25);
                    }
                    return true;
                }));
    }

    // ---------------------------------------------------------------- 3. Frostbinder  (attack 2.1 hearts)
    private static Power frostbinder() {
        return new Power("frostbinder", "Frostbinder",
                new Ability("Glacier Spikes", 45, p -> {
                    LivingEntity locked = first(p, "frostbinder");
                    if (locked == null) return false;
                    for (int i = -1; i <= 1; i++) {
                        boolean counts = i == 0; // the three shards count as one hit
                        Fx.homing(p, locked, i * 0.8, 1.2, Particle.DUST, dust(120, 220, 255, 1.7f), (loc, hit) -> {
                            World w = loc.getWorld();
                            // Look: a burst of ice shards and snow where each spike lands
                            ParticleSize.spawn(w, Particle.BLOCK, loc, 30, 0.4, 0.4, 0.4, 0, Material.ICE.createBlockData());
                            ParticleSize.spawn(w, Particle.SNOWFLAKE, loc, 30, 0.5, 0.5, 0.5, 0.08);
                            hit.setNoDamageTicks(0); // let all three shards land
                            Fx.damage(p, hit, 0.7, counts); // 3 shards x 0.7 heart = 2.1 hearts total
                            Fx.effect(hit, PotionEffectType.SLOWNESS, 3, 1);
                        });
                    }
                    p.getWorld().playSound(p.getLocation(), Sound.BLOCK_GLASS_BREAK, 1f, 1.6f);
                    return true;
                }),
                new Ability("Ice Skate", 40, p -> {
                    Fx.effect(p, PotionEffectType.SPEED, 5, 2);
                    Fx.noFall(p, 6); // no fall damage while skating
                    Location start = p.getLocation();
                    ring(start.clone().add(0, 0.2, 0), Particle.SNOWFLAKE, 2, 24, null);
                    ParticleSize.spawn(start.getWorld(), Particle.BLOCK, start.clone().add(0, 0.3, 0), 40, 0.6, 0.2, 0.6, 0, Material.ICE.createBlockData());
                    new BukkitRunnable() {
                        int ticks = 0;

                        @Override
                        public void run() {
                            if (!p.isOnline() || ticks >= 100) {
                                cancel();
                                return;
                            }
                            ticks += 2;
                            Location l = p.getLocation();
                            // Look: a wide swirl of snowflakes and frosty blue dust under your feet
                            ParticleSize.spawn(l.getWorld(), Particle.SNOWFLAKE, l.clone().add(0, 0.15, 0), 18, 0.5, 0.05, 0.5, 0.03);
                            ParticleSize.spawn(l.getWorld(), Particle.DUST, l.clone().add(0, 0.1, 0), 10, 0.5, 0.05, 0.5, 0, dust(150, 230, 255, 1.6f));
                            for (int dx = -1; dx <= 1; dx++) {
                                for (int dz = -1; dz <= 1; dz++) {
                                    Block b = l.clone().add(dx, -1, dz).getBlock();
                                    if (b.getType() == Material.WATER
                                            && b.getBlockData() instanceof Levelled lv && lv.getLevel() == 0
                                            && b.getRelative(BlockFace.UP).getType().isAir()) {
                                        b.setType(Material.FROSTED_ICE);
                                    }
                                }
                            }
                        }
                    }.runTaskTimer(CustomPowers.get(), 0L, 2L);
                    p.getWorld().playSound(p.getLocation(), Sound.BLOCK_GLASS_PLACE, 1f, 1.4f);
                    return true;
                }));
    }

    // ---------------------------------------------------------------- 4. Verdant  (attack 1.65 hearts)
    private static Power verdant() {
        return new Power("verdant", "Verdant",
                new Ability("Thorn Lash", 45, p -> {
                    Set<LivingEntity> victims = Reach.targets(p, "verdant");
                    Fx.line(p, 6, Particle.DUST, dust(50, 200, 70, 1.8f), Particle.HAPPY_VILLAGER);
                    for (LivingEntity le : victims) {
                        Fx.damage(p, le, 1.65);
                        Fx.effect(le, PotionEffectType.SLOWNESS, 3, 0);
                        ParticleSize.spawn(le.getWorld(), Particle.HAPPY_VILLAGER, le.getLocation().add(0, 1, 0), 30, 0.4, 0.7, 0.4, 0.1);
                        ParticleSize.spawn(le.getWorld(), Particle.BLOCK, le.getLocation().add(0, 1, 0), 20, 0.4, 0.6, 0.4, 0, Material.OAK_LEAVES.createBlockData());
                    }
                    p.getWorld().playSound(p.getLocation(), Sound.BLOCK_GRASS_BREAK, 1f, 0.8f);
                    return true;
                }),
                new Ability("Wildgrowth", 50, p -> {
                    for (Player friend : Fx.trustedNearby(p, 5)) {
                        Fx.effect(friend, PotionEffectType.REGENERATION, 5, 0);
                        ParticleSize.spawn(friend.getWorld(), Particle.HEART, friend.getLocation().add(0, 2, 0), 5, 0.4, 0.2, 0.4, 0);
                    }
                    new BukkitRunnable() {
                        int pulses = 0;

                        @Override
                        public void run() {
                            if (!p.isOnline() || p.isDead() || pulses++ >= 5) {
                                cancel();
                                return;
                            }
                            Fx.heal(p, 0.8); // 5 pulses x 0.8 = 4 hearts
                            Location c = p.getLocation();
                            ParticleSize.spawn(p.getWorld(), Particle.HAPPY_VILLAGER, c.clone().add(0, 1, 0), 25, 0.5, 0.7, 0.5, 0);
                            ParticleSize.spawn(p.getWorld(), Particle.HEART, c.clone().add(0, 2, 0), 3, 0.4, 0.2, 0.4, 0);
                            ring(c.clone().add(0, 0.2, 0), Particle.HAPPY_VILLAGER, 5, 32, null);
                        }
                    }.runTaskTimer(CustomPowers.get(), 0L, 20L);
                    // Look: a ring of green sparkles that grows outward, plus falling blossoms
                    repeat(p, 11, (t, l) -> ring(l.clone().add(0, 0.2, 0), Particle.HAPPY_VILLAGER, 0.5 + t * 0.45, 8 + t * 3, null));
                    Location c = p.getLocation().add(0, 0.2, 0);
                    column(c, Particle.HAPPY_VILLAGER, 3, 4, 0.5, null);
                    ParticleSize.spawn(c.getWorld(), Particle.CHERRY_LEAVES, c.clone().add(0, 2.5, 0), 60, 2.5, 1, 2.5, 0.02);
                    p.getWorld().playSound(p.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, 1.2f);
                    return true;
                }));
    }

    // ---------------------------------------------------------------- 5. Shadow  (attack 2.3 hearts)
    private static Power shadow() {
        return new Power("shadow", "Shadow",
                new Ability("Shadow Slash", 45, p -> {
                    Set<LivingEntity> victims = Reach.targets(p, "shadow");
                    Fx.line(p, 5, Particle.DUST, dust(90, 0, 140, 2.2f), Particle.LARGE_SMOKE);
                    for (LivingEntity le : victims) {
                        Fx.damage(p, le, 2.3);
                        Fx.effect(le, PotionEffectType.BLINDNESS, 2, 0);
                        ParticleSize.spawn(le.getWorld(), Particle.SQUID_INK, le.getLocation().add(0, 1, 0), 30, 0.4, 0.7, 0.4, 0.08);
                        ParticleSize.spawn(le.getWorld(), Particle.SMOKE, le.getLocation().add(0, 1, 0), 30, 0.4, 0.7, 0.4, 0.05);
                    }
                    Location eye = p.getEyeLocation();
                    Vector dir = eye.getDirection();
                    for (int i = 1; i <= 4; i++) {
                        ParticleSize.spawn(p.getWorld(), Particle.SWEEP_ATTACK, eye.clone().add(dir.clone().multiply(i)), 1);
                    }
                    p.getWorld().playSound(p.getLocation(), Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1f, 0.6f);
                    return true;
                }),
                new Ability("Void Walk", 40, p -> {
                    // TELEPORT: dissolve into black smoke and reappear 12 blocks away
                    Location from = p.getLocation();
                    if (!Fx.blink(p, 12, Particle.LARGE_SMOKE)) return false;
                    Fx.noFall(p, 6); // no fall damage after teleporting
                    World w = p.getWorld();
                    Location to = p.getLocation();
                    for (Location spot : new Location[]{from, to}) {
                        ParticleSize.spawn(w, Particle.LARGE_SMOKE, spot.clone().add(0, 1, 0), 50, 0.4, 0.8, 0.4, 0.03);
                        ParticleSize.spawn(w, Particle.SQUID_INK, spot.clone().add(0, 1, 0), 40, 0.4, 0.8, 0.4, 0.06);
                        ParticleSize.spawn(w, Particle.PORTAL, spot.clone().add(0, 1, 0), 80, 0.5, 1, 0.5, 1.0);
                        ring(spot.clone().add(0, 0.2, 0), Particle.DUST, 1.6, 24, dust(90, 0, 140, 2f));
                    }
                    Fx.effect(p, PotionEffectType.INVISIBILITY, 3, 0);
                    p.getWorld().playSound(p.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 1.2f);
                    return true;
                }));
    }

    // ---------------------------------------------------------------- 6. Gale  (attack 1.5 hearts)
    private static Power gale() {
        return new Power("gale", "Gale",
                new Ability("Cyclone Burst", 45, p -> {
                    Location eye = p.getEyeLocation();
                    Vector dir = eye.getDirection();
                    Vector push = Fx.flat(dir).multiply(1.5);
                    push.setY(0.45);
                    for (LivingEntity le : Reach.targets(p, "gale")) {
                        Fx.damage(p, le, 1.5);
                        le.setVelocity(push);
                        ParticleSize.spawn(le.getWorld(), Particle.CLOUD, le.getLocation().add(0, 1, 0), 30, 0.4, 0.6, 0.4, 0.15);
                    }
                    // Look: a wide, thick cone of wind with sweeping slashes and a shockwave ring
                    for (int d = 1; d <= 6; d++) {
                        Location l = eye.clone().add(dir.clone().multiply(d));
                        ParticleSize.spawn(p.getWorld(), Particle.CLOUD, l, 16, d * 0.18, d * 0.18, d * 0.18, 0.04);
                        ParticleSize.spawn(p.getWorld(), Particle.POOF, l, 5, d * 0.15, d * 0.15, d * 0.15, 0.02);
                        if (d % 2 == 0) ParticleSize.spawn(p.getWorld(), Particle.SWEEP_ATTACK, l, 1);
                    }
                    ring(p.getLocation().add(0, 0.3, 0), Particle.CLOUD, 2, 24, null);
                    p.getWorld().playSound(p.getLocation(), Sound.ENTITY_PHANTOM_FLAP, 1f, 0.5f);
                    return true;
                }),
                new Ability("Ascend", 40, p -> {
                    Vector v = Fx.flat(p.getEyeLocation().getDirection()).multiply(0.3);
                    v.setY(1.7);
                    Fx.launch(p, v);
                    Fx.effect(p, PotionEffectType.SLOW_FALLING, 8, 0);
                    Fx.noFall(p, 12); // no fall damage after launching up
                    Location start = p.getLocation();
                    ParticleSize.spawn(start.getWorld(), Particle.CLOUD, start, 60, 0.5, 0.1, 0.5, 0.15);
                    ring(start.clone().add(0, 0.2, 0), Particle.CLOUD, 1.8, 24, null);
                    ring(start.clone().add(0, 0.2, 0), Particle.POOF, 1.2, 16, null);
                    // Look: a big triple spiral of wind spinning up around you
                    repeat(p, 22, (t, l) -> {
                        for (int k = 0; k < 3; k++) {
                            double a = t * 0.8 + k * (2 * Math.PI / 3);
                            Location c = l.clone().add(Math.cos(a) * 1.1, 0.4 + k * 0.3, Math.sin(a) * 1.1);
                            ParticleSize.spawn(l.getWorld(), Particle.CLOUD, c, 3, 0.05, 0.05, 0.05, 0);
                            ParticleSize.spawn(l.getWorld(), Particle.DUST, c, 1, 0, 0, 0, 0, dust(235, 245, 255, 1.6f));
                        }
                    });
                    p.getWorld().playSound(p.getLocation(), Sound.ENTITY_BREEZE_JUMP, 1f, 1f);
                    return true;
                }));
    }

    // ---------------------------------------------------------------- 7. Terra  (attack 3 hearts)
    private static Power terra() {
        return new Power("terra", "Terra",
                new Ability("Tremor Crush", 45, p -> {
                    Vector dir = Fx.flat(p.getEyeLocation().getDirection());
                    if (dir.lengthSquared() == 0) return Fx.fail(p, "Look more level");
                    Location origin = p.getLocation();
                    // Everyone the wave will hit is decided now, so stepping aside doesn't dodge it
                    Set<LivingEntity> victims = Reach.targets(p, "terra");
                    new BukkitRunnable() {
                        int step = 0;

                        @Override
                        public void run() {
                            if (++step > 8 || !p.isOnline()) {
                                cancel();
                                return;
                            }
                            victims.removeIf(le -> {
                                double along = le.getLocation().toVector().subtract(origin.toVector()).dot(dir);
                                if (step < 8 && along > step) return false; // wave not there yet
                                Fx.damage(p, le, 3);
                                le.setVelocity(new Vector(0, 0.6, 0));
                                return true;
                            });
                            Location l = origin.clone().add(dir.clone().multiply(step));
                            Block ground = null;
                            for (int k = 0; k <= 3 && ground == null; k++) {
                                Block b = l.getBlock().getRelative(0, -k, 0);
                                if (!b.isPassable()) ground = b;
                            }
                            if (ground == null) return;
                            Location at = ground.getLocation().add(0.5, 1, 0.5);
                            // Look: chunks of the real ground erupt upward in a thick spray, with dust and a ring
                            ParticleSize.spawn(at.getWorld(), Particle.BLOCK, at, 60, 0.7, 0.2, 0.7, 0, ground.getBlockData());
                            ParticleSize.spawn(at.getWorld(), Particle.BLOCK, at.clone().add(0, 1.2, 0), 30, 0.5, 0.8, 0.5, 0.1, ground.getBlockData());
                            ParticleSize.spawn(at.getWorld(), Particle.CLOUD, at, 8, 0.6, 0.1, 0.6, 0.02);
                            ring(at.clone().add(0, 0.1, 0), Particle.POOF, 1.5, 12, null);
                            at.getWorld().playSound(at, Sound.BLOCK_STONE_BREAK, 1f, 0.8f);
                        }
                    }.runTaskTimer(CustomPowers.get(), 0L, 1L);
                    return true;
                }),
                new Ability("Solid Stone", 75, p -> {
                    // 3 absorption hearts: Absorption II raises the cap to 8 HP, then we set exactly 6 HP (3 hearts).
                    // The effect expires after 10 seconds and takes any leftover absorption with it.
                    double before = p.getAbsorptionAmount();
                    Fx.effect(p, PotionEffectType.ABSORPTION, 10, 1);
                    p.setAbsorptionAmount(Math.max(before, 6.0));
                    Fx.effect(p, PotionEffectType.RESISTANCE, 6, 1); // Resistance II for 6 seconds, no slowness
                    Location start = p.getLocation();
                    ParticleSize.spawn(start.getWorld(), Particle.BLOCK, start.clone().add(0, 1, 0), 80, 0.5, 0.9, 0.5, 0,
                            Material.STONE.createBlockData());
                    ring(start.clone().add(0, 0.2, 0), Particle.BLOCK, 1.5, 24, Material.STONE.createBlockData());
                    // Look: a visible stone shell of rock chips and grey dust around you for the whole 6 seconds
                    repeat(p, 120, (t, l) -> {
                        if (t % 3 != 0) return;
                        ParticleSize.spawn(l.getWorld(), Particle.BLOCK, l.clone().add(0, 1, 0), 12, 0.5, 0.9, 0.5, 0, Material.STONE.createBlockData());
                        ParticleSize.spawn(l.getWorld(), Particle.DUST, l.clone().add(0, 1, 0), 8, 0.5, 0.9, 0.5, 0, dust(140, 140, 140, 1.7f));
                    });
                    p.getWorld().playSound(p.getLocation(), Sound.BLOCK_STONE_PLACE, 1f, 0.6f);
                    return true;
                }));
    }

    // ---------------------------------------------------------------- 8. Aqua  (attack 1.8 hearts)
    private static Power aqua() {
        return new Power("aqua", "Aqua",
                new Ability("Tidal Lance", 45, p -> {
                    Vector push = p.getEyeLocation().getDirection().multiply(1.0);
                    push.setY(Math.max(push.getY(), 0.2));
                    Set<LivingEntity> victims = Reach.targets(p, "aqua");
                    Fx.line(p, 8, Particle.DUST, dust(40, 130, 255, 2f), Particle.SPLASH);
                    for (LivingEntity le : victims) {
                        Fx.damage(p, le, 1.8);
                        le.setVelocity(push);
                        ParticleSize.spawn(le.getWorld(), Particle.SPLASH, le.getLocation().add(0, 1, 0), 50, 0.5, 0.7, 0.5, 0.2);
                        ParticleSize.spawn(le.getWorld(), Particle.BUBBLE_POP, le.getLocation().add(0, 1, 0), 15, 0.5, 0.7, 0.5, 0.05);
                    }
                    p.getWorld().playSound(p.getLocation(), Sound.ENTITY_PLAYER_SPLASH, 1f, 1.2f);
                    return true;
                }),
                new Ability("Tidal Rush", 40, p -> {
                    // A short riptide surge you can steer by looking around. Faster in water or rain.
                    Fx.heal(p, 2); // dash + 2 hearts of healing
                    Fx.noFall(p, 6); // no fall damage after the dash
                    Fx.effect(p, PotionEffectType.WATER_BREATHING, 10, 0);
                    Location start = p.getLocation();
                    ParticleSize.spawn(start.getWorld(), Particle.SPLASH, start, 150, 0.8, 0.4, 0.8, 0.3);
                    ring(start.clone().add(0, 0.3, 0), Particle.SPLASH, 2.2, 36, null);
                    ParticleSize.spawn(p.getWorld(), Particle.HEART, p.getLocation().add(0, 2, 0), 5, 0.3, 0.2, 0.3, 0);
                    p.getWorld().playSound(p.getLocation(), Sound.ITEM_TRIDENT_RIPTIDE_3, 1f, 1f);
                    Set<UUID> alreadyHit = new HashSet<>();
                    repeat(p, 10, (t, l) -> {
                        boolean wet = p.isInWater() || p.isInRain();
                        Vector dir = p.getEyeLocation().getDirection();
                        Vector v = dir.clone().multiply(wet ? 1.6 : 1.15);
                        if (!wet) v.setY(Math.max(-0.4, Math.min(v.getY(), 0.6))); // no endless flying on dry land
                        Fx.launch(p, v);
                        // Look: two streams of water corkscrewing around your path
                        Location c = l.clone().add(0, 0.9, 0);
                        Vector side = dir.clone().crossProduct(new Vector(0, 1, 0));
                        if (side.lengthSquared() < 1.0E-4) side = new Vector(1, 0, 0);
                        side.normalize();
                        Vector up = side.clone().crossProduct(dir).normalize();
                        for (int k = 0; k < 2; k++) {
                            double a = t * 0.9 + k * Math.PI;
                            Location o = c.clone().add(side.clone().multiply(Math.cos(a) * 1.1))
                                    .add(up.clone().multiply(Math.sin(a) * 1.1));
                            ParticleSize.spawn(l.getWorld(), Particle.DUST, o, 6, 0.08, 0.08, 0.08, 0, dust(40, 130, 255, 1.8f));
                            ParticleSize.spawn(l.getWorld(), Particle.FALLING_WATER, o, 5, 0.1, 0.1, 0.1, 0);
                        }
                        ParticleSize.spawn(l.getWorld(), Particle.SPLASH, c, 30, 0.5, 0.5, 0.5, 0.1);
                        ParticleSize.spawn(l.getWorld(), Particle.BUBBLE_POP, c, 8, 0.5, 0.6, 0.5, 0.02);
                        if (t % 5 == 0) l.getWorld().playSound(l, Sound.ENTITY_PLAYER_SPLASH, 0.7f, 1.4f);
                        // Trusted players you surge past get 2 hearts of healing, once per dash
                        for (Player friend : Fx.trustedNearby(p, 1.8)) {
                            if (alreadyHit.add(friend.getUniqueId())) {
                                Fx.heal(friend, 2);
                                ParticleSize.spawn(friend.getWorld(), Particle.HEART, friend.getLocation().add(0, 2, 0), 5, 0.3, 0.2, 0.3, 0);
                            }
                        }
                        // Anything you surge through takes 1 heart and gets thrown aside, once per dash
                        for (Entity e : p.getNearbyEntities(1.8, 1.8, 1.8)) {
                            if (Fx.valid(p, e) && alreadyHit.add(e.getUniqueId())) {
                                LivingEntity le = (LivingEntity) e;
                                Fx.damage(p, le, 1);
                                Vector away = Fx.flat(le.getLocation().toVector().subtract(p.getLocation().toVector()));
                                le.setVelocity(away.multiply(0.9).setY(0.5));
                            }
                        }
                        if (t == 9) { // finishing splash
                            p.setVelocity(v.multiply(0.35));
                            ring(l.clone().add(0, 0.3, 0), Particle.SPLASH, 1.5, 24, null);
                            ring(l.clone().add(0, 0.3, 0), Particle.BUBBLE_POP, 2.5, 36, null);
                            ParticleSize.spawn(l.getWorld(), Particle.SPLASH, l, 150, 1, 0.5, 1, 0.3);
                            l.getWorld().playSound(l, Sound.ENTITY_PLAYER_SPLASH_HIGH_SPEED, 1f, 0.9f);
                        }
                    });
                    return true;
                }));
    }

    // ---------------------------------------------------------------- 9. Vampire  (attack 2 hearts)
    private static Power vampire() {
        return new Power("vampire", "Vampire",
                new Ability("Blood Siphon", 45, p -> {
                    LivingEntity t = Reach.pick(p, 6);
                    if (t == null) return Fx.fail(p, "No target within 7 blocks");
                    Fx.damage(p, t, 2);
                    // 2 absorption hearts (Absorption I = 4 HP). The real potion effect is needed: the game caps
                    // absorption at 0 without it. It fades after 10 seconds if not used up.
                    Fx.effect(p, PotionEffectType.ABSORPTION, 10, 0);
                    Location from = t.getLocation().add(0, 1, 0);
                    Vector way = p.getLocation().add(0, 1, 0).toVector().subtract(from.toVector());
                    double len = way.length();
                    if (len > 0.1) {
                        Vector unit = way.clone().normalize();
                        Particle.DustOptions red = dust(170, 0, 25, 1.9f);
                        for (double d = 0; d < len; d += 0.25) {
                            Location l = from.clone().add(unit.clone().multiply(d));
                            ParticleSize.spawn(p.getWorld(), Particle.DUST, l, 3, 0.08, 0.08, 0.08, 0, red);
                        }
                    }
                    // Look: blood bursts out of the target and swirls into you
                    ParticleSize.spawn(t.getWorld(), Particle.DAMAGE_INDICATOR, from, 10, 0.4, 0.5, 0.4, 0.1);
                    ParticleSize.spawn(t.getWorld(), Particle.DUST, from, 40, 0.5, 0.7, 0.5, 0, dust(170, 0, 25, 2f));
                    Location me = p.getLocation().add(0, 1, 0);
                    ParticleSize.spawn(p.getWorld(), Particle.DUST, me, 40, 0.5, 0.8, 0.5, 0, dust(200, 20, 50, 2f));
                    ParticleSize.spawn(p.getWorld(), Particle.HEART, me.clone().add(0, 1, 0), 6, 0.4, 0.3, 0.4, 0);
                    p.getWorld().playSound(p.getLocation(), Sound.ENTITY_WITCH_DRINK, 1f, 0.7f);
                    return true;
                }),
                new Ability("Bat Form", 40, p -> {
                    CustomPowers plugin = CustomPowers.get();
                    Vector dir = p.getEyeLocation().getDirection().multiply(0.9);
                    plugin.projectileImmuneUntil.put(p.getUniqueId(), System.currentTimeMillis() + 900);
                    Fx.noFall(p, 5); // no fall damage after the flight
                    p.setGravity(false);
                    List<Bat> bats = new ArrayList<>();
                    for (int i = 0; i < 5; i++) {
                        bats.add(p.getWorld().spawn(p.getLocation().add(0, 1, 0), Bat.class, b -> {
                            b.setSilent(true);
                            b.setInvulnerable(true);
                            b.setPersistent(false);
                            b.setGravity(false);
                        }));
                    }
                    Location start = p.getLocation().add(0, 1, 0);
                    ParticleSize.spawn(p.getWorld(), Particle.LARGE_SMOKE, start, 50, 0.6, 0.8, 0.6, 0.05);
                    ParticleSize.spawn(p.getWorld(), Particle.DUST, start, 40, 0.6, 0.8, 0.6, 0, dust(60, 0, 20, 2f));
                    p.getWorld().playSound(p.getLocation(), Sound.ENTITY_BAT_TAKEOFF, 1f, 1f);
                    new BukkitRunnable() {
                        int ticks = 0;

                        @Override
                        public void run() {
                            if (!p.isOnline() || p.isDead() || ticks++ >= 14) {
                                p.setGravity(true);
                                p.setFallDistance(0f);
                                bats.forEach(Entity::remove);
                                cancel();
                                return;
                            }
                            p.setVelocity(dir); // ~12 blocks over 14 ticks
                            p.setFallDistance(0f);
                            ThreadLocalRandom r = ThreadLocalRandom.current();
                            for (Bat b : bats) {
                                b.teleport(p.getLocation().add(r.nextDouble(-0.8, 0.8), r.nextDouble(0.2, 1.8), r.nextDouble(-0.8, 0.8)));
                            }
                            // Look: a thick dark cloud of smoke and blood-red dust trailing the swarm
                            Location c = p.getLocation().add(0, 1, 0);
                            ParticleSize.spawn(p.getWorld(), Particle.SMOKE, c, 16, 0.5, 0.5, 0.5, 0.02);
                            ParticleSize.spawn(p.getWorld(), Particle.LARGE_SMOKE, c, 4, 0.4, 0.4, 0.4, 0.01);
                            ParticleSize.spawn(p.getWorld(), Particle.DUST, c, 6, 0.5, 0.5, 0.5, 0, dust(120, 0, 30, 1.6f));
                        }
                    }.runTaskTimer(plugin, 0L, 1L);
                    return true;
                }));
    }

    // ---------------------------------------------------------------- 10. Lightbringer  (attack 2.65 hearts)
    private static Power lightbringer() {
        return new Power("lightbringer", "Lightbringer",
                new Ability("Solar Beam", 45, p -> {
                    // Hits everything in every direction within 8 blocks (walls still block it)
                    for (LivingEntity le : Reach.targets(p, "lightbringer")) {
                        Fx.damage(p, le, 2.65);
                        ParticleSize.spawn(le.getWorld(), Particle.END_ROD, le.getLocation().add(0, 1, 0), 50, 0.5, 0.8, 0.5, 0.15);
                        ParticleSize.spawn(le.getWorld(), Particle.FLAME, le.getLocation().add(0, 1, 0), 20, 0.4, 0.6, 0.4, 0.05);
                    }
                    // Look: a ring of light racing outward to the edge of the blast
                    Location centre = p.getLocation().add(0, 1, 0);
                    repeat(p, 8, (t, l) -> {
                        ring(centre, Particle.END_ROD, t + 1, 16 + t * 8, null);
                        ring(centre, Particle.DUST, t + 1, 16 + t * 8, dust(255, 220, 60, 2.4f));
                    });
                    column(p.getLocation(), Particle.END_ROD, 5, 5, 0.3, null);
                    p.getWorld().playSound(p.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 1f, 1.8f);
                    return true;
                }),
                new Ability("Shine", 75, p -> {
                    Fx.heal(p, 5);
                    for (Player friend : Fx.trustedNearby(p, 6)) {
                        Fx.heal(friend, 2);
                        ParticleSize.spawn(friend.getWorld(), Particle.HEART, friend.getLocation().add(0, 2, 0), 8, 0.4, 0.3, 0.4, 0);
                    }
                    Location c = p.getLocation();
                    ParticleSize.spawn(p.getWorld(), Particle.END_ROD, c.clone().add(0, 1, 0), 80, 0.5, 0.9, 0.5, 0.1);
                    ParticleSize.spawn(p.getWorld(), Particle.HEART, c.clone().add(0, 2, 0), 8, 0.4, 0.3, 0.4, 0);
                    column(c, Particle.END_ROD, 6, 3, 0.3, null);
                    // Look: golden rings of light that sweep outward to the edge of the heal radius
                    repeat(p, 12, (t, l) -> {
                        double r = 0.5 + t * 0.5;
                        ring(l.clone().add(0, 0.2, 0), Particle.END_ROD, r, 10 + t * 3, null);
                        ring(l.clone().add(0, 0.3, 0), Particle.DUST, r, 10 + t * 3, dust(255, 220, 60, 2f));
                    });
                    p.getWorld().playSound(p.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 1f, 1.5f);
                    return true;
                }));
    }
}
