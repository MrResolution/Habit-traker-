# Avatar art

Avatars are stacks of transparent 640x640 PNG layers in `app/src/main/res/drawable-nodpi/`,
in the flat, outline-free, three-quarter style of the classic avatars (`av1` to `av9`,
collected in `docs/avatar-reference/style_reference.png`). The app finds layers by name
and counts them, so numbers start at 1 and must not skip.

| Part | Files | Colour |
|---|---|---|
| Head and neck | `avatar_head_N` | skin tint |
| Eyes | `avatar_eyes_N_open`, `avatar_eyes_N_closed` | as drawn |
| Eyebrows | `avatar_brows_N` | hair tint |
| Mouth | `avatar_mouth_N`, plus one shared `avatar_mouth_big` for celebrating | as drawn |
| Hair | `avatar_hair_front_N`, optional `avatar_hair_back_N` behind the head | hair tint |
| Hair under a hat | `avatar_hair_front_N_hat`, `avatar_hair_back_N_hat` | hair tint |
| Beard | `avatar_facial_hair_N` | hair tint |
| Clothes | `avatar_outfit_N`, optional `avatar_outfit_N_trim` for fixed-colour parts | outfit tint / as drawn |
| Headwear | `avatar_headwear_N`: 1 cap, 2 beanie, 3 headscarf | as drawn |
| Extras | `avatar_accessory_N`: 1 glasses, 2 sunglasses, 3 and up earrings | as drawn |

Tinted layers are multipliers: white shows the chosen colour as is, darker values shade it.

Special cases in `AnimatedAvatar.kt`:
- The headscarf hides hair and earrings and drapes over the clothes.
- With a cap or beanie on, each hairstyle switches to its `_hat` version.
- All heads share the same ear and neck line, so hair fits every face.

The layers are generated, not hand-edited. See `tools/avatar-sheets/README.md`.
