"""Модель предмета «Каністра з бензином»: src/main/resources/assets/maniac/models/item/gasoline.json"""
import json, os

A = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources", "assets", "maniac")
NAMES = ['black', 'dsteel', 'steel', 'lsteel', 'red', 'dred', 'yellow', 'green',
         'white', 'wood', 'orange', 'blue', 'glass', 'rust', 'beige', 'void']
PAL = {n: i for i, n in enumerate(NAMES)}
FACES = ("north", "south", "east", "west", "up", "down")


def uvc(c):
    i = PAL[c]
    return [(i % 4) * 4 + 1, (i // 4) * 4 + 1, (i % 4) * 4 + 3, (i // 4) * 4 + 3]


def box(f, t, c):
    return {"from": f, "to": t, "faces": {k: {"uv": uvc(c), "texture": "#p"} for k in FACES}}


els = [
    box([3.5, 0, 4.5], [12.5, 12, 11.5], 'dred'),         # корпус: темно-червоний, трохи вищий за ширину
    box([4, 0.5, 4.3], [12, 11.5, 4.5], 'red'),           # світліші панелі спереду й ззаду
    box([4, 0.5, 11.5], [12, 11.5, 11.7], 'red'),
    box([5.6, 0.7, 4.2], [6.2, 11.3, 4.4], 'dred'),       # вертикальні ребра
    box([7.7, 0.7, 4.2], [8.3, 11.3, 4.4], 'dred'),
    box([9.8, 0.7, 4.2], [10.4, 11.3, 4.4], 'dred'),
    box([5.6, 0.7, 11.6], [6.2, 11.3, 11.8], 'dred'),
    box([7.7, 0.7, 11.6], [8.3, 11.3, 11.8], 'dred'),
    box([9.8, 0.7, 11.6], [10.4, 11.3, 11.8], 'dred'),
    box([3.3, 5.5, 4.4], [12.7, 6.1, 11.6], 'dred'),      # пояс жорсткості
    box([3.5, 11.6, 4.5], [12.5, 12.4, 11.5], 'red'),     # верх
    box([4.3, 12.4, 6.3], [7.3, 14.3, 9.7], 'black'),     # чорний носик-кришка зліва
    box([4.8, 14.3, 7.0], [6.8, 15.0, 9.0], 'black'),
    box([8.6, 12.4, 6.6], [12.0, 14.2, 9.4], 'black'),    # ручка зверху
    box([9.0, 12.4, 7.0], [11.6, 13.4, 9.0], 'void'),
    box([3.5, 0, 4.5], [12.5, 0.8, 11.5], 'black'),       # темний низ
]
base = json.load(open(os.path.join(A, "models", "item", "medkit.json"), encoding="utf8"))
model = {k: v for k, v in base.items() if k != "elements"}
model["elements"] = els
json.dump(model, open(os.path.join(A, "models", "item", "gasoline.json"), "w", encoding="utf8"), indent=1)
print("ok")
