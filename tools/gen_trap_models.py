"""3D-моделі пасток (блоки trap_bear, trap_smoke, trap_rope, trap_net, trap_cans, trap_mask).
Кольори з textures/block/palette.png (клітинки 4x4). Запуск: python3 gen_trap_models.py"""
import json, os

A = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources", "assets", "maniac")

NAMES = ['black', 'dsteel', 'steel', 'lsteel', 'red', 'dred', 'yellow', 'green',
         'white', 'wood', 'orange', 'blue', 'glass', 'rust', 'beige', 'void']
PAL = {n: i for i, n in enumerate(NAMES)}
FACES = ("north", "south", "east", "west", "up", "down")


def uvc(color):
    i = PAL[color]
    cx, cy = i % 4, i // 4
    return [cx * 4 + 1, cy * 4 + 1, cx * 4 + 3, cy * 4 + 3]


def box(frm, to, color, rot=None):
    e = {"from": frm, "to": to,
         "faces": {f: {"uv": uvc(color), "texture": "#p"} for f in FACES}}
    if rot:
        e["rotation"] = rot
    return e


def model(elements):
    return {"parent": "minecraft:block/block",
            "textures": {"p": "maniac:block/palette", "particle": "maniac:block/palette"},
            "elements": elements}


import math

# ---- капкан: круглий, із зубами по колу, пластиною, пружиною й ланцюгом (як на референсі) ----
CX = CZ = 8.0


def ring_cells(rin, rout, y0, y1, color, only=None):
    """Кільце з клітинок 1x1, злитих у рядки. only='L'/'R' залишає ліву/праву половину."""
    els = []
    for zi in range(16):
        zc = zi + 0.5
        run = None
        for xi in range(17):
            ok = False
            if xi < 16:
                xc = xi + 0.5
                d = math.hypot(xc - CX, zc - CZ)
                ok = rin <= d <= rout
                if only == 'L' and xc > CX:
                    ok = False
                if only == 'R' and xc < CX:
                    ok = False
            if ok and run is None:
                run = xi
            if not ok and run is not None:
                els.append((run, xi, zi))
                run = None
    return els


def ring_boxes(rin, rout, y0, y1, color, rot=None, only=None):
    return [box([x0, y0, z], [x1, y1, z + 1], color, rot) for (x0, x1, z) in ring_cells(rin, rout, y0, y1, color, only)]


def tooth(cx, cz, rot=None):
    layers = [(2.2, 3.4, 0.75, 'steel'), (3.4, 4.6, 0.5, 'lsteel'), (4.6, 5.7, 0.25, 'white')]
    return [box([cx - hw, y0, cz - hw], [cx + hw, y1, cz + hw], c, rot) for (y0, y1, hw, c) in layers]


def teeth(rot=None, only=None):
    els = []
    n = 14
    for i in range(n):
        a = 2 * math.pi * (i + 0.5) / n
        cx = CX + 6.65 * math.cos(a)
        cz = CZ + 6.65 * math.sin(a)
        if only == 'L' and cx > CX:
            continue
        if only == 'R' and cx < CX:
            continue
        els += tooth(cx, cz, rot)
    return els


def bear_hardware(blood=False):
    els = [
        box([1.5, 1.0, 7.3], [5.4, 1.9, 8.7], 'rust'),          # важелі-перемички
        box([10.6, 1.0, 7.3], [14.5, 1.9, 8.7], 'rust'),
        box([5.3, 1.9, 6.1], [10.7, 2.5, 9.9], 'rust'),         # пластина тиску
        box([5.6, 2.5, 6.4], [10.4, 2.7, 6.9], 'beige'),
        box([7.3, 2.5, 7.3], [8.7, 2.9, 8.7], 'dsteel'),
    ]
    for i in range(5):                                           # пружина
        x = 10.8 + i * 0.5
        els.append(box([x, 1.2, 6.5], [x + 0.35, 2.5, 8.2], 'steel' if i % 2 == 0 else 'dsteel'))
    for i, x in enumerate((14.3, 15.0)):                         # ланцюг
        els.append(box([x, 0.3, 7.3], [x + 0.9, 1.3, 8.7], 'steel' if i % 2 == 0 else 'dsteel'))
    els.append(box([14.5, 0.5, 7.7], [16, 1.1, 8.3], 'dsteel'))
    if blood:
        els.append(box([7, 2.5, 7], [9, 2.8, 9], 'dred'))
    return els


bear_open = (ring_boxes(5.9, 7.4, 0.2, 1.0, 'dsteel') + ring_boxes(5.9, 7.4, 1.0, 2.2, 'steel')
             + teeth() + bear_hardware())

