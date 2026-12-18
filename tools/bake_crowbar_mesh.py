"""white_mesh лома (GLB) -> crowbar.bin + crowbar_mesh.png. Зайву окрему деталь (капсула) викидаємо,
червоний стрижень, чорний кінець, біло-блакитний дзьоб."""
import sys, struct, json, numpy as np
from scipy import sparse
from scipy.sparse.csgraph import connected_components
from PIL import Image
glb,out_bin,out_png=sys.argv[1:4]
d=open(glb,'rb').read();off=12
while off<len(d):
    cl,ct=struct.unpack('<II',d[off:off+8]);ch=d[off+8:off+8+cl]
    if ct==0x4E4F534A: js=json.loads(ch)
    else: bn=ch
    off+=8+cl
pr=js['meshes'][0]['primitives'][0]
def get(i):
    a=js['accessors'][i];b=js['bufferViews'][a['bufferView']]
    ct={5126:np.float32,5125:np.uint32,5123:np.uint16}[a['componentType']]
    n={'SCALAR':1,'VEC3':3}[a['type']]
    arr=np.frombuffer(bn,ct,a['count']*n,b.get('byteOffset',0)+a.get('byteOffset',0))
    return arr.reshape(-1,n) if n>1 else arr
V=get(pr['attributes']['POSITION']).astype(np.float64);F=get(pr['indices']).reshape(-1,3).astype(int)
# зв'язні компоненти: лишаємо найбільшу
N=len(V);e=np.concatenate([F[:,[0,1]],F[:,[1,2]]])
g=sparse.coo_matrix((np.ones(len(e)),(e[:,0],e[:,1])),shape=(N,N))
nc,lab=connected_components(g,directed=False)
big=np.bincount(lab[F[:,0]]).argmax()
F=F[lab[F[:,0]]==big]
T=V[F];c=T.mean(1)
ctr=(T.reshape(-1,3).min(0)+T.reshape(-1,3).max(0))/2
T=T-ctr;c=c-ctr
n=np.cross(T[:,1]-T[:,0],T[:,2]-T[:,0]);n/=np.linalg.norm(n,axis=1,keepdims=True)+1e-12
y0,y1=c[:,1].min(),c[:,1].max();h=y1-y0
col=np.zeros(len(F),int)                       # 0 червоний, 1 чорний, 2 біло-блакитний
col[c[:,1]<y0+0.13*h]=1
col[c[:,1]>y0+0.80*h]=2
uv={0:(0.25,0.25),1:(0.75,0.25),2:(0.25,0.75)}
img=np.zeros((8,8,4),np.uint8);img[:]=(200,35,35,255)
img[:4,4:]=(25,25,28,255);img[4:,:4]=(200,225,245,255);img[4:,4:]=(200,35,35,255)
Image.fromarray(img).save(out_png)
with open(out_bin,'wb') as f:
    f.write(struct.pack('>ii',0x4A534E31,1));f.write(struct.pack('>i3f',len(F),0,0,0))
    for i in range(len(F)):
        f.write(struct.pack('>3f',*n[i]));u,v=uv[col[i]]
        for k in range(3): f.write(struct.pack('>3f2f',*T[i,k],u,v))
print('tris',len(F),[int((col==k).sum()) for k in range(3)])
np.save('/tmp/crow_col.npy',col);np.save('/tmp/crow_c.npy',c)
