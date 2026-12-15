"""Скін Джейсона 64x64: src/main/resources/assets/maniac/textures/entity/jason.png
Хокейна маска (на шарі hat, щоб була обʼємною), брудна куртка, штани, чоботи."""
import os, random
from PIL import Image, ImageDraw

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources",
                   "assets", "maniac", "textures", "entity", "jason.png")
random.seed(13)
im = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
px = im.load()

SKIN = (150, 120, 95)
SKIN_D = (118, 92, 72)
HAIR = (28, 22, 20)
BONE = (226, 222, 205)
BONE_D = (196, 190, 170)
BONE_S = (168, 160, 140)
BLACK = (14, 12, 12)
RED = (160, 28, 24)
JACKET = (74, 82, 62)
JACKET_D = (52, 58, 44)
SHIRT = (96, 96, 88)
BLOOD = (110, 22, 20)
PANTS = (52, 48, 40)
PANTS_D = (38, 34, 28)
BOOT = (22, 20, 20)
STRAP = (40, 30, 24)


def fill(x, y, w, h, c):
    for i in range(x, x + w):
        for j in range(y, y + h):
            px[i, j] = c + (255,) if len(c) == 3 else c


def noise(x, y, w, h, base, dark, chance=0.18):
    for i in range(x, x + w):
        for j in range(y, y + h):
            px[i, j] = (dark if random.random() < chance else base) + (255,)


def box(u, v, w, h, d, base, dark=None, chance=0.18):
    """Усі 6 граней коробки в розкладці скіна."""
    dark = dark or base
    for (x, y, ww, hh) in [(u + d, v, w, d), (u + d + w, v, w, d), (u, v + d, d, h),
                           (u + d, v + d, w, h), (u + d + w, v + d, d, h), (u + 2 * d + w, v + d, w, h)]:
        noise(x, y, ww, hh, base, dark, chance)


# ---- голова: шкіра й волосся під маскою ----
box(0, 0, 8, 8, 8, SKIN, SKIN_D)
fill(8, 0, 8, 8, HAIR)       # верх
fill(24, 8, 8, 8, HAIR)      # потилиця
fill(0, 8, 8, 3, HAIR)       # боки зверху
fill(16, 8, 8, 3, HAIR)
fill(8, 8, 8, 2, HAIR)       # чоло

# ---- шар hat (32,0): ХОКЕЙНА МАСКА, обʼємна ----
u, v = 32, 0
fill(u + 8, v + 8, 8, 8, BONE)          # перед (40..48, 8..16)
fill(u, v + 8, 8, 8, BONE_D)            # правий бік
fill(u + 16, v + 8, 8, 8, BONE_D)       # лівий бік
fill(u + 8, v, 8, 8, BONE_D)            # верх (40..48, 0..8)
fill(u + 24, v + 8, 8, 8, (0, 0, 0, 0))  # потилиця лишається з волоссям
for x in (u + 24, u + 25, u + 30, u + 31):
    fill(x, v + 11, 1, 2, STRAP)
fill(u, v + 11, 8, 1, STRAP)            # ремінець через боки
fill(u + 16, v + 11, 8, 1, STRAP)
# верхню й нижню частини боків прибираємо під шкіру (маска до вух)
fill(u + 16, v + 14, 8, 2, (0, 0, 0, 0))
fill(u, v + 14, 8, 2, (0, 0, 0, 0))
# очні проріз
fx, fy = u + 8, v + 8
fill(fx + 1, fy + 3, 2, 1, BLACK)
fill(fx + 5, fy + 3, 2, 1, BLACK)
fill(fx + 1, fy + 2, 2, 1, BONE_S)
fill(fx + 5, fy + 2, 2, 1, BONE_S)
# три червоні шеврони на лобі й щоці
fill(fx + 3, fy + 0, 2, 1, RED)
fill(fx + 2, fy + 1, 1, 1, RED)
fill(fx + 5, fy + 1, 1, 1, RED)
fill(fx + 1, fy + 5, 1, 2, RED)
fill(fx + 6, fy + 5, 1, 2, RED)
# вентиляційні отвори
for (a, b) in [(2, 5), (3, 6), (4, 5), (5, 6), (3, 4), (4, 7)]:
    fill(fx + a, fy + b, 1, 1, BLACK)
# тріщина й бруд
for (a, b) in [(1, 1), (0, 2), (6, 4), (7, 3)]:
    fill(fx + a, fy + b, 1, 1, BONE_S)
fill(fx + 1, fy + 6, 1, 1, BLOOD)
fill(fx + 6, fy + 2, 1, 1, BLOOD)

# ---- тіло: брудна сорочка (16,16) і куртка (16,32) ----
box(16, 16, 8, 12, 4, SHIRT, (70, 70, 64))
fill(20, 20, 8, 8, SHIRT)
box(16, 32, 8, 12, 4, JACKET, JACKET_D, 0.3)
fill(26, 38, 3, 6, JACKET_D)
fill(21, 37, 1, 7, (30, 30, 26))   # розстебнута застібка
for (a, b) in [(22, 41), (23, 42), (24, 40)]:
    fill(a, b, 1, 1, BLOOD)
# ---- руки: рукави куртки й оголені передпліччя ----
for (u0, v0) in ((40, 16), (32, 48)):
    box(u0, v0, 4, 12, 4, SKIN, SKIN_D)
    fill(u0, v0 + 4, 16, 4, JACKET)    # плече
    fill(u0 + 4, v0, 8, 4, JACKET)
    fill(u0, v0 + 9, 16, 3, SKIN_D)    # кисть і передпліччя
    fill(u0 + 4, v0 + 12 - 1, 4, 1, SKIN_D)
for (u0, v0) in ((40, 32), (48, 48)):
    box(u0, v0, 4, 12, 4, JACKET, JACKET_D, 0.3)
    fill(u0, v0 + 7, 16, 5, (0, 0, 0, 0))   # рукав закінчується вище ліктя
    fill(u0 + 4, v0 + 4, 8, 3, JACKET_D)
# ---- ноги ----
for (u0, v0) in ((0, 16), (16, 48)):
    box(u0, v0, 4, 12, 4, PANTS, PANTS_D, 0.3)
    fill(u0, v0 + 9, 16, 3, BOOT)
    fill(u0 + 4, v0 + 11, 8, 1, BOOT)
for (u0, v0) in ((0, 32), (0, 48)):
    box(u0, v0, 4, 12, 4, PANTS_D, (24, 22, 18), 0.3)
    fill(u0, v0 + 9, 16, 3, BOOT)
    fill(u0, v0, 16, 3, (0, 0, 0, 0))
# лишаємо лівий шар штанів тільки там, де він реально є (0,48) зайнятий лівою ногою? ні: у скіні 1.8 це (0,48)
im.save(OUT)

# розгорнутий перегляд + front montage
big = im.resize((256, 256), Image.NEAREST)
bg = Image.new("RGBA", big.size, (60, 60, 70, 255))
bg.alpha_composite(big)
bg.save("/tmp/claude-0/-home-claude/b63e5265-a4c0-50f4-88e1-17a0d919b52d/scratchpad/prev_jason.png")
print("ok")
