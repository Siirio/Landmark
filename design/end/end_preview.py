import zlib,math,random,base64,struct,collections
D='C:/MyProjects/Minecraft/Landmark/src/main/resources/data/landmark/scenes/'
N=224
raw=zlib.decompress(open(D+'arena_7.bin','rb').read())
off=[];p=0
for i in range(N*N):
    off.append(p); p+=2+2*(raw[p]|raw[p+1]<<8)
cache={}
def column(x,z):
    x=max(0,min(N-1,x));z=max(0,min(N-1,z));k=x+N*z
    if k not in cache:
        p=off[k];n=raw[p]|raw[p+1]<<8;p+=2;c=bytearray();
        for i in range(n):
            m,l=raw[p],raw[p+1];p+=2;c+=bytes([0 if m==44 else m])*l
        cache[k]=(bytes(c)+bytes(N))[:N]
    return cache[k]
def noise(x,z):
    def h(a,b): return random.Random((a*73856093)^(b*19349663)).random()
    x0,z0=math.floor(x),math.floor(z);u,v=x-x0,z-z0
    return (h(x0,z0)*(1-u)+h(x0+1,z0)*u)*(1-v)+(h(x0,z0+1)*(1-u)+h(x0+1,z0+1)*u)*v
def arena(x,z):
    """blocks of the current arena column: list of (y0,y1,material), world coordinates"""
    out=max(abs(x),abs(z))
    if out>=224: return []
    vx,vz=(x+224)/2-.5,(z+224)/2-.5
    x0,z0=math.floor(vx),math.floor(vz);u,v=vx-x0,vz-z0
    cols=[column(x0+(i&1),z0+(i>>1)) for i in range(4)]
    w=[(1-u)*(1-v),u*(1-v),(1-u)*v,u*v]; near=(0 if u<.5 else 1)+(0 if v<.5 else 2)
    level=[0.0]*N
    for i in range(4):
        for y,m in enumerate(cols[i]):
            if m and m not in (8,41): level[y]+=w[i]
    ys=[]
    for y in range(0,256):
        src=48-(48-y)*1.8 if y<48 else y
        fy=(src+88)/2-.25
        if fy<0 or fy>=N-1: continue
        a=int(math.floor(fy));b=min(N-1,a+1);t=fy-a
        if level[a]+(level[b]-level[a])*t>=.5:
            m=cols[near][a if t<.5 else b]
            k=0
            while m==0 and k<8: m=cols[k&3][a if k<4 else b]; k+=1
            ys.append((y,m))
    runs=[]
    for y,m in ys:
        if runs and runs[-1][1]==y: runs[-1][1]=y+1
        else: runs.append([y,y+1,m])
        runs[-1][2]=m
    keep=(224-out-28*noise(x/23,z/23))/48
    if keep<1:
        runs=[[r[1]-round((r[1]-r[0])*max(0,keep)),r[1],r[2]] for r in runs]
    return [r for r in runs if r[1]>r[0]]
COL={55:(219,222,158),56:(219,222,158),57:(203,196,185),22:(224,225,220),25:(224,225,220),79:(224,225,220),80:(190,190,193),
 99:(193,193,196),3:(125,125,125),4:(136,136,136),23:(136,136,136),6:(245,250,252),14:(210,178,161),30:(210,178,161),59:(170,126,170),
 60:(22,16,34),61:(229,225,207),26:(82,82,86),27:(72,72,78),65:(80,80,84),67:(108,109,102),76:(108,109,102),46:(44,38,44),48:(44,38,44),
 39:(134,98,191),40:(172,199,190),62:(211,234,208),15:(89,110,46),63:(89,110,46),5:(216,203,155),9:(216,203,155),21:(141,180,250)}
boxes={'before':[], 'after':[]}
used=collections.Counter()
def add(k,x,z,sx,y0,y1,c,f=0): boxes[k].append((x,y0,z,sx,y1-y0,c,f))
def shade(m,top,x,z):
    r,g,b=COL.get(m,(150,140,150)); f=.93+.1*noise(x/3.1,z/2.7)
    return (min(255,int(r*f)),min(255,int(g*f)),min(255,int(b*f)))
