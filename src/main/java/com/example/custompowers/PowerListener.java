package com.example.custompowers;

import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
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
        if (plugin.rolling.contains(p.getUniqueId())) { e.setCancelled(true); return; }

        if (p.isSneaking()) {
            if (plugin.onCooldown(p, power, 2)) return; // on cooldown: normal offhand swap
            e.setCancelled(true); // Sneak + F casts the utility ability
            plugin.cast(p, power, 2, power.utility());
        } else if (Fx.target(p, 40) != null) {
            e.setCancelled(true); // locked onto a mob/player: F casts the attack
            plugin.cast(p, power, 1, power.damage());
        }
        // otherwise: normal offhand swap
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

        // Anyone without a saved power gets a random one (with the roll animation).
        // The power is saved on the player, so rejoining never re-rolls.
        if (plugin.powerOf(player) == null) {
            PowerRoll.start(plugin, player);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        plugin.clearState(e.getPlayer());
    }
}
