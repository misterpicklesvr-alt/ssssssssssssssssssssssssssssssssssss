package com.example.custompowers;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;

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

    /** Charge and timer for the ultimate. */
    final Ultimate ultimate = new Ultimate(this);

    public static CustomPowers get() {
        return instance;
    }

    @Override
    public void onEnable() {
        instance = this;
        powerKey = new NamespacedKey(this, "power");
        getServer().getPluginManager().registerEvents(new PowerListener(this), this);
        getServer().getPluginManager().registerEvents(ultimate, this);
        getServer().getScheduler().runTaskTimer(this, ultimate::tick, 1L, 4L);
        RerollToken reroll = new RerollToken(this);
        reroll.registerRecipe();
        getServer().getPluginManager().registerEvents(reroll, this);
        PowerCommand cmd = new PowerCommand(this);
        getCommand("dusk").setExecutor(cmd);
        getCommand("dusk").setTabCompleter(cmd);
        // Keeps permanent passive effects applied (re-applies after milk, death, etc.).
        new BukkitRunnable() {
            @Override public void run() {
                for (Player player : getServer().getOnlinePlayers()) {
                    applyPassives(player);
                }
            }
        }.runTaskTimer(this, 20L, 20L);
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

    /** Whether this player wants to see the key labels (saved on the player; on by default). */
    public boolean showsKeys(Player p) {
        return !p.getPersistentDataContainer().has(new NamespacedKey(this, "hide_keys"), PersistentDataType.BYTE);
    }

    /** Flips the key labels on or off and returns the new setting. */
    public boolean toggleKeys(Player p) {
        NamespacedKey key = new NamespacedKey(this, "hide_keys");
        boolean show = !showsKeys(p);
        if (show) p.getPersistentDataContainer().remove(key);
        else p.getPersistentDataContainer().set(key, PersistentDataType.BYTE, (byte) 1);
        return show;
    }

    /** Whether this player has the ultimate bar switched on (saved on the player; off by default). */
    public boolean showsUltBar(Player p) {
        return p.getPersistentDataContainer().has(new NamespacedKey(this, "ult_bar"), PersistentDataType.BYTE);
    }

    public void toggleUltBar(Player p) {
        NamespacedKey key = new NamespacedKey(this, "ult_bar");
        if (showsUltBar(p)) p.getPersistentDataContainer().remove(key);
        else p.getPersistentDataContainer().set(key, PersistentDataType.BYTE, (byte) 1);
        ultimate.refresh(p);
    }

    /** Index into ParticleSize.NAMES chosen by this player (saved on the player). */
    public int particleSize(Player p) {
        int i = p.getPersistentDataContainer().getOrDefault(new NamespacedKey(this, "particle_size"),
                PersistentDataType.INTEGER, ParticleSize.NORMAL);
        return Math.floorMod(i, ParticleSize.NAMES.length);
    }

    /** Moves to the next (step 1) or previous (step -1) particle size. */
    public void changeParticleSize(Player p, int step) {
        p.getPersistentDataContainer().set(new NamespacedKey(this, "particle_size"), PersistentDataType.INTEGER,
                Math.floorMod(particleSize(p) + step, ParticleSize.NAMES.length));
    }

    /** Players this player trusts (saved on the player). */
    public java.util.Set<java.util.UUID> trusted(Player p) {
        String saved = p.getPersistentDataContainer()
                .getOrDefault(new NamespacedKey(this, "trusted"), PersistentDataType.STRING, "");
        java.util.Set<java.util.UUID> out = new java.util.LinkedHashSet<>();
        for (String id : saved.split(",")) {
            if (!id.isEmpty()) out.add(java.util.UUID.fromString(id));
        }
        return out;
    }

    /** Adds or removes trust; returns false if nothing changed. */
    public boolean setTrusted(Player owner, java.util.UUID other, boolean trust) {
        java.util.Set<java.util.UUID> all = trusted(owner);
        boolean changed = trust ? all.add(other) : all.remove(other);
        if (changed) {
            owner.getPersistentDataContainer().set(new NamespacedKey(this, "trusted"), PersistentDataType.STRING,
                    all.stream().map(java.util.UUID::toString).collect(java.util.stream.Collectors.joining(",")));
        }
        return changed;
    }

    /** True once /dusk start has been run (saved in config.yml, so it survives restarts). */
    public boolean started() {
        return getConfig().getLong("started") != 0;
    }

    /** Switches the plugin on and rolls a power for everyone online. */
    public void start() {
        getConfig().set("started", System.currentTimeMillis());
        saveConfig();
        for (Player player : getServer().getOnlinePlayers()) {
            PowerRoll.start(this, player);
        }
    }

    /** Switches the plugin off and clears everyone's power, ready for a fresh /dusk start. */
    public void stop() {
        getConfig().set("started", 0L);
        saveConfig();
        for (Player player : getServer().getOnlinePlayers()) {
            setPower(player, null); // also removes passives and cooldowns
            clearState(player);
            player.setGravity(true);
            player.clearTitle();
            player.sendActionBar(Component.empty());
        }
        // Offline players' old powers are ignored, and their passives are removed when they join.
    }

    /** The player's power, or null if they have none from since /dusk start. */
    public Power powerOf(Player p) {
        Long rolledIn = p.getPersistentDataContainer()
                .get(new NamespacedKey(this, "started"), PersistentDataType.LONG);
        if (!started() || rolledIn == null || rolledIn != getConfig().getLong("started")) return null;
        return storedPower(p);
    }

    /** Whatever is saved on the player, including a power from before /dusk start. */
    Power storedPower(Player p) {
        String id = p.getPersistentDataContainer().get(powerKey, PersistentDataType.STRING);
        return id == null ? null : Powers.get(id);
    }

    public void setPower(Player p, Power power) {
        removePassives(p, storedPower(p)); // strip the old power's permanent effects first
        if (power == null) {
            p.getPersistentDataContainer().remove(powerKey);
        } else {
            p.getPersistentDataContainer().set(powerKey, PersistentDataType.STRING, power.id());
            p.getPersistentDataContainer().set(new NamespacedKey(this, "started"), PersistentDataType.LONG,
                    getConfig().getLong("started"));
        }
        cooldowns.remove(p.getUniqueId());
        ultimate.reset(p); // a new power starts with an empty charge
        applyPassives(p);
    }

    /** Gives the player their power's permanent effects (infinite duration, no particles). */
    public void applyPassives(Player p) {
        Power power = powerOf(p);
        if (power == null || p.isDead()) return;
        for (Powers.Passive passive : Powers.passives(power.id())) {
            PotionEffect cur = p.getPotionEffect(passive.type());
            // Don't downgrade a stronger effect (e.g. Ice Skate's Speed III); re-apply if missing/weaker.
            if (cur != null && cur.getAmplifier() >= passive.amplifier()
                    && (cur.getDuration() == PotionEffect.INFINITE_DURATION || cur.getAmplifier() > passive.amplifier())) {
                continue;
            }
            p.addPotionEffect(new PotionEffect(passive.type(), PotionEffect.INFINITE_DURATION,
                    passive.amplifier(), true, false, true));
        }
    }

    /** Removes only the infinite-duration copies of a power's passive effects. */
    public void removePassives(Player p, Power power) {
        if (power == null) return;
        for (Powers.Passive passive : Powers.passives(power.id())) {
            PotionEffect cur = p.getPotionEffect(passive.type());
            if (cur != null && cur.getDuration() == PotionEffect.INFINITE_DURATION) {
                p.removePotionEffect(passive.type());
            }
        }
    }

    public void clearState(Player p) {
        cooldowns.remove(p.getUniqueId());
        noFallUntil.remove(p.getUniqueId());
        projectileImmuneUntil.remove(p.getUniqueId());
        hudHoldUntil.remove(p.getUniqueId());
        rolling.remove(p.getUniqueId());
        ultimate.end(p);
    }

    /** Shows a message on the action bar and pauses the HUD for ~1.5s so it can be read. */
    public void flash(Player p, Component message) {
        hudHoldUntil.put(p.getUniqueId(), System.currentTimeMillis() + 1500L);
        p.sendActionBar(message);
    }


    private static final int BAR_SEGMENTS = 5;
    private static final TextColor EMPTY_SEGMENT = TextColor.color(0x3A3A3A);

    private Component hud(Player player, Power power) {
        PowerStyle st = PowerStyle.of(power.id());
        // Keybind components are shown by the client as whatever key THIS player bound them to.
        Component offhand = Component.keybind("key.swapOffhand");
        Component attackKey = offhand;
        Component utilityKey = Component.keybind("key.sneak").append(Component.text("+")).append(offhand);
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

        Component bar = Component.text("|".repeat(filled), st.color())
                .append(Component.text("|".repeat(BAR_SEGMENTS - filled), EMPTY_SEGMENT));
        Component status = remaining == 0
                ? Component.text("READY", st.color(), TextDecoration.BOLD)
                : Component.text(((remaining + 999) / 1000) + "s", NamedTextColor.GRAY);

        return Component.text(icon + " ", st.color(), TextDecoration.BOLD)
                .append(showsKeys(player)
                        ? key.colorIfAbsent(NamedTextColor.WHITE).append(Component.text(" "))
                        : Component.empty())
                .append(Component.text(ability.name() + " ", NamedTextColor.WHITE))
                .append(bar).append(Component.text(" ")).append(status);
    }

    public boolean onCooldown(Player p, Power power, int slot) {
        return cooldowns.getOrDefault(p.getUniqueId(), Map.of())
                .getOrDefault(power.id() + ":" + slot, 0L) > System.currentTimeMillis();
    }

    /** Handles cooldown checking and firing of an ability. slot = 1 (offhand key) or 2 (Sneak + offhand key). */
    public boolean cast(Player p, Power power, int slot, Ability ability) {
        String key = power.id() + ":" + slot;
        Map<String, Long> map = cooldowns.computeIfAbsent(p.getUniqueId(), k -> new HashMap<>());
        long now = System.currentTimeMillis();
        long ready = map.getOrDefault(key, 0L);
        if (ready > now) {
            long secs = (ready - now + 999) / 1000;
            flash(p, Component.text(ability.name() + " ready in " + secs + "s", NamedTextColor.RED));
            return false;
        }
        if (slot == 1 && !Reach.canHit(p, power.id())) { // attacks need something in range; no cooldown used
            flash(p, Component.text("No target you can hit", NamedTextColor.RED));
            return false;
        }
        org.bukkit.entity.LivingEntity aim = slot == 1 // remembered before the hit can kill it
                ? Reach.targets(p, power.id()).stream().findFirst().orElse(null) : null;
        boolean fired = ability.cast().run(p);
        if (fired) {
            Flair.cast(p, power.id(), slot);
            if (slot == 1) Shapes.attack(p, power.id(), aim);
            else Shapes.utility(p, power.id());
            map.put(key, now + ability.cooldownSeconds() * 1000L);
            PowerStyle st = PowerStyle.of(power.id());
            flash(p, Component.text(ability.name() + "!", st.color(), TextDecoration.BOLD));
        }
        return fired;
    }
}
