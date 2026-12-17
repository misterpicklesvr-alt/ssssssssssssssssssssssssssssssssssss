# CustomPowers (Paper 1.21.11)

10 custom powers, 2 abilities each:

- **Offhand key** (F by default, whatever you've bound it to) = damage ability while locked onto a mob or player; otherwise it swaps items normally
- **Sneak + offhand key** = movement / healing ability

## Passive effects (permanent)
Some powers also grant an infinite potion effect (no particles, re-applied automatically if removed by milk or death; removed if the power is changed or cleared):
- Pyromancer: Fire Resistance
- Frostbinder: Speed I
- Aqua: Water Breathing
- Vampire: Weaving (cobwebs spawn around you when you die)
- Lightbringer: Strength I

Edit them in the `PASSIVES` map at the top of `Powers.java`.

## Abilities
| Power | Attack (F) | Damage | Movement / Utility (Sneak + F) | Type |
|---|---|---|---|---|
| Pyromancer | Inferno Orb | 3.5 hearts | Flame Dash | Dash with a blazing flame + lava trail |
| Stormcaller | Skybolt | 4 hearts | Thunder Blink | **Teleport** 9 blocks, lightning at both ends |
| Frostbinder | Glacier Spikes | 2.25 hearts (3 x 0.75) | Rime Glide | Speed boost, snowflake trail, freezes water |
| Verdant | Thorn Lash | 2 hearts | Wildgrowth | **Healing** zone (4 hearts to you + regen to allies) |
| Shadow | Nightfall Cleave | 3 hearts | Void Walk | **Teleport** 12 blocks in black smoke + invisibility |
| Gale | Cyclone Burst | 1.5 hearts (big knockback) | Zephyr Lift | Launch straight up in a wind spiral |
| Terra | Tremor Crush | 4.5 hearts | Bedrock Hide | 3 absorption hearts + Resistance |
| Aqua | Tidal Lance | 2.5 hearts | Tidal Rush | Water dash + **heals 2 hearts** |
| Vampire | Blood Siphon | 2.75 hearts (heals you 1.5) | Nocturne Swarm | Bat-swarm flight |
| Lightbringer | Solar Lance | 3.75 hearts | Sunburst Mend | **Healing** burst (5 to you, 2 to allies) |

## Damage
Every attack deals a **fixed amount that is different for each power** (table above) and ignores armor, armor toughness, protection enchants and Resistance (absorption hearts from Bedrock Hide still soak it). Edit values in `Powers.java`. Creative-mode players can't be hurt.

## Cooldown HUD
The action bar shows each ability with an icon, the key *you* have bound (it adapts to your keybinds), a fill bar in the power's own color, and READY / seconds left. Colors and icons are in `PowerStyle.java`.

## Power roll
Anyone with no saved power (new players, or anyone who has never had one) gets a random power with a slot-machine roll animation. The power is saved on the player, so it stays when they leave and rejoin. `/power clear` removes it (they will re-roll next join); `/power set` changes it.

## Commands
- `/power list` – show all powers and cooldowns
- `/power info` – show your power
- `/power set <power> [player]` – admin only (`custompowers.admin`, OP by default)
- `/power clear [player]` – admin only

Power ids: pyromancer, stormcaller, frostbinder, verdant, shadow, gale, terra, aqua, vampire, lightbringer

## Build a .jar on GitHub
1. Create a new GitHub repo and push this folder to it (keep the `.github` folder).
2. Open the **Actions** tab. The *Build* workflow runs on every push.
3. Open the finished run and download the **CustomPowers** artifact (a zip containing the .jar).
4. Optional: push a tag like `v1.0.0` and the workflow attaches the .jar to a GitHub Release.

## Install
Drop `CustomPowers-1.0.0.jar` into your server's `plugins/` folder (Paper or a Paper fork, 1.21.11, Java 21).

## Local build
`mvn clean package` (needs JDK 21), jar ends up in `target/`.

## Notes
- "Allies" for Wildgrowth and Sunburst Mend are any other nearby players (no team check).
- Movement distances for velocity-based abilities (dashes, leaps) are approximate. Tune the multipliers in `Powers.java`.
- Abilities that fail (no target, blocked teleport) don't use up their cooldown.
- Spigot is not supported (uses Paper's action bar API).
