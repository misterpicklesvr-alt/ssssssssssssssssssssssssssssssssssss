package com.example.custompowers;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

/** The /dusk menu. Nothing in it can be taken out. */
final class PowerGui implements Listener {

    private static final int[] POWER_SLOTS = {11, 12, 13, 14, 15, 20, 21, 22, 23, 24};
    private static final int KEYS = 38, RECIPE = 40, CLOSE = 42, CLEAR = 44, BACK = 36, SIZE = 36, ULT = 31;

    private final CustomPowers plugin;

    PowerGui(CustomPowers plugin) {
        this.plugin = plugin;
    }

    private static final class Menu implements InventoryHolder {
        private Inventory inventory;
        private boolean recipePage;

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    void open(Player p) {
        Menu menu = new Menu();
        menu.inventory = Bukkit.createInventory(menu, 45,
                Component.text("✦ Dusk Powers ✦", TextColor.color(0x6A1B9A), TextDecoration.BOLD));
        render(p, menu);
        p.openInventory(menu.inventory);
        p.playSound(p.getLocation(), Sound.BLOCK_ENDER_CHEST_OPEN, 0.7f, 1.4f);
    }

    private static Component line(String text, NamedTextColor color) {
        return Component.text(text, color).decoration(TextDecoration.ITALIC, false);
    }

    private static ItemStack item(Material type, Component name, List<Component> lore, boolean glow) {
        ItemStack stack = new ItemStack(type);
        ItemMeta meta = stack.getItemMeta();
        meta.displayName(name.decoration(TextDecoration.ITALIC, false));
        meta.lore(lore);
        if (glow) meta.setEnchantmentGlintOverride(true);
        stack.setItemMeta(meta);
        return stack;
    }

    private static Material icon(String id) {
        return switch (id) {
            case "pyromancer" -> Material.BLAZE_POWDER;
            case "stormcaller" -> Material.LIGHTNING_ROD;
            case "frostbinder" -> Material.BLUE_ICE;
            case "verdant" -> Material.OAK_SAPLING;
            case "shadow" -> Material.ENDER_EYE;
            case "gale" -> Material.FEATHER;
            case "terra" -> Material.DEEPSLATE;
            case "aqua" -> Material.HEART_OF_THE_SEA;
            case "vampire" -> Material.REDSTONE;
            default -> Material.GLOWSTONE;
        };
    }

    private List<Component> details(Player p, Power power) {
        boolean keys = plugin.showsKeys(p);
        List<Component> lore = new ArrayList<>();
        lore.add(line((keys ? "[Offhand] " : "Attack: ") + power.damage().name()
                + " (" + power.damage().cooldownSeconds() + "s)", NamedTextColor.RED));
        lore.add(line((keys ? "[Sneak + Offhand] " : "Utility: ") + power.utility().name()
                + " (" + power.utility().cooldownSeconds() + "s)", NamedTextColor.AQUA));
        for (Powers.Passive passive : Powers.passives(power.id())) {
            lore.add(line("Passive: " + passive.label(), NamedTextColor.GREEN));
        }
        return lore;
    }

