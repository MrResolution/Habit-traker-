"""
Builds the app's avatar layers from the generated part sheets in source/.

Each part is cut from its 3x3 cell, every pixel is assigned to one of the part's
flat colours (which removes compression noise and edge fringes), and the shapes
are redrawn with smooth edges at their place on a shared 640x640 canvas.
Sheet 5 was drawn on top of the app's real head (see make_fit_template.py), so its parts
need no positioning.
Layers the app recolours are stored as "multipliers": white where the chosen
colour shows as is, darker where it is shaded.

usage: python3 build_layers.py <out_dir>
"""
import os
import sys
from concurrent.futures import ProcessPoolExecutor

import numpy as np
from PIL import Image, ImageDraw
from scipy import ndimage as ndi

HERE = os.path.dirname(os.path.abspath(__file__))
OUT, SS = 640, 3
CELL = 644.0                       # sheets are measured on a 1932-wide grid of 3x3 cells
WX, WY, W = -40.0, -75.0, 740.0    # part of head A's cell that becomes the avatar canvas

GREEN, NAVY, TEAL, YELLOW = (0, 255, 0), (40, 33, 62), (37, 126, 126), (234, 162, 30)
SKIN, SKIN_SH, NOSE, EAR = (247, 114, 114), (184, 58, 62), (105, 18, 32), (184, 58, 62)
WHITE, INK = (255, 255, 255), (28, 28, 30)

# colour sets: [(colour on the sheet, colour in the layer)]
HAIR = [(NAVY, WHITE)]
HEAD = [(SKIN, WHITE), (SKIN_SH, (190, 140, 145)), (NOSE, (112, 50, 66))]
EYES = [(INK, INK)]
MOUTH = [((105, 20, 32), (107, 20, 32)), (WHITE, WHITE)]
CLOTH = [(TEAL, WHITE)]
TRIM = [(TEAL, None), (YELLOW, (234, 162, 30)), (NAVY, (40, 33, 63))]
CLOTH_T = [(TEAL, WHITE), (YELLOW, None), (NAVY, None)]


class P:
    """sheet, cell (1-9), colours, anchor point in the cell -> point on head A's cell, scale."""
    def __init__(self, sheet, cell, colours, src=(322, 322), dst=(322, 322), sx=1.0, sy=None, clean=0, fill=None):
        self.sheet, self.cell, self.colours = sheet, cell, colours
        self.src, self.dst, self.sx, self.sy = src, dst, sx, sy or sx
        self.clean, self.fill = clean, fill


def shift(dx, dy, s=1.0, sy=None):
    return dict(src=(322, 200), dst=(322 + dx, 200 + dy), sx=s, sy=sy)


OUTFIT_DY = 125
PARTS = {
    "head_1": P(1, 1, HEAD, **shift(0, 0)),
    "head_2": P(1, 2, HEAD, (290, 287), (284, 217), 1.04, .97),
    "head_3": P(1, 3, HEAD, (294, 321), (284, 217), 1.12, .98),
    "eyes_1_open": P(1, 4, EYES, (322, 322), (299, 230), .443),
    "eyes_2_open": P(1, 5, EYES, (322, 324), (299, 230), .443),
    "eyes_1_closed": P(1, 6, EYES, (318, 331), (299, 234), .443),
    "eyes_2_closed": P(1, 6, EYES, (318, 331), (299, 234), .443),
    "brows_1": P(1, 7, HAIR, (322, 322), (292, 194), .41),
    "brows_2": P(1, 8, HAIR, (322, 322), (292, 194), .38),
    "mouth_1": P(1, 9, MOUTH, (322, 322), (294, 306), .38),
    "mouth_2": P(4, 7, MOUTH, (322, 322), (298, 310), .28),
    "mouth_3": P(4, 8, MOUTH, (322, 322), (298, 318), .25),
    "mouth_4": P(4, 9, MOUTH, (322, 322), (296, 310), .27),
    "mouth_big": P(4, 8, MOUTH, (322, 322), (298, 320), .28),
    "hair_front_1": P(2, 1, HAIR, **shift(0, 0)),
    "hair_front_4": P(2, 4, HAIR, **shift(0, -72)),
    "hair_front_6": P(2, 6, HAIR, **shift(9, -29)),
    "hair_back_1": P(3, 1, HAIR, **shift(0, 0)),
    "hair_back_4": P(3, 2, HAIR, **shift(-18, -71)),
    "hair_back_6": P(3, 4, HAIR, **shift(0, -40)),
    "facial_hair_2": P(3, 6, HAIR, (280, 356), (296, 289), .45),
    "headwear_1": P(3, 7, [((36, 66, 106), (36, 66, 108)), (TEAL, (37, 126, 126))], (330, 274), (334, 172), 1.05),
    "headwear_2": P(3, 8, [((170, 54, 56), (168, 54, 56)), ((194, 70, 74), (188, 74, 74)), (YELLOW, (234, 162, 30))],
                    **shift(5, -92)),
    "headwear_3": P(3, 9, [((184, 60, 60), (180, 60, 60))], **shift(10, -75)),
    "accessory_1": P(2, 9, [(NAVY, (40, 33, 63))], (282.5, 315), (299.5, 230), .76),
    "accessory_2": P(2, 9, [(NAVY, (40, 33, 63))], (282.5, 315), (299.5, 230), .76, fill=(66, 56, 100)),
}
for n in range(1, 7):
    colours = [(TEAL, WHITE), ((33, 102, 104), (205, 205, 210))] if n == 5 else CLOTH if n == 2 else CLOTH_T
    PARTS[f"outfit_{n}"] = P(4, n, colours, **shift(5 if n == 5 else 0, OUTFIT_DY, 1.07 if n == 5 else 1.0, 1.0))
    if n in (1, 3, 4, 6):
        PARTS[f"outfit_{n}_trim"] = P(4, n, TRIM, **shift(0, OUTFIT_DY))


