<p align="center"><img src=".github/listing/banner.png" alt="Propwash FPV for Minecraft 1.21.1"></p>

> [!WARNING]
> **Beta / early access.** This is the first public version of Propwash FPV for Minecraft 1.21.1. Every build runs
> through a large set of automated tests, but it hasn't had a real playtest yet. **Back up your worlds** before you
> install it, and please [report everything that goes wrong](https://github.com/LardTom/propwash-fpv-1.21.1/issues).

**Real FPV drone flying in Minecraft 1.21.1.** Build a quadcopter from real-world parts, put on your goggles and fly it
in first person with your RC transmitter, a gamepad or the keyboard. This is Propwash FPV 0.6.0, backported from
Minecraft 26.3 to 1.21.1 for **Fabric and NeoForge**, with the same flight model, and on NeoForge with
**Create compatibility** on top.

<p align="center"><img src=".github/listing/gif-freestyle-spin.gif" alt="Freestyle: a Trippy Spin between overgrown skyscrapers"></p>

<sub>A few clips in this README were recorded in Propwash 0.6.0 on Minecraft 26.3. The features they show are also in
the 1.21.1 backport.</sub>

<p align="center"><a href="https://github.com/LardTom/propwash-fpv-1.21.1/releases"><b>Download from the Releases page</b></a></p>

<p align="center"><img src=".github/listing/header-create.png" alt="Create compatibility (NeoForge)"></p>

<p align="center"><img src=".github/listing/gif-create-drone-line.gif" alt="The Drone Line running in the world: a frame rides the belt under the deployers, gets its parts, is flashed and painted, and arrives as a finished drone"></p>

**Only on NeoForge, with Create 6.0.** Install [Create](https://modrinth.com/mod/create) next to Propwash and your
drones can come out of a factory: Create machines make the parts, hoppers charge the batteries, and a belt with
deployers builds, tunes and paints finished drones. **Create is optional.** Without it, none of this shows up, and
Propwash plays like on Fabric.

<p align="center"><img src=".github/listing/create-overview.png" width="800" alt="A small Create drone factory in the world: press and mixer over basins, the charger tower above the battery deployer, and the Drone Line with a finished drone at the end of the belt"></p>

<table>
<tr>
<td width="50%"><img src=".github/listing/create-parts.png" alt="Flight School: a Mechanical Press over a basin turns dried kelp and an iron nugget into a whoop frame"><br><b>Parts from Create machines.</b> 71 Create recipes (compacting, mixing, cutting, mechanical crafting, sequenced assembly) turn raw materials into frames, motors, props, batteries, flight controllers and video parts.</td>
<td width="50%"><img src=".github/listing/create-charging.png" alt="In the world: a hopper on top of the Battery Charger, a hopper below it and the battery deployer of a Drone Line"><br><b>Charge batteries automatically.</b> A hopper on top of the Battery Charger pushes empty batteries in, a hopper below only takes full ones out, straight into the battery deployer of a Drone Line.</td>
</tr>
<tr>
<td><img src=".github/listing/create-drone-line.png" alt="Flight School: the Drone Line, a frame on a Mechanical Belt and one deployer per part above it"><br><b>Drone Line: drones off the belt.</b> Put a frame on a belt or depot, then one deployer per part. Every drone the Drone Workbench allows can come off the line, with the same rules and costs.</td>
<td><img src=".github/listing/create-flash-stick.png" alt="The Drone Workbench with a Flash Stick in the offhand: Save to stick, Load from stick and Paint code to stick"><br><b>Flash Stick.</b> Save a drone's tune and paint plan at the Drone Workbench. A deployer holding the stick flashes every drone with the same frame on the line.</td>
</tr>
<tr>
<td><img src=".github/listing/create-deployers.png" alt="Flight School: dye deployers above the belt paint the drones, one deployer per color"><br><b>Spray and dye deployers.</b> A deployer with Waterproof Coating makes drones waterproof, dye deployers paint them by the plan on the stick. Accessory deployers mount accessories.</td>
<td><img src=".github/listing/create-combo-goggles.png" alt="Wearing Combo Goggles: Create's goggle info shows the stress impact of a Mechanical Press"><br><b>Combo Goggles.</b> Craft any FPV goggles with Create's Engineer's Goggles: you fly FPV and see Create's goggle info. Craft them alone to split them again.</td>
</tr>
</table>

<p align="center"><img src=".github/listing/create-flight-school.png" alt="The six Create Factory scenes of the Flight School"></p>

- **Six *Create Factory* Flight School scenes,** shown only with Create: *Overview of the Whole Factory*, *Raw
  Materials to Parts*, *Charge Batteries Automatically*, *Your Own Drone from the Belt*, *Tune and Paint* and *Combo
  Goggles*. Press **M** on a Flash Stick, a workpiece, Waterproof Coating or Combo Goggles to open the matching scene.
- **Fully automatic.** Every step from raw materials to a finished whoop, cinewhoop, racer or freestyle drone works
  with machines. No Create recipe is more than 20 % cheaper than the Drone Workbench.
- **JEI pages** (optional): a *Drone Line* category, info pages on all parts and the Flash Stick, and the Combo Goggles
  as their own entries.
- **Works with Create Aeronautics** 1.3.2 and Sable 2.0.6: drones and their sounds work as usual.
- **For servers:** `createOnlyRecipes` in `config/propwash/core.json` switches off the normal crafting recipes while
  Create is installed. If the server uses Create, every player needs Create too.

<p align="center"><img src=".github/listing/create-jei.png" width="600" alt="JEI shows the Combo Goggles recipe: FPV goggles plus Engineer's Goggles"></p>

<sub>Propwash FPV is not affiliated with or endorsed by Create or its authors. Create is a separate mod by the Create
team; Propwash only works together with it.</sub>

<p align="center"><img src=".github/listing/header-loaders.png" alt="Fabric or NeoForge?"></p>

Both jars bring the full Propwash 0.6.0 for 1.21.1. The Create content is **only in the NeoForge jar**.

| | Fabric | NeoForge |
|---|:---:|:---:|
| Flight model, drones, parts, Drone Workbench, FPV, OSD | ✅ | ✅ |
| Racing, ghosts, freestyle tricks, Flight School, world rules | ✅ | ✅ |
| Built-in content of Just More Parts, Camera Drones, Mob Defense | ✅ | ✅ |
| Battery Charger with hoppers | ✅ | ✅ |
| **Create 6.0:** recipes for parts, Drone Line, Flash Stick, spray and dye deployers | ❌ | ✅ |
| **Create 6.0:** Combo Goggles, six *Create Factory* Flight School scenes | ❌ | ✅ |
| JEI pages for the Create content | ❌ | ✅ |
| Create Aeronautics | ❌ | ✅ |
| Sodium, Iris (without shader pack) | ✅ | ✅ |
| Mod Menu | ✅ | – |
| Quilt Loader (with Fabric API) | ✅ | – |

**Fabric players:** download the Fabric jar. **NeoForge players:** download the NeoForge jar; for the Create content,
add Create 6.0. The server and every player use the same loader.

<p align="center"><img src=".github/listing/header-fly.png" alt="Fly it for real"></p>

- **A real flight model.** Rigid-body physics with motor, ESC and battery simulation, prop wash, ground effect and
  wind. Betaflight-style rates and PIDs, Acro, Angle and Horizon, GPS Rescue. It gives exactly the same results as
  Propwash 0.6.0 on Minecraft 26.3.
- **Your own radio.** EdgeTX/OpenTX transmitters over USB, gamepads or the keyboard. A receiver wizard sets it up,
  stick modes 1 to 4.
- **FPV or line of sight.** Goggles put you behind the drone's camera with a Betaflight-style OSD; without goggles you
  fly line of sight.
- **Analog and digital video.** Analog breaks up into snow and static, digital turns blocky and freezes. Walls,
  hills and caves weaken the signal.

<table>
<tr>
<td width="50%"><img src=".github/listing/fly-1211-gates.png" alt="In the goggles on Minecraft 1.21.1: FPV view through a row of gates, with the OSD"></td>
<td width="50%"><img src=".github/listing/fly-1211-sunset.png" alt="A 5-inch freestyle drone in the evening light on Minecraft 1.21.1"></td>
</tr>
</table>

<p align="center"><img src=".github/listing/gif-fpv-race.gif" alt="In the goggles: FPV through gates at sunset"></p>

<p align="center"><img src=".github/listing/header-build.png" alt="Build your drone"></p>

- **Real parts, real numbers.** Five frames from a 65 mm whoop to a 7″ long range, with flight controllers, motors,
  props, batteries and video units that carry real specs. Weight, thrust, top speed and flight time follow from the
  build.
- **Drone Workbench** with a live 3D preview and a warning for every part that doesn't fit. Ready-to-fly presets in
  creative.
- **Paint jobs** with dyes and finishes, and **wear**: props chip, motors get hot, parts can be repaired.

<p align="center"><img src=".github/listing/header-racing.png" alt="Racing &amp; freestyle"></p>

<p align="center"><img src=".github/listing/gif-race-ghost-fpv.gif" alt="Race against the ghost: splits and gap at every gate in the OSD"></p>

- **Build your track** with gates, flags and poles, and race it with splits at every gate, ghosts and leaderboards.
- **Freestyle tricks** are recognized as you fly them, with points and combos in the OSD.

<p align="center"><img src=".github/listing/gif-freestyle-trick-combo-osd.gif" alt="Sbang combo in the OSD: Eject, Split-S and Juicy Flick"></p>

<p align="center"><img src=".github/listing/header-flight-school.png" alt="Flight School"></p>

<p align="center"><img src=".github/listing/gif-flight-school-racing.gif" alt="Flight School: the animated lesson on gates and racing"></p>

**Animated 3D lessons** explain the mod with a small diorama, callouts and your own key bindings, and **training
flights** let you practise through a holographic course. Hold **M** over any Propwash item to open its lesson.

<p align="center"><img src=".github/listing/header-world.png" alt="Survival &amp; worlds"></p>

- **Survival progression.** Parts, drones, goggles and radios are craftable; high-end parts need rarer materials.
- **Bandos.** Abandoned places to fly generate in the world, and a Bando map leads you there.
- **World rules** for gravity, battery life, wind, crash damage, range and more.
- **RX block:** bind it to your radio and one channel becomes a redstone signal.
- **Server-side checks.** The server streams the chunks around your drone and checks its movement.

<p align="center"><img src=".github/listing/gif-rx-block-redstone.gif" alt="RX block: the throttle stick becomes a redstone signal"></p>

<p align="center"><img src=".github/listing/header-built-in.png" alt="Built-in add-on content"></p>

Parts of the three official add-ons are **built into the Propwash jar**. They sit in the *Propwash FPV* creative tab,
and their tooltips say where they come from.

- **Just More Parts:** the presets *Deadcat 7″ · 8S* and *H-Frame 13″ · 8S* with their 10 parts.
- **Camera Drones:** the *Cine · 6S* camera drone with the *360° Cine Gimbal*, the *Flight Planner* with flight modes
  and waypoints, and a second pilot on the gimbal.
- **Mob Defense:** the *Dispenser Mount*.

**Don't install Just More Parts, Camera Drones or Mob Defense separately.** Their jars are made for Minecraft 26.3 and
won't load on 1.21.1.

<p align="center"><img src=".github/listing/header-missing.png" alt="Not in the backport"></p>

Compared with Propwash 0.6.0 on Minecraft 26.3, these are left out of the backport:

- **Share codes** (no import or export, no chat links), **zones** and the Zone Marker.
- **Action Cam** (no video recording) and **Flashback** support, the **freecam drone** and the **LED strip**.
- The other parts and presets of Just More Parts, the Compact and Tour camera drones and the camera view and automatic
  flights of Camera Drones, and the spear, rocket booster and mob reactions of Mob Defense. Other add-ons for the
  Propwash API don't load.
- **Mixed servers:** NeoForge players can't join a Fabric server. Use the same loader everywhere.
- Radio profiles from 26.3 don't carry over (set up your radio once), Apple MFi controllers aren't supported, props blur
  as a disc and headlights cast no shadows.

The backport is its own version line: a 1.21.1 game can't join a 26.3 server, and the other way round.

<p align="center"><img src=".github/listing/header-requirements.png" alt="Requirements"></p>

- Minecraft **1.21.1** · **Java 21**
- **Fabric:** Fabric Loader 0.16.0 or newer and [Fabric API](https://modrinth.com/mod/fabric-api) 0.102.0+1.21.1 or
  newer. Quilt Loader 0.30.2 with Fabric API works too.
- **NeoForge:** 21.1.219 or newer (tested on 21.1.219, 21.1.266 and 21.1.268)
- Optional on NeoForge: [Create](https://modrinth.com/mod/create) 6.0 (tested with 6.0.10),
  [JEI](https://modrinth.com/mod/jei), Create Aeronautics 1.3.2 with Sable 2.0.6 (they need NeoForge 21.1.228 or
  newer; tested on 21.1.266)
- Optional: Sodium (tested with 0.8.13 on both loaders), Iris without a shader pack, Mod Menu on Fabric
- Required on the **client and the server**, in the same version (and Create on both, if the server uses it)
- Radios in USB joystick mode

<p align="center"><img src=".github/listing/header-install.png" alt="Installation"></p>

Download the jar for your loader from the [Releases page](https://github.com/LardTom/propwash-fpv-1.21.1/releases).

- **Fabric:** install Fabric Loader for Minecraft 1.21.1 with the [Fabric installer](https://fabricmc.net/use/installer/),
  then put the Propwash Fabric jar and Fabric API into your `mods` folder.
- **NeoForge:** install [NeoForge](https://neoforged.net/) 21.1.219 or newer for Minecraft 1.21.1, then put the
  Propwash NeoForge jar into your `mods` folder. For the Create content add Create 6.0.
- **Servers:** the same jar goes into the server's `mods` folder (on Fabric with Fabric API, on NeoForge with Create
  if you want the Create content). Every player needs the same Propwash version.

**Get started:** build a drone at the **Drone Workbench** (or take a preset from the creative tab), place it, bind it
by right-clicking it with the **FPV Remote**, put on **FPV goggles** that match its video system, then hold the radio,
right-click into the air, arm with your switch or **Z** and fly. Stuck? Hold **M** over any Propwash item for its
Flight School lesson.

<p align="center"><img src=".github/listing/header-known.png" alt="Known issues"></p>

- **Entity Culling:** add `"propwash:drone"` to `tickCullingWhitelist` in `config/entityculling.json`. Otherwise
  Entity Culling pauses drones you aren't looking at: their motor sound can cut out or come from the wrong place, and
  in our tests starting a flight with such a drone sometimes failed. With the drone on the whitelist, all our tests
  pass (NeoForge with Entity Culling 1.12.1 and Lithium 0.15.4).
- **Shader packs:** Iris works without a shader pack in our tests (Iris 1.8.8 on Fabric, 1.8.12 on NeoForge). Shader
  packs are not tested; with one, the video effect falls back to a simpler overlay.
- Setting the *Players* volume to 0 also mutes the motor sound (Minecraft 1.21.1 behaviour).
- This is a beta: **back up your worlds** or test on a copy.
- **Not tested yet:** playing by hand, Windows and Linux, a real launcher, and several players on a dedicated server.
  All results so far come from automated tests on macOS.

Found something else? [Open an issue](https://github.com/LardTom/propwash-fpv-1.21.1/issues) with your loader,
versions and `logs/latest.log`, or tell us on Discord.

<p align="center"><img src=".github/listing/header-community.png" alt="Community"></p>

<p align="center">

[![Discord](.github/listing/button-discord.png)](https://discord.gg/bNhkSXYSgZ) [![Website](.github/listing/button-website.png)](https://propwashfpv.com) [![Support on Ko-fi](.github/listing/button-kofi.png)](https://ko-fi.com/propwashfpv)

</p>

Questions, builds, race times? Join the Discord or read the docs on the website. Propwash is free; if you enjoy it,
you can support the project on [Ko-fi](https://ko-fi.com/propwashfpv). Thank you!

Propwash FPV for the current Minecraft version: [LardTom/propwash-fpv](https://github.com/LardTom/propwash-fpv).

## Building from source

You need a Java 21 JDK for the mod and a Java 25 JDK for the Gradle daemon. `gradle.properties` looks for both under
Homebrew's default paths; if yours are elsewhere, set `org.gradle.java.installations.paths` in
`~/.gradle/gradle.properties` (see [`CONTRIBUTING.md`](CONTRIBUTING.md)). Then:

```sh
./gradlew build
```

The jars end up in `fabric/build/libs/` and `neoforge/build/libs/`. Test runs and the self-test are listed in
[`CONTRIBUTING.md`](CONTRIBUTING.md).

## Contributing

Bug reports and pull requests are welcome. Please read [`CONTRIBUTING.md`](CONTRIBUTING.md) first; every pull request
needs the short contributor agreement in [`CLA.md`](CLA.md). Player-facing changes per version are in
[`CHANGELOG.md`](CHANGELOG.md).

## License

The source code of Propwash FPV is published under the
[PolyForm Shield License 1.0.0](https://polyformproject.org/licenses/shield/1.0.0), the same license Sodium uses. In
plain words:

- **Allowed:** reading and inspecting the code, compiling it yourself, including Propwash in modpacks, and
  contributing through pull requests with a quick contributor agreement.
- **Not allowed:** re-uploading Propwash, publishing forks as alternative downloads, and building competing mods from
  the codebase.
- **MIT:** the add-on API (`de.lardtom.propwash.api`) and the documentation are under the MIT License;
  [`LICENSE-MIT`](LICENSE-MIT) lists the exact files.
- **Exit clause:** if there are no new releases and no maintainer activity for 12 months, the code automatically
  becomes available under the MIT License as well.

The built-in content of Just More Parts, Camera Drones and Mob Defense is by the same author and under the same
license. The license texts are binding: [`LICENSE`](LICENSE), [`LICENSE-MIT`](LICENSE-MIT) and [`NOTICE`](NOTICE). The
Gradle setup started from the [MultiLoader Template](https://github.com/jaredlll08/MultiLoader-Template).

*Propwash FPV is an original mod. It is not affiliated with Create, Betaflight, EdgeTX, OpenTX or any drone
manufacturer.*

NOT AN OFFICIAL MINECRAFT PRODUCT. NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT.
