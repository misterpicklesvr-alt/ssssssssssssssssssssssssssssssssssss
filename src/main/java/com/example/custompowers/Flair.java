package com.example.custompowers;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

/** Extra sound and visual layers: a cast animation for every ability and a burst on every hit. */
final class Flair {
    private Flair() {}

    private record Theme(Particle main, Particle accent, Color color) {}

    private static Theme theme(String id) {
        return switch (id) {
            case "pyromancer" -> new Theme(Particle.FLAME, Particle.LAVA, Color.fromRGB(255, 110, 20));
            case "stormcaller" -> new Theme(Particle.ELECTRIC_SPARK, Particle.FIREWORK, Color.fromRGB(255, 245, 120));
            case "frostbinder" -> new Theme(Particle.SNOWFLAKE, Particle.ITEM_SNOWBALL, Color.fromRGB(150, 225, 255));
            case "verdant" -> new Theme(Particle.HAPPY_VILLAGER, Particle.COMPOSTER, Color.fromRGB(60, 200, 70));
            case "shadow" -> new Theme(Particle.SMOKE, Particle.REVERSE_PORTAL, Color.fromRGB(80, 0, 130));
            case "gale" -> new Theme(Particle.CLOUD, Particle.SMALL_GUST, Color.fromRGB(225, 245, 245));
            case "terra" -> new Theme(Particle.CRIT, Particle.CAMPFIRE_COSY_SMOKE, Color.fromRGB(140, 100, 60));
            case "aqua" -> new Theme(Particle.SPLASH, Particle.NAUTILUS, Color.fromRGB(30, 140, 255));
            case "vampire" -> new Theme(Particle.DAMAGE_INDICATOR, Particle.WITCH, Color.fromRGB(170, 0, 30));
            default -> new Theme(Particle.END_ROD, Particle.WAX_ON, Color.fromRGB(255, 220, 70));
        };
    }

    private static void play(Player p, Sound sound, float volume, float pitch, long delay) {
        CustomPowers.get().getServer().getScheduler().runTaskLater(CustomPowers.get(), () -> {
            if (p.isOnline()) p.getWorld().playSound(p.getLocation(), sound, volume, pitch);
        }, delay);
    }

    private static void sounds(Player p, String id, int slot) {
        boolean attack = slot == 1;
        switch (id) {
            case "pyromancer" -> {
                play(p, Sound.ITEM_FIRECHARGE_USE, 1f, 0.6f, 0);
                play(p, attack ? Sound.ENTITY_BLAZE_SHOOT : Sound.ENTITY_GENERIC_EXPLODE, 0.6f, attack ? 0.7f : 1.6f, 3);
            }
            case "stormcaller" -> {
                play(p, Sound.ENTITY_LIGHTNING_BOLT_IMPACT, 0.8f, 1.4f, 0);
                play(p, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 0.6f, attack ? 1.2f : 1.8f, 2);
                play(p, Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 1f, 2f, 5);
            }
            case "frostbinder" -> {
                play(p, Sound.ENTITY_PLAYER_HURT_FREEZE, 1f, 1.2f, 0);
                play(p, Sound.BLOCK_POWDER_SNOW_BREAK, 1f, 0.8f, 2);
                play(p, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, 1.8f, 5);
            }
            case "verdant" -> {
                play(p, Sound.BLOCK_AZALEA_LEAVES_BREAK, 1f, 0.6f, 0);
                play(p, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, attack ? 0.7f : 1.2f, 3);
                play(p, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, attack ? 0.9f : 1.6f, 7);
            }
            case "shadow" -> {
                play(p, Sound.ENTITY_WARDEN_HEARTBEAT, 1f, 1f, 0);
                play(p, Sound.ENTITY_WITHER_SHOOT, 0.4f, attack ? 1.7f : 0.6f, 2);
            }
            case "gale" -> {
                play(p, Sound.ENTITY_BREEZE_SHOOT, 1f, 0.8f, 0);
                play(p, Sound.ENTITY_BREEZE_WIND_BURST, 1f, attack ? 0.9f : 1.4f, 3);
                play(p, Sound.ENTITY_ENDER_DRAGON_FLAP, 0.6f, 1.4f, 6);
            }
            case "terra" -> {
                play(p, Sound.BLOCK_ANVIL_LAND, 0.5f, 0.5f, 0);
                play(p, Sound.BLOCK_DEEPSLATE_BREAK, 1f, 0.6f, 3);
                play(p, attack ? Sound.ENTITY_GENERIC_EXPLODE : Sound.BLOCK_DEEPSLATE_BREAK, 0.7f, 0.6f, 6);
            }
            case "aqua" -> {
                play(p, Sound.BLOCK_CONDUIT_ACTIVATE, 1f, 1.5f, 0);
                play(p, attack ? Sound.ENTITY_PLAYER_SPLASH_HIGH_SPEED : Sound.ENTITY_DOLPHIN_JUMP, 1f, 1f, 2);
            }
            case "vampire" -> {
                play(p, Sound.ENTITY_PHANTOM_BITE, 1f, 0.6f, 0);
                play(p, Sound.ENTITY_BAT_AMBIENT, 1f, 0.8f, 3);
                play(p, Sound.ENTITY_WARDEN_HEARTBEAT, 1f, 1.4f, 6);
            }
            default -> {
                play(p, Sound.BLOCK_BEACON_POWER_SELECT, 1f, 1.6f, 0);
                play(p, Sound.BLOCK_BELL_RESONATE, 0.7f, attack ? 1.8f : 1.2f, 2);
                play(p, Sound.ENTITY_PLAYER_LEVELUP, 0.5f, 1.8f, 5);
            }
        }
    }

