"""Іконки пасток 16x16: src/main/resources/assets/maniac/textures/gui/trap_0..5.png"""
import os
from PIL import Image, ImageDraw

OUT = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources",
                   "assets", "maniac", "textures", "gui")

def save(name, img):
    img.save(os.path.join(OUT, name))

def new():
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    return im, ImageDraw.Draw(im)

# 0 капкан: дві щелепи із зубами
im, d = new()
d.rectangle([2, 11, 13, 13], fill=(70, 70, 78, 255))
d.arc([1, 3, 14, 15], 180, 360, fill=(170, 175, 185, 255), width=2)
for x in range(3, 14, 2):
    d.point((x, 8), fill=(235, 235, 240, 255))
    d.point((x, 9), fill=(200, 205, 215, 255))
d.point((7, 12), fill=(200, 60, 60, 255)); d.point((8, 12), fill=(200, 60, 60, 255))
save("trap_0.png", im)

# 1 електрична розтяжка: блискавка
im, d = new()
d.ellipse([1, 1, 14, 14], fill=(20, 30, 60, 255), outline=(70, 120, 220, 255))
d.polygon([(9, 1), (4, 8), (7, 8), (6, 15), (12, 6), (8, 6)], fill=(250, 220, 40, 255))
save("trap_1.png", im)

# 2 мотузка: бухта
im, d = new()
for r, c in [(6, (150, 105, 55, 255)), (4, (190, 145, 85, 255)), (2, (150, 105, 55, 255))]:
    d.ellipse([8 - r, 9 - r, 8 + r, 9 + r], outline=c, width=1)
d.line([8, 0, 8, 4], fill=(190, 145, 85, 255), width=1)
save("trap_2.png", im)

# 3 сітка
im, d = new()
c = (150, 200, 225, 255)
for i in range(1, 16, 4):
    d.line([i, 1, i, 14], fill=c)
    d.line([1, i, 14, i], fill=c)
d.line([1, 1, 14, 14], fill=(100, 150, 185, 255))
save("trap_3.png", im)

# 4 уламки скла
im, d = new()
d.polygon([(2, 12), (6, 4), (8, 12)], fill=(170, 220, 240, 255), outline=(235, 250, 255, 255))
d.polygon([(8, 13), (11, 2), (14, 13)], fill=(140, 200, 230, 255), outline=(235, 250, 255, 255))
d.polygon([(5, 14), (7, 9), (10, 14)], fill=(210, 240, 250, 255))
save("trap_4.png", im)

# 5 маска темряви
im, d = new()
d.ellipse([2, 1, 13, 14], fill=(40, 25, 60, 255), outline=(110, 80, 150, 255))
d.rectangle([4, 6, 6, 8], fill=(240, 240, 250, 255))
d.rectangle([9, 6, 11, 8], fill=(240, 240, 250, 255))
d.line([5, 11, 10, 11], fill=(110, 80, 150, 255))
save("trap_5.png", im)
