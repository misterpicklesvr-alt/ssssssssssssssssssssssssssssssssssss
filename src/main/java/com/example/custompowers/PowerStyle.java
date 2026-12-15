package com.example.custompowers;

import net.kyori.adventure.text.format.TextColor;

import java.util.Map;

/** Look of a power on the HUD and in the roll animation: a colour and one icon per ability. */
record PowerStyle(TextColor color, String attackIcon, String utilityIcon) {

    private static final PowerStyle DEFAULT = new PowerStyle(TextColor.color(0xFFFFFF), "⚔", "✦");

    private static final Map<String, PowerStyle> STYLES = Map.of(
            "pyromancer",   new PowerStyle(TextColor.color(0xFF6A1A), "☄", "➤"),
            "stormcaller",  new PowerStyle(TextColor.color(0xFFE14D), "⚡", "↯"),
            "frostbinder",  new PowerStyle(TextColor.color(0x6FD8FF), "❄", "❅"),
            "verdant",      new PowerStyle(TextColor.color(0x4CD964), "✿", "✚"),
            "shadow",       new PowerStyle(TextColor.color(0x9B5DE5), "☠", "✧"),
            "gale",         new PowerStyle(TextColor.color(0xCFE8F0), "☁", "⇧"),
            "terra",        new PowerStyle(TextColor.color(0xB5835A), "◆", "▣"),
            "aqua",         new PowerStyle(TextColor.color(0x2E8BFF), "≋", "≈"),
            "vampire",      new PowerStyle(TextColor.color(0xD81B4A), "♦", "✠"),
            "lightbringer", new PowerStyle(TextColor.color(0xFFD84A), "☀", "✦"));

    static PowerStyle of(String powerId) {
        return STYLES.getOrDefault(powerId, DEFAULT);
    }
}
