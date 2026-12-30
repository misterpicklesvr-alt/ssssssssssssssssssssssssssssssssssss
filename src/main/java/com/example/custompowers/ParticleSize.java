package com.example.custompowers;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Sends ability particles to each nearby player at the size they picked in /dusk. Dust particles are
 * really resized. Minecraft can't resize the other kinds, so for those more or fewer are sent.
 */
final class ParticleSize {
    static final String[] NAMES = {"Small", "Normal", "Large", "Huge"};
    static final int NORMAL = 1;
    private static final float[] SCALE = {0.5f, 1.0f, 1.6f, 2.2f};

    private ParticleSize() {}

    static void spawn(World w, Particle particle, Location at, int count) {
        spawn(w, particle, at, count, 0, 0, 0, 1, null);
    }

    static void spawn(World w, Particle particle, Location at, int count, double x, double y, double z) {
        spawn(w, particle, at, count, x, y, z, 1, null);
    }

    static void spawn(World w, Particle particle, Location at, int count, double x, double y, double z,
                      double extra) {
        spawn(w, particle, at, count, x, y, z, extra, null);
    }

    static void spawn(World w, Particle particle, Location at, int count, double x, double y, double z,
                      double extra, Object data) {
        CustomPowers plugin = CustomPowers.get();
        for (Player viewer : w.getPlayers()) {
            if (viewer.getLocation().distanceSquared(at) > 32 * 32) continue; // normal particle view distance
            float scale = SCALE[plugin.particleSize(viewer)];
            Object shown = data;
            int amount = count;
            if (data instanceof Particle.DustOptions d) {
                shown = new Particle.DustOptions(d.getColor(), Math.min(4f, d.getSize() * scale));
            } else {
                double wanted = count * scale;
                amount = (int) wanted;
                if (ThreadLocalRandom.current().nextDouble() < wanted - amount) amount++;
                amount = Math.max(1, amount); // shapes drawn one dot at a time stay complete
            }
            viewer.spawnParticle(particle, at, amount, x, y, z, extra, shown);
        }
    }
}