    private interface Frame {
        void draw(int t, World w, Location feet);
    }

    private static void animate(Player p, int ticks, Frame frame) {
        new BukkitRunnable() {
            int t = 0;

            @Override
            public void run() {
                if (!p.isOnline() || p.isDead() || t >= ticks) {
                    cancel();
                    return;
                }
                frame.draw(t++, p.getWorld(), p.getLocation());
            }
        }.runTaskTimer(CustomPowers.get(), 0L, 1L);
    }

    private static void circle(Location c, Particle particle, double radius, int points, Object data) {
        for (int i = 0; i < points; i++) {
            double a = i * 2 * Math.PI / points;
            c.getWorld().spawnParticle(particle, c.clone().add(Math.cos(a) * radius, 0, Math.sin(a) * radius),
                    1, 0, 0, 0, 0, data);
        }
    }

    private static void sphere(Location c, Particle particle, double radius, int points, Object data) {
        for (int i = 0; i < points; i++) {
            double y = 1 - 2.0 * (i + 0.5) / points;
            double r = Math.sqrt(1 - y * y);
            double a = i * 2.39996;
            c.getWorld().spawnParticle(particle, c.clone().add(Math.cos(a) * r * radius, y * radius, Math.sin(a) * r * radius),
                    1, 0, 0, 0, 0, data);
        }
    }

    /** Rings that travel out along the look direction, one per tick. */
    private static void tunnel(Player p, Particle particle, double length, double radius, Object data) {
        Location eye = p.getEyeLocation();
        org.bukkit.util.Vector dir = eye.getDirection();
        org.bukkit.util.Vector side = dir.clone().crossProduct(new org.bukkit.util.Vector(0, 1, 0));
        if (side.lengthSquared() < 1.0E-4) side = new org.bukkit.util.Vector(1, 0, 0);
        org.bukkit.util.Vector a = side.normalize();
        org.bukkit.util.Vector b = a.clone().crossProduct(dir).normalize();
        var hit = p.getWorld().rayTraceBlocks(eye, dir, length, org.bukkit.FluidCollisionMode.NEVER, true);
        double reach = hit == null ? length : hit.getHitPosition().distance(eye.toVector());
        animate(p, (int) (reach / 1.5), (t, w, feet) -> {
            Location c = eye.clone().add(dir.clone().multiply(1.5 * (t + 1)));
            for (int i = 0; i < 18; i++) {
                double an = i * Math.PI / 9 + t * 0.3;
                Location o = c.clone().add(a.clone().multiply(Math.cos(an) * radius))
                        .add(b.clone().multiply(Math.sin(an) * radius));
                w.spawnParticle(particle, o, 1, 0, 0, 0, 0, data);
            }
        });
    }

