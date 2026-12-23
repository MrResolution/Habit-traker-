"""
Draws the 3x3 template for replacement parts: the app's real head in every cell, on
green, so new hair and beards are drawn in place. Cells 7-9 wear a plain white hat.

usage: python3 make_fit_template.py <layers_dir> <out.png>
"""
import sys

import numpy as np
from PIL import Image

D, OUT = sys.argv[1], sys.argv[2]
SIZE, CELL = 2048, 682
SKIN = (244, 114, 114)
NECK_END = 0.87      # cut the neck here so every cell keeps an empty margin


def layer(name, tint=None, flat=None):
    a = np.asarray(Image.open(f"{D}/avatar_{name}.png").convert("RGBA").resize((CELL, CELL), Image.LANCZOS)).astype(float)
    if tint:
        a[..., :3] *= np.array(tint) / 255
    if flat:
        a[..., :3] = flat
    return a


head = layer("head_1", tint=SKIN)
head[int(CELL * NECK_END):, :, 3] = 0
sheet = Image.new("RGBA", (SIZE, SIZE), (0, 255, 0, 255))
for i in range(9):
    parts = [head]
    if i == 5:
        parts.append(layer("mouth_1"))
    if i >= 6:
        parts.append(layer("headwear_2", flat=(255, 255, 255)))
    for p in parts:
        sheet.alpha_composite(Image.fromarray(p.clip(0, 255).astype(np.uint8), "RGBA"), (i % 3 * CELL + 1, i // 3 * CELL + 1))
sheet.convert("RGB").save(OUT)
