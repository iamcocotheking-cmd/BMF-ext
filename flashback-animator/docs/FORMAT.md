# Animation data format (version 1)

Files live in `.minecraft/config/flashback_animator/`. Flashback's replay files are never opened for writing.

| Path | Contents |
|---|---|
| `projects/<replay-uuid>.json` | Everything animated in one replay. The UUID is Flashback's `replayIdentifier`. |
| `projects/<replay-uuid>.json.bak` | The previous save. |
| `projects/*.damaged-<time>` | An unreadable file, set aside instead of overwritten. |
| `library/<name>.json` | One player's animation, exported for reuse. |

## Project file

```json
{
  "format": "flashback-animator/project",
  "version": 1,
  "replay": { "id": "0b0e...-uuid", "name": "My Replay" },
  "createdMillis": 1796700000000,
  "modifiedMillis": 1796700100000,
  "players": [
    {
      "uuid": "player-uuid",
      "name": "Alice",
      "enabled": true,
      "holdOutsideRange": true,
      "tracks": {
        "head": {
          "enabled": true,
          "blend": "add",
          "keyframes": [
            {
              "tick": 100,
              "position": [0.0, 0.0, 0.0],
              "rotation": [0.0, -35.0, 0.0],
              "scale": [1.0, 1.0, 1.0],
              "interpolation": "smooth",
              "shortestRotation": true
            }
          ]
        }
      }
    }
  ]
}
```

## Library file

```json
{ "format": "flashback-animator/animation", "version": 1, "animation": { "name": "...", "enabled": true, "holdOutsideRange": true, "tracks": {} } }
```

Importing shifts the earliest keyframe to the playhead and replaces the selected player's animation (undoable).

## Fields

* **Track ids:** `head`, `body`, `left_arm`, `right_arm`, `left_leg`, `right_leg`, `hat`, `jacket`,
  `left_sleeve`, `right_sleeve`, `left_pants`, `right_pants`. Unknown ids are ignored.
* **tick:** absolute replay tick (20 per second of recording).
* **position:** model pixels (1/16 block). +X is the player's left, +Y up, +Z backward. Limit ±512.
* **rotation:** degrees about the model part's X, Y and Z axes. Limit ±36000.
* **scale:** multiplier, limited to 0.01 - 10.
* **blend:** `add` (offset on top of recorded motion) or `replace` (offset from the default pose).
* **interpolation:** applies from this keyframe to the next: `linear`, `smooth`, `ease_in`, `ease_out`,
  `ease_in_out`, `cubic` (Catmull-Rom spline), `hold`.
* **shortestRotation:** if true, rotate the short way to the next keyframe; if false, keep full turns.

A file with a higher `version` is opened read-only and never overwritten.
