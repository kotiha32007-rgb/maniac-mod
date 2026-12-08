import json, math, os
from PIL import Image, ImageDraw

A='/home/claude/maniac-mod/src/main/resources/assets/maniac'

# ---------- палітра: 16 кольорів, клітинки 4x4 ----------
COLORS=[
 ('black',(35,35,40)),('dsteel',(80,84,92)),('steel',(150,155,165)),('lsteel',(210,214,222)),
 ('red',(200,40,40)),('dred',(130,25,25)),('yellow',(245,205,50)),('green',(60,220,90)),
 ('white',(238,238,240)),('wood',(120,85,50)),('orange',(230,130,40)),('blue',(70,105,165)),
 ('glass',(205,230,240)),('rust',(140,75,35)),('beige',(215,195,160)),('void',(15,15,18)),
]
PAL={n:i for i,(n,_) in enumerate(COLORS)}
RGB={n:c for n,c in COLORS}

img=Image.new('RGBA',(16,16))
for i,(n,c) in enumerate(COLORS):
    cx,cy=i%4,i//4
    for y in range(4):
        for x in range(4):
            img.putpixel((cx*4+x,cy*4+y),(*c,255))
img.save(A+'/textures/block/palette.png')

def uvc(color):
    i=PAL[color]; cx,cy=i%4,i//4
    return [cx*4+1,cy*4+1,cx*4+3,cy*4+3]

FACES=("north","south","east","west","up","down")
def box(frm,to,color,rot=None):
    e={"from":frm,"to":to,"faces":{f:{"uv":uvc(color),"texture":"#p"} for f in FACES}}
    if rot: e["rotation"]=rot
    e['_color']=color
    return e
def texbox(frm,to,tex="#tex"):
    return {"from":frm,"to":to,"faces":{f:{"uv":[0,0,16,16],"texture":tex} for f in FACES},'_color':None}

def clean(els):
    return [{k:v for k,v in e.items() if not k.startswith('_')} for e in els]

TOOLROT={"origin":[8,8,8],"axis":"z","angle":-45}

# ---------- БЛОК: ГЕНЕРАТОР ----------
generator=[
 box([0,0,0],[16,2,16],'black'),
 box([0,2,3],[1,3,13],'dsteel'), box([15,2,3],[16,3,13],'dsteel'),
 texbox([1,2,2],[15,11,14]),
 box([3,11,4],[10,14,12],'red'),
 box([3,13.5,4],[10,14,12],'dred'),
 box([5,14,7],[7.5,15.2,9.5],'yellow'),
 box([11,11,10],[13,15,12],'dsteel'),
 box([10.5,15,9.5],[13.5,16,12.5],'steel'),
 box([11,8,1.4],[13,9.2,2],'green'),
 box([11,5,1.4],[13,6.2,2],'red'),
 box([3,4,1.5],[9,8,2],'void'),
 box([3.5,4.5,1.4],[8.5,5.2,2],'steel'),
 box([3.5,6,1.4],[8.5,6.7,2],'steel'),
 box([2,0,2],[4,3,4],'dsteel'), box([12,0,2],[14,3,4],'dsteel'),
]
gen_model={"parent":"minecraft:block/block",
 "textures":{"tex":"maniac:block/generator","p":"maniac:block/palette","particle":"maniac:block/generator"},
 "elements":clean(generator)}

# ---------- БЛОК: ВОРОТА (тонкі, товщина по Z 6..10) ----------
gate=[
 box([0,0,6],[2,16,10],'dsteel'), box([14,0,6],[16,16,10],'dsteel'),
 box([2,14,6],[14,16,10],'dsteel'), box([2,0,6],[14,2,10],'dsteel'),
 box([2,7,7],[14,9,9],'steel'),
]
for bx in (3.5,6.5,9.5,12.5):
    gate.append(box([bx,2,7.2],[bx+1,14,8.8],'steel'))
