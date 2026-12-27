"""DesignLab's own backgrounds, computed here: no third-party pictures."""
import os, numpy as np, cv2
S=1440
import pathlib
OUT=str(pathlib.Path(__file__).resolve().parents[1])+'/app/src/main/assets/library/bg'
os.makedirs(OUT,exist_ok=True)
for f in os.listdir(OUT): os.remove(os.path.join(OUT,f))
R=np.random.default_rng(7)
Y,X=np.mgrid[0:S,0:S].astype(np.float32)/S
def C(h): h=h.lstrip('#'); return np.array([int(h[i:i+2],16) for i in (0,2,4)],np.float32)
def solid(h): return np.ones((S,S,3),np.float32)*C(h)
def ramp(t,cols):
    t=np.clip(t,0,1); xs=np.linspace(0,1,len(cols)); v=np.array([C(c) for c in cols])
    return np.dstack([np.interp(t,xs,v[:,k]).astype(np.float32) for k in range(3)])
def over(img,col,a):
    a=np.clip(a,0,1)[...,None]; return img*(1-a)+(C(col) if isinstance(col,str) else col)*a
def blob(img,x,y,rx,ry,col,al=1.0,p=2.0):
    d=((X-x)/rx)**2+((Y-y)/ry)**2
    return over(img,col,np.exp(-d**(p/2)*2.2)*al)
def fbm(scale,oct=5,sx=1,sy=1,seed=0):
    r=np.random.default_rng(seed); out=np.zeros((S,S),np.float32); a=1; tot=0; n=scale
    for o in range(oct):
        small=r.random((max(2,int(n*sy)),max(2,int(n*sx)))).astype(np.float32)
        out+=a*cv2.resize(small,(S,S),interpolation=cv2.INTER_CUBIC); tot+=a; a*=.55; n*=2
    return out/tot