def stand_up(boxes, north):
    """Піднімає половину капкана на 90 градусів навколо осі X: щелепа стоїть вертикальною аркою,
    а зуби дивляться на протилежну щелепу (вона змикається навколо ноги)."""
    out = []
    for e in boxes:
        f, t, col = e['from'], e['to'], e['_c']
        x0, y0, z0 = f
        x1, y1, z1 = t
        dy0, dy1 = y0 - 1.0, y1 - 1.0
        if north:   # північна половина (z<8)
            ny0, ny1 = 1.0 + (8 - z1), 1.0 + (8 - z0)
            nz0, nz1 = 5.0 + dy0, 5.0 + dy1
        else:       # південна половина (z>8)
            ny0, ny1 = 1.0 + (z0 - 8), 1.0 + (z1 - 8)
            nz0, nz1 = 11.0 - dy1, 11.0 - dy0
        out.append(box([x0, ny0, nz0], [x1, ny1, nz1], col))
    return out


def half_parts(only):
    parts = []
    for (x0, x1, z) in ring_cells(5.9, 7.4, 1.0, 2.2, 'steel', only=None):
        zc = z + 0.5
        if (only == 'N' and zc < CZ) or (only == 'S' and zc > CZ):
            e = box([x0, 1.0, z], [x1, 2.2, z + 1], 'steel')
            e['_c'] = 'steel'
            parts.append(e)
    n = 14
    for i in range(n):
        a_ = 2 * math.pi * (i + 0.5) / n
        cx = CX + 6.65 * math.cos(a_)
        cz = CZ + 6.65 * math.sin(a_)
        if (only == 'N' and cz > CZ) or (only == 'S' and cz < CZ):
            continue
        for (y0, y1, hw, c) in [(2.2, 3.4, 0.75, 'steel'), (3.4, 4.6, 0.5, 'lsteel'), (4.6, 5.7, 0.25, 'white')]:
            e = box([cx - hw, y0, cz - hw], [cx + hw, y1, cz + hw], c)
            e['_c'] = c
            parts.append(e)
    return parts


bear_closed = (ring_boxes(5.9, 7.4, 0.2, 1.0, 'dsteel') + stand_up(half_parts('N'), True)
               + stand_up(half_parts('S'), False) + bear_hardware(True))

# ---- електрична розтяжка: стовпчик-ізолятор (кінці) і дріт між ними ----
post = [
    box([4.5, 0, 4.5], [11.5, 1.2, 11.5], 'dsteel'),
    box([6.8, 1.2, 6.8], [9.2, 11, 9.2], 'steel'),
    box([6.4, 2.5, 6.4], [9.6, 3.5, 9.6], 'yellow'),
    box([6.4, 3.5, 6.4], [9.6, 4.2, 9.6], 'black'),
    box([5.8, 4.8, 5.8], [10.2, 6.2, 10.2], 'white'),
    box([6.4, 6.9, 6.4], [9.6, 7.7, 9.6], 'yellow'),
    box([9.2, 1.6, 7], [10.6, 4.4, 9], 'dsteel'),
    box([10.6, 3.2, 7.8], [10.9, 3.8, 8.2], 'red'),
    box([6.5, 10.6, 6.5], [9.5, 11, 9.5], 'dsteel'),
    box([7, 11, 7], [9, 12.2, 9], 'blue'),
]
post_on = post + [
    box([4.4, 5.4, 7.2], [5.6, 6.6, 8.2], 'white'),
    box([10.4, 4.6, 8], [11.6, 5.8, 9], 'white'),
    box([7.2, 12.2, 7.2], [8.8, 13.6, 8.8], 'white'),
    box([3.6, 7, 7.4], [4.8, 8, 8.4], 'yellow'),
    box([11.2, 7.6, 7.2], [12.4, 8.6, 8.2], 'yellow'),
    box([6, 8.5, 4.2], [7, 9.5, 5.4], 'white'),
]


ROT = {"d1": {"angle": -45, "axis": "y", "origin": [8, 0, 8], "rescale": True},
       "d2": {"angle": 45, "axis": "y", "origin": [8, 0, 8], "rescale": True}}