gate += [
 box([7,7.4,9],[9,8.6,9.4],'green'),
 box([0,12,9.9],[2,14,10.1],'rust'),
 box([14,3,5.9],[16,5,6.1],'rust'),
]
gate_model={"parent":"minecraft:block/block",
 "textures":{"p":"maniac:block/palette","particle":"maniac:block/exit_gate"},
 "elements":clean(gate)}

# ---------- ПРЕДМЕТИ-ІНСТРУМЕНТИ (діагональні, як спрайти) ----------
crowbar=[
 box([7,0,7],[9,8,9],'red',TOOLROT),
 box([7,8,7],[9,13,9],'steel',TOOLROT),
 box([7,13,7],[12,15,9],'steel',TOOLROT),
 box([10.5,10.5,7],[12,15,9],'steel',TOOLROT),
 box([5.5,0,7],[9,1.5,9],'dsteel',TOOLROT),
 box([5.5,0,7],[7,3.5,9],'dsteel',TOOLROT),
]
wrench=[
 box([7,0,7],[9,10,9],'steel',TOOLROT),
 box([7,0,7],[9,1.2,9],'dsteel',TOOLROT),
 box([5,10,7],[11,12,9],'steel',TOOLROT),
 box([5,12,7],[7,15.5,9],'steel',TOOLROT),
 box([9,12,7],[11,15.5,9],'steel',TOOLROT),
 box([6.8,5,7],[9.2,6,9],'lsteel',TOOLROT),
]
flashlight=[
 box([7,0,7],[9,9,9],'dsteel',TOOLROT),
 box([6.7,2,6.7],[9.3,3,9.3],'black',TOOLROT),
 box([6.7,5,6.7],[9.3,6,9.3],'black',TOOLROT),
 box([8.8,6.5,7.4],[9.6,8,8.6],'red',TOOLROT),
 box([5.8,9,5.8],[10.2,12.5,10.2],'steel',TOOLROT),
 box([6.2,12.5,6.2],[9.8,13.5,9.8],'yellow',TOOLROT),
]
syringe=[
 box([7,3,7],[9,8,9],'yellow',TOOLROT),
 box([7,8,7],[9,11,9],'glass',TOOLROT),
 box([5.5,10.5,7],[10.5,11.5,9],'lsteel',TOOLROT),
 box([7.75,11.5,7.75],[8.25,14,8.25],'steel',TOOLROT),
 box([6.2,14,6.8],[9.8,15.2,9.2],'red',TOOLROT),
 box([7.7,0,7.7],[8.3,3,8.3],'steel',TOOLROT),
 box([7.4,2.5,7.4],[8.6,3.2,8.6],'dsteel',TOOLROT),
]

# ---------- ПРЕДМЕТИ-КОРОБКИ ----------
medkit=[
 box([2,0,4],[14,9,12],'white'),
 box([2,4.6,4],[14,5.1,12],'steel'),
 box([5,3,12],[11,5,12.3],'red'),
 box([7,1.2,12],[9,6.8,12.3],'red'),
 box([5,9,7.2],[6,11,8.8],'black'), box([10,9,7.2],[11,11,8.8],'black'),
 box([5,10.4,7.2],[11,11.4,8.8],'black'),
 box([3.5,3.5,12],[4.5,6,12.3],'dsteel'), box([11.5,3.5,12],[12.5,6,12.3],'dsteel'),
]
bandage=[
 box([4,0,4],[12,5,12],'white'),
 box([3.8,1.4,3.8],[12.2,3.4,12.2],'beige'),
 box([7,5,7],[9,5.1,9],'void'),
 box([12,0,6],[14.5,0.5,10],'white'),
 box([4,5,4],[12,5.5,12],'beige'),
]
shield=[
 box([2,9,7],[14,15,8.5],'blue'),
 box([3,6,7],[13,9,8.5],'blue'),
 box([4,3,7],[12,6,8.5],'blue'),
 box([6,1.5,7],[10,3,8.5],'blue'),
 box([2,9,8.5],[14,10,8.8],'steel'),
 box([7.2,3.5,8.5],[8.8,14,8.9],'white'),
 box([4,10,8.5],[12,11.5,8.9],'white'),
 box([7,6.5,6],[9,10.5,7],'wood'),
]
energy=[
 box([5.5,0.8,5.5],[10.5,9.2,10.5],'red'),
 box([5.5,0,5.5],[10.5,0.8,10.5],'steel'),
 box([5.5,9.2,5.5],[10.5,10,10.5],'steel'),
 box([5.4,4,5.4],[10.6,6.2,10.6],'yellow'),
 box([7.5,10,7.5],[9,10.5,8.5],'lsteel'),
 box([5.5,6.2,5.5],[10.5,8,10.5],'dred'),
]