def soft(a,k): 
    s=cv2.resize(a,(S//4,S//4),interpolation=cv2.INTER_AREA); s=cv2.GaussianBlur(s,(0,0),k/4); return cv2.resize(s,(S,S))
def grain(img,a=3.0): return img+(R.random((S,S)).astype(np.float32)-.5)[...,None]*a*2
def mask(draw):
    m=np.zeros((S,S),np.uint8); draw(m); return m.astype(np.float32)/255
def P(pts): return np.array([[int(x*S*16),int(y*S*16)] for x,y in pts],np.int32)
def poly(m,pts): cv2.fillPoly(m,[P(pts)],255,cv2.LINE_AA,4)
def circ(m,x,y,r,t=-1,v=255): cv2.circle(m,(int(x*S*16),int(y*S*16)),max(0,int(r*S*16)),v,t,cv2.LINE_AA,4)
def ell(m,x,y,rx,ry,t=-1,v=255): cv2.ellipse(m,(int(x*S*16),int(y*S*16)),(int(rx*S*16),int(ry*S*16)),0,0,360,v,t,cv2.LINE_AA,4)
def shadow(img,m,dx,dy,blur,al,col='#000000'):
    s=cv2.warpAffine(m,np.float32([[1,0,dx*S],[0,1,dy*S]]),(S,S)); return over(img,col,soft(s,blur*S)*al)
def save(name,img):
    u=np.clip(grain(img,1.2),0,255).astype(np.uint8)[...,::-1].copy()
    cv2.imwrite(f'{OUT}/{name}.webp',u,[cv2.IMWRITE_WEBP_QUALITY,84])
    cv2.imwrite(f'{OUT}/{name}_t.webp',cv2.resize(u,(220,220),interpolation=cv2.INTER_AREA),[cv2.IMWRITE_WEBP_QUALITY,80])

# gradients
G={'aurora':('#0b1736',[(.2,.25,.55,.35,'#19d3a2'),(.75,.35,.5,.4,'#3b7bff'),(.55,.8,.6,.35,'#8b3dff')]),
 'sunrise':('#ffd3a5',[(.1,.05,.7,.6,'#fd6585'),(.9,.2,.6,.6,'#ffc46b'),(.6,.95,.8,.5,'#fff1d6')]),
 'ocean':('#06325c',[(.8,.15,.7,.5,'#00c6d7'),(.15,.85,.7,.5,'#1457d9'),(.5,.5,.3,.3,'#1d8fb8')]),
 'candy':('#ffd6ec',[(.15,.15,.55,.5,'#ff8fc7'),(.85,.3,.5,.5,'#b9a2ff'),(.4,.9,.7,.45,'#9fe8ff')]),
 'ember':('#1a0704',[(.5,1.0,.8,.55,'#ff5a1f'),(.2,.75,.4,.35,'#d1102f'),(.85,.7,.35,.3,'#ffb000')]),
 'mint':('#e9fff4',[(.1,.2,.6,.55,'#9ff0c8'),(.9,.75,.65,.55,'#8fd8ef')]),
 'lavender':('#efe7ff',[(.8,.1,.6,.55,'#b79cff'),(.15,.9,.7,.55,'#ffc3e1')]),
 'night':('#05060f',[(.25,.2,.6,.45,'#232b6b'),(.85,.85,.6,.45,'#4a1d5f')]),
 'peach':('#ffe3d1',[(.0,1.0,.8,.7,'#ff9a76'),(1,0,.7,.7,'#fff6c9')]),
 'graphite':('#16181c',[(.3,.15,.8,.6,'#3a3f49'),(.9,.9,.6,.5,'#232830')])}
for n,(base,bs) in G.items():
    im=solid(base)
    for b in bs: im=blob(im,*b,al=.95,p=2)
    save('01gradient_'+n,grain(im,2.5))
# studio: wall meets floor in one soft sweep
for n,(wall,floor,light) in {'white':('#eceae7','#d5d2ce','#ffffff'),'charcoal':('#2a2b2e','#151618','#5a5d63'),
 'blue':('#4d79b8','#2c4a78','#9cc0ee'),'peach':('#f2b99b','#cf8a6c','#ffe0cc'),'rose':('#d98ca0','#a85a70','#f7c9d4'),
 'olive':('#8d9464','#5c6140','#c6cd9b'),'sand':('#d9c3a3','#ab9273','#f4e6ce')}.items():
    im=ramp((Y-.45)/.35,[wall,floor]); im=blob(im,.5,.36,.55,.42,light,.85); im=blob(im,.5,.82,.45,.11,light,.45)
    im=over(im,'#000000',np.clip(((X-.5)**2+(Y-.5)**2-.22)*1.1,0,.4)); save('02studio_'+n,im)
# podiums
for n,(wall,floor,top,side,edge) in {'pink':('#f6c5d0','#e8a7b6','#fbdce3','#d98a9d','#ffffff'),
 'navy':('#152446','#0e1a34','#2c4478','#182c55','#8fa8dd'),'cream':('#efe3cf','#ddcdb2','#faf2e2','#cdb794','#ffffff'),
 'green':('#1f4d3f','#163a30','#3b7a62','#255443','#a9d8c2'),'white':('#e9eaee','#d3d5db','#ffffff','#c2c5cd','#ffffff'),
 'black':('#141416','#0b0b0d','#2b2b30','#17171a','#d3a94f')}.items():
    im=ramp(Y/.7,[wall,wall]); im=blob(im,.5,.3,.5,.4,edge,.35 if n not in('black','navy') else .12)
    im=over(im,floor,np.clip((Y-.7)*60,0,1))
    cx,ty,rx,ry,h=.5,.69,.29,.07,.13
    foot=mask(lambda m:ell(m,cx+.05,ty+h+.015,rx+.05,ry)); im=over(im,'#000000',soft(foot,.05*S)*.5)
    body=mask(lambda m:(poly(m,[(cx-rx,ty),(cx+rx,ty),(cx+rx,ty+h),(cx-rx,ty+h)]),ell(m,cx,ty+h,rx,ry)))
    shade=ramp((X-(cx-rx))/(2*rx),[side,top,side]); im=over(im,shade,body)
    cap=mask(lambda m:ell(m,cx,ty,rx,ry)); im=over(im,ramp((Y-(ty-ry))/(2*ry),[top,side if n in('black','navy') else top]),cap)
    im=over(im,edge,mask(lambda m:cv2.ellipse(m,(int(cx*S),int(ty*S)),(int(rx*S),int(ry*S)),0,0,180,255,3,cv2.LINE_AA))*.8)
    save('03podium_'+n,im)
# paper
def paper(col,rough=9.,fib=5.):
    im=solid(col); n=fbm(8,6,seed=3)-.5; f=fbm(220,2,seed=4)-.5
    return grain(im+(n*rough*2+f*fib*4)[...,None],fib)
for n,c in {'white':'#f7f5f0','kraft':'#b98e62','blush':'#f4d8d2','sage':'#c7d3bd','ivory':'#f2e8cf','black':'#1d1d1f'}.items():
    save('04paper_'+n,paper(c))
def crumpled(col,k):
    pts=R.random((70,2))*1.2-.1
    d=np.stack([(X-p[0])**2+(Y-p[1])**2 for p in pts]); idx=d.argmin(0); del d
    h=np.zeros((S,S),np.float32)
    for i,p in enumerate(pts):
        g=R.normal(0,1,2); h=np.where(idx==i,(X-p[0])*g[0]+(Y-p[1])*g[1],h)
    h=cv2.GaussianBlur(h.astype(np.float32),(0,0),3); light=cv2.Sobel(h,cv2.CV_32F,1,0,ksize=5)+cv2.Sobel(h,cv2.CV_32F,0,1,ksize=5)
    light=np.clip(light/(np.abs(light).std()*3+1e-6),-1,1)
    return paper(col,4,3)+(light*k)[...,None]
save('04paper_crumpled',crumpled('#e9e6e0',16)); save('04paper_crumpled-dark',crumpled('#2e3035',12))
im=paper('#fbfaf6',3,2)
for i in range(1,30):
    w=3 if i%5==0 else 1
    im=over(im,'#6f9fd0',mask(lambda m:(cv2.line(m,(i*48,0),(i*48,S),255,w),cv2.line(m,(0,i*48),(S,i*48),255,w)))*.45)
save('04paper_graph',im)
# patterns
def pat(name,base,col,draw,al=1.0): save('05pattern_'+name,over(solid(base),col,mask(draw)*al))
pat('dots','#f7e7c6','#e0663f',lambda m:[circ(m,(i+.5*(j%2))/12,j/12,.017) for i in range(13) for j in range(13)])
pat('stripes','#f4efe6','#2f6f73',lambda m:[poly(m,[(i*.14-1,0),(i*.14-.93,0),(i*.14+.07,1),(i*.14,1)]) for i in range(16)])
def checks(m):
    for i in range(10):
        for j in range(10):
            if (i+j)%2==0: poly(m,[(i/10,j/10),((i+1)/10,j/10),((i+1)/10,(j+1)/10),(i/10,(j+1)/10)])
pat('checks','#fdf6ec','#d9546e',checks,.85)
def scales(m):
    for j in range(18,-2,-1):
        for i in range(-1,12):
            x,y=(i+.5*(j%2))/10,j/16
            circ(m,x,y,.05,v=0)
            for r in (.05,.033,.016): circ(m,x,y,r,3*16//16)
pat('scales','#16324f','#e8c778',scales)
def islamic(m):
    s=1/6
    for i in range(7):
        for j in range(7):
            cx,cy=i*s,j*s
            for a0 in (0,np.pi/4):
                pts=[(cx+s*.42*np.cos(a0+k*np.pi/2),cy+s*.42*np.sin(a0+k*np.pi/2)) for k in range(4)]
                cv2.polylines(m,[P(pts)],True,255,4,cv2.LINE_AA,4)
            circ(m,cx,cy,s*.16,3); circ(m,cx+s/2,cy+s/2,s*.2,3)
pat('islamic','#0f4c45','#e3c46e',islamic)
im=solid('#f3eadb')
cols=['#e4572e','#17bebb','#ffc914','#2e282a','#76b041']
for k in range(150):
    i,j=k%12,k//12; x,y=(i+R.random()*.7)/12,(j+R.random()*.7)/12; r=.018+R.random()*.016; t=k%4
    def d(m):
        a=R.random()*6.28
        if t==0: circ(m,x,y,r)
        elif t==1: poly(m,[(x+r*1.3*np.cos(a+q*2.09),y+r*1.3*np.sin(a+q*2.09)) for q in range(3)])
        elif t==2: cv2.polylines(m,[P([(x+q*r*.5-r*1.5,y+(q%2)*r*.8) for q in range(7)])],False,255,7,cv2.LINE_AA,4)
        else: circ(m,x,y,r,7)
    im=over(im,cols[int(R.integers(5))],mask(d))
save('05pattern_memphis',im)
im=solid('#f2d5a0')
for r,c in zip(np.linspace(1.35,.12,11),['#7a3b2e','#c8553d','#f28f3b','#ffd5a0','#588b8b']*3):
    im=over(im,c,mask(lambda m:circ(m,.5,1.02,r)))
save('05pattern_retro',im)
def waves(m):
    for j in range(16):
        cv2.polylines(m,[P([(t,(j+.5)/15+.018*np.sin(t*6.283*6)) for t in np.linspace(-.02,1.02,300)])],False,255,9,cv2.LINE_AA,4)
pat('waves','#eef6fb','#3a7ca5',waves)
# comic
def halftone(base,dot,fx,fy):
    def d(m):
        for j in range(52):
            for i in range(52):
                x,y=(i+.5*(j%2))/50,j/50
                v=np.clip(1-np.hypot(x-fx,y-fy)/1.15,0,1); circ(m,x,y,.0145*v**1.2)
    return over(solid(base),dot,mask(d))
save('06comic_halftone-yellow',halftone('#ffd83d','#f25c05',1,1))
save('06comic_halftone-blue',halftone('#37b6ff','#0b3d91',0,1))
save('06comic_halftone-pink',halftone('#ff6fae','#8e1152',1,0))
def rays(base,col,cx=.5,cy=.5):
    a=np.arctan2(Y-cy,X-cx); v=np.clip(np.sin(a*24)*30+.5,0,1); im=over(solid(base),col,v)
    return blob(im,cx,cy,.3,.3,'#ffffff',.9)
save('06comic_rays-red',rays('#e5383b','#ba181b')); save('06comic_rays-yellow',rays('#ffd60a','#ffb703'))
save('06comic_rays-blue',rays('#4cc9f0','#4361ee',.5,.6))
# light
def bokeh(a,b,cols,seed):
    r=np.random.default_rng(seed); im=ramp(Y,[a,b])
    for k in range(90):
        x,y,rad=r.random(),r.random(),.015+r.random()**2*.08; c=cols[k%len(cols)]
        m=mask(lambda m:circ(m,x,y,rad)); m=cv2.GaussianBlur(m,(0,0),2+r.random()*7)
        im=im+(C(c)*(m*(.12+r.random()*.4))[...,None])
    return im
save('07light_bokeh-gold',bokeh('#120b04','#2b1903',['#ffcc55','#ffa726','#fff1b8'],1))
save('07light_bokeh-blue',bokeh('#040a1c','#071a3a',['#4fc3f7','#7c8cff','#c5f1ff'],2))
save('07light_bokeh-pink',bokeh('#1d0414','#3a0a28',['#ff6fb1','#ffa8d0','#b967ff'],3))
def silk(dark,mid,hi,seed):
    w=fbm(3,3,seed=seed); v=np.sin((X*1.3+Y*.8+w*1.9)*7.5)*.5+.5; v2=np.sin((X*.4-Y+w*2.6)*5)*.5+.5
    return ramp(v**1.6*.75+v2*.25,[dark,mid,hi])
save('07light_silk-red',silk('#2a0006','#a10f24','#ff8f8f',5)); save('07light_silk-gold',silk('#2b1a02','#a8771c','#ffe9a8',8))
save('07light_silk-navy',silk('#020617','#16336e','#8fb4ff',11))
im=ramp(Y/.6,['#130326','#5b1668','#ff6a88'])
sun=mask(lambda m:circ(m,.5,.5,.2))
for k in range(7): sun[int((.5+k*.03)*S):int((.5+k*.03)*S)+4+k*3]=0
im=over(im,ramp((Y-.3)/.35,['#ffe66d','#ff3f81']),sun*(Y<.62))
im=over(im,'#12022b',(Y>.6).astype(np.float32))
g=np.zeros((S,S),np.uint8); hz=int(.6*S)
for i in range(-14,15): cv2.line(g,(S//2+i*30,hz),(S//2+i*330,S),255,3,cv2.LINE_AA)
for k in range(1,14): y=int(hz+(k/13)**2*(S-hz)); cv2.line(g,(0,y),(S,y),255,3)
g=g.astype(np.float32)/255; g[:hz]=0
im=over(im,'#22e6ff',g); im=im+C('#22e6ff')*(soft(g,14)*.7)[...,None]; save('07light_retro-grid',im)
# layered shapes
def layers(name,sky,cols,seed):
    r=np.random.default_rng(seed); im=ramp(Y,sky); n=len(cols)
    for i,c in enumerate(cols):
        base=.28+i*(.66/n); ph=r.random(3)*6.28
        t=np.linspace(0,1,200); ys=base+.05*np.sin(t*5+ph[0])+.028*np.sin(t*11+ph[1])+.012*np.sin(t*23+ph[2])
        m=mask(lambda m:poly(m,list(zip(t,ys))+[(1,1.05),(0,1.05)]))
        im=shadow(im,m,0,-.012,.014,.28); im=over(im,c,m)
    save('08layer_'+name,im)
layers('waves-blue',['#eaf6ff','#bfe3ff'],['#9fd0f5','#6fb3e8','#4392d6','#2a6fb8','#1b4f8c','#10345f'],1)
layers('waves-sunset',['#ffe5b4','#ffb5a7'],['#ff9e8a','#f77f7f','#d35d7e','#a04578','#6d3168','#3d1f4f'],2)
layers('waves-green',['#f1fae8','#d8f3dc'],['#b7e4c7','#95d5b2','#74c69d','#52b788','#2d6a4f','#1b4332'],3)
def topo(name,base,line,seed):
    h=fbm(3,4,seed=seed); h=cv2.GaussianBlur(h,(0,0),6); v=h*26
    gx=cv2.Sobel(v,cv2.CV_32F,1,0); gy=cv2.Sobel(v,cv2.CV_32F,0,1); g=np.sqrt(gx*gx+gy*gy)/8+1e-6
    d=np.abs(v-np.round(v))/g
    save('08layer_'+name,over(solid(base),line,np.clip(2.0-d,0,1)*.8))
topo('topo-dark','#111418','#5fd0b0',21); topo('topo-sand','#eadbc0','#8a6a42',33)
# textures
def marble(base,vein,seed,n):
    w=fbm(4,6,seed=seed); w2=fbm(9,5,seed=seed+1)
    v=np.abs(np.sin((X*1.6+Y+w*3.4)*3.1)); a=np.clip(1-v*7,0,1)**1.5
    v2=np.abs(np.sin((X-Y*1.3+w2*4)*4.3)); a2=np.clip(1-v2*14,0,1)
    im=solid(base)+((w2-.5)*34)[...,None]; im=over(im,vein,a*.8); im=over(im,vein,a2*.45)
    im=over(im,vein,soft(a,30)*.35); save('09texture_'+n,im)
marble('#f1efec','#6f6e73',41,'marble-white'); marble('#17171a','#cfd0d6',42,'marble-black')
marble('#efe3cd','#a9855a',43,'marble-cream'); marble('#0f3b3a','#d8c27a',44,'onyx-teal')
def wood(cols,seed,n):
    w=fbm(3,4,sx=1.5,sy=.6,seed=seed); fine=fbm(5,4,sx=36,sy=1,seed=seed+1)
    v=(np.sin((X*9+w*7)*3.1)*.5+.5); im=ramp(v*.5+fine*.75-.12,cols)
    for k in range(1,5):
        x=k*S//5; im[:,x-2:x+2]*=.6; im[:,x+2:x+S//5]*=.93+R.random()*.14
    save('09texture_'+n,im)
wood(['#a9794a','#cfa06b','#e8c391'],51,'wood-light'); wood(['#24130a','#4a2a17','#70452a'],52,'wood-dark')
im=solid('#9c9b98')+((fbm(5,7,seed=61)-.5)*90+(fbm(120,2,seed=62)-.5)*36)[...,None]
pits=(R.random((S//3,S//3))>.996).astype(np.float32); im=over(im,'#55534f',cv2.resize(pits,(S,S))*.8)
save('09texture_concrete',grain(im,7))
th=fbm(4,2,sx=90,sy=1,seed=71)+fbm(4,2,sx=1,sy=90,seed=72)-1
weave=(np.sin(X*S*.9)+np.sin(Y*S*.9))*3
save('09texture_linen',grain(solid('#d9cfbd')+(th*95+weave)[...,None],8))
im=solid('#eee8df')
for col,cnt,sz in [('#c96f53',130,.028),('#2f4858',110,.022),('#d9a441',100,.02),('#8a9a7b',120,.024),('#3b3b3b',200,.009)]:
    def chips(m):
        for k in range(cnt):
            x,y=R.random(),R.random(); s=sz*(.4+R.random()); a=R.random()*6.28
            poly(m,[(x+s*(.45+R.random()*.6)*np.cos(a+q*1.257),y+s*(.45+R.random()*.6)*np.sin(a+q*1.257)) for q in range(5)])
    im=over(im,col,mask(chips))
save('09texture_terrazzo',im)
h=cv2.GaussianBlur(fbm(70,3,seed=81),(0,0),2)
light=cv2.Sobel(h,cv2.CV_32F,1,0,ksize=5)+cv2.Sobel(h,cv2.CV_32F,0,1,ksize=5); light/=light.std()+1e-6
save('09texture_leather',solid('#6b3f27')+np.clip(light*11,-24,24)[...,None]+((fbm(4,4,seed=82)-.5)*46)[...,None])
# skies
def sky(n,cols,cloud,shade,amount,seed):
    im=ramp(Y,cols); d=fbm(4,7,sx=1,sy=2.1,seed=seed)
    a=np.clip((d-(1-amount))*4.2,0,1); up=cv2.warpAffine(d,np.float32([[1,0,0],[0,1,22]]),(S,S),borderMode=cv2.BORDER_REPLICATE)
    body=ramp(np.clip((d-up)*9+.6,0,1),[shade,cloud]); im=over(im,body,a*.95); save('10sky_'+n,im)
sky('clouds',['#2f74c0','#8fc4ee','#d6ecfa'],'#ffffff','#b4c4d8',.47,101)
sky('soft',['#9ec9ea','#e8f3fb','#fdf6ee'],'#ffffff','#d9dfe8',.44,102)
sky('golden',['#4a6fa8','#f2a65a','#ffe0a3'],'#ffe9bf','#b9684a',.46,103)
sky('dusk',['#141a44','#6b3f78','#f07e5b'],'#ffad7a','#4a2d5e',.48,104)
im=ramp(Y,['#03051a','#111a45','#33407a'])
for k in range(1100):
    x,y=int(R.integers(S)),int(R.integers(S)); b=float(R.random()**3)
    cv2.circle(im,(x,y),1+int(b*2.2),(150+105*b,)*3,-1,cv2.LINE_AA)
save('10sky_stars',im)
# contact sheet
names=sorted(f for f in os.listdir(OUT) if f.endswith('_t.webp'))
cols=8; sheet=np.full(((len(names)+cols-1)//cols*226,cols*226,3),40,np.uint8)
for i,f in enumerate(names): y,x=i//cols*226,i%cols*226; sheet[y:y+220,x:x+220]=cv2.imread(f'{OUT}/{f}')
cv2.imwrite('/tmp/backgrounds.jpg',sheet,[cv2.IMWRITE_JPEG_QUALITY,85])
print(len(names),sum(os.path.getsize(f'{OUT}/{f}') for f in os.listdir(OUT))/1e6)
