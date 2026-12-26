# Krabs-EnemyArmor 1.0.0 (Minecraft 1.21.11, Fabric, client-side)

## Status: source complete, NOT yet compiled into a jar or played
The machine that wrote this could not download Minecraft or Fabric. The first build below may fail;
if it does, copy the red error text and send it back to get it fixed.

## 1. Build the jar (free, in the browser; GitHub accounts are for ages 13+)
1. Unzip. Create a new repository on github.com.
2. "uploading an existing file": drag in everything INSIDE the Krabs-EnemyArmor folder,
   including `.github` (on a Mac press Cmd+Shift+. to see it). Commit.
3. Open the Actions tab, wait for "Build mod" to turn green, open it and download
   `krabs-enemyarmor-jar`. Unzip it. Use the jar WITHOUT "-sources" in its name.

Or on your own computer: install JDK 21 and Gradle 9.2.1, then run `gradle build` in this folder.
The jar is in `build/libs`.

## 2. Install
1. Install Fabric Loader 0.18.1 or newer for Minecraft 1.21.11 from fabricmc.net.
2. Put Fabric API (for 1.21.11) and the built jar into the `.minecraft/mods` folder.
3. Start the Fabric 1.21.11 profile.

## 3. Use
K: settings. J: switch Nametag / Target / Nearby mode. A show/hide key can be set in Controls.
Config file: `.minecraft/config/krabs-enemyarmor.json` (reloaded when you press K).
Profiles: `.minecraft/config/krabs-enemyarmor/profiles/`.

## Accuracy labels (short views show E, ES or U; estimates also start with "~")
- **EXACT**: read from the armor the server sent. Numbers have no "~".
- **ESTIMATED**: numbers start with "~". A rough guess from hits, or an inferred break.
- **UNKNOWN**: shown as "?". Armor reads as full and nothing yet proves this server sends durability.
  As soon as any other player's armor shows damage, full readings become EXACT.

## Tested
37 automated checks of the logic that needs no Minecraft: independent pieces and players, damage,
repairs, percentages and colors, unknown/estimated rules, leaving and re-entering range, renames,
saving, expiry, server separation, broken files, config limits, screen projection math.
The tracking logic took well under 1 ms per scan with 100 players (drawing was not measured).

## Not tested
Compiling against Minecraft, single-player, multiplayer, real Mending, the three display modes,
the settings screens, reconnecting in game, and in-game frame rate.

## In-game test checklist (two accounts on your own server)
- [ ] Hit the other player: only damaged pieces change; numbers match what they see with F3+H.
- [ ] Give them Mending armor and throw XP bottles at their feet: values go up.
- [ ] Press J through all three modes. Try three players at once.
- [ ] Walk out of range and back; disconnect and reconnect.
- [ ] Check FPS (F3) with and without the mod.

## Known limitations
- Some servers hide durability from other players. Then values are UNKNOWN or ESTIMATED, and
  Mending cannot be seen. A server that sends FAKE damage values cannot be detected.
- A swap between two identical pieces looks like damage or repair.
- Nametags only show with a clear line of sight. Position can drift slightly in third person,
  while sprinting, or with view bobbing.
- On offline-mode servers a username change creates a new UUID, so a new profile.
- Color buttons cycle a preset palette; any color can be typed into the config file.
