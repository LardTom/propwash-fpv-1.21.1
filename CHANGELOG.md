# Changelog

What changed in Propwash FPV for Minecraft 1.21.1, for players and server owners. What changed in Propwash FPV itself
(on Minecraft 26.x) is in the [changelog of the main repository](https://github.com/LardTom/propwash-fpv/blob/main/CHANGELOG.md).

## [0.6.0-beta.1+1.21.1] - First public beta for Minecraft 1.21.1

This is a beta (early access): the automated tests run on every build, but the version hasn't had a real playtest
yet. Back up your worlds first, and please report everything that goes wrong.

### Highlights
- **Propwash FPV 0.6.0 on Minecraft 1.21.1,** for Fabric and NeoForge: the same flight model, drones, parts, Drone
  Workbench, radio, goggles, FPV view and OSD, gates and races with ghosts, Flight School and world rules as
  Propwash 0.6.0 on Minecraft 26.3. The flight model gives exactly the same results.
- **Create compatibility on NeoForge (Create 6.0, optional):** Create recipes for parts, automatic battery charging,
  the Drone Line that builds drones on a belt, the Flash Stick for tuning and paint, waterproofing and dye deployers,
  Combo Goggles, six *Create Factory* Flight School scenes and JEI pages. Works together with Create Aeronautics.
- **Built in:** the Deadcat 7″ and H-Frame 13″ from Just More Parts, the Cine camera drone with gimbal and Flight
  Planner from Camera Drones, and the Dispenser Mount from Mob Defense. Don't install the add-ons separately.

### Changed since the closed playtests
- No permanent "Preview · not final" text in the game window and on screenshots any more.
- Includes the fixes from the two closed playtests: drones far away from you load their whole view distance, hitting
  a placed drone in Creative no longer breaks the block behind it, and the built-in add-on content shows the right
  names in the World rules tab, in JEI and in tooltips.

### Tested with
Automated tests on macOS, with this build:
- Fabric Loader 0.16.0 with Fabric API 0.102.0, Fabric Loader 0.19.5 with Fabric API 0.116.17, Quilt Loader 0.30.2
  with Fabric API 0.116.17
- NeoForge 21.1.219, 21.1.266 and 21.1.268; on NeoForge Create 6.0.10, and Create Aeronautics 1.3.2 with Sable 2.0.6
  (NeoForge 21.1.266)
- Sodium 0.8.13 on both loaders, Iris 1.8.8 (Fabric) and 1.8.12 (NeoForge) without a shader pack, Mod Menu 11.0.5

Not tested yet: playing by hand, Windows and Linux, a real launcher, several players on a dedicated server, shader
packs, Lithium on Fabric.

### Known issues
- **Entity Culling:** add `"propwash:drone"` to `tickCullingWhitelist` in `config/entityculling.json`. Otherwise
  Entity Culling pauses drones you aren't looking at: their motor sound can cut out or come from the wrong place, and
  in our tests starting a flight with such a drone sometimes failed. With the drone on the whitelist, all our tests
  pass (NeoForge with Entity Culling 1.12.1 and Lithium 0.15.4).

### Not in this version
- Share codes, zones, the Action Cam and Flashback support, the freecam drone and the LED strip.
- The other parts of Just More Parts, Camera Drones and Mob Defense, and other add-ons for the Propwash API.
- NeoForge players on a Fabric server: use the same loader on the server and on every client.
