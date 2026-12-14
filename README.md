# CustomPowers (Paper 1.21.11)

10 custom powers, 2 abilities each:

- **F (offhand key)** = damage ability
- **Sneak + F** = movement / healing ability

Damage and healing numbers are in hearts (1 heart = 2 HP). Edit them in `Powers.java`.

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
- "Allies" for Bloom and Dawn Heal are any other nearby players (no team check).
- Movement distances for velocity-based abilities (dashes, leaps) are approximate. Tune the multipliers in `Powers.java`.
- Abilities that fail (no target, blocked teleport) don't use up their cooldown.
- Spigot is not supported (uses Paper's action bar API).
