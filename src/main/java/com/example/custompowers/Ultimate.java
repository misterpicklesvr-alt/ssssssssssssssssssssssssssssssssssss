package com.example.custompowers;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.persistence.PersistentDataType;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Land 30 hits to get double damage for 15 seconds. Also draws the optional on-screen charge bar. */
final class Ultimate implements Listener {
    static final int HITS = 30;
    static final int SECONDS = 15;

    private static final Map<UUID, Long> activeUntil = new HashMap<>();
    private static final Map<UUID, BossBar> bars = new HashMap<>();
    /** True while an ability is dealing its own damage, so it isn't counted or doubled twice. */
    static boolean abilityDamage;

    private static NamespacedKey hitsKey() {
        return new NamespacedKey(CustomPowers.get(), "ult_hits");
    }

    private static NamespacedKey barKey() {
        return new NamespacedKey(CustomPowers.get(), "ult_bar");
    }

    static boolean active(Player p) {
        return activeUntil.getOrDefault(p.getUniqueId(), 0L) > System.currentTimeMillis();
    }

    static double multiplier(Player p) {
        return active(p) ? 2.0 : 1.0;
    }

    private static int hits(Player p) {
        return p.getPersistentDataContainer().getOrDefault(hitsKey(), PersistentDataType.INTEGER, 0);
    }

    /** Counts one hit towards the ultimate and starts it on the 30th. */
    static void hit(Player p) {
        if (active(p) || CustomPowers.get().powerOf(p) == null) return; // no charging during the ultimate
        int count = hits(p) + 1;
        if (count < HITS) {
            p.getPersistentDataContainer().set(hitsKey(), PersistentDataType.INTEGER, count);
            return;
        }
        p.getPersistentDataContainer().remove(hitsKey());
        activeUntil.put(p.getUniqueId(), System.currentTimeMillis() + SECONDS * 1000L);
        p.showTitle(Title.title(Component.text("ULTIMATE!", NamedTextColor.GOLD, TextDecoration.BOLD),
                Component.text("Double damage for " + SECONDS + " seconds", NamedTextColor.YELLOW),
                Title.Times.times(Duration.ZERO, Duration.ofSeconds(2), Duration.ofMillis(500))));
        p.playSound(p.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 0.6f, 1.5f);
    }

    /** New power (or none): charge and any running ultimate are lost. */
    static void reset(Player p) {
        p.getPersistentDataContainer().remove(hitsKey());
        activeUntil.remove(p.getUniqueId());
    }

    static boolean barOn(Player p) {
        return p.getPersistentDataContainer().has(barKey(), PersistentDataType.BYTE);
    }

    static void toggleBar(Player p) {
        if (barOn(p)) p.getPersistentDataContainer().remove(barKey());
        else p.getPersistentDataContainer().set(barKey(), PersistentDataType.BYTE, (byte) 1);
        updateBar(p);
    }

    static void hideBar(Player p) {
        BossBar bar = bars.remove(p.getUniqueId());
        if (bar != null) p.hideBossBar(bar);
    }

    /** Called a few times a second by the HUD task. */
    static void updateBar(Player p) {
        if (!barOn(p) || CustomPowers.get().powerOf(p) == null || CustomPowers.get().rolling.contains(p.getUniqueId())) {
            hideBar(p);
            return;
        }
        BossBar bar = bars.computeIfAbsent(p.getUniqueId(), id -> {
            BossBar made = BossBar.bossBar(Component.empty(), 0f, BossBar.Color.PURPLE, BossBar.Overlay.PROGRESS);
            p.showBossBar(made);
            return made;
        });
        long left = activeUntil.getOrDefault(p.getUniqueId(), 0L) - System.currentTimeMillis();
        if (left > 0) {
            bar.name(Component.text("ULTIMATE " + ((left + 999) / 1000) + "s", NamedTextColor.GOLD, TextDecoration.BOLD));
            bar.color(BossBar.Color.YELLOW);
            bar.progress(Math.min(1f, left / (SECONDS * 1000f)));
        } else {
            bar.name(Component.text("Ultimate " + hits(p) + "/" + HITS, NamedTextColor.LIGHT_PURPLE));
            bar.color(BossBar.Color.PURPLE);
            bar.progress(Math.min(1f, hits(p) / (float) HITS));
        }
    }

    /** The player behind an ordinary melee or projectile hit, or null. */
    private static Player attacker(EntityDamageByEntityEvent e) {
        if (abilityDamage || !(e.getEntity() instanceof LivingEntity)) return null;
        DamageCause cause = e.getCause();
        Player p = null;
        if (e.getDamager() instanceof Player direct
                && (cause == DamageCause.ENTITY_ATTACK || cause == DamageCause.ENTITY_SWEEP_ATTACK)) {
            p = direct;
        } else if (e.getDamager() instanceof Projectile shot && shot.getShooter() instanceof Player shooter) {
            p = shooter;
        }
        return p != null && Fx.valid(p, e.getEntity()) ? p : null;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent e) {
        Player p = attacker(e);
        if (p != null && CustomPowers.get().powerOf(p) != null) e.setDamage(e.getDamage() * multiplier(p));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent e) {
        Player p = attacker(e);
        // Sweep splash doesn't count, only the thing you actually hit
        if (p != null && e.getCause() != DamageCause.ENTITY_SWEEP_ATTACK && e.getFinalDamage() > 0) hit(p);
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        activeUntil.remove(e.getEntity().getUniqueId());
    }
}
