package com.example.custompowers;

import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;

public final class PowerListener implements Listener {

    private final CustomPowers plugin;

    public PowerListener(CustomPowers plugin) {
        this.plugin = plugin;
    }

    /** The offhand keybind (F by default) fires a swap-hand event. */
    @EventHandler(ignoreCancelled = true)
    public void onSwap(PlayerSwapHandItemsEvent e) {
        Player p = e.getPlayer();
        Power power = plugin.powerOf(p);
        if (power == null) return;
        if (p.getGameMode() == GameMode.SPECTATOR) return;

        e.setCancelled(true); // don't actually swap items
        if (p.isSneaking()) {
            plugin.cast(p, power, 2, power.utility());
        } else {
            plugin.cast(p, power, 1, power.damage());
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onFall(EntityDamageEvent e) {
        if (e.getCause() != EntityDamageEvent.DamageCause.FALL) return;
        if (e.getEntity() instanceof Player p
                && plugin.noFallUntil.getOrDefault(p.getUniqueId(), 0L) > System.currentTimeMillis()) {
            e.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onProjectile(EntityDamageByEntityEvent e) {
        if (e.getDamager() instanceof Projectile && e.getEntity() instanceof Player p
                && plugin.projectileImmuneUntil.getOrDefault(p.getUniqueId(), 0L) > System.currentTimeMillis()) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player player = e.getPlayer();
        player.setGravity(true); // safety net if someone logged out mid Bat Form
        if (!player.hasPlayedBefore()) {
            // First-join power reveal: a rising, rotating particle spiral around the player.
            new BukkitRunnable() {
                int tick = 0;
                @Override public void run() {
                    if (!player.isOnline() || tick >= 80) {
                        cancel();
                        return;
                    }
                    Location base = player.getLocation().clone();
                    double angle = tick * 0.32;
                    for (int i = 0; i < 3; i++) {
                        double a = angle + i * (Math.PI * 2 / 3);
                        double y = 0.25 + ((tick % 30) / 30.0) * 2.0;
                        Location particle = base.clone().add(Math.cos(a) * 1.1, y, Math.sin(a) * 1.1);
                        player.getWorld().spawnParticle(Particle.END_ROD, particle, 2, 0.03, 0.03, 0.03, 0.01);
                        player.getWorld().spawnParticle(Particle.PORTAL, particle, 3, 0.08, 0.08, 0.08, 0.02);
                    }
                    if (tick == 2) {
                        player.showTitle(net.kyori.adventure.title.Title.title(
                                net.kyori.adventure.text.Component.text("POWER AWAKENING", net.kyori.adventure.text.format.NamedTextColor.GOLD),
                                net.kyori.adventure.text.Component.text("Your abilities are ready to discover", net.kyori.adventure.text.format.NamedTextColor.AQUA)));
                        player.playSound(player.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 0.8f, 1.2f);
                    }
                    tick++;
                }
            }.runTaskTimer(plugin, 20L, 1L);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        plugin.clearState(e.getPlayer());
    }
}
