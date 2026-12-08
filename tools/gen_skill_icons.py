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

T=(0,0,0,0)
def new(): return [[T]*16 for _ in range(16)]
def put(g,x,y,c):
    if 0<=x<16 and 0<=y<16: g[y][x]=(c[0],c[1],c[2],255)
def line(g,x0,y0,x1,y1,c,w=1):
    n=int(max(abs(x1-x0),abs(y1-y0)))*2+1
    for i in range(n+1):
        t=i/n; x=x0+(x1-x0)*t; y=y0+(y1-y0)*t
        for dx in range(w):
            for dy in range(w):
                put(g,int(round(x))+dx,int(round(y))+dy,c)
def outline(g,col=(25,22,24)):
    o=[r[:] for r in g]
    for y in range(16):
        for x in range(16):
            if g[y][x][3]==0:
                for dx,dy in ((1,0),(-1,0),(0,1),(0,-1)):
                    nx,ny=x+dx,y+dy
                    if 0<=nx<16 and 0<=ny<16 and g[ny][nx][3]>0:
                        o[y][x]=(*col,255); break
    return o

# кулак
fist=new()
skin=(232,190,150); sh=(190,140,105); hi=(250,220,190)
for x in range(3,13):
    for y in range(4,10): put(fist,x,y,skin)
for x in range(4,12):
    for y in range(10,13): put(fist,x,y,sh if y==12 else skin)
for x in (5,8,11):
    for y in range(4,9): put(fist,x,y,sh)
for x in range(3,13): put(fist,x,4,hi)
for x in range(2,5):
    for y in range(8,12): put(fist,x,y,skin)
put(fist,2,8,hi)
for x in range(5,11): put(fist,x,13,(200,45,45))   # браслет-смуга
fist=outline(fist)

# око
eye=new()
cx,cy,a,b=7.5,7.5,7.0,4.6
for y in range(16):
    for x in range(16):
        e=((x-cx)/a)**2+((y-cy)/b)**2
        if e<=1.0: put(eye,x,y,(235,235,240))
for y in range(16):
    for x in range(16):
        if (x-cx)**2+(y-cy)**2<=9.5: put(eye,x,y,(205,40,40))
for y in range(16):
    for x in range(16):
        if (x-cx)**2+(y-cy)**2<=2.6: put(eye,x,y,(15,15,18))
put(eye,6,6,(255,255,255))
eye=outline(eye)

# біг
run=new()
w=(240,240,245)
for x in range(9,13):
    for y in range(1,5):
        if (x-10.5)**2+(y-2.5)**2<=2.6: put(run,x,y,w)
line(run,10,5,7,10,w,2)           # тулуб
line(run,9,6,13,8,w,1)            # рука вперед
line(run,9,6,5,5,w,1)             # рука назад
line(run,7,10,11,13,w,1)          # нога вперед
line(run,7,10,3,13,w,1)           # нога назад
for y,xs in ((5,(0,1)),(8,(0,2)),(11,(1,3))):
    for x in xs: put(run,x,y,(200,200,210))
run=outline(run)

# мачете
mach=new()
steel=(205,210,220); dk=(120,125,138); brown=(110,75,45)
line(mach,4,12,12,4,steel,2)
line(mach,5,13,13,5,dk,1)
line(mach,3,13,1,15,brown,2)
put(mach,4,12,(60,45,30)); put(mach,3,12,(60,45,30)); put(mach,4,13,(60,45,30))
for (x,y) in [(14,9),(15,8),(15,7),(14,2),(15,3)]:
    put(mach,x,y,(205,40,40))
for (x,y) in [(9,14),(10,15),(11,15)]:
    put(mach,x,y,(205,40,40))
mach=outline(mach)

icons={'skill_fist':fist,'skill_eye':eye,'skill_run':run,'skill_machete':mach}
for n,g in icons.items(): write_png(A+n+'.png',g)
sheet=[[(60,60,66,255)]*64 for _ in range(16)]
for i,n in enumerate(icons):
    for y in range(16):
        for x in range(16):
            if icons[n][y][x][3]>0: sheet[y][i*16+x]=icons[n][y][x]
write_png('/home/claude/tex3/preview.png',sheet,scale=10)