    /** One unique effect and sound accent for each of the 20 abilities. */
    private static void signature(Player p, String id, int slot, Particle.DustOptions dust) {
        World world = p.getWorld();
        Location here = p.getLocation();
        Location chest = here.clone().add(0, 1, 0);
        switch (id + ":" + slot) {
            case "pyromancer:1" -> { // flaming muzzle rings
                tunnel(p, Particle.FLAME, 9, 0.9, null);
                world.spawnParticle(Particle.LAVA, chest, 25, 0.5, 0.5, 0.5, 0);
                play(p, Sound.ENTITY_GHAST_SHOOT, 0.6f, 0.8f, 0);
            }
            case "pyromancer:2" -> { // jet afterburner
                animate(p, 14, (t, w, l) -> {
                    w.spawnParticle(Particle.SOUL_FIRE_FLAME, l.clone().add(0, 0.5, 0), 12, 0.2, 0.2, 0.2, 0.05);
                    circle(l.clone().add(0, 0.2, 0), Particle.FLAME, 0.9, 14, null);
                    if (t % 4 == 0) w.playSound(l, Sound.ITEM_FIRECHARGE_USE, 0.6f, 1.4f);
                });
            }
            case "stormcaller:1" -> { // charge gathers around you
                animate(p, 8, (t, w, l) -> sphere(l.clone().add(0, 1, 0), Particle.ELECTRIC_SPARK, 2.0 - t * 0.22, 40, null));
                play(p, Sound.ITEM_TRIDENT_THUNDER, 0.8f, 1.5f, 3);
            }
            case "stormcaller:2" -> {
                sphere(chest, Particle.FIREWORK, 1.6, 60, null);
                play(p, Sound.ENTITY_FIREWORK_ROCKET_TWINKLE, 1f, 1.5f, 1);
            }
            case "frostbinder:1" -> {
                tunnel(p, Particle.SNOWFLAKE, 12, 0.8, null);
                play(p, Sound.BLOCK_GLASS_BREAK, 1f, 2f, 4);
            }
            case "frostbinder:2" -> { // snow trail and skating scrapes
                animate(p, 100, (t, w, l) -> {
                    if (t % 2 == 0) circle(l.clone().add(0, 0.1, 0), Particle.SNOWFLAKE, 0.8, 8, null);
                    if (t % 8 == 0) w.playSound(l, Sound.BLOCK_GLASS_STEP, 0.7f, 1.8f);
                });
            }
            case "verdant:1" -> {
                tunnel(p, Particle.COMPOSTER, 6, 0.7, null);
                world.spawnParticle(Particle.CHERRY_LEAVES, chest, 40, 1, 0.8, 1, 0.05);
                play(p, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1f, 1.4f, 0);
            }
            case "verdant:2" -> { // blooming circle for as long as it heals
                animate(p, 100, (t, w, l) -> {
                    if (t % 5 != 0) return;
                    circle(l.clone().add(0, 0.2, 0), Particle.HAPPY_VILLAGER, 2.5, 20, null);
                    w.spawnParticle(Particle.SPORE_BLOSSOM_AIR, l.clone().add(0, 2, 0), 20, 2, 0.5, 2, 0);
                    if (t % 20 == 0) w.playSound(l, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.8f, 1f + t / 100f);
                });
            }
            case "shadow:1" -> {
                tunnel(p, Particle.SQUID_INK, 5, 1.0, null);
                play(p, Sound.ENTITY_PHANTOM_SWOOP, 1f, 0.6f, 0);
            }
            case "shadow:2" -> {
                animate(p, 10, (t, w, l) -> sphere(l.clone().add(0, 1, 0), Particle.DUST, 1.8 - t * 0.15, 36, dust));
                world.spawnParticle(Particle.SCULK_SOUL, chest, 15, 0.4, 0.7, 0.4, 0.05);
                play(p, Sound.BLOCK_PORTAL_TRIGGER, 0.3f, 1.8f, 0);
            }
            case "gale:1" -> {
                tunnel(p, Particle.CLOUD, 7, 1.6, null);
                world.spawnParticle(Particle.GUST, here.clone().add(here.getDirection().multiply(3)).add(0, 1, 0), 3, 1, 0.5, 1, 0);
            }
            case "gale:2" -> {
                world.spawnParticle(Particle.GUST, here, 4, 0.8, 0.1, 0.8, 0);
                animate(p, 25, (t, w, l) -> {
                    w.spawnParticle(Particle.SMALL_GUST, l, 2, 0.4, 0.2, 0.4, 0);
                    if (t % 5 == 0) w.playSound(l, Sound.ENTITY_ENDER_DRAGON_FLAP, 0.5f, 1.2f + t * 0.03f);
                });
            }
            case "terra:1" -> { // shockwaves and rumbling
                animate(p, 9, (t, w, l) -> {
                    circle(here.clone().add(0, 0.2, 0), Particle.CAMPFIRE_COSY_SMOKE, 0.5 + t * 0.35, 12, null);
                    w.playSound(here, Sound.BLOCK_GRAVEL_BREAK, 1f, 0.5f);
                });
                world.spawnParticle(Particle.EXPLOSION, here, 2, 0.6, 0.1, 0.6, 0);
            }
            case "terra:2" -> { // orbiting boulders
                animate(p, 120, (t, w, l) -> {
                    for (int k = 0; k < 3; k++) {
                        double a = t * 0.18 + k * 2.094;
                        w.spawnParticle(Particle.BLOCK, l.clone().add(Math.cos(a) * 1.3, 1, Math.sin(a) * 1.3),
                                6, 0.1, 0.1, 0.1, 0, org.bukkit.Material.DEEPSLATE.createBlockData());
                    }
                });
                play(p, Sound.ITEM_ARMOR_EQUIP_NETHERITE, 1f, 0.6f, 2);
            }
            case "aqua:1" -> {
                tunnel(p, Particle.NAUTILUS, 8, 0.9, null);
                tunnel(p, Particle.BUBBLE_POP, 8, 1.3, null);
                play(p, Sound.ITEM_TRIDENT_THROW, 1f, 0.8f, 0);
            }
            case "aqua:2" -> {
                sphere(chest, Particle.DUST, 1.5, 60, dust);
                play(p, Sound.ITEM_TRIDENT_RIPTIDE_2, 0.8f, 1.2f, 6);
            }
            case "vampire:1" -> { // blood vortex closing in
                animate(p, 14, (t, w, l) -> circle(l.clone().add(0, 2.0 - t * 0.12, 0), Particle.DUST, 1.8 - t * 0.11, 22, dust));
                play(p, Sound.ENTITY_GENERIC_DRINK, 1f, 0.6f, 4);
            }
            case "vampire:2" -> {
                world.spawnParticle(Particle.WITCH, chest, 50, 0.8, 0.8, 0.8, 0.1);
                animate(p, 14, (t, w, l) -> {
                    if (t % 3 == 0) w.playSound(l, Sound.ENTITY_BAT_AMBIENT, 0.8f, 0.8f + t * 0.05f);
                });
            }
            case "lightbringer:1" -> {
                world.spawnParticle(Particle.END_ROD, chest, 100, 0.2, 0.2, 0.2, 0.6); // starburst
                play(p, Sound.ENTITY_WARDEN_SONIC_BOOM, 0.4f, 1.8f, 0);
            }
            case "lightbringer:2" -> { // halo and a rising dome of light
                world.spawnParticle(Particle.TOTEM_OF_UNDYING, chest, 60, 0.4, 0.6, 0.4, 0.4);
                animate(p, 30, (t, w, l) -> {
                    circle(l.clone().add(0, 2.4, 0), Particle.DUST, 0.6, 16, dust);
                    if (t < 10) sphere(l.clone().add(0, 1, 0), Particle.END_ROD, 0.5 + t * 0.3, 30, null);
                });
                play(p, Sound.ITEM_TOTEM_USE, 0.4f, 1.5f, 0);
            }
            default -> { }
        }
    }