def classify(px, colours, clean):
    """Label map: 0 = background, i = colours[i-1]. Thin colour fringes are absorbed."""
    refs = np.array([GREEN] + [c for c, _ in colours], np.float32)
    lab = ((px[:, :, None, :] - refs) ** 2).sum(-1).argmin(-1)
    yy, xx = np.ogrid[-2:3, -2:3]
    disk = xx ** 2 + yy ** 2 <= 5
    core = np.zeros(lab.shape, int) - 1
    for i in range(len(refs)):
        m = ndi.binary_erosion(lab == i, disk, border_value=1)
        comp, n = ndi.label(m)
        if n:                                                  # drop specks
            size = ndi.sum(m, comp, range(1, n + 1))
            m &= np.isin(comp, 1 + np.flatnonzero(size >= 6))
        core[m] = i
    idx = ndi.distance_transform_edt(core < 0, return_distances=False, return_indices=True)
    lab = core[tuple(idx)]
    if clean:                                                  # remove stray thin strands
        r = clean
        yy, xx = np.ogrid[-r:r + 1, -r:r + 1]
        keep = ndi.binary_opening(lab > 0, xx ** 2 + yy ** 2 <= r * r)
        lab[~keep] = 0
    return lab


def render(labels, out_colours, p, f):
    n = OUT * SS
    k = W / n                                                   # canvas pixel -> cell units
    m = np.array([k / p.sy, k / p.sx]) * f
    off = np.array([(WY - p.dst[1]) / p.sy + p.src[1], (WX - p.dst[0]) / p.sx + p.src[0]]) * f
    count = len(out_colours)
    best = np.full((n, n), -1, np.float32)
    win = np.zeros((n, n), np.uint8)
    for i in range(count):
        soft = ndi.gaussian_filter((labels == i).astype(np.float32), 1.1)
        a = ndi.affine_transform(soft, m, off + 0.5 * (m - 1), (n, n), order=1, cval=1.0 if i == 0 else 0.0)
        upd = a > best
        best[upd], win[upd] = a[upd], i
    rgba = np.zeros((n, n, 4), np.float32)
    for i, c in enumerate(out_colours):
        if c is not None:
            rgba[win == i] = (*c, 255)
    return rgba


def finish(rgba, name, out):
    a = rgba[..., 3:] / 255
    pm = np.concatenate([rgba[..., :3] * a, rgba[..., 3:]], -1)
    pm = pm.reshape(OUT, SS, OUT, SS, 4).mean((1, 3))
    al = pm[..., 3:] / 255
    pm[..., :3] = np.where(al > 0, pm[..., :3] / np.maximum(al, 1e-6), 255)
    Image.fromarray(pm.round().clip(0, 255).astype(np.uint8), "RGBA").save(
        os.path.join(out, f"avatar_{name}.png"), optimize=True)


