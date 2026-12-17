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
import java.util.function.BiConsumer;
import java.util.concurrent.ThreadLocalRandom;

/**
 * All 10 powers. Tweak cooldowns and damage here (damage values are in hearts).
 * Every attack deals a FIXED amount that is different for each power and ignores armour (see Fx.damage).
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

    // ---------------------------------------------------------------- 1. Pyromancer
    private static Power pyromancer() {
        return new Power("pyromancer", "Pyromancer",
                new Ability("Inferno Orb", 45, p -> {
                    Fx.projectile(p, p.getEyeLocation().getDirection(), 40, 1.2, Particle.FLAME, null, 0.8, (loc, hit) -> {
                        World w = loc.getWorld();
                        w.spawnParticle(Particle.EXPLOSION, loc, 1);
                        w.playSound(loc, Sound.ENTITY_GENERIC_EXPLODE, 0.8f, 1.3f);
                        for (Entity e : w.getNearbyEntities(loc, 2, 2, 2)) {
                            if (Fx.valid(p, e)) {
                                LivingEntity le = (LivingEntity) e;
                                Fx.damage(p, le, 3.5);
                            }
                        }
                    });
                    p.getWorld().playSound(p.getLocation(), Sound.ENTITY_BLAZE_SHOOT, 1f, 1f);
                    return true;
                }),
                new Ability("Flame Dash", 40, p -> {
                    Vector v = p.getEyeLocation().getDirection().multiply(1.8);
                    v.setY(Math.max(v.getY() * 0.5, 0.2));
                    Fx.launch(p, v);
                    Fx.effect(p, PotionEffectType.FIRE_RESISTANCE, 5, 0);
                    p.getWorld().spawnParticle(Particle.FLAME, p.getLocation(), 30, 0.3, 0.2, 0.3, 0.05);
                    // Look: a blazing trail of flames and lava sparks behind you
                    repeat(p, 12, (t, l) -> {
                        l.getWorld().spawnParticle(Particle.FLAME, l.clone().add(0, 0.5, 0), 10, 0.3, 0.3, 0.3, 0.02);
                        l.getWorld().spawnParticle(Particle.LAVA, l.clone().add(0, 0.5, 0), 2, 0.3, 0.3, 0.3, 0);
                    });
                    p.getWorld().playSound(p.getLocation(), Sound.ENTITY_BLAZE_SHOOT, 1f, 1.5f);
                    return true;
                }));
    }

    // ---------------------------------------------------------------- 2. Stormcaller
    private static Power stormcaller() {
        return new Power("stormcaller", "Stormcaller",
                new Ability("Skybolt", 45, p -> {
                    LivingEntity t = Fx.target(p, 20);
                    if (t == null) return Fx.fail(p, "No target in sight");
                    t.getWorld().strikeLightningEffect(t.getLocation());
                    Fx.damage(p, t, 4);
                    Fx.effect(t, PotionEffectType.SLOWNESS, 1, 0);
                    return true;
                }),
                new Ability("Thunder Blink", 40, p -> {
                    // TELEPORT: a lightning flash where you vanish and where you land
                    Location from = p.getLocation();
                    if (!Fx.blink(p, 9, Particle.ELECTRIC_SPARK)) return false;
                    World w = p.getWorld();
                    w.strikeLightningEffect(from);
                    w.strikeLightningEffect(p.getLocation());
                    w.spawnParticle(Particle.ELECTRIC_SPARK, p.getLocation().add(0, 1, 0), 50, 0.4, 0.8, 0.4, 0.2);
                    return true;
                }));
    }

    // ---------------------------------------------------------------- 3. Frostbinder
    private static Power frostbinder() {
        return new Power("frostbinder", "Frostbinder",
                new Ability("Glacier Spikes", 45, p -> {
                    Vector base = p.getEyeLocation().getDirection();
                    for (int i = -1; i <= 1; i++) {
                        Vector dir = base.clone().rotateAroundY(Math.toRadians(i * 8));
                        Fx.projectile(p, dir, 20, 1.2, Particle.SNOWFLAKE, null, 0.6, (loc, hit) -> {
                            if (hit == null) return;
                            hit.setNoDamageTicks(0); // let all three shards land
                            Fx.damage(p, hit, 0.75); // 3 shards x 0.75 heart = 2.25 hearts total
                            Fx.effect(hit, PotionEffectType.SLOWNESS, 3, 1);
                        });
                    }
                    p.getWorld().playSound(p.getLocation(), Sound.BLOCK_GLASS_BREAK, 1f, 1.6f);
                    return true;
                }),
                new Ability("Rime Glide", 40, p -> {
                    Fx.effect(p, PotionEffectType.SPEED, 5, 2);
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
                            // Look: a swirling snowflake trail under your feet
                            l.getWorld().spawnParticle(Particle.SNOWFLAKE, l.clone().add(0, 0.15, 0), 8, 0.35, 0.05, 0.35, 0.02);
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
                    p.getWorld().spawnParticle(Particle.SNOWFLAKE, p.getLocation(), 30, 0.4, 0.2, 0.4, 0.05);
                    return true;
                }));
    }

    // ---------------------------------------------------------------- 4. Verdant
    private static Power verdant() {
        return new Power("verdant", "Verdant",
                new Ability("Thorn Lash", 45, p -> {
                    for (LivingEntity le : Fx.line(p, 6, 0.8, Particle.HAPPY_VILLAGER, null)) {
                        Fx.damage(p, le, 2);
                        Fx.effect(le, PotionEffectType.SLOWNESS, 3, 0);
                    }
                    p.getWorld().playSound(p.getLocation(), Sound.BLOCK_GRASS_BREAK, 1f, 0.8f);
                    return true;
                }),
                new Ability("Wildgrowth", 50, p -> {
                    for (Player ally : Fx.nearbyPlayers(p, 5)) {
                        Fx.effect(ally, PotionEffectType.REGENERATION, 5, 0);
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
                            p.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, p.getLocation().add(0, 1, 0), 10, 0.4, 0.5, 0.4, 0);
                        }
                    }.runTaskTimer(CustomPowers.get(), 0L, 20L);
                    // Look: a ring of green sparkles and falling blossoms around the healing zone
                    Location c = p.getLocation().add(0, 0.2, 0);
                    for (int i = 0; i < 30; i++) {
                        double a = i * Math.PI / 15;
                        c.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, c.clone().add(Math.cos(a) * 5, 0, Math.sin(a) * 5), 1, 0, 0, 0, 0);
                    }
                    c.getWorld().spawnParticle(Particle.CHERRY_LEAVES, c.clone().add(0, 2, 0), 40, 2.5, 1, 2.5, 0.02);
                    p.getWorld().playSound(p.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, 1.2f);
                    return true;
                }));
    }

    // ---------------------------------------------------------------- 5. Shadow
    private static Power shadow() {
        return new Power("shadow", "Shadow",
                new Ability("Nightfall Cleave", 45, p -> {
                    for (LivingEntity le : Fx.line(p, 5, 1.0, Particle.LARGE_SMOKE, null)) {
                        Fx.damage(p, le, 3);
                        Fx.effect(le, PotionEffectType.BLINDNESS, 2, 0);
                    }
                    p.getWorld().spawnParticle(Particle.SWEEP_ATTACK,
                            p.getEyeLocation().add(p.getEyeLocation().getDirection().multiply(2)), 1);
                    p.getWorld().playSound(p.getLocation(), Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1f, 0.6f);
                    return true;
                }),
                new Ability("Void Walk", 40, p -> {
                    // TELEPORT: dissolve into black smoke and reappear 12 blocks away
                    Location from = p.getLocation().add(0, 1, 0);
                    if (!Fx.blink(p, 12, Particle.LARGE_SMOKE)) return false;
                    World w = p.getWorld();
                    w.spawnParticle(Particle.LARGE_SMOKE, from, 40, 0.4, 0.8, 0.4, 0.02);
                    w.spawnParticle(Particle.SQUID_INK, p.getLocation().add(0, 1, 0), 30, 0.4, 0.8, 0.4, 0.05);
                    Fx.effect(p, PotionEffectType.INVISIBILITY, 3, 0);
                    p.getWorld().playSound(p.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 1.2f);
                    return true;
                }));
    }

    // ---------------------------------------------------------------- 6. Gale
    private static Power gale() {
        return new Power("gale", "Gale",
                new Ability("Cyclone Burst", 45, p -> {
                    Location eye = p.getEyeLocation();
                    Vector dir = eye.getDirection();
                    Vector push = Fx.flat(dir).multiply(1.5);
                    push.setY(0.45);
                    for (Entity e : p.getNearbyEntities(6, 6, 6)) {
                        if (!Fx.valid(p, e)) continue;
                        LivingEntity le = (LivingEntity) e;
                        Vector to = le.getEyeLocation().toVector().subtract(eye.toVector());
                        if (to.length() > 6 || to.clone().normalize().dot(dir) < 0.82) continue; // ~35 degree cone
                        Fx.damage(p, le, 1.5);
                        le.setVelocity(push);
                    }
                    for (int d = 1; d <= 6; d++) {
                        Location l = eye.clone().add(dir.clone().multiply(d));
                        p.getWorld().spawnParticle(Particle.CLOUD, l, 6, d * 0.12, d * 0.12, d * 0.12, 0.02);
                    }
                    p.getWorld().playSound(p.getLocation(), Sound.ENTITY_PHANTOM_FLAP, 1f, 0.5f);
                    return true;
                }),
                new Ability("Zephyr Lift", 40, p -> {
                    Vector v = Fx.flat(p.getEyeLocation().getDirection()).multiply(0.3);
                    v.setY(1.7);
                    Fx.launch(p, v);
                    Fx.effect(p, PotionEffectType.SLOW_FALLING, 8, 0);
                    p.getWorld().spawnParticle(Particle.CLOUD, p.getLocation(), 40, 0.4, 0.1, 0.4, 0.1);
                    // Look: a twin spiral of wind spinning up around you
                    repeat(p, 18, (t, l) -> {
                        for (int k = 0; k < 2; k++) {
                            double a = t * 0.9 + k * Math.PI;
                            l.getWorld().spawnParticle(Particle.CLOUD, l.clone().add(Math.cos(a) * 0.9, 0.6, Math.sin(a) * 0.9), 1, 0, 0, 0, 0);
                        }
                    });
                    p.getWorld().playSound(p.getLocation(), Sound.ENTITY_BREEZE_JUMP, 1f, 1f);
                    return true;
                }));
    }

    // ---------------------------------------------------------------- 7. Terra
    private static Power terra() {
        return new Power("terra", "Terra",
                new Ability("Tremor Crush", 45, p -> {
                    Vector dir = Fx.flat(p.getEyeLocation().getDirection());
                    if (dir.lengthSquared() == 0) return Fx.fail(p, "Look more level");
                    Location origin = p.getLocation();
                    Set<UUID> alreadyHit = new HashSet<>();
                    new BukkitRunnable() {
                        int step = 0;

                        @Override
                        public void run() {
                            if (++step > 8 || !p.isOnline()) {
                                cancel();
                                return;
                            }
                            Location l = origin.clone().add(dir.clone().multiply(step));
                            Block ground = null;
                            for (int k = 0; k <= 3 && ground == null; k++) {
                                Block b = l.getBlock().getRelative(0, -k, 0);
                                if (!b.isPassable()) ground = b;
                            }
                            if (ground == null) return;
                            Location at = ground.getLocation().add(0.5, 1, 0.5);
                            at.getWorld().spawnParticle(Particle.BLOCK, at, 20, 0.5, 0.2, 0.5, 0, ground.getBlockData());
                            at.getWorld().playSound(at, Sound.BLOCK_STONE_BREAK, 1f, 0.8f);
                            for (Entity e : at.getWorld().getNearbyEntities(at, 1.5, 2, 1.5)) {
                                if (Fx.valid(p, e) && alreadyHit.add(e.getUniqueId())) {
                                    LivingEntity le = (LivingEntity) e;
                                    Fx.damage(p, le, 4.5);
                                    le.setVelocity(new Vector(0, 0.6, 0));
                                }
                            }
                        }
                    }.runTaskTimer(CustomPowers.get(), 0L, 1L);
                    return true;
                }),
                new Ability("Bedrock Hide", 50, p -> {
                    p.setAbsorptionAmount(Math.max(p.getAbsorptionAmount(), 6.0)); // 3 hearts
                    Fx.effect(p, PotionEffectType.RESISTANCE, 5, 0);
                    Fx.effect(p, PotionEffectType.SLOWNESS, 5, 0);
                    p.getServer().getScheduler().runTaskLater(CustomPowers.get(), () -> {
                        if (p.isOnline()) p.setAbsorptionAmount(Math.max(0, p.getAbsorptionAmount() - 6.0));
                    }, 200L);
                    p.getWorld().spawnParticle(Particle.BLOCK, p.getLocation().add(0, 1, 0), 40, 0.4, 0.8, 0.4, 0,
                            Material.STONE.createBlockData());
                    p.getWorld().playSound(p.getLocation(), Sound.BLOCK_STONE_PLACE, 1f, 0.6f);
                    return true;
                }));
    }

    // ---------------------------------------------------------------- 8. Aqua
    private static Power aqua() {
        return new Power("aqua", "Aqua",
                new Ability("Tidal Lance", 45, p -> {
                    Vector push = p.getEyeLocation().getDirection().multiply(1.0);
                    push.setY(Math.max(push.getY(), 0.2));
                    for (LivingEntity le : Fx.line(p, 8, 0.9, Particle.SPLASH, null)) {
                        Fx.damage(p, le, 2.5);
                        le.setVelocity(push);
                    }
                    p.getWorld().playSound(p.getLocation(), Sound.ENTITY_PLAYER_SPLASH, 1f, 1.2f);
                    return true;
                }),
                new Ability("Tidal Rush", 40, p -> {
                    Vector v = p.getEyeLocation().getDirection().multiply(2.0);
                    v.setY(Math.max(v.getY() * 0.6, 0.2));
                    Fx.launch(p, v);
                    Fx.heal(p, 2); // dash + 2 hearts of healing
                    Fx.effect(p, PotionEffectType.WATER_BREATHING, 10, 0);
                    p.getWorld().spawnParticle(Particle.SPLASH, p.getLocation(), 40, 0.4, 0.4, 0.4, 0.1);
                    // Look: a streaming wave of splashes and bubbles
                    repeat(p, 12, (t, l) -> {
                        l.getWorld().spawnParticle(Particle.SPLASH, l.clone().add(0, 0.8, 0), 14, 0.4, 0.4, 0.4, 0.1);
                        l.getWorld().spawnParticle(Particle.BUBBLE_POP, l.clone().add(0, 1, 0), 6, 0.4, 0.5, 0.4, 0.02);
                    });
                    p.getWorld().spawnParticle(Particle.HEART, p.getLocation().add(0, 2, 0), 4, 0.3, 0.2, 0.3, 0);
                    p.getWorld().playSound(p.getLocation(), Sound.ITEM_TRIDENT_RIPTIDE_1, 1f, 1f);
                    return true;
                }));
    }

    // ---------------------------------------------------------------- 9. Vampire
    private static Power vampire() {
        return new Power("vampire", "Vampire",
                new Ability("Blood Siphon", 45, p -> {
                    LivingEntity t = Fx.target(p, 6);
                    if (t == null) return Fx.fail(p, "No target within 6 blocks");
                    Fx.damage(p, t, 2.75);
                    Fx.heal(p, 1.5);
                    Location from = t.getLocation().add(0, 1, 0);
                    Vector way = p.getLocation().add(0, 1, 0).toVector().subtract(from.toVector());
                    double len = way.length();
                    if (len > 0.1) {
                        Vector unit = way.clone().normalize();
                        Particle.DustOptions red = new Particle.DustOptions(Color.fromRGB(150, 0, 20), 1.3f);
                        for (double d = 0; d < len; d += 0.4) {
                            p.getWorld().spawnParticle(Particle.DUST, from.clone().add(unit.clone().multiply(d)), 1, 0, 0, 0, 0, red);
                        }
                    }
                    p.getWorld().playSound(p.getLocation(), Sound.ENTITY_WITCH_DRINK, 1f, 0.7f);
                    return true;
                }),
                new Ability("Nocturne Swarm", 40, p -> {
                    CustomPowers plugin = CustomPowers.get();
                    Vector dir = p.getEyeLocation().getDirection().multiply(0.9);
                    plugin.projectileImmuneUntil.put(p.getUniqueId(), System.currentTimeMillis() + 900);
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
                            p.getWorld().spawnParticle(Particle.SMOKE, p.getLocation().add(0, 1, 0), 6, 0.3, 0.3, 0.3, 0.01);
                        }
                    }.runTaskTimer(plugin, 0L, 1L);
                    return true;
                }));
    }

    // ---------------------------------------------------------------- 10. Lightbringer
    private static Power lightbringer() {
        return new Power("lightbringer", "Lightbringer",
                new Ability("Solar Lance", 45, p -> {
                    for (LivingEntity le : Fx.line(p, 15, 0.8, Particle.END_ROD, null)) {
                        Fx.damage(p, le, 3.75);
                    }
                    p.getWorld().playSound(p.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 1f, 1.8f);
                    return true;
                }),
                new Ability("Sunburst Mend", 50, p -> {
                    Fx.heal(p, 5);
                    for (Player ally : Fx.nearbyPlayers(p, 6)) {
                        Fx.heal(ally, 2);
                        ally.getWorld().spawnParticle(Particle.HEART, ally.getLocation().add(0, 2, 0), 5, 0.3, 0.2, 0.3, 0);
                    }
                    p.getWorld().spawnParticle(Particle.END_ROD, p.getLocation().add(0, 1, 0), 40, 0.5, 0.8, 0.5, 0.05);
                    // Look: a golden ring of light expanding outward from you
                    Location c = p.getLocation().add(0, 0.2, 0);
                    for (int i = 0; i < 40; i++) {
                        double a = i * Math.PI / 20;
                        c.getWorld().spawnParticle(Particle.END_ROD, c.clone().add(Math.cos(a) * 6, 0, Math.sin(a) * 6), 1, 0, 0.05, 0, 0.02);
                    }
                    p.getWorld().playSound(p.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 1f, 1.5f);
                    return true;
                }));
    }
}
