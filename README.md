# Legendary Weapons (Paper 1.21.11)

Four legendary weapons with custom textures, abilities and crafting recipes.

| Weapon | Base item | Recipe (top → bottom) | Abilities |
|---|---|---|---|
| Dawnbreaker | Netherite Sword | ` N ` / `GSG` / ` B ` (N=Nether Star, G=Gold Block, S=Netherite Sword, B=Blaze Rod) | +6 dmg & fire vs undead; right-click Holy Burst (20s) |
| Stormbringer | Netherite Axe | ` N ` / `LAL` / ` B ` (L=Lightning Rod, A=Netherite Axe, B=Breeze Rod) | 25% lightning on hit; right-click smite (15s) |
| Soulreaper | Netherite Hoe | ` W ` / `EHE` / ` B ` (W=Wither Skull, E=Echo Shard, H=Netherite Hoe, B=Blaze Rod) | 25% lifesteal, Wither on hit |
| Earthshatter | Mace | ` N ` / `OMO` / ` B ` (O=Crying Obsidian, M=Mace, B=Breeze Rod) | Shockwave on hit (2s cooldown) |

Commands: `/legendary list`, `/legendary give <weapon> [player]` (perm `legendary.give`, op by default).

## Build
Push to GitHub — the Action builds the jar automatically (Actions tab → artifact).
Tag a release (`git tag v1.0.0 && git push --tags`) to publish the jar + resource pack on the Releases page.
Local build: `mvn package` (Java 21) → `target/LegendaryWeapons-1.0.0.jar`.

## Textures
Plugins can't ship textures themselves, so the textures are in `resourcepack/`.
The Action zips it as `LegendaryWeapons-ResourcePack.zip`.
Either have players install it, or set it in `server.properties`
(`resource-pack=<direct download URL>`, `require-resource-pack=true`; also set `resource-pack-sha1`).
Without the pack, the weapons still work and just show as their normal vanilla item.

## Requirements
Paper 1.21.11 (uses Paper/Adventure API and the `item_model` component) and Java 21.
