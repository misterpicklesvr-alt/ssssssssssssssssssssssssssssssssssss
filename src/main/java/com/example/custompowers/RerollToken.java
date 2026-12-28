package com.example.custompowers;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Crafter;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.CrafterCraftEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;

/** Craftable item that rerolls the holder's power on right-click. */
final class RerollToken implements Listener {

    private final CustomPowers plugin;
    private final NamespacedKey key;

    RerollToken(CustomPowers plugin) {
        this.plugin = plugin;
        this.key = new NamespacedKey(plugin, "reroll_token");
    }

    private ItemStack create() {
        ItemStack item = new ItemStack(Material.ECHO_SHARD);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text("Reroll Token", NamedTextColor.LIGHT_PURPLE, TextDecoration.BOLD)
                .decoration(TextDecoration.ITALIC, false));
        meta.lore(List.of(Component.text("Right-click to reroll your power", NamedTextColor.GRAY)
                .decoration(TextDecoration.ITALIC, false)));
        meta.setEnchantmentGlintOverride(true);
        meta.getPersistentDataContainer().set(key, PersistentDataType.BYTE, (byte) 1);
        item.setItemMeta(meta);
        return item;
    }

    private boolean isToken(ItemStack item) {
        return item != null && item.hasItemMeta()
                && item.getItemMeta().getPersistentDataContainer().has(key, PersistentDataType.BYTE);
    }

    void registerRecipe() {
        ShapedRecipe recipe = new ShapedRecipe(key, create());
        recipe.shape("SDS", "DND", "SDS");
        recipe.setIngredient('D', Material.DIAMOND);
        recipe.setIngredient('S', Material.NETHERITE_SCRAP);
        recipe.setIngredient('N', Material.NETHERITE_INGOT);
        Bukkit.removeRecipe(key); // avoids a duplicate-key error if the plugin is reloaded
        Bukkit.addRecipe(recipe);
    }

    /** Shows the recipe in every player's recipe book. */
    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        e.getPlayer().discoverRecipe(key);
    }

    @EventHandler
    public void onUse(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        ItemStack item = e.getItem();
        if (!isToken(item)) return;
        Player p = e.getPlayer();
        if (p.getGameMode() == GameMode.SPECTATOR) return;
        // Let chests, doors etc. open normally unless the player is sneaking.
        if (e.getClickedBlock() != null && !p.isSneaking()
                && e.getClickedBlock().getType().isInteractable()) return;

        e.setCancelled(true);
        if (!plugin.started()) return; // keeps the token until /dusk start
        if (plugin.rolling.contains(p.getUniqueId())) return; // don't waste a second token mid-roll
        item.subtract();
        PowerRoll.start(plugin, p, plugin.powerOf(p));
    }

    /** Stops the token being used up as a plain echo shard (e.g. in a recovery compass). */
    @EventHandler
    public void onPrepareCraft(PrepareItemCraftEvent e) {
        for (ItemStack item : e.getInventory().getMatrix()) {
            if (isToken(item)) {
                e.getInventory().setResult(null);
                return;
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onCrafterCraft(CrafterCraftEvent e) {
        if (!(e.getBlock().getState() instanceof Crafter crafter)) return;
        for (ItemStack item : crafter.getInventory().getContents()) {
            if (isToken(item)) {
                e.setCancelled(true);
                return;
            }
        }
    }
}