    /** Layered sounds, a ground shockwave and a double helix spiralling up the caster. */
    static void cast(Player p, String id, int slot) {
        Theme th = theme(id);
        sounds(p, id, slot);
        signature(p, id, slot, new Particle.DustOptions(th.color(), 1.8f));
        Particle.DustOptions dust = new Particle.DustOptions(th.color(), 1.4f);
        new BukkitRunnable() {
            int t = 0;

            @Override
            public void run() {
                if (!p.isOnline() || p.isDead() || t >= 12) {
                    cancel();
                    return;
                }
                World w = p.getWorld();
                Location base = p.getLocation();
                for (int k = 0; k < 2; k++) {
                    double a = t * 0.6 + k * Math.PI;
                    Location c = base.clone().add(Math.cos(a) * 0.9, t * 0.18, Math.sin(a) * 0.9);
                    w.spawnParticle(th.main(), c, 2, 0.03, 0.03, 0.03, 0);
                    w.spawnParticle(Particle.DUST, c, 2, 0.05, 0.05, 0.05, 0, dust);
                }
                if (t < 6) {
                    double radius = 0.6 + t * 0.5;
                    for (int i = 0; i < 24; i++) {
                        double a = i * Math.PI / 12;
                        w.spawnParticle(Particle.DUST, base.clone().add(Math.cos(a) * radius, 0.15, Math.sin(a) * radius),
                                1, 0, 0, 0, 0, dust);
                    }
                }
                if (t % 4 == 0) w.spawnParticle(th.accent(), base.clone().add(0, 1, 0), 8, 0.5, 0.7, 0.5, 0.02);
                t++;
            }
        }.runTaskTimer(CustomPowers.get(), 0L, 1L);
    }