def grid():
    n = OUT * SS
    v = (np.arange(n) + .5) * W / n
    return np.meshgrid(v + WX, v + WY)


def part(p):
    img = Image.open(os.path.join(HERE, "source", f"sheet{p.sheet}.webp")).convert("RGB")
    f = img.width / (3 * CELL)
    c, r = (p.cell - 1) % 3, (p.cell - 1) // 3
    x0, y0 = round(c * CELL * f), round(r * CELL * f)
    size = round(CELL * f)
    px = np.asarray(img.crop((x0, y0, x0 + size, y0 + size)), np.float32)
    lab = classify(px, p.colours, p.clean)
    colours = [None] + [o for _, o in p.colours]
    if p.fill:
        holes = ndi.binary_fill_holes(lab > 0) & (lab == 0)
        lab[holes] = len(colours)
        colours.append(p.fill)
    return render(lab, colours, p, f)


# Where each head's neck starts to widen towards the collar.
NECK_FLARE = {"head_1": 470, "head_2": 440, "head_3": 370}


def fitted(cell):
    """Masks (hair, white hat) of a sheet 5 cell, already in place on the canvas."""
    c, r = (cell - 1) % 3, (cell - 1) // 3
    colours = [(NAVY, (255, 0, 0)), (WHITE, (0, 255, 0)), (SKIN, None), (SKIN_SH, None), (NOSE, None)]
    rgba = part(P(5, cell, colours, (.94 - .6 * c, .94 - .6 * r), (WX, WY), W / (682 * 1932 / 2048)))
    return rgba[..., 0] > 0, rgba[..., 1] > 0


def units(n):
    return n * OUT * SS / W


def near(mask, n):
    return ndi.distance_transform_edt(~mask) <= units(n)


# Sheet 5 cell for each hairstyle, and for the hair each style shows under a cap or beanie.
FITTED = {2: 4, 3: 5, 5: 3, 7: 1, 8: 2}
UNDER_HAT = {1: 7, 2: 7, 3: 7, 4: 8, 5: 7, 6: 7, 7: 7, 8: 9}
# Long hair keeps its own back layer under a hat, cut along the hat's lower edge.
LONG = (1, 5, 6)
HAT_EDGE = [(-40, 400), (100, 225), (180, 160), (330, 172), (482, 172), (530, 205), (570, 250), (700, 400)]


def hair(name, x, y):
    n, front, hat = int(name.split("_")[2]), "front" in name, name.endswith("_hat")
    if hat and not front and n in LONG:
        mask = hair_back(n, x, y) if n in FITTED else part(PARTS[f"hair_back_{n}"])[..., 3] > 0
        edge = Image.new("L", (OUT * SS,) * 2)
        points = [(units(a - WX), units(b - WY)) for a, b in HAT_EDGE]
        ImageDraw.Draw(edge).polygon([*points, (OUT * SS, OUT * SS), (0, OUT * SS)], fill=1)
        if n == 5:
            mask &= x > 300                                    # no loose strand beside the face
            mask &= y > 200 + np.clip(x - 480, 0, None) * 2    # slope away from the hat
        return mask & (np.asarray(edge) > 0)
    if not front:
        return hair_back(n, x, y, UNDER_HAT[n] if hat else None)
    mask, white = fitted(UNDER_HAT[n] if hat else FITTED[n])
    if hat:                                                    # carry the hair up under the hat
        size = int(units(45))
        up = ndi.maximum_filter1d(mask.astype(np.uint8), 2 * size + 1, axis=0) > 0
        above = np.cumsum(mask[::-1], 0)[::-1] > 0
        mask = mask | (white & up & above & (x > 190) & (x < 484))
    if n == 5 and not hat:
        mask = mask & ~((y > 318) & (x > 435))                 # the ponytail sways with the back layer
        lift = units(32 * np.sin(np.pi * np.clip((x[0] - 225) / 172, 0, 1))).astype(int)
        rows = np.minimum(np.arange(len(mask))[:, None] + lift, len(mask) - 1)
        raised = np.take_along_axis(mask, rows, 0)             # lift the fringe clear of the eye
        mask = np.where((y > 110) & (x > 225) & (x < 397), raised, mask)
    return mask