DISPLAY_TOOL={
 "thirdperson_righthand":{"rotation":[0,-90,55],"translation":[0,4,0.5],"scale":[0.85,0.85,0.85]},
 "thirdperson_lefthand":{"rotation":[0,90,-55],"translation":[0,4,0.5],"scale":[0.85,0.85,0.85]},
 "firstperson_righthand":{"rotation":[0,-90,25],"translation":[1.13,3.2,1.13],"scale":[0.68,0.68,0.68]},
 "firstperson_lefthand":{"rotation":[0,90,-25],"translation":[1.13,3.2,1.13],"scale":[0.68,0.68,0.68]},
 "gui":{"rotation":[15,-30,0],"translation":[0,0,0],"scale":[0.95,0.95,0.95]},
 "ground":{"rotation":[0,0,0],"translation":[0,2,0],"scale":[0.5,0.5,0.5]},
 "fixed":{"rotation":[0,180,0],"translation":[0,0,0],"scale":[0.9,0.9,0.9]},
}
def tool_model(els):
    return {"gui_light":"side","textures":{"p":"maniac:block/palette","particle":"maniac:block/palette"},
            "elements":clean(els),"display":DISPLAY_TOOL}
def box_model(els):
    return {"parent":"minecraft:block/block",
            "textures":{"p":"maniac:block/palette","particle":"maniac:block/palette"},
            "elements":clean(els)}

def save(path,obj):
    os.makedirs(os.path.dirname(path),exist_ok=True)
    json.dump(obj,open(path,'w',encoding='utf-8'),indent=1)

save(A+'/models/block/generator.json',gen_model)
save(A+'/models/block/exit_gate.json',gate_model)
save(A+'/models/item/crowbar.json',tool_model(crowbar))
save(A+'/models/item/wrench.json',tool_model(wrench))
save(A+'/models/item/flashlight.json',tool_model(flashlight))
save(A+'/models/item/adrenaline.json',tool_model(syringe))
save(A+'/models/item/medkit.json',box_model(medkit))
save(A+'/models/item/bandage.json',box_model(bandage))
save(A+'/models/item/shield.json',box_model(shield))
save(A+'/models/item/energy_drink.json',box_model(energy))

# ---------- БЛОК: ГАК (сторона, куди висить гравець: північ, -Z) ----------
hook=[
 box([4,2,12],[12,16,16],'dsteel'),
 box([5,4,11.6],[6.5,5.5,12],'rust'), box([9.5,10,11.6],[11,11.5,12],'rust'),
 box([5,13,11.6],[11,14.5,12],'steel'),
 box([6.5,12.5,3],[9.5,15.5,12],'steel'),
 box([6.5,8,3],[9.5,12.5,5.5],'steel'),
 box([6.5,6.5,3],[9.5,9,8.5],'steel'),
 box([6.5,6.5,7],[9.5,10.5,8.5],'steel'),
 box([6.5,12.5,3],[9.5,13.3,12],'rust'),
]
hook_model={"parent":"minecraft:block/block",
 "textures":{"p":"maniac:block/palette","particle":"maniac:block/palette"},
 "elements":clean(hook)}
