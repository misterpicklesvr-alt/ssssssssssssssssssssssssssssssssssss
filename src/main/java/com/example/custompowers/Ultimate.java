package com.example.custompowers;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Hit players enough times and your damage doubles for a short while. */
final class Ultimate implements Listener {
    static final int HITS_NEEDED = 30;
    static final int SECONDS = 15;

    private final CustomPowers plugin;
    private final Map<UUID, Integer> hits = new HashMap<>();
    /** player -> time the running ultimate ends, in ms. */
    private final Map<UUID, Long> activeUntil = new HashMap<>();
    private final Map<UUID, BossBar> bars = new HashMap<>();
    /** "attacker:target" -> last counted ability hit, so a 3-shard volley counts once. */
    private final Map<String, Long> lastAbilityHit = new HashMap<>();

    Ultimate(CustomPowers plugin) {
        this.plugin = plugin;
    }

    private boolean active(Player p) {
        return activeUntil.getOrDefault(p.getUniqueId(), 0L) > System.currentTimeMillis();
    }

    double multiplier(Player p) {
        return active(p) ? 2.0 : 1.0;
    }

    void abilityHit(Player src, LivingEntity target) {
        if (!(target instanceof Player)) return;
        long now = System.currentTimeMillis();
        String key = src.getUniqueId() + ":" + target.getUniqueId();
        if (now - lastAbilityHit.getOrDefault(key, 0L) < 500L) return;
        lastAbilityHit.put(key, now);
        count(src);
    }

    private void count(Player p) {
        if (plugin.powerOf(p) == null || active(p)) return;
        int total = hits.merge(p.getUniqueId(), 1, Integer::sum);
        if (total >= HITS_NEEDED) activate(p);
        refresh(p);
    }

    private void activate(Player p) {
        hits.remove(p.getUniqueId());
        activeUntil.put(p.getUniqueId(), System.currentTimeMillis() + SECONDS * 1000L);
        PowerStyle st = PowerStyle.of(plugin.powerOf(p).id());
        p.showTitle(Title.title(
                Component.text("ULTIMATE!", st.color(), TextDecoration.BOLD),
                Component.text("Double damage for " + SECONDS + " seconds", NamedTextColor.WHITE),
                Title.Times.times(Duration.ofMillis(100), Duration.ofMillis(1500), Duration.ofMillis(400))));
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 0.6f, 1.6f);
    }

    /** The damage an ordinary attack comes from, or null. Ability damage is handled in Fx.damage. */
    private static Player attacker(EntityDamageByEntityEvent e) {
        EntityDamageEvent.DamageCause cause = e.getCause();
        if (cause == EntityDamageEvent.DamageCause.ENTITY_ATTACK
                || cause == EntityDamageEvent.DamageCause.ENTITY_SWEEP_ATTACK) {
            return e.getDamager() instanceof Player p ? p : null;
        }
        if (cause == EntityDamageEvent.DamageCause.PROJECTILE && e.getDamager() instanceof Projectile pr) {
            return pr.getShooter() instanceof Player p ? p : null;
        }
        return null;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBoost(EntityDamageByEntityEvent e) {
        Player p = attacker(e);
        if (p != null && !p.equals(e.getEntity())) e.setDamage(e.getDamage() * multiplier(p));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent e) {
        Player p = attacker(e);
        if (p == null || !(e.getEntity() instanceof Player victim) || victim.equals(p)) return;
        // Sweep splash doesn't count: one swing is one hit
        if (e.getCause() != EntityDamageEvent.DamageCause.ENTITY_SWEEP_ATTACK) count(p);
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        activeUntil.remove(e.getEntity().getUniqueId());
        refresh(e.getEntity());
    }

    /** Runs a few times a second: drains the bar and finishes ultimates that have run out. */
    void tick() {
        long now = System.currentTimeMillis();
        for (Player p : plugin.getServer().getOnlinePlayers()) {
            Long until = activeUntil.get(p.getUniqueId());
            if (until != null) {
                if (until <= now) {
                    activeUntil.remove(p.getUniqueId());
                    plugin.flash(p, Component.text("Ultimate over", NamedTextColor.GRAY));
                } else {
                    p.getWorld().spawnParticle(Particle.END_ROD, p.getLocation().add(0, 1, 0), 3, 0.4, 0.6, 0.4, 0.01);
                }
            }
            refresh(p);
        }
    }

    /** Shows, updates or hides this player's bar. */
    void refresh(Player p) {
        Power power = plugin.powerOf(p);
        if (power == null || !plugin.showsUltBar(p)) {
            hide(p);
            return;
        }
        float progress;
        String text;
        if (active(p)) {
            long left = activeUntil.get(p.getUniqueId()) - System.currentTimeMillis();
            progress = left / (SECONDS * 1000f);
            text = "ULTIMATE ACTIVE " + ((left + 999) / 1000) + "s";
        } else {
            int n = hits.getOrDefault(p.getUniqueId(), 0);
            progress = n / (float) HITS_NEEDED;
            text = "Ultimate " + n + "/" + HITS_NEEDED;
        }
        progress = Math.max(0f, Math.min(1f, progress));
        Component name = Component.text(text, PowerStyle.of(power.id()).color(), TextDecoration.BOLD);
        BossBar bar = bars.computeIfAbsent(p.getUniqueId(),
                k -> BossBar.bossBar(name, 0f, BossBar.Color.PURPLE, BossBar.Overlay.PROGRESS));
        bar.name(name);
        bar.progress(progress);
        p.showBossBar(bar); // does nothing if already shown
    }

    private void hide(Player p) {
        BossBar bar = bars.remove(p.getUniqueId());
        if (bar != null) p.hideBossBar(bar);
    }

    /** Leaving or stopping: end any running ultimate and remove the bar, but keep the charge. */
    void end(Player p) {
        activeUntil.remove(p.getUniqueId());
        hide(p);
    }

    void reset(Player p) {
        hits.remove(p.getUniqueId());
        end(p);
    }
}
