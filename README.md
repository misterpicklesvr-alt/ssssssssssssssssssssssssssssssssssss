# CustomPowers (Paper 1.21.11)

10 custom powers, 2 abilities each:

- **Offhand key** (F by default, whatever you've bound it to) = damage ability
- **Sneak + offhand key** = movement / healing ability
- The damage ability only fires when it is certain to damage something. Targets are locked in when you cast, so orbs, ice shards and the tremor can't be dodged
- The key casts your ability when it can be used. Otherwise (on cooldown, or nothing to hit) it swaps items normally

## Reroll Token
Craft it, then right-click while holding it to roll a new power (never your current one). One token is used up per roll.

```
S D S      S = Netherite Scrap
D N D      D = Diamond
S D S      N = Netherite Ingot
```

Change the recipe in `RerollToken.java`.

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
| Gale | Cyclone Burst | 1.5 hearts (big knockback) | Ascend | Launch straight up in a wind spiral |
| Verdant | Thorn Lash | 1.65 hearts | Wildgrowth | **Healing** zone (4 hearts, only you) |
| Aqua | Tidal Lance | 1.8 hearts | Tidal Rush | Water dash + **heals 2 hearts** |
| Vampire | Blood Siphon | 2 hearts | Bat Form | Bat-swarm flight (Blood Siphon also gives you 2 absorption hearts) |
| Frostbinder | Glacier Spikes | 2.1 hearts (3 x 0.7) | Ice Skate | Speed boost, snowflake trail, freezes water |
| Shadow | Shadow Slash | 2.3 hearts | Void Walk | **Teleport** 12 blocks in black smoke + invisibility |
| Pyromancer | Inferno Orb | 2.5 hearts | Flame Dash | Dash with a blazing flame + lava trail |
| Lightbringer | Solar Beam | 2.65 hearts | Shine | **Healing** burst (5 hearts, only you) |
| Stormcaller | Skybolt | 2.75 hearts | Thunder Blink | **Teleport** 9 blocks, lightning at both ends |
| Terra | Tremor Crush | 3 hearts | Solid Stone | 3 absorption hearts + Resistance II for 6 seconds (no slowness) |

## Damage
Every attack deals a **fixed amount between 1.5 and 3 hearts, different for each power** (table above). It is the same no matter what armor, enchantments or Resistance the target has. Only absorption hearts (from Solid Stone or Blood Siphon) can soak it up. Edit values in `Powers.java`. Creative-mode players can't be hurt.

## Cooldown HUD
The action bar shows each ability with an icon, the key *you* have bound (it adapts to your keybinds), a fill bar in the power's own color, and READY / seconds left. Colors and icons are in `PowerStyle.java`.

## Particle size
`/dusk` menu, bottom left: Small, Normal, Large or Huge. It only changes what you see. Dust particles are resized; other particle types can't be resized by a plugin, so more or fewer are sent.

## Cooldowns
All attacks: 50 seconds. Shine and Solid Stone: 75 seconds. Wildgrowth: 50. Other utilities: 40.

## Ultimate
Hit players 30 times (melee, projectiles or abilities) and it activates by itself: double damage for 15 seconds. Hits during the ultimate don't count towards the next one. Changing power resets the charge, and so does a server restart. Turn on the on-screen bar in the `/dusk` menu (off by default). Edit `HITS_NEEDED` and `SECONDS` in `Ultimate.java`.

## Power roll
Anyone with no saved power (new players, or anyone who has never had one) gets a random power with a short roll animation. The power is saved on the player, so it stays when they leave and rejoin. `/dusk clear` removes it (they will re-roll next join); `/dusk set` changes it.

## Commands
- `/dusk start` – (admin) switch the plugin on and roll everyone. Nothing works before this; later joiners roll automatically
- `/dusk stop` – (admin) switch the plugin off and clear everyone's power; `/dusk start` then rolls fresh
- `/dusk` or `/dusk gui` – open the menu
- `/dusk list` – show all powers and cooldowns
- `/dusk info` – show your power
- `/dusk offhandkey` – hide or show the offhand key labels (just for you)
- `/dusk trust <player>` / `/dusk untrust <player>` – your abilities can't hurt trusted players, and your healing reaches them (one-way; `/dusk trust` alone lists them)
- `/dusk set <power> [player]` – admin only (`custompowers.admin`, OP by default)
- `/dusk clear [player]` – admin only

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
- "Allies" for Wildgrowth and Shine are any other nearby players (no team check).
- Movement distances for velocity-based abilities (dashes, leaps) are approximate. Tune the multipliers in `Powers.java`.
- Abilities that fail (no target, blocked teleport) don't use up their cooldown.
- Spigot is not supported (uses Paper's action bar API).
