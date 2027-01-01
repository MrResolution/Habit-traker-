"""Stacks built layers the way the app does. usage: preview.py <layers_dir> <out.png> [set]"""
import os
import sys

import numpy as np
from PIL import Image, ImageDraw

D, OUT = sys.argv[1], sys.argv[2]
C = 512
_c = {}


def L(name, tint=None):
    if (name, tint) not in _c:
        p = f"{D}/avatar_{name}.png"
        if not os.path.exists(p):
            return None
        im = np.asarray(Image.open(p).resize((C, C), Image.LANCZOS)).astype(np.float32)
        if tint:
            im = im * np.array([*[int(tint[i:i + 2], 16) / 255 for i in (1, 3, 5)], 1])
        _c[name, tint] = Image.fromarray(im.astype(np.uint8), "RGBA")
    return _c[name, tint]


def avatar(head=1, eyes=1, brows=1, mouth=1, hair=0, beard=0, outfit=1, wear=0, acc=0,
           skin="#F47272", hc="#28213F", oc="#257E7E", bg="#FFC9AD", big=False, closed=False):
    im = Image.new("RGBA", (C, C), bg)
    def put(n, t=None):
        l = L(n, t)
        if l is not None:
            im.alpha_composite(l)
    hat = "_hat" if wear in (1, 2) else ""
    if wear != 3: put(f"hair_back_{hair}{hat}", hc)
    put(f"head_{head}", skin); put(f"facial_hair_{beard}", hc)
    put("mouth_big" if big else f"mouth_{mouth}")
    put(f"eyes_{eyes}_{'closed' if closed else 'open'}"); put(f"brows_{brows}", hc)
    if wear != 3: put(f"hair_front_{hair}{hat}", hc); put(f"headwear_{wear}")
    put(f"accessory_{acc}") if wear != 3 or acc < 3 else None
    put(f"outfit_{outfit}", oc); put(f"outfit_{outfit}_trim")
    if wear == 3: put("headwear_3")
    m = Image.new("L", (C, C), 0); ImageDraw.Draw(m).ellipse([0, 0, C - 1, C - 1], fill=255)
    r = Image.new("RGBA", (C, C), "white"); r.paste(im, (0, 0), m)
    return r


def sheet(items, cols, s=330):
    im = Image.new("RGB", (cols * s, -(-len(items) // cols) * s), "white")
    for i, k in enumerate(items):
        im.paste(avatar(**k).resize((s, s), Image.LANCZOS).convert("RGB"), (i % cols * s, i // cols * s))
    im.save(OUT)


if __name__ == "__main__":
    which = sys.argv[3] if len(sys.argv) > 3 else "hair"
    if which == "hair":
        sheet([dict(head=h, hair=n, hc="#7E4E18") for h in (1, 2, 3) for n in range(0, 9)], 9, 210)
    elif which == "big":
        sheet([dict(hair=n, hc="#7E4E18") for n in range(1, 9)], 4, 480)
    elif which == "fit":
        sheet([dict(head=h, outfit=n, skin="#A26042", hair=(0, 7, 5)[h - 1], beard=(1, 2, 1)[h - 1], big=h == 1) for h in (1, 2, 3) for n in range(1, 7)]
              + [dict(head=h, wear=w, hair=k, oc="#7C4DFF") for h, k in ((1, 0), (1, 4), (1, 1), (1, 2), (2, 3), (2, 8), (3, 4), (3, 5)) for w in (1, 2)], 6, 320)
    elif which == "rest":
        sheet([dict(outfit=n, hair=7, mouth=1 + n % 4) for n in range(1, 7)]
              + [dict(beard=1, hair=5), dict(beard=2, hair=2, mouth=2), dict(wear=1, hair=7, beard=2), dict(wear=2, hair=8), dict(wear=3),
                 dict(wear=1, hair=6), dict(acc=1, hair=2), dict(acc=2, hair=6), dict(acc=3, hair=3), dict(hair=4, eyes=2, brows=2, closed=True),
                 dict(big=True, hair=6), dict(wear=3, head=3, outfit=4)], 6, 320)
