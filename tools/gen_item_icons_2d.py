import zlib, struct

def write_png(path, grid, scale=1):
    h=len(grid); w=len(grid[0]); rows=[]
    for y in range(h):
        row=b''.join(bytes(grid[y][x])*scale for x in range(w))
        for _ in range(scale): rows.append(b'\x00'+row)
    raw=b''.join(rows)
    def ch(t,d):
        c=struct.pack('>I',len(d))+t+d
        return c+struct.pack('>I',zlib.crc32(t+d)&0xffffffff)
    open(path,'wb').write(b'\x89PNG\r\n\x1a\n'+ch(b'IHDR',struct.pack('>IIBBBBB',w*scale,h*scale,8,6,0,0,0))+ch(b'IDAT',zlib.compress(raw))+ch(b'IEND',b''))

T=(0,0,0,0)
def grid_from(d):
    g=[[T]*16 for _ in range(16)]
    for (x,y),c in d.items():
        if 0<=x<16 and 0<=y<16: g[y][x]=(c[0],c[1],c[2],255)
    return g
def outline(g, col=(30,26,28,255)):
    o=[row[:] for row in g]
    for y in range(16):
        for x in range(16):
            if g[y][x][3]==0:
                for dx,dy in ((1,0),(-1,0),(0,1),(0,-1)):
                    nx,ny=x+dx,y+dy
                    if 0<=nx<16 and 0<=ny<16 and g[ny][nx][3]>0:
                        o[y][x]=col; break
    return o
def from_ascii(rows, pal):
    d={}
    for y,r in enumerate(rows):
        assert len(r)==16,(y,len(r),r)
        for x,ch in enumerate(r):
            if ch in pal: d[(x,y)]=pal[ch]
    return d

# --- аптечка ---
medkit=from_ascii([
"................",
"................",
"......kkkk......",
".....k....k.....",
"..kkkkkkkkkkkk..",
"..kwwwwwwwwwwk..",
"..kwwwwrrwwwwk..",
"..kwwwwrrwwwwk..",
"..kwwrrrrrrwwk..",
"..kwwrrrrrrwwk..",
"..kwwwwrrwwwwk..",
"..kwwwwrrwwwwk..",
"..kwwwwwwwwwwk..",
"..kkkkkkkkkkkk..",
"................",
"................"],
{'k':(60,48,48),'w':(235,235,240),'r':(210,40,40)})

# --- бандаж ---
bandage=from_ascii([
"................",
"................",
"....kkkkkkkk....",
"...kwwwwwwwwk...",
"..kwwbbbbbbwwk..",
"..kwbkkkkkkbwk..",
"..kwbkwwwwkbwk..",
"..kwbkwkkwkbwk..",
"..kwbkwkkwkbwk..",
"..kwbkwwwwkbwk..",
"..kwbkkkkkkbwk..",
"..kwwbbbbbbwwk..",
"...kwwwwwwwwk...",
"....kkkkkkkk....",
"................",
"................"],
{'k':(70,60,55),'w':(240,240,238),'b':(215,195,160)})

# --- гайковий ключ ---
def wrench():
    d={}
    steel=(185,190,200); dk=(120,125,138); lt=(228,231,238)
    for t in range(8):
        x=3+t; y=12-t
        d[(x,y)]=steel; d[(x+1,y)]=dk
        if (x,y-1) not in d: d[(x,y-1)]=lt
    for x in range(9,15):
        for y in range(1,7):
            if (x-11.5)**2+(y-3.5)**2<=7.5: d[(x,y)]=steel
    for x in range(13,15):
        for y in range(1,4):
            d.pop((x,y),None)
    for p in [(10,3),(10,4),(11,2)]:
        if p in d: d[p]=lt
    for p in [(11,6),(12,5),(10,5)]:
        if p in d: d[p]=dk
    return d

# --- адреналін (шприц) ---
def adrenaline():
    d={}
    glass=(205,230,240); liq=(250,215,50); dk=(140,150,160); red=(210,50,50)
    for t in range(7):
        x=5+t; y=10-t
        c=liq if t<4 else glass
        d[(x,y)]=c; d[(x+1,y)]=c
    for t in range(1,4): d[(5-t,10+t)]=dk
    d[(12,3)]=dk; d[(13,2)]=dk
    d[(14,1)]=red; d[(13,1)]=red; d[(14,2)]=red
    d[(11,5)]=dk; d[(6,9)]=(255,240,120)
    return d

# --- щит ---
def shield():
    d={}
    blue=(70,105,165); lt=(110,145,200); dk=(45,70,120); em=(225,225,235)
    for y in range(1,15):
        hw=6 if y<=8 else max(0,6-(y-8))
        for x in range(8-hw,8+hw):
            c=blue
            if x==8-hw: c=lt
            if x==7+hw: c=dk
            d[(x,y)]=c
    for y in range(4,11): d[(7,y)]=em; d[(8,y)]=em
    for x in range(5,11): d[(x,6)]=em
    return d

# --- енергетик ---
def energy():
    d={}
    red=(200,45,45); hi=(235,95,95); dk=(145,25,25); sil=(195,198,208); sil2=(235,238,245)
    for y in range(2,15):
        for x in range(5,11):
            c=red
            if x==5: c=hi
            if x==10: c=dk
            d[(x,y)]=c
    for x in range(5,11):
        d[(x,2)]=sil2; d[(x,3)]=sil; d[(x,14)]=sil; d[(x,13)]=sil
    bolt=[(8,5),(7,6),(8,6),(7,7),(8,7),(9,7),(8,8),(9,8),(7,9),(8,9),(8,10)]
    for p in bolt: d[p]=(250,225,60)
    return d

# --- ліхтарик ---
def flashlight():
    d={}
    body=(70,72,80); hi=(115,118,130); steel=(170,175,185); lens=(255,238,130)
    for t in range(6):
        x=3+t; y=12-t
        d[(x,y)]=body; d[(x+1,y)]=hi
    for t in range(3):
        x=9+t; y=6-t
        d[(x,y)]=steel; d[(x+1,y)]=steel; d[(x,y-1)]=steel; d[(x+1,y-1)]=steel
    d[(12,3)]=lens; d[(13,3)]=lens; d[(12,2)]=lens; d[(13,2)]=lens
    d[(13,1)]=(255,250,200); d[(14,2)]=(255,250,200)
    return d

icons={
 'medkit':outline(grid_from(medkit)),
 'bandage':outline(grid_from(bandage)),
 'wrench':outline(grid_from(wrench())),
 'adrenaline':outline(grid_from(adrenaline())),
 'shield':outline(grid_from(shield())),
 'energy_drink':outline(grid_from(energy())),
 'flashlight':outline(grid_from(flashlight())),
}
for n,g in icons.items():
    write_png('/home/claude/tex2/item/%s.png'%n,g)

# превʼю: 4x2 сітка зі сірим фоном
names=list(icons)
sheet=[[(120,120,125,255)]*(16*4) for _ in range(16*2)]
for i,n in enumerate(names):
    ox=(i%4)*16; oy=(i//4)*16
    for y in range(16):
        for x in range(16):
            if icons[n][y][x][3]>0: sheet[oy+y][ox+x]=icons[n][y][x]
write_png('/home/claude/tex2/preview/sheet.png',sheet,scale=8)
print(names)
