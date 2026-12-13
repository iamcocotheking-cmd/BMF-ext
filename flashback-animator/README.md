# Flashback Animator 1.0.0 (not yet built or run in game)

A client-side Fabric add-on that keyframes individual player body parts inside Flashback replays.
Target: Minecraft 1.21.11, Java 21, Flashback 0.39.10, Fabric API 0.140.2+1.21.11, Fabric Loader 0.18.2+.

## Status: read this first

**There is no JAR yet.** The environment this was written in refuses connections to Fabric's Maven server,
Mojang's download servers and Modrinth, so Gradle cannot build it there.

| What | How it was checked |
|---|---|
| Keyframes, interpolation, undo, copy/paste, save/load | Compiled; 14 unit tests pass |
| Editor panel (clicks, drags, typing, scrubbing, player switching) | Run in the real ImGui library from Flashback's repository with a fake replay; 29 scripted checks and random-input runs at four sizes |
| Flashback classes, methods and hook targets | Read in Flashback's source at 0.39.10 (commit 3b31c5f) |
| Game-side code and mixins | Type-checked against hand-written stand-in classes only |
| Gradle build, mod loading, model rendering, replay playback/seeking/speed, export, docking inside Flashback | **Not tested** |

Expect that the first real build or launch may need small fixes.

## Build the JAR

### Option A: on GitHub (nothing to install)
1. Create a repository on github.com and upload the **contents** of this folder (the folder that holds `build.gradle`
   must be the repository root).
2. Check that `.github/workflows/build.yml` was uploaded. Browser uploads can skip dot-folders; if it is missing,
   use *Add file > Create new file*, type that path as the name and paste the file's contents.
3. Open the **Actions** tab, pick **Build mod**, and run it (it also runs on each push).
4. Download the `flashback-animator-jar` artifact. Use `flashback-animator-1.0.0.jar`, not the `-sources` one if present.
5. If it fails, download the `build-log` artifact and share the errors.

### Option B: on your computer (JDK 21)
```
python3 tools/fetch-flashback.py      # downloads Flashback into libs/, for compiling only
./gradlew build                       # Windows: gradlew.bat build
```
Without Python, download Flashback 0.39.10 for 1.21.11 from Modrinth and save it as `libs/flashback-0.39.10.jar`.
The JAR appears in `build/libs/`.

## Install
Put these in `.minecraft/mods` of a Fabric 1.21.11 profile: Fabric API, Flashback 0.39.10, and the built JAR.
Flashback is not bundled.

## Use
1. Open a replay. Click **Animator** at the end of Flashback's menu bar, press **F8** (rebindable under Controls),
   or right-click a player and choose **Animate this player**.
2. Pick the player, then a body part.
3. Pause, move the playhead, change position/rotation/scale. With **Auto-key** on, that writes a keyframe.
4. Move to another time, change again, press Play.

The window can be dragged, resized or docked beside Flashback's panels.

Shortcuts, while the animator window has focus: `K` add key, `Delete` remove, `Ctrl+C`/`Ctrl+V` copy/paste,
`Ctrl+B` duplicate to playhead, `Ctrl+Z`/`Ctrl+Y` undo/redo, arrows step 1 tick (Ctrl: 5).
Timeline: drag the ruler to scrub, drag diamonds to move, Ctrl/Shift-click or box-drag to multi-select,
double-click a diamond to jump to it, wheel to zoom, Shift+wheel to scroll, wheel over part names to scroll rows.

## First-launch checklist
1. Game reaches the title screen with all three mods.
2. A replay shows the **Animator** menu entry and Flashback's own panels look unchanged.
3. Rotate Head and Right Arm: only the chosen player moves; armour and skin layers follow.
4. Play, seek backward and forward, change playback speed.
5. Delete a body keyframe while a camera keyframe is selected in Flashback: the camera keyframe stays.
6. Close the animator, leave the replay, reopen it: keyframes return.
7. Export a short video and check the pose is in it.

## Features
* Six body parts and six skin overlays, each with its own track: position, rotation, scale
* Add, delete, move, duplicate, copy/paste, multi-select; undo/redo (200 steps)
* Linear, Smooth, Ease In, Ease Out, Ease In-Out, Cubic, Hold; short-way or full-turn rotation
* Per track: mute, add-to or replace recorded motion. Per player: enable, hold pose outside keys
* Follows Flashback's clock, including its video export; no playback engine of its own
* Players identified by UUID; absent players keep their data
* Autosave with backup; animation library for reuse across players and replays

## Known limitations
* No JAR and no in-game testing yet (see Status).
* Parts move independently, as in the vanilla model: bending the body does not carry head or arms with it.
  There is no whole-player move, elbows, knees or inverse kinematics.
* Capes, elytra and first-person arms are not specifically handled.
* Held items and armour are expected to follow their parts, but this is unverified.
* Large offsets may be culled when the player's original box is off screen.
* Other player-animation mods may override or stack with these poses.
* Animator undo history is separate from Flashback's and is cleared on leaving a replay.
* Keyframes sit at whole ticks. Replay data is keyed to Flashback's replay id, so a re-encoded or merged
  replay with a new id will not pick up old animations (use the library).
* The toggle key only works inside the editor for letters, digits and F1-F12.
* The UI is English only. Flashback versions other than 0.39.10 are refused.

## Code layout
| Package | Contents |
|---|---|
| `core` | Data model, interpolator, `AnimationDataManager`, `AnimationStorage`. No Minecraft types. |
| `ui` | `AnimationEditorPanel`, `AnimationTimeline`, `TransformEditor`. ImGui only; talks to the game through `EditorHost`. |
| `client` | `PlayerAnimationController`, `BodyPartController`, `ReplayTimeSynchronizer`, `ReplayPlayerSelector`. |
| `mixin` | The hooks below. |

The editor is an ImGui window rather than a Minecraft `Screen`, because Flashback's editor is ImGui.

## Mixins
Flashback has no public extension API that this add-on could use, so:

| Mixin | Purpose |
|---|---|
| `AvatarRenderStateMixin` | Carry one player's pose on its render state |
| `AvatarRendererMixin` | Sample the pose when the state is extracted |
| `HumanoidModelMixin` | Apply base parts and hat (also reaches armour models); restore before reuse |
| `PlayerModelMixin` | Apply jacket, sleeves, pants |
| `ReplayUIMixin` | Draw the window inside Flashback's ImGui frame |
| `MainMenuBarMixin` | Add the menu entry |
| `TimelineWindowMixin` | Pause Flashback's timeline shortcuts while the animator has focus |
| `SelectedEntityPopupMixin` | Add "Animate this player" |

No Flashback source is copied into this project and its JAR is not redistributed.
The "Actors" repository named in the brief could not be cloned, so nothing is based on it.
The license field is `All-Rights-Reserved`; change it in `fabric.mod.json` if you want to publish openly.
