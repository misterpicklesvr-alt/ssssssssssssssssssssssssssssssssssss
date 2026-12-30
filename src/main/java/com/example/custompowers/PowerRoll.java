package com.example.custompowers;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Power roll. The power is picked and saved FIRST (so it is kept even if the player leaves
 * mid-animation), then power names flick past on screen for about 2 seconds and it lands on it.
 */
final class PowerRoll {
    private static final int FRAMES = 12;
    private static final int TICKS_PER_FRAME = 3;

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
            int frame = 0;

            @Override
            public void run() {
                if (!player.isOnline() || plugin.getConfig().getLong("started") != round) {
                    plugin.rolling.remove(id);
                    cancel();
                    return;
                }
                if (frame >= FRAMES) {
                    reveal(player, chosen);
                    plugin.rolling.remove(id);
                    cancel();
                    return;
                }
                showFrame(player, pool.get(Math.floorMod(startIdx + frame, n)));
                frame++;
            }
        }.runTaskTimer(plugin, 30L, TICKS_PER_FRAME);
    }

    private static void showFrame(Player p, Power cur) {
        p.showTitle(Title.title(
                Component.text(cur.displayName(), PowerStyle.of(cur.id()).color(), TextDecoration.BOLD),
                Component.empty(),
                Title.Times.times(Duration.ZERO, Duration.ofMillis((TICKS_PER_FRAME + 4) * 50L), Duration.ZERO)));
        p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 0.5f, 1.4f);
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
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.2f);
    }
}
