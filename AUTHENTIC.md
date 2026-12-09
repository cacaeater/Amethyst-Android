# Minecraft For Android (Authentic Launcher)

Authentic Launcher is an Android Minecraft launcher built on [Amethyst](https://github.com/AngelAuraMC/Amethyst-Android), the successor to PojavLauncher. Its goal is the unaltered experience of each version: **Alpha 1.x and Beta start straight on the version's own title screen**, and are played with a controller that feels like it was always part of the game.

The first release covers Alpha 1.x and Beta. Every other version launches the same way it does in Amethyst.

> **Status: built and checked on a PC, not yet run on a phone.** See [What has been tested](#what-has-been-tested).

## What changes compared with Amethyst

| | Amethyst / most launchers | Authentic Launcher |
|---|---|---|
| How Alpha/Beta start | Through Mojang's launchwrapper: an applet frame wrapped around the game, running on the LWJGLX compatibility jar | The vanilla client is created directly, with no applet, frame or replacement menu. The first thing on screen is the game's own title screen |
| Game code | Unchanged | Unchanged. Only the jar's LWJGL 2 references are pointed at a compatibility layer on the launcher's LWJGL 3 |
| Controller | Stick-to-mouse emulation | Console-style layout (below). Menus snap to buttons and inventory slots in b1.7.3; other versions use a free pointer |
| Look while using a controller | Emulated cursor | Choose **Vanilla** (plain pointer, looks like PC), **Subtle** prompts, or **Xbox 360 Edition** prompts |

Sign-in is unchanged. You use the same Microsoft account flow as Amethyst, and the launcher passes the resulting session to the game exactly as the original 2011 launcher did.

## Build the APK

You need a PC with a JDK (17 or newer), Git, and the Android SDK with NDK **27.3.13750724** (install both from Android Studio's SDK Manager).

1. Clone Amethyst into a folder **whose path has no spaces** (an ndk-build limitation), at the commit this patch was made against:
   ```bash
   git clone --recursive https://github.com/AngelAuraMC/Amethyst-Android.git AuthenticLauncher
   cd AuthenticLauncher
   git checkout 9423d60
   ```
2. Apply the patch (Git Bash on Windows):
   ```bash
   git apply --whitespace=nowarn authentic-launcher.patch
   ```
3. Build:
   ```bash
   ./gradlew :app_pojavlauncher:assembleDebug        # gradlew.bat on Windows
   ```
   The APK appears in `app_pojavlauncher/build/outputs/apk/debug/`. Install it on your phone. It shows up as **Authentic Launcher (Debug)** with the package ID `com.authentic.launcher.debug`, so it can be installed next to Amethyst.

If Gradle reports that the language list is missing, run `scripts/languagelist_updater.sh` (`.bat` on Windows) once, as in Amethyst's README.

## Play

1. Sign in with your Microsoft account (the account must own Minecraft: Java Edition).
2. Create a profile for a vanilla version such as **b1.7.3** and press Play.
3. The game opens on its own title screen. The log line `Authentic launch for b1.7.3` confirms which path was used.

Settings → Controls → **Alpha & Beta** has two options:
- **Authentic launch:** turn it off to go back to the classic applet launch.
- **Controller look:** Vanilla (default), Subtle prompts, or Xbox 360 Edition prompts.

Modded Alpha/Beta profiles (Babric and similar) always use the classic launch.

## Controller

| In game | | In menus and inventories | |
|---|---|---|---|
| Left stick | Move | Left stick / D-pad | Jump between buttons and slots (b1.7.3) |
| Right stick | Look | Right stick | Free pointer |
| A | Jump | A | Click / pick up |
| B | Drop item | X | Right click / pick up half |
| X or Y | Inventory | Y | Shift-click (quick move) |
| RT | Mine / attack | B or Start | Back / close |
| LT | Use / place | LB / RB | Scroll |
| RB / LB, D-pad ← → | Hotbar | | |
| Right stick click | Sneak (toggle) | | |
| Back | Camera (F5) | | |
| D-pad ↑ | Hide HUD (F1) | | |
| D-pad ↓ | Prompts on/off | | |
| Start | Pause | | |

Look speed follows the game's own **Sensitivity** option. Touch controls and a Bluetooth keyboard or mouse keep working as in Amethyst.

On versions other than b1.7.3, the left stick moves the pointer as well, because button positions are only mapped for b1.7.3 so far. Adding another version means adding one row to `MAPPINGS` in `authentic_runtime/.../GameAccess.java`.

## How it works

- **`authentic_runtime/`**: the jar that runs inside the game's JVM. It is built as an Amethyst component and unpacked to `games/.../authentic_runtime/`.
  - `JarRemapper`: copies the client jar and rewrites only the class-file constant pools, `org/lwjgl/` → `betacompat/lwjgl/`. All code is copied byte for byte.
  - `betacompat/lwjgl/*`: the LWJGL 2 API these versions call (Display, Keyboard, Mouse, GL11, AL10…), implemented on the launcher's LWJGL 3 and GLFW.
  - `AuthenticMain`: finds the game's constructor, game-folder field and session class by their shape, since obfuscated names differ per version. It generates the window-less `Minecraft` subclass and runs the game.
  - `XboxController` / `XboxOverlay`: switch Amethyst into direct gamepad input (so its own stick-to-mouse emulation turns off), then press the same keys and mouse buttons a PC player would, and draw the chosen look.
- **`AuthenticLaunch.java`** (app): decides when to use this path and builds the classpath (runtime + LWJGL 3.3.3, no LWJGLX, no client jar), arguments and JVM options. `Tools.launchMinecraft` calls it.

The runtime is shared with the Minecraft Beta for Xbox project.

## What has been tested

On a PC, against the real b1.7.3 jar:

- The runtime compiles as Java 8 against Amethyst's own bundled LWJGL 3.3.3 jars. All 140 LWJGL calls it makes exist in them.
- After remapping, all 161 LWJGL references in b1.7.3 resolve to the compatibility layer, and none are left over.
- The real game was run headless with a scripted controller, twice. As b1.7.3, it went from the title screen through world creation into the game using menu snapping. It then walked, turned, used the inventory with slot hopping, and opened and closed the pause menu. Run as an unknown version, the generic discovery and free pointer did the same.

**Not tested:** running on an Android device (rendering through Amethyst's GL layer, sound, touch alongside the pad), Alpha and other Beta versions on real jars, and the Gradle/Android build itself. The new Android code was only type-checked against stand-ins.

## Known limits

- No on-screen keyboard inside the game yet. World names default to "New World"; signs need the touch keyboard from Amethyst's controls or a Bluetooth keyboard.
- Beta multiplayer servers in online mode can't verify you, because Mojang's legacy session server is gone. Singleplayer and offline-mode servers work.
- Skins come from a retired Mojang server, so everyone is Steve.
- Classic, Indev, Infdev and pre-classic versions use the classic launch path, because they have no `Canvas` constructor to start from.

## License

Amethyst is LGPL-3.0, and so is this fork. If you publish the app, publish its source and keep the credits to Amethyst, PojavLauncher and their dependencies (see `README.md`). Minecraft itself is downloaded from Mojang at runtime with your own account and is not part of this project.
