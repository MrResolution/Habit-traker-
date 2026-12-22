"""
Builds the reference sheets Antigravity redraws: every cell shows the current
layer (in place on a faint head + body guide) on the flat green key colour.

usage: python3 -I make_templates.py <layers_dir> <out_dir>
"""
import os
import sys

from PIL import Image, ImageDraw

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from sheets import CELL, KEY, SHEETS  # noqa: E402

src, out = sys.argv[1], sys.argv[2]
os.makedirs(out, exist_ok=True)


def layer(name):
    return Image.open(os.path.join(src, name + ".png")).convert("RGBA").resize((CELL, CELL), Image.LANCZOS)


def ghost():
    """Faint outline of head + body so the artist sees where each part sits."""
    g = Image.new("RGBA", (CELL, CELL), (0, 0, 0, 0))
    for n in ("avatar_body_1", "avatar_head_1"):
        a = layer(n).getchannel("A")
        tint = Image.new("RGBA", (CELL, CELL), (255, 255, 255, 0))
        tint.putalpha(a.point(lambda v: v * 70 // 255))
        g.alpha_composite(tint)
    return g


guide = ghost()
for sheet, (cols, rows, names) in SHEETS.items():
    img = Image.new("RGBA", (cols * CELL, rows * CELL), KEY + (255,))
    d = ImageDraw.Draw(img)
    for i, name in enumerate(names):
        x, y = (i % cols) * CELL, (i // cols) * CELL
        if name:
            img.alpha_composite(guide, (x, y))
            img.alpha_composite(layer(name), (x, y))
            d.text((x + 10, y + 8), name.replace("avatar_", ""), fill=(0, 90, 0))
    for c in range(1, cols):
        d.line([(c * CELL, 0), (c * CELL, rows * CELL)], fill=(0, 150, 0), width=2)
    for r in range(1, rows):
        d.line([(0, r * CELL), (cols * CELL, r * CELL)], fill=(0, 150, 0), width=2)
    img.convert("RGB").save(os.path.join(out, f"template_{sheet}.png"))
    print("wrote", f"template_{sheet}.png", img.size)