def wire(kind, on):
    """kind: x, z, d1 (діагональ dx,dz одного знаку), d2 (різного). Кінці виходять за блок,
    щоб дріт торкався стовпчиків-ізоляторів у сусідніх блоках."""
    def b(f, t, c):
        if kind == 'z':
            return box([f[2], f[1], f[0]], [t[2], t[1], t[0]], c)
        return box(f, t, c, ROT.get(kind))
    els = [b([-6.9, 5.2, 7.6], [22.9, 5.8, 8.4], 'blue'),
           b([7.6, 5.0, 7.4], [8.4, 6.0, 8.6], 'yellow'),
           b([3.5, 5.8, 7.7], [4.3, 6.4, 8.3], 'white'),
           b([11.5, 5.8, 7.7], [12.3, 6.4, 8.3], 'white')]
    if on:
        els += [b([1.5, 5.8, 7.4], [2.7, 7.0, 8.6], 'white'),
                b([5.5, 4.4, 7.4], [6.7, 5.2, 8.6], 'yellow'),
                b([9.5, 5.8, 7.2], [10.8, 7.2, 8.8], 'white'),
                b([13.2, 4.6, 7.4], [14.6, 5.2, 8.6], 'yellow'),
                b([-6.9, 5.0, 7.5], [22.9, 6.0, 8.5], 'white')]
    return els


# ---- мотузка-петля на землі (ніжна пастка): петля, вузол, хвіст і колишок ----
rope = []
for (x0, x1, z) in ring_cells(3.5, 4.7, 0, 1, 'beige'):
    rope.append(box([x0, 0, z], [x1, 0.9, z + 1], 'beige'))
rope += [
    box([7, 0, 2.6], [9, 1.5, 4.0], 'wood'),                    # вузол
    box([7.5, 0, 0.5], [8.5, 0.8, 2.8], 'beige'),               # хвіст
    box([7, 0, 0], [9, 2.8, 1.4], 'wood'),                      # колишок
    box([6.7, 2.2, 0], [9.3, 2.8, 1.4], 'dsteel'),
    box([5.2, 0, 11.4], [6.2, 0.9, 12.4], 'beige'),             # зайвий кінець
]

# ---- мотузка вгору (після спрацювання): вертикальний трос ----
rope_line = [
    box([7.4, 0, 7.4], [8.6, 16, 8.6], 'beige'),
    box([7.1, 4, 7.1], [8.9, 5.2, 8.9], 'wood'),
    box([7.1, 10, 7.1], [8.9, 11.2, 8.9], 'wood'),
]
rope_line_top = rope_line + [
    box([5.5, 15, 5.5], [10.5, 16, 10.5], 'dsteel'),
    box([7, 13, 7], [9, 15, 9], 'steel'),
]

# ---- рибальська сітка, розкинута на підлозі ----
net = []
for p in (1.5, 4.5, 7.5, 10.5, 13.5):
    net.append(box([0.8, 0.2, p], [15.2, 0.8, p + 0.7], 'beige'))
    net.append(box([p, 0.8, 0.8], [p + 0.7, 1.4, 15.2], 'beige'))
for p in (1.5, 4.5, 7.5, 10.5, 13.5):
    for q in (1.5, 4.5, 7.5, 10.5, 13.5):
        net.append(box([p - 0.3, 0.2, q - 0.3], [p + 1.0, 1.6, q + 1.0], 'wood'))
for (x, z) in ((0.2, 0.2), (14.3, 0.2), (0.2, 14.3), (14.3, 14.3), (7.2, 0.2), (7.2, 14.8), (0.2, 7.2), (14.8, 7.2)):
    net.append(box([x, 0, z], [x + 1.5, 1.6, z + 1.5], 'dsteel'))
for (x, z) in ((3.5, 3.5), (11.5, 11.5)):
    net.append(box([x, 1.6, z], [x + 1.6, 2.6, z + 1.6], 'orange'))

# ---- бляшанки на розтяжці ----
cans = [
    box([0, 0, 7], [1.6, 7, 9], 'wood'),
    box([14.4, 0, 7], [16, 7, 9], 'wood'),
    box([1.6, 6, 7.5], [2.3, 6.8, 8.5], 'dsteel'),
    box([13.7, 6, 7.5], [14.4, 6.8, 8.5], 'dsteel'),
    box([1.6, 5.4, 7.8], [14.4, 5.9, 8.2], 'lsteel'),
]
for cx in (3.6, 6.4, 9.6, 12.4):
    cans.append(box([cx - 0.12, 3.7, 7.88], [cx + 0.12, 5.4, 8.12], 'white'))
    cans.append(box([cx - 0.9, 0.4, 7.1], [cx + 0.9, 3.7, 8.9], 'steel'))
    cans.append(box([cx - 0.65, 0.4, 6.9], [cx + 0.65, 3.7, 9.1], 'steel'))
    cans.append(box([cx - 1.0, 1.3, 7.0], [cx + 1.0, 2.5, 9.0], 'red' if cx in (3.6, 9.6) else 'yellow'))
    cans.append(box([cx - 0.8, 3.7, 7.3], [cx + 0.8, 4.0, 8.7], 'lsteel'))

