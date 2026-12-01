# IntentPay app icon: design brief and generation prompts

Written against Apple's HIG app-icon guidance (`app-icons.md`): one simple idea, a minimal number of
filled shapes, a plain background, no text, no baked-in effects, square unmasked layers, content centred.
**Status:** the mark in this brief has been drawn as vector layers and is in the app. Sources and 1024 px
renders are in `docs/logo/` (`intentpay-icon.svg/png`, `intentpay-icon-light.svg/png`, the four layer SVGs and
`mono.svg`). In the app it is `res/drawable/ic_launcher_foreground.xml` (colour layers),
`ic_launcher_monochrome.xml` (themed icons), `ic_launcher_background.xml` and `ic_stat_mark.xml`
(notifications), and the splash draws the same icon tile. In the final drawing the bowl sits underneath the
stem as a muted sage, so the two shapes read as two layers by tone rather than by an overlap tint. The rest
of this document is the brief it was drawn from, and the prompts remain useful for exploring alternatives.

## 1. The idea

IntentPay's whole point is the pause between paying and forgetting: it catches a UPI payment and asks
"what was this for". The icon should say **a payment, noticed**.

Concept: a bold, geometric **P**, built from two overlapping filled shapes.

- A solid vertical **stem** (the payment, the fact).
- A rounded **bowl** that overlaps the stem, drawn as a slightly translucent sage shape (the reflection,
  the "why").
- A single small **dot** inside the bowl's counter: the app's signature detail, the same sage dot that
  marks every auto-detected payment in the UI. It is the one bright accent.

Three shapes, no outlines, no letters other than the P form itself, no rupee symbol, no coin or wallet.

## 2. Palette (matches the app)

| Role | Hex |
|---|---|
| Background, default | `#1C1C1E` (graphite), optionally a very gentle tonal ramp to `#000000` toward the bottom |
| Stem | `#B8D4A4` (sage), fully opaque |
| Bowl | `#B8D4A4` at about 60 to 70% opacity so it reads as layered over the stem |
| Dot | `#F2F2F7` (off white) or `#B8D4A4`; pick one, keep it solid |
| Light-appearance variant | background `#F4F4F2`, shapes `#4F7046` |

One accent only. No hue gradients, no second colour.

## 3. Production rules (Apple, adapted for Android)

- Canvas **1024 x 1024 px**, square, **no rounded corners, no border, no pre-applied mask**. The system
  masks it.
- **Layers, not a flat image:** (1) background, (2) stem, (3) bowl, (4) dot. Foreground layers on a
  transparent canvas, background full-bleed and opaque.
- **Clearly defined edges**: no feathering, blur or soft glow on foreground shapes.
- **Let the system add effects**: no drop shadows, specular highlights, bevels, glass, glow or inner shadows.
- Keep the mark **centred** and inside the central safe zone: about **61% of the canvas** (the 66 dp circle
  inside the 108 dp Android adaptive canvas). Nothing important near the edges.
- Avoid very thin strokes; the stem and bowl walls should each be at least about 8% of the canvas width so the
  icon survives at 48 px.
- **Appearances:** same features in every variant. Default (graphite), dark (same), and a **monochrome**
  version (the same three shapes in one colour on transparent) for Android 13+ themed icons and iOS tinted.
- Deliver **SVG layers** plus a flattened 1024 px PNG in sRGB (and Display P3 if available).

## 4. Prompt for an image generator (copy this)

> A minimal app icon, 1024 by 1024, flat vector illustration, front view, perfectly centred. The subject
> is a bold geometric capital letter P built from two overlapping solid shapes: a tall rounded vertical stem
> in soft sage green (#B8D4A4), and a rounded bowl that overlaps the stem in the same sage green at about 65%
> opacity so the overlap reads as a darker layered area. Inside the bowl's empty counter sits one small solid
> off-white circle (#F2F2F7), the only bright accent. Background: a plain solid deep graphite (#1C1C1E),
> square, full bleed, with no border and no rounded corners. Clean crisp edges, generous empty space around
> the mark, the mark occupies the central 60% of the canvas. Calm, precise, quiet, trustworthy. Style:
> Apple-style flat iconography, two or three shapes only, no outlines.

**Negative prompt:** text, extra letters, words, rupee symbol, coin, wallet, credit card, robot, sparkle,
AI glow, neon, glass, glossy, 3D, bevel, emboss, drop shadow, inner shadow, lens flare, blur, gradient between
hues, rainbow, purple, blue, photo, texture, noise, thin lines, outlines, border, rounded-corner frame, mockup,
phone, hand.

Generator settings that help: square aspect (`--ar 1:1`), low stylisation / raw style, vector or flat
illustration mode, and a fixed seed once a direction is chosen. Generate 8 to 12 options, pick one, then
**redraw it as clean vector shapes** in Figma or Icon Composer rather than shipping the raster output.

## 5. Variation prompts (explore, then choose one)

1. **Pause mark.** Replace the P with two short, equal, rounded vertical bars (a pause symbol) in sage, the
   right bar at 65% opacity, and one off-white dot above the gap between them. Same background and rules.
2. **Question ring.** A thick open ring (about 300 degrees) in sage with a small solid off-white dot sitting in
   the opening, suggesting "what was this for" without using a question mark. Same background and rules.
3. **Stacked receipt.** Two overlapping rounded rectangles, the back one solid sage, the front one sage at 60%
   opacity, offset diagonally, with one off-white dot at the front rectangle's top-left. Same background and
   rules.

## 6. Handing it to the app

To replace the mark, edit `res/drawable/ic_launcher_foreground.xml` (colour layers),
`ic_launcher_monochrome.xml` (single-colour themed-icon layer), `ic_launcher_background.xml` and `ic_stat_mark.xml`
(white notification mark, no fine detail at 24 dp). Keep the foreground inside the 66 dp safe zone. The in-app
splash draws `ic_launcher_foreground` on a graphite tile, so it follows the launcher icon automatically.
