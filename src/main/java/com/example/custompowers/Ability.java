package com.example.custompowers;

import org.bukkit.entity.Player;

/** One castable ability. The Cast returns true if it actually fired (so a failed cast costs no cooldown). */
public record Ability(String name, int cooldownSeconds, Cast cast) {
    @FunctionalInterface
    public interface Cast {
        boolean run(Player player);
    }
}
