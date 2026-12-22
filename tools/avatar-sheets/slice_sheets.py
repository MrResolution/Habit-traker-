"""
Cuts Antigravity's avatar sprite sheets into the separate 1024x1024 layer files
the app loads (res/drawable-nodpi/avatar_*.png).

For every cell it:
  1. removes the flat green background (and the faint head/body guide if copied),
  2. turns hair/beard/outfit layers into greyscale (the app tints them),
  3. snaps the part onto the exact spot the current layer occupies (bounding box
     fit), so small drift or scale errors from the image generator are corrected,
  4. writes avatar_<name>.png into the output folder.

usage:
  python3 -I slice_sheets.py <sheets_dir> <reference_layers_dir> <out_dir> [--no-snap]

<sheets_dir> holds hair.png, face.png, outfits.png, accessories.png (any subset).
<reference_layers_dir> is res/drawable-nodpi (used for positions when snapping).
"""
import os
import sys

import numpy as np
from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from sheets import SHEETS, is_greyscale  # noqa: E402

LAYER = 1024
MIN_PIXELS = 400        # fewer opaque pixels than this in a cell = treat as empty


def key_out(cell):
    """RGBA cell with green background (incl. light-green guide) made transparent."""
    a = np.asarray(cell.convert("RGB")).astype(np.float32)
    r, g, b = a[..., 0], a[..., 1], a[..., 2]
    greenness = g - np.maximum(r, b)              # 255 on pure key, ~0 on greys
    alpha = np.clip((90 - greenness) / 50, 0, 1)   # soft edge between 40 and 90
    # despill: edge pixels keep no more green than their other channels
    g = np.where(greenness > 0, np.maximum(r, b), g)
    out = np.dstack([r, g, b, alpha * 255]).astype(np.uint8)
    return Image.fromarray(out, "RGBA")


def to_grey(img):
    a = img.getchannel("A")
    grey = img.convert("L")
    out = Image.merge("RGBA", (grey, grey, grey, a))
    return out


def bbox(img, threshold=128):
    return img.getchannel("A").point(lambda v: 255 if v >= threshold else 0).getbbox()


def place(part, ref_box):
    """Scale/translate the part so its bounding box matches ref_box on a 1024 canvas."""
    box = bbox(part)
    crop = part.crop(box)
    pw, ph = crop.size
    rw, rh = ref_box[2] - ref_box[0], ref_box[3] - ref_box[1]
    scale = (rw / pw + rh / ph) / 2           # uniform: keep the artist's proportions
    w, h = max(1, round(pw * scale)), max(1, round(ph * scale))
    crop = crop.resize((w, h), Image.LANCZOS)
    cx, cy = (ref_box[0] + ref_box[2]) / 2, (ref_box[1] + ref_box[3]) / 2
    canvas = Image.new("RGBA", (LAYER, LAYER), (0, 0, 0, 0))
    canvas.alpha_composite(crop, (round(cx - w / 2), round(cy - h / 2)))
    return canvas


def main():
    args = [a for a in sys.argv[1:] if not a.startswith("--")]
    snap = "--no-snap" not in sys.argv
    sheets_dir, ref_dir, out_dir = args
    os.makedirs(out_dir, exist_ok=True)
    written, skipped = [], []
    for sheet, (cols, rows, names) in SHEETS.items():
        path = os.path.join(sheets_dir, f"{sheet}.png")
        if not os.path.exists(path):
            continue
        img = Image.open(path).convert("RGB")
        cw, ch = img.width / cols, img.height / rows     # tolerate sheets at any size
        for i, name in enumerate(names):
            if not name:
                continue
            x, y = (i % cols) * cw, (i // cols) * ch
            inset = 0.012 * cw                               # drop grid lines and labels at the edge
            cell = img.crop((round(x + inset), round(y + inset * 3), round(x + cw - inset), round(y + ch - inset)))
            # put the inset cell back in full-cell coordinates, then scale to the layer canvas
            full = Image.new("RGB", (round(cw), round(ch)), (0, 255, 0))
            full.paste(cell, (round(inset), round(inset * 3)))
            part = key_out(full).resize((LAYER, LAYER), Image.LANCZOS)
            if np.count_nonzero(np.asarray(part.getchannel("A")) > 128) < MIN_PIXELS:
                skipped.append(f"{name} (empty cell)")
                continue
            if is_greyscale(name):
                part = to_grey(part)
            ref_path = os.path.join(ref_dir, name + ".png")
            if snap and os.path.exists(ref_path):
                part = place(part, bbox(Image.open(ref_path).convert("RGBA")))
            part.save(os.path.join(out_dir, name + ".png"), optimize=True)
            written.append(name)
    print(f"wrote {len(written)} layers to {out_dir}")
    for s in skipped:
        print("skipped", s)


if __name__ == "__main__":
    main()
