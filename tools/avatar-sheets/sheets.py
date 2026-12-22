"""Shared layout of the avatar sprite sheets (see README.md here)."""
CELL = 512                    # one cell = the 1024x1024 layer canvas at half size
KEY = (0, 255, 0)             # flat background colour the artist paints behind the parts

# sheet name -> (columns, rows, [layer file names in reading order; None = empty cell])
SHEETS = {
    "hair": (4, 4, [f"avatar_hair_front_{i}" for i in range(1, 11)]
             + ["avatar_hair_back_6", "avatar_hair_back_7", "avatar_hair_back_9", None, None, None]),
    "face": (3, 3, [f"avatar_facial_hair_{i}" for i in range(1, 5)]
             + ["avatar_mouth_5", "avatar_mouth_5_big", "avatar_mouth_6", "avatar_mouth_6_big", None]),
    "outfits": (3, 3, [f"avatar_outfit_{i}" for i in range(1, 9)] + [None]),
    "accessories": (3, 2, [f"avatar_accessory_{i}" for i in range(1, 7)]),
}

GREYSCALE_PREFIXES = ("avatar_body_", "avatar_head_", "avatar_brows_", "avatar_hair_",
                      "avatar_facial_hair_", "avatar_outfit_")


def is_greyscale(name):
    return name.startswith(GREYSCALE_PREFIXES)
