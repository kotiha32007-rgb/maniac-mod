import zlib, struct, math
A='/home/claude/maniac-mod/src/main/resources/assets/maniac/textures/gui/'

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

def lerp(a,b,t): return tuple(int(a[i]+(b[i]-a[i])*t) for i in range(3))

# ---- ромбоподібні слоти 32x32 ----
def diamond(selected):
    g=[[(0,0,0,0)]*32 for _ in range(32)]
    for y in range(32):
        for x in range(32):
            d=abs(x-15.5)+abs(y-15.5)
            if d<=15.5:
                t=y/31.0
                if selected:
                    c=lerp((85,140,200),(14,24,48),t); a=255
                    if d>=13.3: c=(255,255,255)
                else:
                    c=lerp((60,80,115),(24,32,55),t); a=130
                    if d>=14.4: c=(140,160,200); a=190
                g[y][x]=(c[0],c[1],c[2],a)
    return g

# ---- медальйон із серцем 32x32 ----
def emblem():
    g=[[(0,0,0,0)]*32 for _ in range(32)]
    for y in range(32):
        for x in range(32):
            r=math.hypot(x-15.5,y-15.5)
            if r<=15.5:
                if r>=14: g[y][x]=(25,28,36,255)
                elif r>=12.4: g[y][x]=(120,135,160,255)
                else: g[y][x]=lerp((34,38,50),(16,18,26),y/31.0)+(255,)
    for y in range(32):
        for x in range(32):
            nx=(x-15.5)/7.4; ny=-(y-16.5)/7.4
            v=(nx*nx+ny*ny-1)**3-nx*nx*ny**3
            if v<=0:
                t=min(1,max(0,(y-8)/14.0))
                c=lerp((235,80,80),(140,22,34),t)
                if nx<-0.2 and ny>0.35: c=(255,150,150)
                g[y][x]=(c[0],c[1],c[2],255)
    return g

# ---- сегмент-пілюля 8x6 ----
def seg(top,bot):
    g=[[(0,0,0,0)]*8 for _ in range(6)]
    for y in range(6):
        for x in range(8):
            if (y in (0,5)) and (x in (0,7)): continue
            c=lerp(top,bot,y/5.0)
            if y==1: c=lerp(c,(255,255,255),0.25)
            g[y][x]=(c[0],c[1],c[2],255)
    return g

write_png(A+'slot.png',diamond(False))
write_png(A+'slot_sel.png',diamond(True))
write_png(A+'hud_emblem.png',emblem())
write_png(A+'seg_red.png',seg((235,75,75),(150,25,38)))
write_png(A+'seg_blue.png',seg((95,175,255),(30,90,205)))
write_png(A+'seg_gold.png',seg((255,225,95),(205,150,30)))
write_png(A+'seg_empty.png',seg((52,46,56),(36,32,40)))

# превʼю: макет інтерфейсу на сірому фоні
W,H=190,60
sheet=[[(70,95,60,255)]*W for _ in range(H)]
def blit(img,ox,oy):
    for y,row in enumerate(img):
        for x,px in enumerate(row):
            if px[3]==0: continue
            X,Y=ox+x,oy+y
            if 0<=X<W and 0<=Y<H:
                a=px[3]/255.0; b=sheet[Y][X]
                sheet[Y][X]=(int(px[0]*a+b[0]*(1-a)),int(px[1]*a+b[1]*(1-a)),int(px[2]*a+b[2]*(1-a)),255)
blit(emblem(),4,24)
for row,(y,topc,botc,n) in enumerate([(29,(235,75,75),(150,25,38),10),(42,(95,175,255),(30,90,205),7)]):
    for yy in range(y,y+11):
        for xx in range(34,34+93): sheet[yy][xx]=(58,58,70,255) if yy in (y,y+10) or xx in (34,34+92) else (18,18,24,255)
    for i in range(10):
        s=seg(topc,botc) if i<n else seg((52,46,56),(36,32,40))
        blit(s,36+i*9,y+2)
blit(diamond(False),130,26); blit(diamond(False),158,26); blit(diamond(True),144,22)
write_png('/home/claude/tex4/preview.png',sheet,scale=5)
print('ok')
