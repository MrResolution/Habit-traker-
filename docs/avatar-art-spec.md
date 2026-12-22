# Avatar art spec (for Antigravity)

The app builds each avatar by stacking transparent PNG layers on top of each other,
then recolours and animates them in code. Every file must follow this spec exactly,
or the layers will not line up.

## Copy-paste prompt for Antigravity

> Create a set of layered 2D avatar parts for a friendly, modern habit-tracker app.
> Style: clean flat vector cartoon, soft shading, rounded shapes, friendly and
> inclusive, consistent line weight, same art style for every part. Human characters,
> head-and-shoulders bust, facing the viewer.
>
> **Every file:** 1024×1024 px PNG with a fully transparent background, containing
> only that one part, drawn in its exact position on the shared canvas (do not crop,
> centre or scale individual parts). All parts must line up when stacked.
>
> **Shared canvas layout (all files):**
> - Head centre at (512, 430). Face about 420 px wide, 480 px tall incl. chin.
> - Neck base (head rotation pivot) at (512, 720).
> - Shoulders run off the bottom edge of the canvas (bust bottom = y 1024).
> - Keep everything inside x 80–944 and y 40–1024 so it fits in a circle crop.
>
> **Greyscale layers** (the app tints them to the chosen skin, hair or outfit
> colour): draw them only in neutral greys, the main fill almost white (#F0F0F0),
> shading in mid greys, outlines darker grey. No colour at all. These are: head,
> body, brows, hair, facial hair, outfits.
>
> **Colour layers** keep their real colours: eyes, mouths, accessories.
>
> Then produce the files listed below, named exactly as shown.

## File list

Put every file in `app/src/main/res/drawable-nodpi/`. Names are lowercase with
underscores only. Numbers start at 1 and must not skip (1, 2, 3 …). Make as many of each as
you like: the app counts them automatically.

| Part | Files | Colour | Notes |
|---|---|---|---|
| Body | `avatar_body_1.png` (more: `_2`, `_3` …) | greyscale (skin) | Neck + shoulders only, no clothes. Behind the head. |
| Head | `avatar_head_1.png` … (aim for 4) | greyscale (skin) | Face shape incl. ears and nose. **No** eyes, brows, mouth or hair. |
| Eyes | `avatar_eyes_1_open.png` + `avatar_eyes_1_closed.png` … (aim for 6 pairs) | colour | Each style needs an open frame **and** a closed (blink) frame in the same spot. |
| Brows | `avatar_brows_1.png` … (aim for 4) | greyscale (hair) | |
| Mouth | `avatar_mouth_1.png` + `avatar_mouth_1_big.png` … (aim for 6 pairs) | colour | `_big` = big open happy smile, used when celebrating. Optional; the normal one is used if missing. |
| Hair | `avatar_hair_front_1.png` … (aim for 10) | greyscale (hair) | Hair in front of / on top of the head. |
| Hair (back) | `avatar_hair_back_1.png` … | greyscale (hair) | Optional, same number as the front style it belongs to: the part of long hair that falls **behind** the head and shoulders. |
| Facial hair | `avatar_facial_hair_1.png` … (aim for 4) | greyscale (hair) | Beards, moustaches. |
| Outfit | `avatar_outfit_1.png` … (aim for 8) | greyscale (outfit) | Clothes on the shoulders; covers the bottom of the body layer. |
| Accessory | `avatar_accessory_1.png` … (aim for 6) | colour | Glasses, sunglasses, headphones, cap, beanie, earrings. On top of everything. |

"Hair style 0", "facial hair 0" and "accessory 0" mean none. Don't make a file for them.

## Stack order (bottom → top)

background colour (drawn by the app) → hair back → body → outfit → head →
facial hair → mouth → eyes → brows → hair front → accessory

## How the app animates it

- **Breathing:** body + outfit gently scale from the bottom edge.
- **Head bob and tilt:** head and everything on it rotate around the neck pivot (512, 720).
- **Hair sway:** back hair lags slightly behind the head motion.
- **Blinking:** swaps `_open` ↔ `_closed` every few seconds.
- **Celebrate:** a bounce plus `_big` mouth when you complete a habit, or tap the avatar.

So: keep the head and all face parts above y 720, and make each `_closed` eye frame sit
exactly where its `_open` frame is.