for x in range(-224,224,2):
    for z in range(-224,224,2):
        for y0,y1,m in arena(x+1,z+1):
            used[m]+=1; add('before',x,z,2,y0,y1,shade(m,y1,x,z))
G={}
for x in range(-112,112):
    for z in range(-112,112):
        G[x,z]=[[round(48+(y0-48)/2),round(48+(y1-48)/2),m] for y0,y1,m in arena(2*x+1,2*z+1)]
TOP={k:max(r[1] for r in v) for k,v in G.items() if v}
W=12
def ring(x,z): return int((math.hypot(x,z)+(noise(x/17,z/17)-.5)*7+W/2)//W)
S=collections.defaultdict(list)
for (x,z),t in TOP.items(): S[ring(x,z)].append(t)
H={n:round(sorted(v)[len(v)//2]) for n,v in S.items()}
for (x,z),runs in G.items():
    if not runs: continue
    n=ring(x,z); hi=max(runs,key=lambda r:r[1])
    # the ragged rim of the island keeps its own shape
    if n<=5 and abs(H[n]-hi[1])<14 and H[n]>hi[0]: hi[1]=H[n]
    for a,b,m in runs:
        if b>a: add('after',x,z,1,a,b,shade(m,b,x,z))
def surface(k,x,z):
    t=[b[1]+b[4] for b in SURF[k].get((x,z),[])]
    return max(t) if t else 48
SURF={'before':collections.defaultdict(list),'after':collections.defaultdict(list)}
for b in boxes['before']: SURF['before'][(b[0],b[2])].append(b)
for b in boxes['after']: SURF['after'][(b[0],b[2])].append(b)
rnd=random.Random(7)
order=list(range(10)); rnd.shuffle(order)
def crystal(k,x,y,z):
    add(k,x-1,z-1,3,y,y+1,(60,55,70))
    add(k,x-2,z-2,5,y+2,y+7,(236,120,222)); add(k,x-1,z-1,3,y+7,y+9,(255,214,250))
OBS=(28,20,44); VEIN=(150,40,235); DEAD=(12,9,18)
styles=['bend','bend','corrupt','bend','bend','bend','bend','corrupt','bend','bend']
for i in range(10):
    size=order[i]; ang=i/10*math.tau+.2; R=3+size//4; H=96+size*6
    # before: vanilla cylinders at radius 140
    cx,cz=math.floor(math.cos(ang)*140),math.floor(math.sin(ang)*140)
    g=surface('before',cx//2*2,cz//2*2)
    for dx in range(-R,R+1):
        for dz in range(-R,R+1):
            if dx*dx+dz*dz<=R*R+1: add('before',cx+dx,cz+dz,1,min(g-6,40),H,OBS,1)
    crystal('before',cx,H,cz)
    # after: radius 70
    cx,cz=math.cos(ang)*70,math.sin(ang)*70; style=styles[i]
    g=surface('after',int(cx),int(cz)); base=min(g-4,44); top=140+size*4
    inside=None; first=len(boxes['after'])
    for y in range(base,top):
        t=(y-base)/(top-base)
        pull=20*t*t
        px=cx-math.cos(ang)*pull; pz=cz-math.sin(ang)*pull
        gone=max(0,(t-.4)/.6)
        r=(R+1.6*(1-t)**3-.6*t)*(1-.35*gone*gone)
        cage=y-(base+int((top-base)*.46))
        if cage==0: inside=(int(round(px)),y-4,int(round(pz)))
        n=int(r)+2
        for dx in range(-n,n+1):
            for dz in range(-n,n+1):
                if dx*dx+dz*dz>r*r+max(0,min(1,r-1)): continue
                if -3<=cage<=4 and not (abs(dx)==abs(dz) and dx*dx+dz*dz>(r-1.5)**2): continue
                # the fading part: an even, unclumped scatter (R3 sequence) whose density falls off smoothly
                if gone>0:
                    # pure chance per block, bent by two noises: clots and holes, and a front that climbs unevenly
                    v=random.Random(((dx+50)*73856093)^((dz+50)*19349663)^(y*83492791)^i).random()
                    ragged=gone+(noise((dx+i*17)/2.6,(dz+y*.23)/2.6)-.5)*.45*min(1,gone*4)
                    clot=.25+1.5*noise((dx+y*.31)/2.1+i*9,(dz-y*.37)/2.1)
                    if v>=max(0,1-ragged)**2*clot: continue
                col=tuple(int(a+(b-a)*gone) for a,b in zip(OBS,(120,100,165)))
                col=tuple(col)
                add('after',int(round(px))+dx,int(round(pz))+dz,1,y,y+1,col,1)
    layers=collections.Counter(b[1] for b in boxes['after'][first:])
    lone=[y for y in sorted(layers) if y>base+int((top-base)*.7) and layers[y]==1]
    if lone:
        drop=set(lone[2:]); boxes['after'][first:]=[b for b in boxes['after'][first:] if b[1] not in drop]
    add('after',inside[0],inside[2],1,inside[1]-3,inside[1]+3,DEAD,1); add('after',inside[0],inside[2],1,inside[1]+3,inside[1]+4,(236,120,222))
add('before',98,-2,5,48,49,(255,120,40)); add('after',98,-2,5,48,49,(255,120,40))
base=max(surface('after',i,j) for i in range(-6,7,3) for j in range(-6,7,3))
BED=(85,85,90); BED2=(58,58,64); PORTAL=(40,190,170)
def cell(k,x,z,y0,y1,c=BED): add(k,x,z,1,y0,y1,c)
def required(k,y):
    # what EndDragonFight looks for: floor disk, ring, centre pillar
    for dx in range(-4,5):
        for dz in range(-4,5):
            d=dx*dx+dz*dz
            if d<=6.25: cell(k,dx,dz,y-1,y)
            if 6.25<d<=12.25: cell(k,dx,dz,y,y+1)
            elif 0<d<=6.25: cell(k,dx,dz,y,y+1,PORTAL)
    cell(k,0,0,y,y+4)
def around(R,f):
    for dx in range(-R,R+1):
        for dz in range(-R,R+1):
            d=math.hypot(dx,dz)
            if d>3.5: f(dx,dz,d,math.atan2(dz,dx))
required('before',surface('before',0,0))
B=base+2
boxes['throne']=[]; boxes['well']=[]; boxes['root']=[]
PINK=(236,120,222); EGG=(255,190,60)
def disk2(y0,y1,r,c,inner=-1):
    for dx in range(-8,9):
        for dz in range(-8,9):
            d=math.hypot(dx,dz)
            if inner<d<=r: cell('root',dx,dz,y0,y1,c)
# the dragon's tower: a lopsided spiral, its axis swinging as it climbs, one thick ridge winding round it
H=17; tower={(0,0),(2,-1)}
for h in range(H):
    t=h/(H-1); sw=1.5*min(1,max(0,h-3)/3)
    ax=math.cos(h*.5)*sw-sw*.4; az=math.sin(h*.5)*sw
    r=1.7-.8*t
    fa=h*.65
    for dx in range(-6,7):
        for dz in range(-6,7):
            core=math.hypot(dx-ax,dz-az)
            off=math.atan2(dz-az,dx-ax)-fa
            fin=h>=1 and abs(math.atan2(math.sin(off),math.cos(off)))<.65 and core<=r+2.4-t*.5
            # at the pool level only the stem and one step stand, the portal takes the rest
            hit=(dx,dz) in tower if h==0 else (core<=r or fin) and math.hypot(dx,dz)<=5
            if hit: cell('root',dx,dz,B+h,B+h+1,BED2 if fin and core>r else BED)
cell('root',round(ax),round(az),B+H,B+H+1,EGG)
solid={(b[0],y,b[2]) for b in boxes['root'] for y in range(b[1],b[1]+b[4])}
def stand(x,y,z): return (x,y,z) in solid and (x,y+1,z) not in solid and (x,y+2,z) not in solid
# the whole tower must be one piece, joined face to face
tw={(x,y,z) for x,y,z in solid if y>B and math.hypot(x,z)<=4.3}
part=[(0,B+1,0)]; seen_=set(part)
while part:
    x,y,z=part.pop()
    for d in ((1,0,0),(-1,0,0),(0,1,0),(0,-1,0),(0,0,1),(0,0,-1)):
        q=(x+d[0],y+d[1],z+d[2])
        if q in tw and q not in seen_: seen_.add(q); part.append(q)
print('loose tower blocks',len(tw-seen_))
todo=[(x,B,z) for x,z in tower if stand(x,B,z)]; got=set(todo)
while todo:
    x,y,z=todo.pop()
    for nx,nz in ((x+1,z),(x-1,z),(x,z+1),(x,z-1)):
        for ny in (y-1,y,y+1):
            if (nx,ny,nz) not in got and stand(nx,ny,nz) and not (ny>y and (x,y+3,z) in solid): got.add((nx,ny,nz)); todo.append((nx,ny,nz))
print('climb reaches',max([p[1] for p in got] or [B-1])-B+1,'blocks of',H)
# wide portal: floor, the pool filling every spot the tower leaves free, a low rim
disk2(base-2,B,5.6,BED2); disk2(base-2,B+1,6.9,BED,5.3)
for dx in range(-6,7):
    for dz in range(-6,7):
        if math.hypot(dx,dz)<=5.3 and (dx,dz) not in tower: cell('root',dx,dz,B,B+1,PORTAL)
for x,z in ((6,0),(-6,0),(0,6),(0,-6)): cell('root',x,z,B+1,B+2,PINK)
# eight roots: winding, humped, every other one long with a side shoot
seen=set()
def root(x0,z0,an,length,y0,w0,phase,branch):
    for n in range(int(length*5)+1):
        t=n/(length*5); side=math.sin(t*math.pi*2.1+phase)*1.9*t; d=t*length
        x=x0+math.cos(an)*d-math.sin(an)*side; z=z0+math.sin(an)*d+math.cos(an)*side
        top=base-.4+(y0-base+.4)*(1-t)**1.4+1.1*max(0,math.sin(t*math.pi*2.5+phase))*(1-t)
        w=max(1,round(w0*(1-t*.75)))
        for a in range(w):
            for b in range(w):
                for y in (round(top),round(top)-1):
                    p=(round(x-(w-1)/2)+a,y,round(z-(w-1)/2)+b)
                    if math.hypot(p[0],p[2])>6.9 and p not in seen:
                        seen.add(p); cell('root',p[0],p[2],p[1],p[1]+1,BED if y==round(top) else BED2)
        if branch and n==int(length*5*.45): root(x,z,an+branch,length*.45,top,max(1,w0-1),phase+2,0)
for k in range(8):
    an=k*math.tau/8+math.tau/16
    root(math.cos(an)*6,math.sin(an)*6,an,13 if k%2==0 else 8,B+.6,3,k*1.7,(.7 if k%4 else -.7) if k%2==0 else 0)
def pack(k): return base64.b64encode(b''.join(struct.pack('<hhhhhBBBB',*b[:5],*b[5],b[6]) for b in boxes[k])).decode()
html='''<!doctype html><meta charset=utf-8><title>End island before / after</title>
<style>html,body{margin:0;height:100%;background:#0b0912;color:#eee;font:14px system-ui;overflow:hidden}canvas{width:100%;height:100%;display:block;cursor:grab}
#bar{position:fixed;left:12px;top:12px}button{font:15px system-ui;padding:8px 16px;margin-right:6px;background:#221c33;color:#eee;border:1px solid #554a77;border-radius:6px;cursor:pointer}button.on{background:#7a4fd0}
.tag{position:fixed;display:none;transform:translate(-50%,-100%);background:#000c;border:1px solid #aaa;padding:3px 8px;border-radius:5px;white-space:nowrap;pointer-events:none}#info{position:fixed;left:12px;bottom:12px;background:#000a;padding:8px 12px;border-radius:6px}</style>
<canvas id=c></canvas><div id=bar><button id=before>Before</button><button id=after class=on>After</button><button id=top>Top view</button><button id=side>Side view</button><button id=close>Portal close-up</button><br><br>Tower colour: <button id=c0 class=on>Obsidian</button><button id=c1>Violet</button><button id=c2>Pale</button><button id=c3>White</button></div><div id=info></div><div class=tag id=t0>Portal</div><div class=tag id=t1>Dragon egg</div><div class=tag id=t2>Crystal spot (4, to respawn the dragon)</div>
<script>
const DATA={before:"__B__",after:"__A__",throne:"__F__",well:"__L__",root:"__H__"};
const TXT={before:"Now: island about 448 blocks wide, 10 straight towers 140 blocks from the centre.",after:"New: half the radius, towers 70 blocks out, all with the same slight inward curve, dissolving at the top: blocks break apart unevenly and turn lighter. One crystal block sits inside each fading part. Orange square: where you arrive."};
const cv=document.getElementById('c'),gl=cv.getContext('webgl2');
const sh=(t,s)=>{const o=gl.createShader(t);gl.shaderSource(o,s);gl.compileShader(o);return o};
const pr=gl.createProgram();
gl.attachShader(pr,sh(35633,`#version 300 es
in vec3 v;in float l;in vec3 o,s,c;in float g;uniform mat4 m;uniform vec4 tint;out vec3 col;void main(){gl_Position=m*vec4(o+v*s,1);col=mix(mix(c,tint.rgb*(.75+.5*c.b),step(.5,g)*tint.a)*l,vec3(.043,.035,.07),clamp((g-1.)/200.,0.,1.));}`));
gl.attachShader(pr,sh(35632,`#version 300 es
precision mediump float;in vec3 col;out vec4 f;void main(){f=vec4(col,1);}`));
gl.linkProgram(pr);gl.useProgram(pr);
const F=[[[0,1,0,0,1,1,1,1,1,1,1,0],1],[[0,0,0,1,0,0,1,0,1,0,0,1],.4],[[1,0,0,1,1,0,1,1,1,1,0,1],.78],[[0,0,0,0,0,1,0,1,1,0,1,0],.62],[[0,0,1,1,0,1,1,1,1,0,1,1],.7],[[0,0,0,0,1,0,1,1,0,1,0,0],.55]];
const cube=[];for(const[q,l]of F)for(const i of[0,1,2,0,2,3])cube.push(q[i*3],q[i*3+1],q[i*3+2],l);
const cb=gl.createBuffer();gl.bindBuffer(34962,cb);gl.bufferData(34962,new Float32Array(cube),35044);
const meshes={};
for(const k in DATA){const raw=Uint8Array.from(atob(DATA[k]),c=>c.charCodeAt(0)),dv=new DataView(raw.buffer),n=raw.length/14;
 const a=new Float32Array(n*10);for(let i=0;i<n;i++){const p=i*14,x=dv.getInt16(p,true),y=dv.getInt16(p+2,true),z=dv.getInt16(p+4,true),w=dv.getInt16(p+6,true),h=dv.getInt16(p+8,true);
 a.set([x,y,z,w,h,w,raw[p+10]/255,raw[p+11]/255,raw[p+12]/255,raw[p+13]],i*10)}
 const vao=gl.createVertexArray();gl.bindVertexArray(vao);
 const at=(name,size,stride,off,div)=>{const l=gl.getAttribLocation(pr,name);gl.enableVertexAttribArray(l);gl.vertexAttribPointer(l,size,5126,false,stride,off);gl.vertexAttribDivisor(l,div)};
 gl.bindBuffer(34962,cb);at('v',3,16,0,0);at('l',1,16,12,0);
 const b=gl.createBuffer();gl.bindBuffer(34962,b);gl.bufferData(34962,a,35044);at('o',3,40,0,1);at('s',3,40,12,1);at('c',3,40,24,1);at('g',1,40,36,1);
 meshes[k]={vao,n}}
const TINT=[[0,0,0,0],[.5,.33,.78,.85],[.68,.62,.76,.9],[.9,.89,.93,.95]];let tint=0;
const base=__Y__+3;let ty=90,mid='root',cur='after',yaw=.6,pitch=.5,dist=560;
function draw(){const W=cv.width=cv.clientWidth*devicePixelRatio,H=cv.height=cv.clientHeight*devicePixelRatio;gl.viewport(0,0,W,H);gl.enable(gl.DEPTH_TEST);gl.clearColor(.043,.035,.07,1);gl.clear(16640);
 const cy=Math.cos(yaw),sy=Math.sin(yaw),cp=Math.cos(pitch),sp=Math.sin(pitch),f=1.8,asp=W/H;
 const R=[cy,0,-sy],U=[-sy*sp,cp,-cy*sp],B=[sy*cp,sp,cy*cp];
 const tx=-(R[1]*ty),tyy=-(U[1]*ty),tz=-(B[1]*ty)-dist,nr=2,fr=4000,A=(fr+nr)/(nr-fr),C=2*fr*nr/(nr-fr);
 const V=[[R[0],R[1],R[2],tx],[U[0],U[1],U[2],tyy],[B[0],B[1],B[2],tz]];
 const M=[V[0].map(v=>v*f/asp),V[1].map(v=>v*f),V[2].map((v,i)=>v*A+(i==3?C:0)),V[2].map(v=>-v)];
 const m=new Float32Array(16);for(let r=0;r<4;r++)for(let c=0;c<4;c++)m[c*4+r]=M[r][c];
 gl.uniformMatrix4fv(gl.getUniformLocation(pr,'m'),false,m);
 gl.uniform4fv(gl.getUniformLocation(pr,'tint'),TINT[tint]);
 for(const me of cur=='after'?[meshes.after,meshes[mid]]:[meshes[cur]]){gl.bindVertexArray(me.vao);gl.drawArraysInstanced(4,0,36,me.n)}
 [[-3,base+1,2,-20],[0,base+20,0,-6],[6.5,base+2,.5,-14]].forEach(([x,y,z,up],i)=>{const p=[0,1,2,3].map(r=>M[r][0]*x+M[r][1]*y+M[r][2]*z+M[r][3]),e=document.getElementById('t'+i);
  e.style.display=cur=='after'&&dist<220&&p[3]>0?'block':'none';e.style.left=(p[0]/p[3]+1)/2*cv.clientWidth+(i==2?170:i==0?-150:0)+'px';e.style.top=(1-p[1]/p[3])/2*cv.clientHeight+up+'px'});
 info.textContent=TXT[cur]+"  Drag to rotate, wheel to zoom."}
let d=null;cv.onpointerdown=e=>{d=[e.clientX,e.clientY];cv.setPointerCapture(e.pointerId)};cv.onpointerup=()=>d=null;
cv.onpointermove=e=>{if(!d)return;yaw-=(e.clientX-d[0])*.006;pitch=Math.max(-1.4,Math.min(1.55,pitch+(e.clientY-d[1])*.006));d=[e.clientX,e.clientY];draw()};
cv.onwheel=e=>{e.preventDefault();dist=Math.max(80,Math.min(1600,dist*Math.exp(e.deltaY*.001)));draw()};
for(const k of['before','after'])document.getElementById(k).onclick=()=>{cur=k;before.className=k=='before'?'on':'';after.className=k=='after'?'on':'';draw()};
document.getElementById('top').onclick=()=>{pitch=1.55;draw()};document.getElementById('side').onclick=()=>{pitch=.06;draw()};
TINT.forEach((_,i)=>document.getElementById('c'+i).onclick=()=>{TINT.forEach((_,j)=>document.getElementById('c'+j).className=i==j?'on':'');tint=i;draw()});
for(const k of[])document.getElementById(k).onclick=()=>{for(const j of['throne','well','root'])document.getElementById(j).className=j==k?'on':'';mid=k;draw()};
document.getElementById('close').onclick=()=>{dist=75;pitch=.65;ty=base;draw()};
for(const i of['before','after','top','side']){const b=document.getElementById(i),f=b.onclick;b.onclick=e=>{ty=90;f(e)}}
onresize=draw;draw();
</script>'''
open('C:/MyProjects/Minecraft/JustEnoughMods/build/worldgen-preview/end-island.html','w',encoding='utf-8').write(html.replace('__Y__',str(base)).replace('__F__',pack('throne')).replace('__L__',pack('well')).replace('__H__',pack('root')).replace('__B__',pack('before')).replace('__A__',pack('after')))
print({k:len(v) for k,v in boxes.items()},used.most_common(8),max(abs(b[0]) for b in boxes['after'] if b[5]!=(255,120,40)))