save(A+'/models/block/hook.json',hook_model)
save(A+'/models/item/hook.json',{"parent":"maniac:block/hook"})
save(A+'/blockstates/hook.json',{"variants":{
 "facing=north":{"model":"maniac:block/hook"},
 "facing=east":{"model":"maniac:block/hook","y":90},
 "facing=south":{"model":"maniac:block/hook","y":180},
 "facing=west":{"model":"maniac:block/hook","y":270}}})

# ---------- ПРЕВʼЮ (грубий ізометричний рендер) ----------
def rot_z(p,angle,origin):
    a=math.radians(angle)
    x,y,z=p[0]-origin[0],p[1]-origin[1],p[2]-origin[2]
    nx=x*math.cos(a)-y*math.sin(a); ny=x*math.sin(a)+y*math.cos(a)
    return (nx+origin[0],ny+origin[1],z+origin[2])

def render(els,yaw,pitch,tex_color=(120,125,135),size=200):
    polys=[]
    cy,cp=math.cos(math.radians(yaw)),math.sin(math.radians(yaw))
    pc,ps=math.cos(math.radians(pitch)),math.sin(math.radians(pitch))
    def proj(p):
        x,y,z=p[0]-8,p[1]-8,p[2]-8
        x2=x*cy+z*cp; z2=-x*cp+z*cy
        y3=y*pc-z2*ps; z3=y*ps+z2*pc
        return (x2,y3,z3)
    for e in els:
        fx,fy,fz=e['from']; tx,ty,tz=e['to']
        col=RGB.get(e.get('_color'),tex_color) if e.get('_color') else tex_color
        v={(i,j,k):(fx if i==0 else tx,fy if j==0 else ty,fz if k==0 else tz) for i in (0,1) for j in (0,1) for k in (0,1)}
        if 'rotation' in e:
            r=e['rotation']; v={k:rot_z(p,r['angle'],r['origin']) for k,p in v.items()}
        faces={'up':([(0,1,0),(1,1,0),(1,1,1),(0,1,1)],1.0),'down':([(0,0,0),(1,0,0),(1,0,1),(0,0,1)],0.5),
               'north':([(0,0,0),(1,0,0),(1,1,0),(0,1,0)],0.8),'south':([(0,0,1),(1,0,1),(1,1,1),(0,1,1)],0.8),
               'west':([(0,0,0),(0,0,1),(0,1,1),(0,1,0)],0.6),'east':([(1,0,0),(1,0,1),(1,1,1),(1,1,0)],0.6)}
        for name,(idx,sh) in faces.items():
            pts=[proj(v[i]) for i in idx]
            depth=sum(p[2] for p in pts)/4
            polys.append((depth,[(p[0],p[1]) for p in pts],tuple(int(c*sh) for c in col)))
    polys.sort(key=lambda t:t[0])
    im=Image.new('RGB',(size,size),(90,92,98)); d=ImageDraw.Draw(im)
    s=size/26.0
    for depth,pts,col in polys:
        d.polygon([(size/2+x*s,size/2-y*s) for x,y in pts],fill=col,outline=(20,20,22))
    return im

sheets=[('generator',generator,45+180,28),('gate',gate,35,25),('crowbar',crowbar,-25,15),('wrench',wrench,-25,15),
        ('flashlight',flashlight,-25,15),('syringe',syringe,-25,15),('medkit',medkit,45+180,28),('bandage',bandage,45+180,28),
        ('shield',shield,35,20),('energy',energy,45+180,28),('hook',hook,45+180,25)]
sheet=Image.new('RGB',(200*4,200*3))
for i,(n,els,yaw,pit) in enumerate(sheets):
    sheet.paste(render(els,yaw,pit,tex_color=(110,114,124)),((i%4)*200,(i//4)*200))
sheet.save('/home/claude/m3d/preview.png')
print('ok')
