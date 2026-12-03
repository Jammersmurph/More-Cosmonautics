# Astronautics camera investigation

Reference: [encdata/Astronautics](https://github.com/encdata/Astronautics), inspected
at commit `ddc2bf593ac9328af0ed0a464684dfd1363784cf`.

## What the source actually does

- [`ZeroGOrientation`](https://github.com/encdata/Astronautics/blob/ddc2bf593ac9328af0ed0a464684dfd1363784cf/src/main/java/com/encdata/astronautics/client/ZeroGOrientation.java)
  maintains a quaternion. Mouse yaw/pitch rotate about the current local axes;
  there is no manual roll input in that path. The resulting forward vector is
  converted back to ordinary player yaw/pitch, with residual twist rendered as roll.
- `SpaceFloatingTurnMixin` intercepts mouse turning for the local floating player.
- `SpaceFloatingPoseMixin` makes the player use the swimming pose.
- `SpaceFloatingCrawlMixin` prevents that visual/physical pose from triggering
  ordinary ground-crawl input slowdown.
- `SpaceFloatingRenderMixin` renders a prone body using the full orientation,
  pivoting about the collision-box center rather than applying ordinary upright
  player rotation. Vanilla supplies the swimming model animation.
- Remote orientations are networked and smoothed, separately from movement.
- `CameraSyncFloat` temporarily suppresses ACS' usual deck camera while floating.
  `PlayerTiltFloat` supplies an identity tilt so deck orientation isn't applied
  again over the independently oriented swimming renderer.

## Implementation here

We use independently written quaternion math, swimming pose, centered anatomical
basis rendering, and view-only networking to achieve the same kind of behavior.
No Astronautics implementation or assets are copied into this repository.
Its PolyForm Shield license includes noncompete restrictions; source visibility
alone is not treated as permission to transplant its implementation.

There are deliberately no added roll/reset keys or custom limb keyframes.
Cosmonautics' native `travel`, key input, jump/sneak and equipment handling remain
active. The previous custom acceleration/camera-relative movement prototype has
been removed. Collision rebound and artificial gravity are separate features.

For ACS we use a narrow public tilt source rather than globally suppressing its
ray/synchronization machinery. The tilt preserves vanilla gaze direction, and an
eye offset keeps the swimming eye in its vanilla location while the picture rolls.
Player Tilt receives an identity source while floating; body orientation is drawn
once by our renderer. These API-level differences must be checked in-game,
particularly near walls, in third person and when returning to a tilted deck.

Automated tests establish math properties, not visual parity or integration
correctness. Only singleplayer is currently authorized for local testing.
