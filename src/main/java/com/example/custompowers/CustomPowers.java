package com.example.custompowers;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Particle;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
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

    /** players currently watching their power roll (abilities are locked meanwhile). */
    final Set<UUID> rolling = new HashSet<>();
    /** player -> time until which a temporary action bar message is held (HUD paused). */
    private final Map<UUID, Long> hudHoldUntil = new HashMap<>();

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
        // Live ability/cooldown HUD on the action bar, coloured per power.
        new BukkitRunnable() {
            @Override public void run() {
                long now = System.currentTimeMillis();
                for (Player player : getServer().getOnlinePlayers()) {
                    if (rolling.contains(player.getUniqueId())) continue;
                    Power power = powerOf(player);
                    if (power == null) continue;
                    if (hudHoldUntil.getOrDefault(player.getUniqueId(), 0L) > now) continue;
                    player.sendActionBar(hud(player, power));
                }
            }
        }.runTaskTimer(this, 1L, 4L);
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
        hudHoldUntil.remove(p.getUniqueId());
        rolling.remove(p.getUniqueId());
    }

    /** Shows a message on the action bar and pauses the HUD for ~1.5s so it can be read. */
    public void flash(Player p, Component message) {
        hudHoldUntil.put(p.getUniqueId(), System.currentTimeMillis() + 1500L);
        p.sendActionBar(message);
    }


    private static final int BAR_SEGMENTS = 10;
    private static final TextColor EMPTY_SEGMENT = TextColor.color(0x3A3A3A);

    private Component hud(Player player, Power power) {
        PowerStyle st = PowerStyle.of(power.id());
        // Keybind components are shown by the client as whatever key THIS player bound them to.
        Component offhand = Component.keybind("key.swapOffhand");
        Component attackKey = Component.text("[", NamedTextColor.GRAY).append(offhand).append(Component.text("]"));
        Component utilityKey = Component.text("[", NamedTextColor.GRAY)
                .append(Component.keybind("key.sneak")).append(Component.text(" + "))
                .append(offhand).append(Component.text("]"));
        return slotHud(player, power, 1, power.damage(), st, st.attackIcon(), attackKey)
                .append(Component.text("   "))
                .append(slotHud(player, power, 2, power.utility(), st, st.utilityIcon(), utilityKey));
    }

    private Component slotHud(Player player, Power power, int slot, Ability ability, PowerStyle st,
                              String icon, Component key) {
        String mapKey = power.id() + ":" + slot;
        long ready = cooldowns.getOrDefault(player.getUniqueId(), Map.of()).getOrDefault(mapKey, 0L);
        long remaining = Math.max(0L, ready - System.currentTimeMillis());
        double total = Math.max(1, ability.cooldownSeconds()) * 1000.0;
        double progress = Math.min(1.0, Math.max(0.0, 1.0 - remaining / total));
        int filled = (int) Math.round(progress * BAR_SEGMENTS);

        Component bar = Component.text("█".repeat(filled), st.color())
                .append(Component.text("█".repeat(BAR_SEGMENTS - filled), EMPTY_SEGMENT));
        Component status = remaining == 0
                ? Component.text("READY", st.color(), TextDecoration.BOLD)
                : Component.text(String.format("%.1fs", remaining / 1000.0), NamedTextColor.GRAY);

        return Component.text(icon + " ", st.color(), TextDecoration.BOLD)
                .append(key.colorIfAbsent(NamedTextColor.WHITE)).append(Component.text(" "))
                .append(Component.text(ability.name() + " ", NamedTextColor.WHITE))
                .append(bar).append(Component.text(" ")).append(status);
    }

    /** Handles cooldown checking and firing of an ability. slot = 1 (offhand key) or 2 (Sneak + offhand key). */
    public void cast(Player p, Power power, int slot, Ability ability) {
        // Slot 1 contains attack abilities. Require a living target under the crosshair
        // before casting; Fx.target accepts mobs and players, but excludes spectators.
        if (slot == 1 && Fx.target(p, 40) == null) {
            flash(p, Component.text("Lock onto a mob or player to use this attack",
                    NamedTextColor.RED));
            return;
        }

        String key = power.id() + ":" + slot;
        Map<String, Long> map = cooldowns.computeIfAbsent(p.getUniqueId(), k -> new HashMap<>());
        long now = System.currentTimeMillis();
        long ready = map.getOrDefault(key, 0L);
        if (ready > now) {
            String secs = String.format("%.1f", (ready - now) / 1000.0);
            flash(p, Component.text(ability.name() + " ready in " + secs + "s", NamedTextColor.RED));
            return;
        }
        boolean fired = ability.cast().run(p);
        if (fired) {
            map.put(key, now + ability.cooldownSeconds() * 1000L);
            PowerStyle st = PowerStyle.of(power.id());
            flash(p, Component.text(ability.name() + "!", st.color(), TextDecoration.BOLD));
        }
    }
}