def hair_back(n, x, y, cell=None):
    """Hair behind the head: continues what shows beside it, so narrower faces leave no gaps."""
    mask, _ = fitted(cell or FITTED[n])
    head = part(PARTS["head_1"])[..., 3] > 0
    head |= neck(head, x, y, NECK_FLARE["head_1"])
    # Same height only, so nothing hangs below the hairstyle.
    behind = ndi.maximum_filter1d((mask & ~head).astype(np.uint8), 2 * int(units(60)) + 1, axis=1) > 0
    back = ((behind & head) | (mask & near(head, 8)) | ~near(~mask, 4))
    back = ~near(~near(back, 4), 4) & (y > 200)                # close hairline seams
    if n == 5 and not cell:
        tail = mask & (y > 318) & (x > 425)
        cut = 528                                              # the template ends here: round the tail off
        row = np.flatnonzero(tail[int(units(cut - 3 - WY))])
        left, right = x[0, row[0]] - 20, x[0, row[-1]]
        tip = (y >= cut - 4) & (((x - (left + right) / 2) / ((right - left) / 2)) ** 2 + ((y - cut + 4) / 48) ** 2 <= 1)
        back = (back & (y < cut)) | (tail & (y < cut)) | tip
    return back


def neck(head, x, y, start):
    """Carries the neck down behind the clothes, widening it to fill the collar."""
    row = np.flatnonzero(head[int((start - WY) / W * OUT * SS)])
    left, right = x[0, row[0]], x[0, row[-1]]
    t = np.clip((y - start) / (506 - start), 0, 1) ** 2
    return ~head & (y > start) & (x > left + (min(left, 240) - left) * t) & (x < right + (449 - right) * t)


def build(args):
    name, out = args
    x, y = grid()
    if name in ("accessory_3", "accessory_4"):               # round earring under the ear
        rgba = np.zeros((*x.shape, 4), np.float32)
        rgba[(x - 447) ** 2 + (y - 322) ** 2 < 17 ** 2] = (*(WHITE if name[-1] == "3" else (234, 162, 30)), 255)
    else:
        drawn = name in PARTS
        rgba = part(PARTS[name]) if drawn else np.zeros((*x.shape, 4), np.float32)
        if name.startswith("hair_") and not drawn:
            rgba[hair(name, x, y)] = 255
        if name == "facial_hair_1":
            rgba[fitted(6)[0]] = 255
        if name == "hair_front_1":                             # its long sides belong to the swaying back layer
            rgba[((y > 232) & ((x < 215) | (x > 492))) | ((y > 300) & (x > 430))] = 0
        if name == "hair_back_1":
            rgba[y < 225] = 0
        if name.startswith("head_"):
            rgba[neck(rgba[..., 3] > 0, x, y, NECK_FLARE[name])] = 255
            if name != "head_1":                               # every face shares one ear and neck line
                first = part(PARTS["head_1"])
                first[neck(first[..., 3] > 0, x, y, NECK_FLARE["head_1"])] = 255
                own = rgba[..., 3] > 0
                right = x > 415
                rgba[right & ((y > 205) | (first[..., 3] > 0))] = first[right & ((y > 205) | (first[..., 3] > 0))]
                rgba[~own & (x > 370) & (x <= 416) & (y > 290)] = 255
        if name == "headwear_3":                               # the sheet cuts the scarf off: round it off
            solid = rgba[..., 3] > 0
            cut = 1926 - 1288 - 75
            row = np.flatnonzero(solid[int((cut - WY) / W * OUT * SS)])
            l, rr = x[0, row[0]], x[0, row[-1]]
            drape = (y >= cut - 1) & (((x - (l + rr) / 2) / ((rr - l) / 2)) ** 2 + ((y - cut) / 62) ** 2 <= 1)
            rgba[y >= cut] = 0
            rgba[drape] = (180, 60, 60, 255)
    finish(rgba, name, out)
    return name


if __name__ == "__main__":
    out = sys.argv[1]
    os.makedirs(out, exist_ok=True)
    names = sys.argv[2:] or [
        *PARTS, "facial_hair_1", "accessory_3", "accessory_4",
        *(f"hair_{side}_{n}" for n in FITTED for side in ("front", "back")),
        *(f"hair_{side}_{n}_hat" for n in UNDER_HAT for side in ("front", "back"))]
    with ProcessPoolExecutor(min(6, os.cpu_count() or 1)) as ex:
        done = list(ex.map(build, [(n, out) for n in names]))
    print("built", len(done), "layers")
