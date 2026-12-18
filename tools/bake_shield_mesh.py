"""white_mesh щита (GLB без UV) -> shield.bin (той самий формат, що jason.bin, 1 група) + shield_mesh.png.
Колір по трикутнику: синій корпус, білий хрест, темно-синя облямівка."""
import sys, struct, json, numpy as np
from scipy import ndimage
from PIL import Image
glb, out_bin, out_png = sys.argv[1:4]
d = open(glb,'rb').read(); off=12
while off < len(d):
    cl,ct = struct.unpack('<II', d[off:off+8]); ch = d[off+8:off+8+cl]
    if ct==0x4E4F534A: js=json.loads(ch)
    else: bn=ch
    off += 8+cl
pr = js['meshes'][0]['primitives'][0]
def get(i):
    a=js['accessors'][i]; b=js['bufferViews'][a['bufferView']]
    ct={5126:np.float32,5125:np.uint32,5123:np.uint16}[a['componentType']]
    n={'SCALAR':1,'VEC3':3}[a['type']]
    arr=np.frombuffer(bn,ct,a['count']*n,b.get('byteOffset',0)+a.get('byteOffset',0))
    return arr.reshape(-1,n) if n>1 else arr
V=get(pr['attributes']['POSITION']).astype(np.float64); F=get(pr['indices']).reshape(-1,3).astype(int)
T=V[F]; c=T.mean(1)
n=np.cross(T[:,1]-T[:,0],T[:,2]-T[:,0]); n/= (np.linalg.norm(n,axis=1,keepdims=True)+1e-12)
# силует у xy
R=200; x0,x1,y0,y1=V[:,0].min(),V[:,0].max(),V[:,1].min(),V[:,1].max()
def px(x,y): return ((x-x0)/(x1-x0)*(R-1)).astype(int), ((y-y0)/(y1-y0)*(R-1)).astype(int)
m=np.zeros((R,R),bool)
ix,iy=px(c[:,0],c[:,1]); m[iy,ix]=True
m=ndimage.binary_closing(ndimage.binary_dilation(m,iterations=2),iterations=3); m=ndimage.binary_fill_holes(m)
dist=ndimage.distance_transform_edt(m)*(x1-x0)/R
cx,cy=c[:,0],c[:,1]
cross=((np.abs(cx+0.03)<0.13)&(cy>-0.52)&(cy<0.58))|((cx>-0.52)&(cx<0.45)&(cy>-0.10)&(cy<0.22))
cross&=np.abs(c[:,2])>0.02
rim=dist[iy,ix]<0.07
col=np.zeros(len(F),int)       # 0 синій, 1 білий, 2 темно-синій
col[rim]=2; col[cross]=1
uv={0:(0.25,0.25),1:(0.75,0.25),2:(0.25,0.75)}
img=np.zeros((8,8,4),np.uint8); img[:]=(40,85,210,255)
img[:4,4:]=(245,245,245,255); img[4:,:4]=(20,45,130,255); img[4:,4:]=(40,85,210,255)
Image.fromarray(img).save(out_png)
pivot=(0.0,0.0,0.0)
with open(out_bin,'wb') as f:
    f.write(struct.pack('>ii',0x4A534E31,1)); f.write(struct.pack('>i3f',len(F),*pivot))
    for i in range(len(F)):
        f.write(struct.pack('>3f',*n[i]))
        u,v=uv[col[i]]
        for k in range(3): f.write(struct.pack('>3f2f',*T[i,k],u,v))
print('tris',len(F),'white',int((col==1).sum()),'rim',int((col==2).sum()))
np.save('/tmp/shield_col.npy',col)
