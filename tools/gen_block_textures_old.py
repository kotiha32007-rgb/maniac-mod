import zlib, struct, random

def write_png(path, px, scale=1):
    h=len(px); w=len(px[0])
    rows=[]
    for y in range(h):
        row=b''
        for x in range(w):
            row+=bytes(px[y][x])*scale
        for _ in range(scale):
            rows.append(b'\x00'+row)
    raw=b''.join(rows)
    def ch(t,d):
        c=struct.pack('>I',len(d))+t+d
        return c+struct.pack('>I',zlib.crc32(t+d)&0xffffffff)
    open(path,'wb').write(b'\x89PNG\r\n\x1a\n'+ch(b'IHDR',struct.pack('>IIBBBBB',w*scale,h*scale,8,6,0,0,0))+ch(b'IDAT',zlib.compress(raw))+ch(b'IEND',b''))

def clamp(v): return max(0,min(255,int(v)))
def shade(c,f): return (clamp(c[0]*f),clamp(c[1]*f),clamp(c[2]*f),255)
def new(): return [[(0,0,0,0)]*16 for _ in range(16)]

# ---------- ГЕНЕРАТОР ----------
def generator():
    rnd=random.Random(1)
    p=new()
    base=(78,82,90)
    for y in range(16):
        for x in range(16):
            n=rnd.uniform(0.9,1.08)
            p[y][x]=shade(base,n)
    # рамка
    for i in range(16):
        for (x,y) in [(i,0),(i,15),(0,i),(15,i)]:
            p[y][x]=shade((30,32,38),1)
        for (x,y) in [(i,1),(1,i)]:
            if 1<=x<=14 and 1<=y<=14: p[y][x]=shade(base,1.25)
        for (x,y) in [(i,14),(14,i)]:
            if 1<=x<=14 and 1<=y<=14: p[y][x]=shade(base,0.7)
    # вентиляційні щілини
    for y in (3,5,7):
        for x in range(3,10):
            p[y][x]=shade((20,22,26),1)
            p[y+1][x]=shade(base,1.2) if y+1<=8 else p[y+1][x]
    # лампочки
    p[3][12]=(60,230,80,255); p[3][13]=(40,170,60,255)
    p[6][12]=(230,50,40,255); p[6][13]=(170,30,30,255)
    # попереджувальні смуги внизу
    for y in range(11,14):
        for x in range(2,14):
            p[y][x]=(235,195,35,255) if ((x+y)//2)%2==0 else (25,25,28,255)
    # іржа
    for _ in range(14):
        x=rnd.randint(2,13); y=rnd.randint(2,13)
        if p[y][x][0]<200 or p[y][x][1]<200:
            if not (11<=y<=13) and not (y in(3,6) and x>=12):
                p[y][x]=shade((140,70,30),rnd.uniform(0.7,1.1))
    return p

# ---------- ЗАБИТІ ДОШКИ ----------
def boards():
    rnd=random.Random(2)
    p=new()
    # задній фон — темна щілина
    for y in range(16):
        for x in range(16):
            p[y][x]=shade((20,14,10),1)
    # 3 горизонтальні дошки по 5px
    plank_cols=[(122,86,50),(108,76,44),(130,94,56)]
    for i,(y0,y1) in enumerate([(0,4),(5,9),(10,14)]):
        for y in range(y0,y1+1):
            for x in range(16):
                n=0.88+0.22*((x*7+y*13+i*5)%5)/4
                n+=rnd.uniform(-0.05,0.05)
                if y==y0: n*=1.18
                if y==y1: n*=0.72
                p[y][x]=shade(plank_cols[i],n)
        # прожилки
        gy=(y0+y1)//2
        for x in range(0,16):
            if (x+i*3)%4!=0:
                p[gy][x]=shade(plank_cols[i],0.75)
    # діагональна дошка поверх
    for t in range(16):
        for d in (-1,0,1):
            x=t; y=15-t+d
            if 0<=y<16:
                f=1.15 if d==-1 else (0.95 if d==0 else 0.7)
                p[y][x]=shade((95,66,38),f*rnd.uniform(0.95,1.05))
    # цвяхи
    for (x,y) in [(1,2),(14,2),(1,7),(14,7),(1,12),(14,12),(7,8)]:
        p[y][x]=(190,190,195,255)
        if x+1<16: p[y][x+1]=(90,90,95,255)
    # тріщини
    for (x,y) in [(5,3),(6,3),(10,12),(11,12),(11,13)]:
        p[y][x]=shade((30,20,12),1)
    return p

# ---------- ВОРОТА ВИХОДУ ----------
def gate():
    rnd=random.Random(3)
    p=new()
    for y in range(16):
        for x in range(16):
            p[y][x]=shade((14,16,18),1)  # темний проріз
    # вертикальні ґрати
    for bx in (1,5,9,13):
        for y in range(16):
            for k,f in enumerate((1.25,1.0,0.7)):
                x=bx+k
                if x<16:
                    p[y][x]=shade((120,125,135),f*rnd.uniform(0.93,1.07))
    # горизонтальні перекладини
    for by in (2,12):
        for x in range(16):
            for k,f in enumerate((1.25,1.0,1.0,0.65)):
                y=by+k
                p[y][x]=shade((105,110,120),f*rnd.uniform(0.93,1.07))
    # заклепки
    for by in (3,13):
        for bx in (2,6,10,14):
            p[by-1 if by==3 else by][bx]=(190,195,205,255)
    # іржа
    for _ in range(22):
        x=rnd.randint(0,15); y=rnd.randint(0,15)
        if p[y][x][0]>60:
            p[y][x]=shade((150,75,30),rnd.uniform(0.7,1.1))
    # зелений індикатор
    p[7][7]=(60,230,90,255); p[7][8]=(60,230,90,255)
    p[8][7]=(35,160,60,255); p[8][8]=(35,160,60,255)
    return p

# ---------- ЛОМ ----------
def crowbar():
    p=new()
    steel=[(210,215,225),(150,155,168),(95,98,110)]
    red=[(230,70,60),(190,40,35),(130,25,22)]
    # основний стрижень по діагоналі (знизу-ліворуч до верху-праворуч)
    for t in range(3,13):
        x=t; y=15-t
        col=red if t<6 else steel
        p[y][x]=(*col[1],255)
        if y-1>=0: p[y-1][x]=(*col[0],255)
        if x+1<16: p[y][x+1]=(*col[2],255)
    # лапка внизу ліворуч
    for (x,y,c) in [(2,13,steel[1]),(1,14,steel[2]),(3,13,steel[0]),(2,14,steel[2])]:
        p[y][x]=(*c,255)
    p[12][3]=(*red[0],255)
    # гачок угорі праворуч
    for (x,y,c) in [(13,2,steel[1]),(14,2,steel[0]),(14,3,steel[1]),(14,4,steel[1]),(13,4,steel[2]),(15,3,steel[2])]:
        p[y][x]=(*c,255)
    # обводка темна
    out=[[ (0,0,0,0) for _ in range(16)] for _ in range(16)]
    for y in range(16):
        for x in range(16):
            out[y][x]=p[y][x]
    for y in range(16):
        for x in range(16):
            if p[y][x][3]==0:
                for dx,dy in ((1,0),(-1,0),(0,1),(0,-1)):
                    nx,ny=x+dx,y+dy
                    if 0<=nx<16 and 0<=ny<16 and p[ny][nx][3]>0:
                        out[y][x]=(25,22,24,255); break
    return out

items={'block/generator':generator(),'block/boards':boards(),'block/exit_gate':gate(),'item/crowbar':crowbar()}
for k,v in items.items():
    write_png('/home/claude/tex/'+k+'.png',v)
    write_png('/home/claude/tex/preview/'+k.split('/')[1]+'.png',v,scale=12)
