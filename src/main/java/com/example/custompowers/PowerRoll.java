package com.example.custompowers;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Slot-machine style power roll. The power is picked and saved FIRST (so it is kept even if the
 * player leaves mid-animation), then the animation scrolls through powers, slows down and lands on it.
 */
final class PowerRoll {
    private static final int FRAMES = 28;

    private PowerRoll() {}

    static void start(CustomPowers plugin, Player player) {
        start(plugin, player, null);
    }

    /** Rolls a power that is never {@code exclude} (null = any power). */
    static void start(CustomPowers plugin, Player player, Power exclude) {
        List<Power> pool = new ArrayList<>(Powers.all());
        int n = pool.size();
        List<Power> choices = new ArrayList<>(pool);
        if (exclude != null) choices.removeIf(p -> p.id().equals(exclude.id()));
        Power chosen = choices.get(ThreadLocalRandom.current().nextInt(choices.size()));
        plugin.setPower(player, chosen); // saved immediately -> persists across leave/rejoin

        UUID id = player.getUniqueId();
        plugin.rolling.add(id);
        long round = plugin.getConfig().getLong("started");

        int startIdx = Math.floorMod(pool.indexOf(chosen) - (FRAMES - 1), n);

        new BukkitRunnable() {
            int tick = 0;
            int frame = 0;
            int nextAt = 0;
            Power shown = pool.get(startIdx);

            @Override
            public void run() {
                if (!player.isOnline() || plugin.getConfig().getLong("started") != round) {
                    plugin.rolling.remove(id);
                    cancel();
                    return;
                }

                if (tick >= nextAt) {
                    if (frame >= FRAMES) {
                        reveal(player, chosen);
                        plugin.rolling.remove(id);
                        cancel();
                        return;
                    }
                    int idx = Math.floorMod(startIdx + frame, n);
                    shown = pool.get(idx);
                    Power prev = pool.get(Math.floorMod(idx - 1, n));
                    Power next = pool.get(Math.floorMod(idx + 1, n));
                    int delay = 1 + (frame * frame) / 110; // starts fast, slows to a crawl
                    showFrame(player, prev, shown, next, delay, frame);
                    nextAt = tick + delay;
                    frame++;
                }

                spiral(player, shown, tick);
                tick++;
            }
        }.runTaskTimer(plugin, 30L, 1L);
    }

    private static void showFrame(Player p, Power prev, Power cur, Power next, int delay, int frame) {
        PowerStyle st = PowerStyle.of(cur.id());
        Component title = Component.text("✦ POWER ROLL ✦", NamedTextColor.GOLD, TextDecoration.BOLD);
        Component sub = Component.text(prev.displayName() + "  ◂  ", NamedTextColor.DARK_GRAY)
                .append(Component.text(st.attackIcon() + " " + cur.displayName() + " " + st.utilityIcon(),
                        st.color(), TextDecoration.BOLD))
                .append(Component.text("  ▸  " + next.displayName(), NamedTextColor.DARK_GRAY));
        p.showTitle(Title.title(title, sub, Title.Times.times(Duration.ZERO,
                Duration.ofMillis((delay + 4) * 50L), Duration.ZERO)));
        p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_BIT, 0.6f, 0.6f + 1.2f * frame / FRAMES);
    }

    private static void spiral(Player p, Power cur, int tick) {
        PowerStyle st = PowerStyle.of(cur.id());
        Color c = Color.fromRGB(st.color().red(), st.color().green(), st.color().blue());
        Particle.DustOptions dust = new Particle.DustOptions(c, 1.3f);
        Location base = p.getLocation();
        double angle = tick * 0.35;
        for (int i = 0; i < 3; i++) {
            double a = angle + i * (Math.PI * 2 / 3);
            double y = 0.2 + ((tick % 40) / 40.0) * 2.0;
            Location l = base.clone().add(Math.cos(a) * 1.1, y, Math.sin(a) * 1.1);
            ParticleSize.spawn(p.getWorld(), Particle.DUST, l, 2, 0.03, 0.03, 0.03, 0, dust);
            ParticleSize.spawn(p.getWorld(), Particle.END_ROD, l, 1, 0.02, 0.02, 0.02, 0.005);
        }
    }

    private static void reveal(Player p, Power chosen) {
        PowerStyle st = PowerStyle.of(chosen.id());
        p.showTitle(Title.title(
                Component.text(st.attackIcon() + " " + chosen.displayName().toUpperCase() + " " + st.utilityIcon(),
                        st.color(), TextDecoration.BOLD),
                Component.text("Your power has been chosen!", NamedTextColor.AQUA),
                Title.Times.times(Duration.ofMillis(100), Duration.ofSeconds(3), Duration.ofMillis(750))));
        p.sendMessage(Component.text("You rolled ", NamedTextColor.GRAY)
                .append(Component.text(chosen.displayName(), st.color(), TextDecoration.BOLD))
                .append(Component.text("! Use /dusk info.", NamedTextColor.GRAY)));
        p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
        p.playSound(p.getLocation(), Sound.ENTITY_FIREWORK_ROCKET_BLAST, 1f, 1f);
        Location at = p.getLocation().add(0, 1, 0);
        ParticleSize.spawn(p.getWorld(), Particle.TOTEM_OF_UNDYING, at, 60, 0.6, 0.8, 0.6, 0.2);
        ParticleSize.spawn(p.getWorld(), Particle.FIREWORK, at, 50, 0.4, 0.6, 0.4, 0.15);
    }
}
