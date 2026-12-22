# Avatar sprite sheets

Instead of one image generation per avatar part, Antigravity draws a few big
sheets. Each sheet is a grid of 512×512 cells, and each cell is one layer's
1024×1024 canvas at half size.

| Sheet | Grid | Cells (reading order) |
|---|---|---|
| `hair.png` | 4×4 (2048×2048) | hair_front_1 … 10, hair_back_6, 7, 9 |
| `face.png` | 3×3 (1536×1536) | facial_hair_1 … 4, mouth_5, mouth_5_big, mouth_6, mouth_6_big |
| `outfits.png` | 3×3 (1536×1536) | outfit_1 … 8 |
| `accessories.png` | 3×2 (1536×1024) | accessory_1 … 6 |

The layout lives in `sheets.py`.

```bash
# 1. reference sheets for the artist (current layers on a faint head/body guide, on green)
python3 -I tools/avatar-sheets/make_templates.py app/src/main/res/drawable-nodpi avatar_art_staging/sheets

# 2. the artist saves hair.png / face.png / outfits.png / accessories.png into avatar_art_staging/sheets/

# 3. cut them into layer files, snapped to each current layer's position
python3 -I tools/avatar-sheets/slice_sheets.py avatar_art_staging/sheets app/src/main/res/drawable-nodpi avatar_art_staging/sliced
```

Check `avatar_art_staging/sliced/`, then copy the files you like into
`app/src/main/res/drawable-nodpi/`. A missing sheet or an empty cell keeps the current layer.
