package com.example.custompowers;

/** A power: ability 1 (F, damage) and ability 2 (Sneak + F, movement/healing). */
public record Power(String id, String displayName, Ability damage, Ability utility) {
}
