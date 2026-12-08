import zlib, struct, random

def write_png(path, px, scale=1):
    h=len(px); w=len(px[0]); rows=[]
    for y in range(h):
        row=b''.join(bytes(px[y][x])*scale for x in range(w))
        for _ in range(scale): rows.append(b'\x00'+row)
    raw=b''.join(rows)
    def ch(t,d):
        c=struct.pack('>I',len(d))+t+d
        return c+struct.pack('>I',zlib.crc32(t+d)&0xffffffff)
    open(path,'wb').write(b'\x89PNG\r\n\x1a\n'+ch(b'IHDR',struct.pack('>IIBBBBB',w*scale,h*scale,8,6,0,0,0))+ch(b'IDAT',zlib.compress(raw))+ch(b'IEND',b''))

def clamp(v): return max(0,min(255,int(v)))
def shade(c,f): return (clamp(c[0]*f),clamp(c[1]*f),clamp(c[2]*f),255)

rnd=random.Random(7)
p=[[(12,8,6,255)]*16 for _ in range(16)]  # темні проміжки

planks=[(0,3,(138,98,58)),(5,8,(118,82,48)),(10,14,(150,108,66))]
for i,(y0,y1,col) in enumerate(planks):
    # стик двох шматків дошки в різних місцях
    joint=[10,5,12][i]
    for y in range(y0,y1+1):
        for x in range(16):
            n=1.0
            # довгі прожилки: темніші лінії вздовж дошки зі зміною висоти
            wave=int(round(1.0*((x//4)%2)))  # плавне зміщення
            if y==y0+1+(wave if y1-y0>3 else 0) and (x+i)%7!=0: n=0.74
            if y==y1-1 and (x*3+i)%9<6: n=0.82
            if y==y0: n*=1.18   # світла верхня кромка
            if y==y1: n*=0.70   # темна нижня кромка
            n+=rnd.uniform(-0.05,0.05)
            p[y][x]=shade(col,n)
    # щілина між шматками дошки
    for y in range(y0,y1+1):
        p[y][joint]=shade(col,0.35)
    # сучок
    kx=[3,12,7][i]; ky=(y0+y1)//2
    p[ky][kx]=shade(col,0.45)
    for dx,dy in ((-1,0),(1,0),(0,-1),(0,1)):
        if y0<=ky+dy<=y1: p[ky+dy][kx+dx]=shade(col,0.65)
    # цвяхи на кінцях
    for nx in (1,14):
        p[ky][nx]=(205,205,212,255)
        p[ky][nx+1 if nx==1 else nx-1]=shade(col,0.5)
write_png('/home/claude/tex/block/boards.png',p)
write_png('/home/claude/tex/preview/boards.png',p,scale=12)
