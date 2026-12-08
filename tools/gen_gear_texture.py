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

N=32
g=[[(0,0,0,0)]*N for _ in range(N)]
cx=cy=(N-1)/2
for y in range(N):
    for x in range(N):
        dx,dy=x-cx,y-cy
        r=math.hypot(dx,dy); th=math.atan2(dy,dx)
        rt=12.5+(2.6 if math.cos(8*th)>0 else 0)
        if r>rt: continue
        hole = 4.2 < r < 8.6
        spoke=False
        for k in range(5):
            a=k*2*math.pi/5+math.pi/2
            d=abs(((th-a+math.pi)%(2*math.pi))-math.pi)
            if d<0.21 and r<=10: spoke=True
        if hole and not spoke: continue
        if r<=2.2: g[y][x]=(30,36,48,255); continue
        shade=0.78+0.3*((-dx-dy)/(2*rt))
        base=(118,150,190)
        c=tuple(max(0,min(255,int(v*shade))) for v in base)
        g[y][x]=(c[0],c[1],c[2],255)
# контур
o=[r[:] for r in g]
for y in range(N):
    for x in range(N):
        if g[y][x][3]==0:
            for dx,dy in ((1,0),(-1,0),(0,1),(0,-1)):
                nx,ny=x+dx,y+dy
                if 0<=nx<N and 0<=ny<N and g[ny][nx][3]>0:
                    o[y][x]=(20,28,40,255); break
write_png(A+'gear.png',o)
write_png('/home/claude/tex4/gear_preview.png',o,scale=8)
print('ok')