    private void render(Player p, Menu menu) {
        Inventory inv = menu.inventory;
        inv.clear();
        ItemStack dark = item(Material.BLACK_STAINED_GLASS_PANE, Component.text(" "), List.of(), false);
        ItemStack purple = item(Material.PURPLE_STAINED_GLASS_PANE, Component.text(" "), List.of(), false);
        for (int i = 0; i < 45; i++) {
            boolean edge = i < 9 || i >= 36 || i % 9 == 0 || i % 9 == 8;
            inv.setItem(i, edge ? purple : dark);
        }
        if (menu.recipePage) {
            renderRecipe(inv);
            return;
        }

        Power mine = plugin.powerOf(p);
        inv.setItem(4, mine == null
                ? item(Material.BARRIER, line("You have no power", NamedTextColor.YELLOW), List.of(), false)
                : item(icon(mine.id()), line("Your power: " + mine.displayName(), NamedTextColor.GOLD),
                        details(p, mine), true));

        boolean admin = p.hasPermission("custompowers.admin");
        int i = 0;
        for (Power power : Powers.all()) {
            if (i >= POWER_SLOTS.length) break;
            boolean current = mine != null && mine.id().equals(power.id());
            List<Component> lore = details(p, power);
            if (admin) lore.add(line("Click to switch to this power", NamedTextColor.YELLOW));
            inv.setItem(POWER_SLOTS[i++], item(icon(power.id()),
                    line(power.displayName(), current ? NamedTextColor.GOLD : NamedTextColor.LIGHT_PURPLE),
                    lore, current));
        }

        boolean keys = plugin.showsKeys(p);
        inv.setItem(KEYS, item(keys ? Material.LIME_DYE : Material.GRAY_DYE,
                line("Key labels: " + (keys ? "ON" : "OFF"), keys ? NamedTextColor.GREEN : NamedTextColor.GRAY),
                List.of(line("Click to toggle", NamedTextColor.YELLOW)), false));
        inv.setItem(SIZE, item(Material.GLOWSTONE_DUST,
                line("Particle size: " + ParticleSize.NAMES[plugin.particleSize(p)], NamedTextColor.AQUA),
                List.of(line("Left-click: bigger", NamedTextColor.YELLOW),
                        line("Right-click: smaller", NamedTextColor.YELLOW),
                        line("Only changes what you see", NamedTextColor.GRAY)), false));
        boolean bar = plugin.showsUltBar(p);
        inv.setItem(ULT, item(bar ? Material.NETHER_STAR : Material.GRAY_DYE,
                line("Ultimate bar: " + (bar ? "ON" : "OFF"), bar ? NamedTextColor.GREEN : NamedTextColor.GRAY),
                List.of(line("Click to toggle", NamedTextColor.YELLOW),
                        line(Ultimate.HITS_NEEDED + " hits on players: double damage for "
                                + Ultimate.SECONDS + "s", NamedTextColor.GRAY)), bar));
        inv.setItem(RECIPE, item(Material.ECHO_SHARD, line("Reroll Token recipe", NamedTextColor.LIGHT_PURPLE),
                List.of(line("Click to view", NamedTextColor.YELLOW)), true));
        inv.setItem(CLOSE, item(Material.BARRIER, line("Close", NamedTextColor.RED), List.of(), false));
        if (admin) {
            inv.setItem(CLEAR, item(Material.LAVA_BUCKET, line("Clear my power", NamedTextColor.RED),
                    List.of(line("Admin only", NamedTextColor.GRAY)), false));
        }
    }

    /** Must match the recipe in RerollToken. */
    private void renderRecipe(Inventory inv) {
        ItemStack scrap = new ItemStack(Material.NETHERITE_SCRAP);
        ItemStack diamond = new ItemStack(Material.DIAMOND);
        ItemStack[] grid = {scrap, diamond, scrap, diamond, new ItemStack(Material.NETHERITE_INGOT), diamond,
                scrap, diamond, scrap};
        for (int i = 0; i < 9; i++) inv.setItem(11 + (i / 3) * 9 + (i % 3), grid[i]);
        inv.setItem(24, item(Material.ECHO_SHARD, line("Reroll Token", NamedTextColor.LIGHT_PURPLE),
                List.of(line("Craft it, then right-click to reroll", NamedTextColor.GRAY)), true));
        inv.setItem(BACK, item(Material.ARROW, line("Back", NamedTextColor.YELLOW), List.of(), false));
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof Menu menu)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p) || e.getClickedInventory() != menu.inventory) return;
        int slot = e.getSlot();

        if (menu.recipePage) {
            if (slot != BACK) return;
            menu.recipePage = false;
        } else if (slot == KEYS) {
            plugin.toggleKeys(p);
        } else if (slot == ULT) {
            plugin.toggleUltBar(p);
        } else if (slot == SIZE) {
            plugin.changeParticleSize(p, e.isRightClick() ? -1 : 1);
        } else if (slot == RECIPE) {
            menu.recipePage = true;
        } else if (slot == CLOSE) {
            plugin.getServer().getScheduler().runTask(plugin, () -> p.closeInventory());
            return;
        } else {
            if (!p.hasPermission("custompowers.admin") || !plugin.started() || plugin.rolling.contains(p.getUniqueId())) return;
            if (slot == CLEAR) {
                plugin.setPower(p, null);
            } else {
                Power chosen = null;
                int i = 0;
                for (Power power : Powers.all()) {
                    if (i < POWER_SLOTS.length && POWER_SLOTS[i++] == slot) chosen = power;
                }
                if (chosen == null) return;
                plugin.setPower(p, chosen);
            }
        }
        p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 0.6f, 1.3f);
        render(p, menu);
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof Menu) e.setCancelled(true);
    }
}
