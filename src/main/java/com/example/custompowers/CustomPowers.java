package com.example.custompowers;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Particle;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class CustomPowers extends JavaPlugin {

    private static CustomPowers instance;
    private NamespacedKey powerKey;

    /** player -> ("powerId:slot" -> time the ability is ready again, in ms). */
    private final Map<UUID, Map<String, Long>> cooldowns = new HashMap<>();
    /** player -> time until fall damage is ignored. */
    final Map<UUID, Long> noFallUntil = new HashMap<>();
    /** player -> time until projectiles are ignored (Bat Form). */
    final Map<UUID, Long> projectileImmuneUntil = new HashMap<>();

    public static CustomPowers get() {
        return instance;
    }

    @Override
    public void onEnable() {
        instance = this;
        powerKey = new NamespacedKey(this, "power");
        getServer().getPluginManager().registerEvents(new PowerListener(this), this);
        PowerCommand cmd = new PowerCommand(this);
        getCommand("power").setExecutor(cmd);
        getCommand("power").setTabCompleter(cmd);
        // Keep a compact live ability/cooldown display in the action bar.
        new BukkitRunnable() {
            @Override public void run() {
                for (Player player : getServer().getOnlinePlayers()) {
                    Power power = powerOf(player);
                    if (power == null) continue;
                    String first = cooldownLabel(player, power, 1, power.damage());
                    String second = cooldownLabel(player, power, 2, power.utility());
                    player.sendActionBar(Component.text(
                            "[F] " + power.damage().name() + " " + first
                                    + "   [Shift+F] " + power.utility().name() + " " + second));
                }
            }
        }.runTaskTimer(this, 1L, 10L);
        getLogger().info("Loaded " + Powers.all().size() + " powers.");
    }

    public Power powerOf(Player p) {
        String id = p.getPersistentDataContainer().get(powerKey, PersistentDataType.STRING);
        return id == null ? null : Powers.get(id);
    }

    public void setPower(Player p, Power power) {
        if (power == null) {
            p.getPersistentDataContainer().remove(powerKey);
        } else {
            p.getPersistentDataContainer().set(powerKey, PersistentDataType.STRING, power.id());
        }
        cooldowns.remove(p.getUniqueId());
    }

    public void clearState(Player p) {
        cooldowns.remove(p.getUniqueId());
        noFallUntil.remove(p.getUniqueId());
        projectileImmuneUntil.remove(p.getUniqueId());
    }


    private String cooldownLabel(Player player, Power power, int slot, Ability ability) {
        String key = power.id() + ":" + slot;
        long ready = cooldowns.getOrDefault(player.getUniqueId(), Map.of()).getOrDefault(key, 0L);
        long remaining = ready - System.currentTimeMillis();
        return remaining <= 0 ? "READY" : String.format("%.1fs", remaining / 1000.0);
    }

    /** Handles cooldown checking and firing of an ability. slot = 1 (F) or 2 (Sneak+F). */
    public void cast(Player p, Power power, int slot, Ability ability) {
        // Slot 1 contains attack abilities. Require a living target under the crosshair
        // before casting; Fx.target accepts mobs and players, but excludes spectators.
        if (slot == 1 && Fx.target(p, 40) == null) {
            p.sendActionBar(Component.text("Lock onto a mob or player to use this attack",
                    NamedTextColor.RED));
            return;
        }

        String key = power.id() + ":" + slot;
        Map<String, Long> map = cooldowns.computeIfAbsent(p.getUniqueId(), k -> new HashMap<>());
        long now = System.currentTimeMillis();
        long ready = map.getOrDefault(key, 0L);
        if (ready > now) {
            String secs = String.format("%.1f", (ready - now) / 1000.0);
            p.sendActionBar(Component.text(ability.name() + " ready in " + secs + "s", NamedTextColor.RED));
            return;
        }
        boolean fired = ability.cast().run(p);
        if (fired) {
            map.put(key, now + ability.cooldownSeconds() * 1000L);
            p.sendActionBar(Component.text(ability.name() + "!", NamedTextColor.GREEN));
        }
    }
}
