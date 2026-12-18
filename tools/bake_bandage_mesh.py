"""white_mesh пластиря (GLB, лежить у площині xz) -> bandage.bin + bandage_mesh.png.
Повертаємо стоячи (y'=z, z'=-y); бежева стрічка, світла подушечка посередині з темнішою рамкою."""
import sys, struct, json, numpy as np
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
V=np.stack([V[:,0],V[:,2],-V[:,1]],1)
T=V[F];c=T.mean(1)
n=np.cross(T[:,1]-T[:,0],T[:,2]-T[:,0]);n/=np.linalg.norm(n,axis=1,keepdims=True)+1e-12
pad=(np.abs(c[:,1])<0.25)&(np.abs(c[:,0])<0.40)
edge=pad&((np.abs(c[:,1])>0.22)|(np.abs(c[:,0])>0.37))
col=np.zeros(len(F),int);col[pad]=1;col[edge]=2     # 0 стрічка, 1 подушечка, 2 рамка
uv={0:(0.25,0.25),1:(0.75,0.25),2:(0.25,0.75)}
img=np.zeros((8,8,4),np.uint8);img[:]=(232,196,150,255)
img[:4,4:]=(245,245,240,255);img[4:,:4]=(200,165,120,255);img[4:,4:]=(232,196,150,255)
Image.fromarray(img).save(out_png)
with open(out_bin,'wb') as f:
    f.write(struct.pack('>ii',0x4A534E31,1));f.write(struct.pack('>i3f',len(F),0,0,0))
    for i in range(len(F)):
        f.write(struct.pack('>3f',*n[i]));u,v=uv[col[i]]
        for k in range(3): f.write(struct.pack('>3f2f',*T[i,k],u,v))
print(len(F),[int((col==k).sum()) for k in range(3)])
