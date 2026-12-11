# Wraith Animator (Fabric 26.3, server-side)

Adds `/wkanim` so the **Royal Kingdoms** data pack can make its soldiers play real vanilla animations:
arm swing, eating / drinking / bow-draw (item "in use"), sneaking, sprinting, jumping, hurt flash, crit particles, totem pop.
Only the **server** needs this mod. Players need nothing.

## Commands
| command | what it does |
|---|---|
| `/wkanim ping` | returns 1 (the data pack uses it to detect the mod) |
| `/wkanim swing <targets> [main\|off]` | swings the arm |
| `/wkanim use <targets> <ticks>` | holds the main-hand item "in use" (eat, drink, draw bow, block) for N ticks, then cancels. Nothing is consumed |
| `/wkanim stop <targets>` | cancels using the item |
| `/wkanim sneak <targets> <true\|false>` | crouch pose, kept every tick |
| `/wkanim sprint <targets> <true\|false>` | sprint animation |
| `/wkanim jump <targets>` | jump impulse (only if on ground) |
| `/wkanim hurt <targets>` / `crit` / `totem` | hurt flash, crit particles, totem pop |

The data pack calls these through a macro, so it keeps working (silently, without animations) when the mod is missing.
Every player can run `/wkanim` too; it only plays harmless animations. Add a permission check in `register()` if you want it locked.

## Build (no PC setup needed)
1. Create an empty GitHub repository and upload everything in this folder.
2. Open the **Actions** tab, run **build** (it also runs on every push).
3. Download the artifact `wraith-animator` and put the `.jar` (not `-sources`) in the server `mods` folder next to Fabric API.

Local build: install JDK 25 and Gradle 9.5+, then run `gradle build`. The jar is in `build/libs`.

If the build complains about a version, open https://fabricmc.net/develop , choose Minecraft 26.3 and copy the
`loader_version`, `loom_version` and `fabric_api_version` into `gradle.properties`.

## Honest note
This was written against the Mojang-named 26.x API **without being compiled** (no Fabric maven access where it was written).
If `gradle build` prints a compile error, send me the first error lines and I will fix the method name.
