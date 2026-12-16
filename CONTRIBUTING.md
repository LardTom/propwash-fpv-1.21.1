# Contributing to Propwash FPV for Minecraft 1.21.1

Thanks for helping! This repository holds the backport of Propwash FPV 0.6.0 to Minecraft 1.21.1. It is
source-available: you can read the code, build it and send pull requests. Bug reports from playing on 1.21.1 are the
most useful contribution right now.

## Where does my change belong?

- **Bugs that only happen on 1.21.1**, in the Create content or in the built-in add-on content: here.
- **Everything else** (flight model, new features, ideas for Minecraft 26.x): in the main repository
  [LardTom/propwash-fpv](https://github.com/LardTom/propwash-fpv). Most of the code in `common/src/upstream` is
  copied from there, so a fix in the main repository reaches the backport with the next update.

## Before you start

- For anything bigger than a small fix, open an issue first and describe what you want to change. This matters most
  for the flight model, the network protocol and save formats, because they affect every player and server.
- Every pull request needs the contributor agreement: tick the box in the pull request template, see
  [`CLA.md`](CLA.md). It is short and you keep the copyright in your work.
- Contributions are licensed like the files they change: the core under the PolyForm Shield License 1.0.0
  ([`LICENSE`](LICENSE)), the files listed in [`LICENSE-MIT`](LICENSE-MIT) under the MIT License.

## Where the code lives

| Path | What it is |
|---|---|
| `common/src/upstream/` | Code and assets copied from Propwash FPV 0.6.0 (and the parts of the built-in add-ons). Please don't change these files here; fix them in the main repository. |
| `common/src/port/` | Code written for 1.21.1 (`de.lardtom.propwash.bp`) and 1.21.1 versions of files from the main repository |
| `common/src/converted/` | Recipes, loot, world generation, language and sound files converted to the 1.21.1 data format |
| `common/src/test/`, `common/src/portTest/` | JUnit tests from the main repository and tests of the backport |
| `common/src/devtest/` | the in-game self-test and smoke tests (never in the release jars) |
| `fabric/`, `neoforge/` | loader code; the Create content lives in `neoforge/` |
| `tools/create-bridge/` | the Create recipe tree and reference id lists that the JUnit tests check the Create recipes against |

## Building and testing

You need a **Java 21** JDK for the mod and a **Java 25** JDK for the Gradle daemon (Fabric Loom needs it). The
project looks for both under Homebrew's default paths (`org.gradle.java.installations.paths` in `gradle.properties`).
If your JDKs are somewhere else, set your own paths in `~/.gradle/gradle.properties`, which wins over the project
file, for example:

```properties
org.gradle.java.installations.paths=/path/to/jdk-21,/path/to/jdk-25
```

| Command | What it does |
|---|---|
| `./gradlew build` | builds both loaders and runs the JUnit tests; jars in `fabric/build/libs/` and `neoforge/build/libs/` |
| `./gradlew :common:test` | JUnit tests only |
| `./gradlew :fabric:runClient`, `:neoforge:runClient` | development client (starts muted) |
| `./gradlew :fabric:runClientSelftest`, `:neoforge:runClientSelftest` | the in-game self-test; must stay green |
| `./gradlew :fabric:runClientSmoke`, `:fabric:runServerSmoke` (same for `:neoforge`) | start-up smoke tests for client and server |
| `./gradlew -PpropwashCreate=true :neoforge:runClientSelftest` | the NeoForge self-test with Create 6.0.10 (the first run needs internet) |

Run only one Minecraft instance at a time. Sodium, Iris, Mod Menu, Create, Create Aeronautics and JEI are only added
to test runs with their switches (`-PpropwashSodium=true` and so on, see `build.gradle` and `neoforge/build.gradle`),
never to the release jars.

## Code rules

The code follows the rules of the main repository
([`docs/CONVENTIONS.md`](https://github.com/LardTom/propwash-fpv/blob/main/docs/CONVENTIONS.md), German). In short:

- No comments in mod code. Explanations belong in commit messages, pull requests or good names.
- Classes, methods and fields in English, records for immutable data, no wildcard imports.
- Only real Minecraft 1.21.1, Fabric and NeoForge APIs. Client classes are never loaded from server code.
- Text that players see goes through the language files (`en_us.json` and `de_de.json`). If you do not speak German,
  put the English text into both files and say so in the pull request.
- The flight model must give the same results as on Minecraft 26.3; the motion goldens and the calibration tests
  have to stay identical.
- The Create content must stay optional: without Create installed, nothing of it may load or show up.
- Only your own work or material under a compatible license; name third-party material and its license in the pull
  request and in [`NOTICE`](NOTICE).
- Never commit build outputs, run directories, personal data or local paths.