# ---- маска темряви: хокейна маска Джейсона (лежить лицем догори, лоб до півночі) ----
mask = [
    # біла основа-овал
    box([6, 0, 0.5], [10, 2.6, 1.5], 'white'),
    box([4.5, 0, 1.5], [11.5, 2.6, 3], 'white'),
    box([3.5, 0, 3], [12.5, 2.6, 13], 'white'),
    box([4.5, 0, 13], [11.5, 2.6, 14.5], 'white'),
    box([6, 0, 14.5], [10, 2.6, 15.5], 'white'),
    # тінь по краях
    box([3.5, 0, 6], [4, 2.7, 11], 'lsteel'),
    box([12, 0, 6], [12.5, 2.7, 11], 'lsteel'),
    # отвори для очей
    box([5, 2.6, 4.5], [7.3, 2.9, 6.6], 'void'),
    box([8.7, 2.6, 4.5], [11, 2.9, 6.6], 'void'),
    # перенісся й ніс
    box([7.4, 2.6, 6.2], [8.6, 3.1, 10], 'white'),
    box([7.4, 2.6, 6.2], [7.6, 3.1, 10], 'lsteel'),
    # вентиляційні отвори на щоках
    box([4.4, 2.6, 8.6], [5.3, 2.9, 9.4], 'void'),
    box([4.4, 2.6, 10.2], [5.3, 2.9, 11], 'void'),
    box([4.4, 2.6, 11.8], [5.3, 2.9, 12.6], 'void'),
    box([10.7, 2.6, 8.6], [11.6, 2.9, 9.4], 'void'),
    box([10.7, 2.6, 10.2], [11.6, 2.9, 11], 'void'),
    # червоні мітки: лоб і щока
    box([7.4, 2.6, 1.8], [8.6, 2.9, 3.8], 'red'),
    box([9.2, 2.6, 8.8], [10.5, 2.9, 9.5], 'red'),
    box([9.5, 2.6, 10.1], [10.7, 2.9, 10.8], 'red'),
    box([9.8, 2.6, 11.4], [11, 2.9, 12.1], 'red'),
    # рот-щілина
    box([6.6, 2.6, 12.6], [9.4, 2.8, 13.2], 'void'),
]

# уламки скла: низькі дрібні шматки, майже непомітні
glass_shards = []
for (x, z, w, d, h, c) in [
        (3, 4, 2.5, 1.2, 0.5, 'glass'), (6.5, 3, 1.5, 2.8, 0.7, 'lsteel'), (10, 4.5, 2.2, 1.4, 0.4, 'glass'),
        (4, 8, 1.4, 2.4, 0.6, 'white'), (8, 7.5, 2.6, 1.1, 0.5, 'glass'), (11.5, 8.5, 1.2, 2.2, 0.7, 'lsteel'),
        (3.5, 11.5, 2.2, 1.3, 0.4, 'lsteel'), (7, 11, 1.2, 1.8, 0.6, 'glass'), (9.8, 12, 2.4, 1.2, 0.5, 'white'),
        (6, 6, 0.9, 0.9, 1.0, 'glass'), (12, 5.5, 0.8, 0.8, 0.9, 'white')]:
    glass_shards.append(box([x, 0.0, z], [x + w, h, z + d], c))

MODELS = {
    "trap_bear": bear_open, "trap_bear_closed": bear_closed,
    "trap_electric": post, "trap_electric_on": post_on,
    "trap_rope": rope, "trap_rope_line": rope_line, "trap_rope_line_top": rope_line_top,
    "trap_net": net, "trap_mask": mask,
    "trap_glass": glass_shards,
}
os.makedirs(os.path.join(A, "models", "block"), exist_ok=True)
os.makedirs(os.path.join(A, "blockstates"), exist_ok=True)
for name, els in MODELS.items():
    with open(os.path.join(A, "models", "block", name + ".json"), "w", encoding="utf8") as f:
        json.dump(model(els), f, indent=1)

# blockstates: усі блоки мають властивість closed
CLOSED = {"trap_bear": "trap_bear_closed", "trap_rope_line": "trap_rope_line_top",
          "trap_electric": "trap_electric_on"}
for name in ("trap_bear", "trap_electric", "trap_rope", "trap_rope_line", "trap_net", "trap_mask", "trap_glass"):
    closed = "maniac:block/" + CLOSED.get(name, name)
    state = {"variants": {"closed=false": {"model": "maniac:block/" + name},
                          "closed=true": {"model": closed}}}
    with open(os.path.join(A, "blockstates", name + ".json"), "w", encoding="utf8") as f:
        json.dump(state, f, indent=1)
print("ok", sum(len(v) for v in MODELS.values()), "elements")
