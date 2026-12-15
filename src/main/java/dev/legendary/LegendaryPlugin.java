package dev.legendary;

import org.bukkit.NamespacedKey;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

public class LegendaryPlugin extends JavaPlugin implements Listener {

    private final List<NamespacedKey> recipeKeys = new ArrayList<>();

    @Override
    public void onEnable() {
        registerRecipes();
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getPluginManager().registerEvents(new WeaponListener(this), this);
        getLogger().info("Legendary Weapons enabled - " + Weapon.values().length + " weapons loaded.");
    }

    @Override
    public void onDisable() {
        for (NamespacedKey key : recipeKeys) {
            getServer().removeRecipe(key);
        }
    }

    private void registerRecipes() {
        for (Weapon weapon : Weapon.values()) {
            NamespacedKey key = new NamespacedKey(this, weapon.id());
            ShapedRecipe recipe = new ShapedRecipe(key, weapon.create());
            recipe.shape(weapon.shape());
            for (Map.Entry<Character, org.bukkit.Material> e : weapon.ingredients().entrySet()) {
                recipe.setIngredient(e.getKey(), e.getValue());
            }
            getServer().addRecipe(recipe);
            recipeKeys.add(key);
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        event.getPlayer().discoverRecipes(recipeKeys);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (args.length == 0 || args[0].equalsIgnoreCase("list")) {
            sender.sendMessage("Legendary weapons: " + String.join(", ",
                    Arrays.stream(Weapon.values()).map(Weapon::id).toList()));
            sender.sendMessage("Use /legendary give <weapon> [player]");
            return true;
        }
        if (args[0].equalsIgnoreCase("give")) {
            if (!sender.hasPermission("legendary.give")) {
                sender.sendMessage("You don't have permission.");
                return true;
            }
            if (args.length < 2) {
                sender.sendMessage("Usage: /legendary give <weapon> [player]");
                return true;
            }
            Weapon weapon = Weapon.fromId(args[1]);
            if (weapon == null) {
                sender.sendMessage("Unknown weapon: " + args[1]);
                return true;
            }
            Player target;
            if (args.length >= 3) {
                target = getServer().getPlayerExact(args[2]);
            } else if (sender instanceof Player p) {
                target = p;
            } else {
                sender.sendMessage("Specify a player.");
                return true;
            }
            if (target == null) {
                sender.sendMessage("Player not found.");
                return true;
            }
            ItemStack item = weapon.create();
            target.getInventory().addItem(item).values()
                    .forEach(left -> target.getWorld().dropItemNaturally(target.getLocation(), left));
            sender.sendMessage("Gave " + weapon.id() + " to " + target.getName());
            return true;
        }
        return false;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
        if (args.length == 1) return List.of("give", "list");
        if (args.length == 2 && args[0].equalsIgnoreCase("give")) {
            return Arrays.stream(Weapon.values()).map(Weapon::id).toList();
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("give")) {
            return getServer().getOnlinePlayers().stream().map(Player::getName).toList();
        }
        return List.of();
    }
}