    /** A coloured burst and a crunchy hit sound on whatever an ability damages. */
    static void impact(Player src, LivingEntity target) {
        Power power = CustomPowers.get().powerOf(src);
        if (power == null) return;
        Theme th = theme(power.id());
        World w = target.getWorld();
        Location c = target.getLocation().add(0, target.getHeight() / 2, 0);
        w.spawnParticle(th.main(), c, 25, 0.3, 0.4, 0.3, 0.15);
        w.spawnParticle(th.accent(), c, 10, 0.3, 0.4, 0.3, 0.05);
        w.spawnParticle(Particle.DUST, c, 25, 0.5, 0.6, 0.5, 0, new Particle.DustOptions(th.color(), 1.8f));
        sphere(c, Particle.DUST, 1.1, 24, new Particle.DustOptions(th.color(), 1.2f));
        Sound accent = switch (power.id()) {
            case "pyromancer" -> Sound.ENTITY_GENERIC_BURN;
            case "stormcaller" -> Sound.ENTITY_LIGHTNING_BOLT_IMPACT;
            case "frostbinder" -> Sound.BLOCK_GLASS_BREAK;
            case "verdant" -> Sound.ENCHANT_THORNS_HIT;
            case "terra" -> Sound.BLOCK_ANVIL_LAND;
            case "aqua" -> Sound.ENTITY_PLAYER_SPLASH;
            case "lightbringer" -> Sound.BLOCK_AMETHYST_BLOCK_CHIME;
            default -> Sound.ENTITY_PLAYER_ATTACK_STRONG;
        };
        w.playSound(c, accent, 0.6f, 1.2f);
        w.playSound(c, Sound.ENTITY_PLAYER_ATTACK_CRIT, 1f, 0.8f);
        src.playSound(src.getLocation(), Sound.ENTITY_ARROW_HIT_PLAYER, 0.7f, 1.2f); // hit marker
    }
}
