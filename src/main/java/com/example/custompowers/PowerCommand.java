package com.example.custompowers;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class PowerCommand implements CommandExecutor, TabCompleter {

    private final CustomPowers plugin;

    private final PowerGui gui;

    public PowerCommand(CustomPowers plugin) {
        this.plugin = plugin;
        this.gui = new PowerGui(plugin);
        plugin.getServer().getPluginManager().registerEvents(gui, plugin);
    }

    private static void msg(CommandSender s, String text, NamedTextColor color) {
        s.sendMessage(Component.text(text, color));
    }

    private void describe(CommandSender s, Power p) {
        boolean keys = !(s instanceof Player viewer) || plugin.showsKeys(viewer);
        msg(s, p.displayName(), NamedTextColor.GOLD);
        msg(s, (keys ? "  [Offhand key] " : "  ") + p.damage().name() + " (" + p.damage().cooldownSeconds() + "s cooldown)", NamedTextColor.RED);
        msg(s, (keys ? "  [Sneak + Offhand key] " : "  ") + p.utility().name() + " (" + p.utility().cooldownSeconds() + "s cooldown)", NamedTextColor.AQUA);
        List<Powers.Passive> passives = Powers.passives(p.id());
        if (!passives.isEmpty()) {
            StringBuilder sb = new StringBuilder("  [Passive] ");
            for (int i = 0; i < passives.size(); i++) sb.append(i > 0 ? ", " : "").append(passives.get(i).label());
            msg(s, sb.toString(), NamedTextColor.GREEN);
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (sender instanceof Player viewer && (args.length == 0 || args[0].equalsIgnoreCase("gui"))) {
            gui.open(viewer);
            return true;
        }
        if (args.length == 0) {
            msg(sender, "Usage: /dusk <gui|list|info|offhandkey|set <power> [player]|clear [player]>", NamedTextColor.YELLOW);
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "list" -> Powers.all().forEach(p -> describe(sender, p));
            case "info" -> {
                if (!(sender instanceof Player self)) {
                    msg(sender, "Only players have a power.", NamedTextColor.RED);
                    return true;
                }
                Power p = plugin.powerOf(self);
                if (p == null) msg(sender, "You have no power. Ask an admin or see /dusk list.", NamedTextColor.YELLOW);
                else describe(sender, p);
            }
            case "offhandkey" -> {
                if (!(sender instanceof Player self)) {
                    msg(sender, "Only players can use this.", NamedTextColor.RED);
                    return true;
                }
                boolean show = plugin.toggleKeys(self);
                msg(sender, "Offhand key labels " + (show ? "shown." : "hidden. Use /dusk offhandkey to show them again."),
                        NamedTextColor.GREEN);
            }
            case "set" -> {
                if (!sender.hasPermission("custompowers.admin")) {
                    msg(sender, "You don't have permission.", NamedTextColor.RED);
                    return true;
                }
                if (args.length < 2) {
                    msg(sender, "Usage: /dusk set <power> [player]", NamedTextColor.YELLOW);
                    return true;
                }
                Power power = Powers.get(args[1]);
                if (power == null) {
                    msg(sender, "Unknown power. Use /dusk list.", NamedTextColor.RED);
                    return true;
                }
                Player target = resolveTarget(sender, args, 2);
                if (target == null) return true;
                plugin.setPower(target, power);
                msg(sender, target.getName() + " is now a " + power.displayName() + ".", NamedTextColor.GREEN);
                if (!target.equals(sender)) msg(target, "You are now a " + power.displayName() + "! Use /dusk info.", NamedTextColor.GREEN);
            }
            case "clear" -> {
                if (!sender.hasPermission("custompowers.admin")) {
                    msg(sender, "You don't have permission.", NamedTextColor.RED);
                    return true;
                }
                Player target = resolveTarget(sender, args, 1);
                if (target == null) return true;
                plugin.setPower(target, null);
                msg(sender, "Cleared " + target.getName() + "'s power.", NamedTextColor.GREEN);
            }
            default -> msg(sender, "Unknown subcommand.", NamedTextColor.RED);
        }
        return true;
    }

    private Player resolveTarget(CommandSender sender, String[] args, int idx) {
        if (args.length > idx) {
            Player t = Bukkit.getPlayerExact(args[idx]);
            if (t == null) msg(sender, "Player not found.", NamedTextColor.RED);
            return t;
        }
        if (sender instanceof Player p) return p;
        msg(sender, "Specify a player.", NamedTextColor.RED);
        return null;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            out.addAll(List.of("gui", "list", "info", "offhandkey", "set", "clear"));
        } else if (args.length == 2 && args[0].equalsIgnoreCase("set")) {
            Powers.all().forEach(p -> out.add(p.id()));
        } else if ((args.length == 3 && args[0].equalsIgnoreCase("set"))
                || (args.length == 2 && args[0].equalsIgnoreCase("clear"))) {
            Bukkit.getOnlinePlayers().forEach(p -> out.add(p.getName()));
        }
        String last = args[args.length - 1].toLowerCase(Locale.ROOT);
        out.removeIf(s -> !s.toLowerCase(Locale.ROOT).startsWith(last));
        return out;
    }
}
