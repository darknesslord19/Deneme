'use strict';
/* Klip Stüdyo — gelişmiş araçlar. index.html'deki işlevleri genişletir; düzen aynı kalır. */

/* ---------- Tanımlar ---------- */
const CURVES={none:['Sabit',null],montage:['Montaj',[1,2.6,.5,.5,2.6,1]],hero:['Kahraman',[1,3,.35,.35,3,1]],bullet:['Mermi',[2.5,2.5,.3,.3,2.5,2.5]],jump:['Sıçrama',[.6,.6,3,.6,.6,.6]],rampup:['Hızlanan',[.4,.5,.8,1.4,2.2,3]],rampdown:['Yavaşlayan',[3,2.2,1.4,.8,.5,.4]]};
const MASKS={none:'Yok',circle:'Daire',rect:'Dikdörtgen',heart:'Kalp',star:'Yıldız',linear:'Doğrusal',mirror:'Şerit'};
const BLENDS={'source-over':'Normal',screen:'Ekran',multiply:'Çarpma',overlay:'Kaplama',lighten:'Aydınlat',darken:'Koyulaştır','soft-light':'Yumuşak ışık','hard-light':'Sert ışık','color-dodge':'Renk soldur',difference:'Fark'};
const ADJ=[['bri','Parlaklık'],['con','Kontrast'],['sat','Doygunluk'],['tem','Sıcaklık'],['hue','Ton'],['fadeA','Soluklaştır'],['vig','Vinyet'],['blur','Bulanıklık']];
let sounds=[],sndNodes=[];

/* ---------- Hız ---------- */
function curveAt(pts,u){const n=pts.length-1,x=clamp(u,0,1)*n,i=Math.min(n-1,Math.floor(x));return pts[i]+(pts[i+1]-pts[i])*(x-i)}
function curveInt(pts,u){const N=120;let s=0;const h=u/N;for(let i=0;i<N;i++)s+=curveAt(pts,(i+.5)*h)*h;return s}
const curvePts=c=>(CURVES[c.curve]||CURVES.none)[1];
const spd=c=>c.speed||1;
/* klip içindeki lt saniyesinde kaynaktan tüketilen süre */
function srcAt(c,lt){const p=curvePts(c),d=c.dur||1,u=clamp(lt/d,0,1);return spd(c)*d*(p?curveInt(p,u)/curveInt(p,1):u)}
function rateAt(c,lt){const p=curvePts(c);return clamp(spd(c)*(p?curveAt(p,lt/c.dur)/curveInt(p,1):1),.0625,16)}
function setSpeed(c,v){const len=c.dur*spd(c);c.speed=v;if(c.type==='video')c.dur=Math.max(.2,len/v)}

/* ---------- Anahtar kare ---------- */
const KF_O=['x','y','scale','rot','opacity'],KF_C=['zoom','px','py','rot','alpha'];
const DEF={zoom:1,px:0,py:0,rot:0,alpha:1};
function kfVal(o,key,lt){
  const K=o.kf;if(!K||!K.length)return o[key]??DEF[key];
  if(lt<=K[0].t)return K[0][key];const L=K[K.length-1];if(lt>=L.t)return L[key];
  const i=K.findIndex(k=>k.t>lt),a=K[i-1],b=K[i];return a[key]+(b[key]-a[key])*ease((lt-a.t)/(b.t-a.t));
}
function kfSet(o,lt,keys){
  o.kf=(o.kf||[]).filter(k=>Math.abs(k.t-lt)>.08);
  const n={t:lt};keys.forEach(k=>n[k]=o[k]??DEF[k]);o.kf.push(n);o.kf.sort((a,b)=>a.t-b.t);
}
const selClip=()=>clips[sel];
const localT=o=>clamp(curT-o.start,0,o.dur);

/* ---------- Yeşil perde, maske, ayna ---------- */
const needsProc=o=>o.chroma||(o.mask&&o.mask!=='none')||o.flipH||o.flipV;
function maskPath(g,type,w,h,s){
  const cx=w/2,cy=h/2,r=Math.min(w,h)/2*s;g.beginPath();
  if(type==='circle')g.arc(cx,cy,r,0,7);
  else if(type==='rect')g.rect(cx-w*s/2,cy-h*s/2,w*s,h*s);
  else if(type==='linear')g.rect(-w,-h,w*3,h+h*s);
  else if(type==='mirror')g.rect(-w,cy-r*.6,w*3,r*1.2);
  else if(type==='heart'){const S=r*2,y=cy-r;g.moveTo(cx,y+S*.3);g.bezierCurveTo(cx,y,cx-S*.5,y,cx-S*.5,y+S*.3);g.bezierCurveTo(cx-S*.5,y+S*.6,cx,y+S*.8,cx,y+S);g.bezierCurveTo(cx,y+S*.8,cx+S*.5,y+S*.6,cx+S*.5,y+S*.3);g.bezierCurveTo(cx+S*.5,y,cx,y,cx,y+S*.3)}
  else if(type==='star'){for(let i=0;i<10;i++){const a=-Math.PI/2+i*Math.PI/5,rr=i%2?r*.45:r;g.lineTo(cx+Math.cos(a)*rr,cy+Math.sin(a)*rr)}}
  g.closePath();g.fill();
}
function processed(o,src,sw,sh){
  const k=Math.min(1,(exporting?1280:600)/Math.max(sw,sh)),w=Math.max(2,Math.round(sw*k)),h=Math.max(2,Math.round(sh*k));
  const cc=o._pc||(o._pc=document.createElement('canvas'));if(cc.width!==w||cc.height!==h){cc.width=w;cc.height=h}
  const g=cc.getContext('2d',{willReadFrequently:!!o.chroma});
  g.save();g.setTransform(1,0,0,1,0,0);g.globalCompositeOperation='source-over';g.filter='none';g.clearRect(0,0,w,h);
  g.translate(o.flipH?w:0,o.flipV?h:0);g.scale(o.flipH?-1:1,o.flipV?-1:1);g.drawImage(src,0,0,w,h);g.setTransform(1,0,0,1,0,0);
  if(o.chroma){
    const hex=o.ckey||'#00d000',R=parseInt(hex.slice(1,3),16),G=parseInt(hex.slice(3,5),16),B=parseInt(hex.slice(5,7),16);
    const cb=(r,g_,b)=>-.169*r-.331*g_+.5*b,cr=(r,g_,b)=>.5*r-.419*g_-.081*b,kb=cb(R,G,B),kr=cr(R,G,B),tol=(o.ctol??.35)*150,soft=30;
    const id=g.getImageData(0,0,w,h),d=id.data,green=G>R&&G>B;
    for(let i=0;i<d.length;i+=4){
      const dist=Math.hypot(cb(d[i],d[i+1],d[i+2])-kb,cr(d[i],d[i+1],d[i+2])-kr);
      if(dist<tol)d[i+3]=0;else if(dist<tol+soft){d[i+3]*=(dist-tol)/soft;if(green)d[i+1]=Math.min(d[i+1],Math.max(d[i],d[i+2]))}
    }
    g.putImageData(id,0,0);
  }
  if(o.mask&&o.mask!=='none'){
    g.globalCompositeOperation=o.minv?'destination-out':'destination-in';g.filter=`blur(${(o.mfeather||0)*Math.min(w,h)*.08}px)`;g.fillStyle='#000';
    maskPath(g,o.mask,w,h,o.msize??.85);
  }
  g.restore();return cc;
}

/* ---------- Renk ayarı ---------- */
function adjFilter(c){
  const a=c.adj||{},f=[];
  if(a.bri)f.push(`brightness(${1+a.bri*.5})`);if(a.con)f.push(`contrast(${1+a.con*.6})`);
  if(a.sat)f.push(`saturate(${1+a.sat})`);if(a.hue)f.push(`hue-rotate(${a.hue*90}deg)`);
  if(a.blur)f.push(`blur(${a.blur*12}px)`);return f.join(' ');
}

/* ---------- Klip çizimi ---------- */
drawClipTo=function(g,c,lt,gt){
  const W=g.canvas.width,H=g.canvas.height,k=c.dur?clamp(lt/c.dur,0,1):0;
  g.save();g.setTransform(1,0,0,1,0,0);g.globalAlpha=1;g.globalCompositeOperation='source-over';g.filter='none';
  g.fillStyle=c.cbg&&c.cbg!=='blur'?c.cbg:'#000';g.fillRect(0,0,W,H);
  const F=FILTERS[c.filter]||FILTERS.none,filt=[F[1]==='none'?'':F[1],adjFilter(c)].join(' ').trim()||'none';
  if(c.type==='title'){
    const a=gt*.4,gr=g.createLinearGradient(W/2-Math.cos(a)*W,H/2-Math.sin(a)*H,W/2+Math.cos(a)*W,H/2+Math.sin(a)*H);
    gr.addColorStop(0,c.bg1);gr.addColorStop(1,c.bg2);g.fillStyle=gr;g.fillRect(0,0,W,H);
  }else{
    let src=c.type==='video'?c.el:c.img;const sw=c.w,sh=c.h;
    if(sw&&(c.type!=='video'||c.el.readyState>=2)){
      let ms=1,dx=0,dy=0,rot=0;const e=ease(k);
      switch(c.motion){
        case'zoomin':ms=1+.22*e;break;case'zoomout':ms=1.22-.22*e;break;
        case'panl':ms=1.2;dx=(.5-e)*W*.16;break;case'panr':ms=1.2;dx=(e-.5)*W*.16;break;
        case'panup':ms=1.2;dy=(.5-e)*H*.12;break;case'pandown':ms=1.2;dy=(e-.5)*H*.12;break;
        case'rotate':ms=1.18;rot=(e-.5)*.12;break;
        case'pulse':{const ph=(gt*bpm()/60)%1;ms=1.05+.07*Math.pow(1-ph,3);break}
        case'shake':{const ph=Math.floor(gt*20);ms=1.1;dx=(rnd(ph)-.5)*W*.02;dy=(rnd(ph+5)-.5)*H*.02;break}
      }
      const cover=Math.max(W/sw,H/sh),fit=Math.min(W/sw,H/sh),base=c.fit==='fit'?fit:cover;
      if(c.fit==='fit'&&(!c.cbg||c.cbg==='blur')){g.save();g.filter='blur(24px) brightness(.6)';g.translate(W/2,H/2);g.scale(cover*1.1,cover*1.1);g.drawImage(src,-sw/2,-sh/2,sw,sh);g.restore()}
      if(needsProc(c))src=processed(c,src,sw,sh);
      const s=base*ms*kfVal(c,'zoom',lt);
      g.save();g.filter=filt;g.globalAlpha=kfVal(c,'alpha',lt);
      g.translate(W/2+dx+kfVal(c,'px',lt)*W,H/2+dy+kfVal(c,'py',lt)*H);g.rotate(rot+kfVal(c,'rot',lt)*Math.PI/180);g.scale(s,s);
      g.drawImage(src,-sw/2,-sh/2,sw,sh);g.restore();
    }
  }
  const a=c.adj||{};
  if(F[2]){g.globalCompositeOperation='overlay';g.fillStyle=F[2];g.fillRect(0,0,W,H)}
  if(a.tem){g.globalCompositeOperation='overlay';g.fillStyle=a.tem>0?`rgba(255,140,0,${a.tem*.5})`:`rgba(0,120,255,${-a.tem*.5})`;g.fillRect(0,0,W,H)}
  g.globalCompositeOperation='source-over';
  if(a.fadeA){g.fillStyle=`rgba(190,190,190,${a.fadeA*.35})`;g.fillRect(0,0,W,H)}
  if(a.vig){const r=g.createRadialGradient(W/2,H/2,Math.min(W,H)*.3,W/2,H/2,Math.hypot(W,H)*.55);r.addColorStop(0,'rgba(0,0,0,0)');r.addColorStop(1,`rgba(0,0,0,${a.vig*.9})`);g.fillStyle=r;g.fillRect(0,0,W,H)}
  drawEffect(g,c.effect,W,H,lt,gt,c);
  drawText(g,c,lt);
  g.restore();
};

/* ---------- Katman çizimi ---------- */
const baseOverlay=drawOverlay;
drawOverlay=function(g,o,t){
  const keep={x:o.x,y:o.y,scale:o.scale,rot:o.rot,opacity:o.opacity,img:o.img,el:o.el,type:o.type};
  if(o.kf&&o.kf.length)KF_O.forEach(k=>o[k]=kfVal(o,k,t-o.start));
  if(o.kind==='media'&&needsProc(o)&&(o.type!=='video'||o.el.readyState>=2)){
    o.img=processed(o,o.type==='video'?o.el:o.img,o.w,o.h);o.type='image';
  }
  g.save();g.globalCompositeOperation=o.blend||'source-over';
  try{baseOverlay(g,o,t)}finally{g.restore();Object.assign(o,keep)}
};

/* ---------- Oynatma: hız ve ses geçişleri ---------- */
const fadeGain=(c,lt)=>Math.min(1,c.fin?lt/c.fin:1,c.fout?(c.dur-lt)/c.fout:1);
syncVideos=function(t){
  clips.concat(overlays).forEach(c=>{
    if(c.type!=='video')return;
    const v=c.el,act=t>=c.start&&t<c.start+c.dur,lt=clamp(t-c.start,0,c.dur),want=c.trim+srcAt(c,lt),rate=rateAt(c,lt);
    if(c.gain)c.gain.gain.value=music.clipMute&&!c.kind?0:c.vol*Math.max(0,fadeGain(c,lt));
    if(playing){
      if(act){
        if(Math.abs(v.playbackRate-rate)>.02)v.playbackRate=rate;
        if(v.paused){v.currentTime=want;v.play().catch(()=>{})}else if(Math.abs(v.currentTime-want)>Math.max(.3,rate*.25))v.currentTime=want;
      }else{if(!v.paused)v.pause();if(t>=c.start-1&&t<c.start&&Math.abs(v.currentTime-c.trim)>.05&&!v.seeking)v.currentTime=c.trim}
    }else{if(!v.paused)v.pause();if(act&&Math.abs(v.currentTime-want)>.04)v.currentTime=want}
  });
};
const baseStartMusic=startMusic,baseStopMusic=stopMusic;
startMusic=function(from){
  baseStartMusic(from);
  if(musicNode&&music.fadeIn&&from<music.fadeIn){const p=musicGain.gain,now=actx.currentTime;p.cancelScheduledValues(now);p.setValueAtTime(music.vol*from/music.fadeIn,now);p.linearRampToValueAtTime(music.vol,now+music.fadeIn-from);const rem=total-from;if(rem>music.fadeIn-from+1.6){p.setValueAtTime(music.vol,now+rem-1.5);p.linearRampToValueAtTime(0,now+rem)}}
  sounds.forEach(s=>{
    const off=from-s.start;if(off>=s.buf.duration||s.start>=total)return;
    const n=actx.createBufferSource(),g=actx.createGain();n.buffer=s.buf;g.gain.value=s.vol;n.connect(g);g.connect(master);
    const when=actx.currentTime+Math.max(0,-off),o=Math.max(0,off);n.start(when,o,Math.min(s.buf.duration-o,total-Math.max(from,s.start)));sndNodes.push(n);
  });
};
stopMusic=function(){baseStopMusic();sndNodes.forEach(n=>{try{n.stop()}catch(e){}});sndNodes=[]};

/* ---------- Bölme ve çoğaltma ---------- */
const deep=v=>v&&JSON.parse(JSON.stringify(v));
const baseCloneClip=cloneClip,baseCloneOverlay=cloneOverlay;
cloneClip=c=>Object.assign(baseCloneClip(c),{kf:deep(c.kf),adj:deep(c.adj),_pc:null});
cloneOverlay=o=>Object.assign(baseCloneOverlay(o),{kf:deep(o.kf),_pc:null});
splitAt=function(t){
  layout();const i=clips.findIndex(c=>t>c.start+.15&&t<c.start+c.dur-.15);
  if(i<0)return toast('Beyaz çizgiyi bölmek istediğin klibin ortasına getir');
  const a=clips[i],off=t-a.start,used=srcAt(a,off),all=srcAt(a,a.dur),b=cloneClip(a);
  b.trans='none';b.dur=a.dur-off;a.dur=off;
  if(a.type==='video'){b.trim=a.trim+used;a.speed=used/a.dur;b.speed=(all-used)/b.dur;a.curve=b.curve='none'}
  if(a.kf){b.kf=a.kf.filter(k=>k.t>=off).map(k=>Object.assign({},k,{t:k.t-off}));a.kf=a.kf.filter(k=>k.t<off)}
  clips.splice(i+1,0,b);sel=i+1;selO=null;layout();refreshUI();seekTo(t);toast('Klip ikiye bölündü');
};

/* ---------- Geri al / ileri al ---------- */
const HIST={undo:[],redo:[],last:null,sig:''};
const plain=o=>{const d=Object.assign({},o);if(d.kf)d.kf=deep(d.kf);if(d.adj)d.adj=deep(d.adj);return d};
const snap=()=>({clips:clips.map(plain),overlays:overlays.map(plain),sounds:sounds.map(s=>Object.assign({},s)),music:Object.assign({},music),aspect});
const sigOf=()=>JSON.stringify([clips,overlays,sounds.map(s=>[s.id,s.start,s.vol]),music.mode,music.style,music.vol,music.off,music.clipMute,music.fadeIn,music.fileName,aspect],
  (k,v)=>k.startsWith('_')||['el','img','buf','fileBuf','thumb','srcNode','gain','key'].includes(k)?undefined:v);
function commit(){
  if(playing||exporting||tdrag||cdrag||!HIST.ready&&(HIST.ready=true,HIST.last=snap(),HIST.sig=sigOf(),true))return;
  const s=sigOf();if(s===HIST.sig)return;
  HIST.undo.push(HIST.last);if(HIST.undo.length>60)HIST.undo.shift();HIST.redo=[];HIST.last=snap();HIST.sig=s;histBtns();
}
function restore(s){
  if(playing)pause();
  clips.concat(overlays).forEach(c=>c.type==='video'&&c.el.pause());
  clips=s.clips.map(plain);overlays=s.overlays.map(plain);sounds=s.sounds.map(x=>Object.assign({},x));Object.assign(music,s.music,{key:''});
  if(s.aspect!==aspect){aspect=s.aspect;$('#aspect').value=aspect;setSize()}
  sel=Math.min(sel,clips.length-1);selO=null;refreshUI();seekTo(curT);HIST.last=snap();HIST.sig=sigOf();histBtns();
}
function histBtns(){$('#undoB').style.opacity=HIST.undo.length?1:.35;$('#redoB').style.opacity=HIST.redo.length?1:.35}
function undo(){commit();if(!HIST.undo.length)return;HIST.redo.push(HIST.last);restore(HIST.undo.pop())}
function redo(){if(!HIST.redo.length)return;HIST.undo.push(HIST.last);restore(HIST.redo.pop())}

/* ---------- Ek araçlar ---------- */
function freeze(){
  layout();const c=clips.find(x=>curT>=x.start&&curT<x.start+x.dur);
  if(!c||c.type!=='video')return toast('Beyaz çizgiyi bir video klibinin üstüne getir');
  const cc=document.createElement('canvas');cc.width=c.w;cc.height=c.h;cc.getContext('2d').drawImage(c.el,0,0,c.w,c.h);
  const f=newClip({type:'image',img:cc,w:c.w,h:c.h,dur:2,motion:'none',trans:'none',filter:c.filter,fit:c.fit,adj:deep(c.adj)});
  mkThumb(f);const t=curT;if(t>c.start+.15&&t<c.start+c.dur-.15)splitAt(t);
  const i=clips.indexOf(c);clips.splice(t<=c.start+.15?i:i+1,0,f);sel=clips.indexOf(f);refreshUI();seekTo(f.start+.1);toast('Kare donduruldu (2 sn)');
}
let recorder=null;
async function voice(){
  if(recorder){recorder.stop();return}
  if(!clips.length)return toast('Önce medya ekle');
  try{
    const st=await navigator.mediaDevices.getUserMedia({audio:{echoCancellation:true,noiseSuppression:true}}),chunks=[],at=curT>=total-.2?0:curT;
    ensureAudio();await actx.resume();recorder=new MediaRecorder(st);
    recorder.ondataavailable=e=>e.data.size&&chunks.push(e.data);
    recorder.onstop=async()=>{
      st.getTracks().forEach(t=>t.stop());recorder=null;voiceBtn();if(playing)pause();
      try{const buf=await actx.decodeAudioData(await new Blob(chunks).arrayBuffer());sounds.push({id:++uid,buf,start:at,vol:1,name:'Seslendirme '+(sounds.length+1)});selO=null;tab='sound';refreshUI();toast('Seslendirme eklendi')}
      catch(e){toast('Ses kaydı işlenemedi')}
    };
    recorder.start();voiceBtn();play(at);
  }catch(e){recorder=null;toast('Mikrofon izni verilmedi')}
}
function voiceBtn(){const b=$('#tools [data-tool="voice"]');b.textContent=recorder?'⏹ Kaydı bitir':'🎙 Seslendirme';b.classList.toggle('hl',!!recorder)}
function addCaptions(text){
  const L=text.split('\n').map(s=>s.trim()).filter(Boolean);if(!L.length)return toast('Her satıra bir altyazı yaz');
  layout();const len=total-curT>1?total-curT:total,from=total-curT>1?curT:0,chars=L.reduce((a,s)=>a+s.length+6,0);let at=from;
  L.forEach(s=>{const d=Math.max(.6,len*(s.length+6)/chars);overlays.push({id:++uid,kind:'text',start:at,dur:d,x:.5,y:.82,scale:1,rot:0,opacity:1,ain:'none',loop:'none',trim:0,vol:1,text:s,tanim:'fade',tcolor:'#ffffff',tsize:6.5,font:'bold',tbg:'box',emoji:'',effect:'none',round:0,border:'none',filter:'none'});at+=d});
  refreshUI();seekTo(from+.4);toast(L.length+' altyazı eklendi');
}
function beats(buf){
  const d=buf.getChannelData(0),hop=Math.round(buf.sampleRate*.023),E=[];
  for(let i=0;i+hop<d.length;i+=hop){let s=0;for(let j=0;j<hop;j+=4)s+=d[i+j]*d[i+j];E.push(Math.sqrt(s/(hop/4)))}
  const on=E.map((v,i)=>Math.max(0,v-(E[i-1]||0))),out=[];
  for(let i=1;i<on.length-1;i++){const w=on.slice(Math.max(0,i-40),i+40),m=w.reduce((a,b)=>a+b,0)/w.length,t=i*hop/buf.sampleRate;if(on[i]>m*2.2&&on[i]>=on[i-1]&&on[i]>=on[i+1]&&(!out.length||t-out[out.length-1]>.28))out.push(t)}
  return out;
}
async function beatSync(every){
  if(!clips.length)return toast('Önce medya ekle');
  if(music.mode==='none')return toast('Önce Müzik sekmesinden müzik seç');
  if(playing)pause();ensureAudio();layout();await prepMusic();
  const off=music.mode==='file'?music.off||0:0,B=beats(music.buf).map(t=>t-off).filter(t=>t>0);
  if(B.length<every+1)return toast('Bu müzikte belirgin ritim bulunamadı');
  let at=0,bi=0,n=0;
  clips.forEach((c,i)=>{
    const T=c.trans!=='none'&&i?Math.min(c.td||TD,.5):0;if(c.type==='video'){at+=c.dur-T;return}
    while(bi<B.length&&B[bi]<at-T+.4)bi++;const end=B[Math.min(B.length-1,bi+every-1)];if(end===undefined||end<=at)return;
    if(i)c.td=Math.min(c.td||TD,.5);c.dur=Math.max(.5,end-at+T);at=end;n++;
  });
  music.key='';refreshUI();seekTo(0);toast(n?n+' fotoğraf klibi ritme oturtuldu':'Ritme göre kesim fotoğraf ve yazı kliplerinde çalışır');
}

/* ---------- Arayüz ---------- */
Object.assign(TABS,{speed:'Hız',adjust:'Ayarla',xform:'Dönüştür',mask:'Maske & Perde',sound:'Ses'});
const order=['edit','speed','xform','adjust','filter','effect','mask','motion','trans','text','music','sound','auto'];
const tabCopy=Object.assign({},TABS);order.forEach(k=>delete TABS[k]);order.forEach(k=>TABS[k]=tabCopy[k]);
OTABS.media={omed:'Görünüm',omask:'Maske & Perde'};
Object.values(OTABS).slice(0,3).forEach(o=>o.okf='Anahtar kare');

const pc=(obj,cur,key)=>`<div class="chips">${Object.entries(obj).map(([k,v])=>`<button class="chip ${k===cur?'on':''}" data-pk="${key}" data-pv="${k}">${Array.isArray(v)?v[0]:v}</button>`).join('')}</div>`;
const ps=(lab,key,min,max,step,val,suf='')=>`<div class="row"><label>${lab}</label><input type="range" data-ps="${key}" data-u="${suf}" min="${min}" max="${max}" step="${step}" value="${val}"><output>${(+val).toFixed(step<.1?2:step<1?1:0)}${suf}</output></div>`;
const btn=(a,label,pri)=>`<button class="btn ${pri?'pri':''}" data-pa="${a}">${label}</button>`;
function maskUI(o){
  return '<div class="h">Maske</div>'+pc(MASKS,o.mask||'none','mask')+(o.mask&&o.mask!=='none'?ps('Boyut','msize',.2,1.4,.05,o.msize??.85)+ps('Yumuşatma','mfeather',0,1,.05,o.mfeather||0)+pc({0:'Normal',1:'Ters çevir'},o.minv?'1':'0','minv'):'')
    +'<div class="h">Yeşil perde (renk silme)</div>'+pc({0:'Kapalı',1:'Açık'},o.chroma?'1':'0','chroma')+(o.chroma?`<div class="row"><label>Silinecek</label><input type="color" data-pc="ckey" value="${o.ckey||'#00d000'}"></div>`+ps('Hassasiyet','ctol',.05,1,.05,o.ctol??.35):'');
}
function kfUI(o){
  return `<p class="hint" style="margin-top:0">Çizgiyi bir noktaya getir, değerleri ayarla, <b>◆ Ekle</b>. Sonra başka noktada tekrarla; arası kendiliğinden hareket eder.</p><div class="chips">${btn('kfadd','◆ Ekle / güncelle',1)}${btn('kfdel','Buradakini sil')}${btn('kfclr','Tümünü sil')}</div><p class="hint">Anahtar kare: ${(o.kf||[]).map(k=>k.t.toFixed(1)+'s').join(' · ')||'yok'}</p>`;
}
const MINE=['speed','adjust','xform','mask','sound'];
const baseRender=renderPanel;
renderPanel=function(){
  const P=$('#panel');
  if(selO){
    const o=selO;
    if(tab==='okf'){P.innerHTML=kfUI(o)+ps('Boyut','o.scale',.2,4,.05,kfVal(o,'scale',localT(o)))+ps('Döndür','o.rot',-180,180,1,kfVal(o,'rot',localT(o)),'°')+ps('Opaklık','o.opacity',0,1,.05,kfVal(o,'opacity',localT(o)))+'<p class="hint">Konum için katmanı önizlemede sürükleyip tekrar Ekle\'ye bas.</p>';return}
    if(tab==='omask'){P.innerHTML=maskUI(o)+'<div class="h">Karışım modu</div>'+pc(BLENDS,o.blend||'source-over','blend')+pc({0:'Düz',1:'Aynala'},o.flipH?'1':'0','flipH');return}
    baseRender();return;
  }
  const c=selClip();
  if(!MINE.includes(tab)){
    baseRender();
    if(tab==='edit'&&c&&c.type==='video'){const d=P.querySelector('[data-s="dur"]');if(d){d.max=Math.max(.5,(c.vd-c.trim)/spd(c)).toFixed(1);d.value=c.dur}}
    if(tab==='music')P.insertAdjacentHTML('beforeend',ps('Yavaş giriş','mfade',0,5,.5,music.fadeIn||0,'s')+'<div class="h">Ritme göre kes</div><div class="chips">'+btn('beat2','Hızlı')+btn('beat4','Orta')+btn('beat8','Yavaş')+'</div>');
    return;
  }
  if(tab==='sound'){
    let h='<div class="chips">'+btn('voice',recorder?'⏹ Kaydı bitir':'🎙 Seslendirme kaydet',1)+'</div>';
    if(c&&c.type==='video')h+='<div class="h">Seçili klip</div>'+ps('Ses','vol',0,2,.05,c.vol)+ps('Yavaş giriş','fin',0,3,.1,c.fin||0,'s')+ps('Yavaş çıkış','fout',0,3,.1,c.fout||0,'s');
    sounds.forEach((s,i)=>h+=`<div class="h">${esc(s.name)}</div>`+ps('Başlangıç','snd.start.'+i,0,Math.max(0,total-.2).toFixed(1),.1,s.start,'s')+ps('Ses','snd.vol.'+i,0,2,.05,s.vol)+`<div class="chips">${btn('snddel'+i,'Sil')}</div>`);
    h+='<div class="h">Altyazı</div><textarea id="cap" rows="3" placeholder="Her satıra bir cümle yaz; çizgiden sona kadar dağıtılır"></textarea><div class="chips" style="margin-top:6px">'+btn('caps','Altyazıları ekle',1)+'</div>';
    P.innerHTML=h;return;
  }
  if(!c){P.innerHTML='<p class="hint">Önce <b>＋ Medya</b> ile klip ekle ve zaman çizelgesinden seç.</p>';return}
  let h='';
  if(tab==='speed'){
    if(c.type!=='video')h='<p class="hint">Hız yalnızca video kliplerinde çalışır.</p>';
    else h=ps('Hız','speed',.1,10,.1,spd(c),'x')+pc({'0.25':'0.25x','0.5':'0.5x','1.0':'1x','1.5':'1.5x','2.0':'2x','4.0':'4x'},Number.isInteger(spd(c))?spd(c).toFixed(1):String(spd(c)),'speed')+'<div class="h">Hız eğrisi</div>'+pc(CURVES,c.curve||'none','curve')+`<p class="hint">Klip süresi: ${c.dur.toFixed(1)} sn</p>`;
  }else if(tab==='adjust'){
    const a=c.adj||{};h=ADJ.map(([k,n])=>ps(n,'adj.'+k,['vig','blur','fadeA'].includes(k)?0:-1,1,.05,a[k]||0)).join('')+'<div class="chips">'+btn('adjreset','Sıfırla')+btn('adjall','Tümüne uygula')+'</div>';
  }else if(tab==='xform'){
    if(c.type==='title')h='<p class="hint">Dönüştürme fotoğraf ve video kliplerinde çalışır.</p>';
    else{const lt=localT(c);h=ps('Yakınlık','zoom',.2,4,.05,kfVal(c,'zoom',lt),'x')+ps('Yatay','px',-1,1,.02,kfVal(c,'px',lt))+ps('Dikey','py',-1,1,.02,kfVal(c,'py',lt))+ps('Döndür','rot',-180,180,1,kfVal(c,'rot',lt),'°')+ps('Opaklık','alpha',0,1,.05,kfVal(c,'alpha',lt))
      +'<div class="chips">'+btn('rot90','⟳ 90°')+btn('fliph','⇋ Aynala')+btn('flipv','⇅ Ters')+btn('xreset','Sıfırla')+'</div><div class="h">Anahtar kare</div>'+kfUI(c)
      +'<div class="h">Arka plan (küçültünce görünür)</div>'+pc({blur:'Bulanık','#000000':'Siyah','#ffffff':'Beyaz','#ff2d6f':'Pembe','#7b5cff':'Mor'},c.cbg||'blur','cbg')}
  }else if(tab==='mask'){
    h=c.type==='title'?'<p class="hint">Maske fotoğraf ve video kliplerinde çalışır.</p>':maskUI(c)+'<p class="hint">Silinen yerlerde klibin arka plan rengi görünür (Dönüştür sekmesi).</p>';
  }
  P.innerHTML=h;
};

$('#panel').addEventListener('click',e=>{
  const b=e.target.closest('button');if(!b)return;
  const o=selO||selClip(),k=b.dataset.pk,v=b.dataset.pv,a=b.dataset.pa;
  if(k){
    if(k==='speed')setSpeed(o,+v);
    else if(k==='curve'){o.curve=v;const p=curvePts(o);if(p&&o.type==='video')o.dur=Math.min(o.dur,Math.max(.2,(o.vd-o.trim)/spd(o)))}
    else if(['chroma','minv','flipH'].includes(k))o[k]=v==='1';
    else o[k]=v;
    layout();drawTL();renderPanel();seekTo(curT);return;
  }
  if(!a)return;
  if(a==='voice'){voice().then(renderPanel);return}
  if(a==='caps'){addCaptions($('#cap').value);return}
  if(a.startsWith('beat')){beatSync(+a.slice(4));return}
  if(a.startsWith('snddel')){sounds.splice(+a.slice(6),1);if(playing)pause();renderPanel();drawTL();return}
  const lt=localT(o),keys=selO?KF_O:KF_C;
  if(a==='kfadd')kfSet(o,lt,keys);
  else if(a==='kfdel')o.kf=(o.kf||[]).filter(x=>Math.abs(x.t-lt)>.2);
  else if(a==='kfclr')o.kf=[];
  else if(a==='adjreset')o.adj={};
  else if(a==='adjall'){clips.forEach(x=>x.adj=deep(o.adj||{}));toast('Tüm kliplere uygulandı')}
  else if(a==='rot90')o.rot=(((o.rot||0)+270)%360)-180;
  else if(a==='fliph')o.flipH=!o.flipH;
  else if(a==='flipv')o.flipV=!o.flipV;
  else if(a==='xreset')Object.assign(o,DEF,{flipH:false,flipV:false,kf:[]});
  drawTL();renderPanel();render(curT);
});
$('#panel').addEventListener('input',e=>{
  const t=e.target;
  if(t.dataset.pc){(selO||selClip())[t.dataset.pc]=t.value;render(curT);return}
  if(t.dataset.s==='trim'){const c=selClip();c.dur=Math.min(c.dur,Math.max(.2,(c.vd-c.trim)/spd(c)));layout();drawTL();return}
  let k=t.dataset.ps;if(!k)return;
  const v=+t.value,step=+t.step;t.nextElementSibling.textContent=v.toFixed(step<.1?2:step<1?1:0)+t.dataset.u;
  if(k.startsWith('snd.')){const [,f,i]=k.split('.');sounds[+i][f]=v;if(playing)pause();drawTL();return}
  if(k==='mfade'){music.fadeIn=v;if(playing)pause();return}
  const o=selO||selClip();
  if(k.startsWith('adj.')){o.adj=Object.assign({},o.adj,{[k.slice(4)]:v})}
  else if(k==='speed'){setSpeed(o,v);layout();drawTL()}
  else{
    k=k.replace('o.','');o[k]=v;
    const keys=selO?KF_O:KF_C;
    if(o.kf&&o.kf.length&&keys.includes(k)){const lt=localT(o);keys.forEach(x=>{if(x!==k)o[x]=kfVal(o,x,lt)});kfSet(o,lt,keys)}
  }
  if(!playing)seekTo(curT);
});
/* anahtar kareli katman sürüklenince o andaki kare güncellenir */
cv.addEventListener('pointerdown',()=>{const o=selO;if(o&&o.kf&&o.kf.length)KF_O.forEach(k=>o[k]=kfVal(o,k,localT(o)))},true);
cv.addEventListener('pointerup',()=>{const o=selO;if(o&&cdrag&&o.kf&&o.kf.length){kfSet(o,localT(o),KF_O);render(curT)}},true);

const baseDrawTL=drawTL;
drawTL=function(){
  baseDrawTL();
  const tin=$('#tlin'),top=parseFloat(tin.style.height)||80;
  sounds.forEach((s,i)=>tin.insertAdjacentHTML('beforeend',`<div class="mb" style="left:${PAD+s.start*PPS}px;width:${Math.max(30,s.buf.duration*PPS)}px;top:${top+i*22}px;background:#1d4ed8">🎙 ${esc(s.name)}</div>`));
  if(sounds.length)tin.style.height=(top+sounds.length*22)+'px';
};

$('#expBtn').insertAdjacentHTML('beforebegin','<button class="btn" id="undoB" title="Geri al">↶</button><button class="btn" id="redoB" title="İleri al">↷</button>');
$('#undoB').onclick=undo;$('#redoB').onclick=redo;
$('#tools [data-tool="split"]').insertAdjacentHTML('afterend','<button data-tool="freeze">❄ Dondur</button><button data-tool="voice">🎙 Seslendirme</button>');
$('#tools').addEventListener('click',e=>{const t=e.target.closest('button')?.dataset.tool;if(t==='freeze'){if(playing)pause();freeze()}if(t==='voice')voice()});
setInterval(commit,600);
drawTabs();drawTL();renderPanel();histBtns();

/* ================= Geçişler ================= */
function part(g,img,sx,sy,sw,sh,dx,dy,dw,dh){if(dw>0&&dh>0&&sw>0&&sh>0)g.drawImage(img,sx,sy,sw,sh,dx,dy,dw,dh)}
const NEW_TX=[
 ['cubeh','Küp (yatay)',(g,A,B,p,e,W,H)=>{part(g,A,0,0,W,H,0,0,W*(1-e),H);part(g,B,0,0,W,H,W*(1-e),0,W*e,H);fill(g,'#000',0)}],
 ['cubev','Küp (dikey)',(g,A,B,p,e,W,H)=>{part(g,A,0,0,W,H,0,0,W,H*(1-e));part(g,B,0,0,W,H,0,H*(1-e),W,H*e)}],
 ['flipy','Kart çevir',(g,A,B,p,e,W,H)=>{const w=W*Math.abs(1-2*e);part(g,e<.5?A:B,0,0,W,H,(W-w)/2,0,w,H)}],
 ['flipx','Takla',(g,A,B,p,e,W,H)=>{const h=H*Math.abs(1-2*e);part(g,e<.5?A:B,0,0,W,H,0,(H-h)/2,W,h)}],
 ['door','Kapı aç',(g,A,B,p,e,W,H)=>{const s=.85+.15*e,w=W/2*(1-e);part(g,B,0,0,W,H,W*(1-s)/2,H*(1-s)/2,W*s,H*s);part(g,A,0,0,W/2,H,0,0,w,H);part(g,A,W/2,0,W/2,H,W-w,0,w,H)}],
 ['blinds','Jaluzi',(g,A,B,p,e,W,H)=>{part(g,A,0,0,W,H,0,0,W,H);const n=10,h=H/n;for(let i=0;i<n;i++)part(g,B,0,i*h,W,h*e,0,i*h,W,h*e)}],
 ['mosaic','Mozaik',(g,A,B,p,e,W,H)=>{part(g,A,0,0,W,H,0,0,W,H);const nx=8,ny=14,w=W/nx,h=H/ny;for(let y=0;y<ny;y++)for(let x=0;x<nx;x++)if(rnd(y*nx+x)<p)part(g,B,x*w,y*h,w,h,x*w,y*h,w+1,h+1)}],
 ['shatter','Parçalan',(g,A,B,p,e,W,H)=>{part(g,B,0,0,W,H,0,0,W,H);const nx=5,ny=8,w=W/nx,h=H/ny;for(let y=0;y<ny;y++)for(let x=0;x<nx;x++){const i=y*nx+x;g.save();g.globalAlpha=1-e;g.translate(x*w+w/2+(rnd(i)-.5)*W*e,y*h+h/2+(rnd(i+9)+.3)*H*e*e);g.rotate((rnd(i+3)-.5)*5*e);g.drawImage(A,x*w,y*h,w,h,-w/2,-h/2,w,h);g.restore()}}],
 ['polaroid','Polaroid',(g,A,B,p,e,W,H)=>{part(g,B,0,0,W,H,0,0,W,H);const s=1-.6*e,m=W*.03;g.save();g.translate(W/2+e*e*W*1.3,H/2);g.rotate(e*.35);g.scale(s,s);g.fillStyle='#fff';g.fillRect(-W/2-m,-H/2-m,W+2*m,H+5*m);g.drawImage(A,-W/2,-H/2);g.restore()}],
 ['ripple','Dalga sil',(g,A,B,p,e,W,H)=>{part(g,A,0,0,W,H,0,0,W,H);const n=40,h=H/n;for(let i=0;i<n;i++){const w=clamp(e*1.4*W+Math.sin(i*.6+p*8)*W*.12-W*.1*(1-e),0,W);part(g,B,0,i*h,w,h+1,0,i*h,w,h+1)}}]
];
NEW_TX.forEach(([id,n,f])=>{T('3D & Yeni',id,n,f);TRANS_IDS.push(id)});TCATS.push('3D & Yeni');

/* hazır geçiş düzenleri: geçiş sırası + fotoğraf süresi + hareket + efekt */
const LAYOUTS=[
 ['Düğün','#f7b2c4,#b76e79',3.5,1,['fade','door','polaroid'],['zoomin','zoomout'],['sparkle','none'],'duygusal'],
 ['Albüm','#c9a271,#5b3a1e',3,.9,['polaroid','flipy','cubeh'],['none','zoomin'],['none'],'sakin'],
 ['3D Küp','#4facfe,#7b5cff',2.5,.7,['cubeh','cubev','flipy','flipx'],['none'],['none'],'enerjik'],
 ['Parçalanma','#ff512f,#7a0000',2,.8,['shatter','mosaic','ripple'],['zoomin'],['none'],'sinematik'],
 ['Sinema','#14213d,#0f9b8e',4,1.2,['fade','blinds','ripple'],['panl','panr'],['vignette','grain'],'sinematik'],
 ['Parti','#ff2d6f,#ffd400',1.4,.5,['mosaic','flipx','cubeh','blinds'],['pulse','shake'],['confetti','flash'],'eglenceli'],
 ['Neon','#00e5ff,#b000ff',2,.6,['ripple','shatter','flipy'],['pulse'],['glitch','none','none'],'enerjik'],
 ['Doğum Günü','#ff9a9e,#fad0c4',2.8,.8,['door','mosaic','polaroid'],['zoomin','rotate'],['confetti','hearts'],'eglenceli']];
function applyLayout(i){
  if(clips.length<2)return toast('En az 2 fotoğraf/video ekle');
  const [name,,dur,td,tr,mo,fx,mu]=LAYOUTS[i];if(playing)pause();
  clips.forEach((c,j)=>{if(j){c.trans=tr[(j-1)%tr.length];c.td=td}if(c.type==='image'&&!c.frames){c.dur=dur;c.motion=mo[j%mo.length];c.effect=fx[j%fx.length]}});
  if(music.mode==='none'){music.mode='gen';music.style=mu;music.key=''}
  selO=null;refreshUI();seekTo(0);play(0);toast(name+' düzeni uygulandı');
}
const render1=renderPanel;
renderPanel=function(){
  render1();
  if(!selO&&tab==='trans'&&clips.length)$('#panel').insertAdjacentHTML('afterbegin','<div class="h">Hazır geçiş düzenleri</div><div class="tpl" style="margin-bottom:12px">'+LAYOUTS.map((l,i)=>`<button data-pa="layout${i}" style="background:linear-gradient(135deg,${l[1]})">${l[0]}<small>${l[4].length} geçiş · ${l[2]} sn</small></button>`).join('')+'</div>');
  if(!selO&&tab==='edit'&&selClip()?.type==='video')$('#panel').insertAdjacentHTML('beforeend','<div class="chips" style="margin-top:8px">'+btn('reverse','⏪ Ters oynat')+'</div>');
  if(!selO&&tab==='sound')$('#panel').insertAdjacentHTML('afterbegin','<div class="h">Metni seslendir</div><textarea id="tts" rows="2" placeholder="Okunacak metni yaz"></textarea><div class="chips" style="margin:6px 0">'+btn('tts','🗣 Seslendir',1)+'</div>');
};
const drawTL1=drawTL;
drawTL=function(){
  drawTL1();
  const tin=$('#tlin');
  clips.forEach((c,i)=>{if(i)tin.insertAdjacentHTML('beforeend',`<button class="tx" data-tx="${i}" style="left:${PAD+(c.start+c.T/2)*PPS-11}px">${c.trans==='none'?'+':'⋈'}</button>`)});
};
document.head.insertAdjacentHTML('beforeend','<style>.tx{position:absolute;top:33px;width:22px;height:22px;border:0;border-radius:6px;background:#fff;color:#000;font-size:12px;font-weight:800;z-index:2;padding:0}</style>');
$('#tlin').addEventListener('click',e=>{
  const b=e.target.closest('.tx');if(!b)return;e.stopImmediatePropagation();
  if(playing)pause();sel=+b.dataset.tx;selO=null;tab='trans';drawTabs();drawTL();renderPanel();$('#panel').scrollTop=0;seekTo(clips[sel].start);
},true);

/* ================= Ters oynatma ================= */
const drawClip1=drawClipTo;
drawClipTo=function(g,c,lt,gt){
  if(c.frames)c.img=c.frames[clamp(Math.floor(lt/c.dur*c.frames.length),0,c.frames.length-1)];
  drawClip1(g,c,lt,gt);
};
const seekEl=(v,t)=>new Promise(r=>{const done=()=>{clearTimeout(to);v.removeEventListener('seeked',done);r()},to=setTimeout(done,1500);v.addEventListener('seeked',done);v.currentTime=t});
async function reverseClip(){
  const c=selClip();if(!c||c.type!=='video')return;
  const used=Math.min(srcAt(c,c.dur),c.vd-c.trim);if(used>10)return toast('Ters oynatma en fazla 10 saniyelik klipte çalışır. Önce klibi böl.');
  if(playing)pause();
  const n=Math.max(2,Math.round(used*15)),k=Math.min(1,720/Math.max(c.w,c.h)),w=Math.round(c.w*k),h=Math.round(c.h*k),v=mkVideo(c.url),frames=[];
  await new Promise(r=>v.onloadeddata=r);
  showOv('<h3>Ters çevriliyor…</h3><p class="hint" id="rp">%0</p>');
  for(let i=n-1;i>=0;i--){
    await seekEl(v,c.trim+used*i/n);const cc=document.createElement('canvas');cc.width=w;cc.height=h;cc.getContext('2d').drawImage(v,0,0,w,h);frames.push(cc);
    $('#rp').textContent='%'+Math.round(frames.length/n*100);
  }
  hideOv();c.el.pause();
  Object.assign(c,{type:'image',frames,img:frames[0],w,h,el:null,srcNode:null,gain:null,mid:null,file:null,speed:1,curve:'none',motion:'none'});
  mkThumb(c);refreshUI();seekTo(c.start+.05);toast('Klip ters çevrildi (bu klibin sesi kaldırıldı)',3500);
}

/* ================= Metni seslendirme ================= */
window.onTts=async b=>{
  hideOv();if(!b)return toast('Ses üretilemedi. Telefonda Türkçe metin okuma sesi yüklü olmalı.',4000);
  try{ensureAudio();const buf=await actx.decodeAudioData(Uint8Array.from(atob(b),x=>x.charCodeAt(0)).buffer);
    layout();sounds.push({id:++uid,buf,start:curT>=total-.2?0:curT,vol:1,name:'Metin sesi '+(sounds.length+1)});tab='sound';selO=null;refreshUI();toast('Ses eklendi')}
  catch(e){toast('Ses dosyası okunamadı')}
};
function speak(text){
  if(!text.trim())return toast('Önce metni yaz');
  if(!clips.length)return toast('Önce medya ekle');
  if(!window.Android||!Android.tts)return toast('Metin seslendirme yalnızca telefonda çalışır');
  showOv('<h3>Ses hazırlanıyor…</h3>');Android.tts(text);
}
$('#panel').addEventListener('click',e=>{
  const a=e.target.closest('button')?.dataset.pa;if(!a)return;
  if(a.startsWith('layout'))applyLayout(+a.slice(6));
  if(a==='reverse')reverseClip();
  if(a==='tts')speak($('#tts').value);
});

/* ================= Proje kaydetme ================= */
const loadMedia1=loadMedia;
loadMedia=async f=>Object.assign(await loadMedia1(f),{file:f});
let musicFile=null;
$('#fMusic').addEventListener('change',e=>{musicFile=e.target.files[0]||musicFile},true);
$('#fVA').addEventListener('change',e=>{musicFile=e.target.files[0]||musicFile},true);
const idb=new Promise((res,rej)=>{const r=indexedDB.open('klipstudyo',1);r.onupgradeneeded=()=>{r.result.createObjectStore('projects');r.result.createObjectStore('media')};r.onsuccess=()=>res(r.result);r.onerror=()=>rej(r.error)});
const dbDo=async(store,mode,fn)=>{const db=await idb;return new Promise((res,rej)=>{const t=db.transaction(store,mode),q=fn(t.objectStore(store));t.oncomplete=()=>res(q.result);t.onerror=t.onabort=()=>rej(t.error)})};
const toBlob=cc=>new Promise(r=>cc.toBlob(r,'image/png'));
function wav(buf){
  const ch=Math.min(2,buf.numberOfChannels),n=buf.length,v=new DataView(new ArrayBuffer(44+n*ch*2)),s=(o,t)=>[...t].forEach((x,i)=>v.setUint8(o+i,x.charCodeAt(0)));
  s(0,'RIFF');v.setUint32(4,36+n*ch*2,true);s(8,'WAVEfmt ');v.setUint32(16,16,true);v.setUint16(20,1,true);v.setUint16(22,ch,true);v.setUint32(24,buf.sampleRate,true);v.setUint32(28,buf.sampleRate*ch*2,true);v.setUint16(32,ch*2,true);v.setUint16(34,16,true);s(36,'data');v.setUint32(40,n*ch*2,true);
  const d=[];for(let c=0;c<ch;c++)d.push(buf.getChannelData(c));let o=44;for(let i=0;i<n;i++)for(let c=0;c<ch;c++,o+=2)v.setInt16(o,clamp(d[c][i],-1,1)*32767,true);
  return new Blob([v],{type:'audio/wav'});
}
const newMid=()=>'m'+Date.now().toString(36)+Math.random().toString(36).slice(2,8);
async function putMedia(blob){const id=newMid();await dbDo('media','readwrite',s=>s.put(blob,id));return id}
const DROP=['el','img','file','frames','srcNode','gain','thumb','buf','url','_pc','_bb','_lane'];
async function pack(o){
  if(o.kind!=='text'&&o.kind!=='sticker'&&o.kind!=='effect'&&o.type!=='title'){
    if(o.frames){if(!o.fmids){o.fmids=[];for(const f of o.frames)o.fmids.push(await putMedia(await toBlob(f)))}}
    else if(!o.mid&&(o.file||o.img))o.mid=await putMedia(o.file||await toBlob(o.img));
  }
  return JSON.parse(JSON.stringify(o,(k,v)=>DROP.includes(k)?undefined:v));
}
let projId='son',saving=false,savedSig='';
const remember=id=>{try{localStorage.setItem('ks_last',id)}catch(e){}};
const lastId=()=>{try{return localStorage.getItem('ks_last')||'son'}catch(e){return 'son'}};
async function saveProject(id,name){
  if(saving||!clips.length)return;saving=true;
  try{
    const p={name,date:Date.now(),aspect,clips:[],overlays:[],sounds:[],music:{mode:music.mode,style:music.style,vol:music.vol,off:music.off,clipMute:music.clipMute,fadeIn:music.fadeIn,fileName:music.fileName}};
    for(const c of clips)p.clips.push(await pack(c));
    for(const o of overlays)p.overlays.push(await pack(o));
    for(const s of sounds){if(!s.mid)s.mid=await putMedia(wav(s.buf));p.sounds.push({id:s.id,mid:s.mid,start:s.start,vol:s.vol,name:s.name})}
    if(music.mode==='file'&&musicFile){if(!musicFile.mid)musicFile.mid=await putMedia(musicFile);p.music.mid=musicFile.mid}
    await dbDo('projects','readwrite',s=>s.put(p,id));remember(id);
  }finally{saving=false}
}
const getBlob=id=>dbDo('media','readonly',s=>s.get(id));
async function blobImg(b){const u=URL.createObjectURL(b);try{return await loadImg(u)}finally{URL.revokeObjectURL(u)}}
async function unpack(o){
  if(o.fmids){o.frames=[];for(const id of o.fmids){const im=await blobImg(await getBlob(id)),cc=document.createElement('canvas');cc.width=im.width;cc.height=im.height;cc.getContext('2d').drawImage(im,0,0);o.frames.push(cc)}o.img=o.frames[0];mkThumb(o)}
  else if(o.mid){
    const b=await getBlob(o.mid),m=await loadMedia1(new File([b],o.name||'medya',{type:b.type}));
    o.el=m.el;o.img=m.img;o.url=m.url;o.file=b;
    if(o.type==='video'){attachAudio(o);if(!o.kind){o.el.addEventListener('seeked',()=>{if(!o.thumb)mkThumb(o)},{once:true});o.el.currentTime=o.trim+.05}}else if(!o.kind)mkThumb(o);
  }
  uid=Math.max(uid,o.id);return o;
}
async function openProject(id){
  const p=await dbDo('projects','readonly',s=>s.get(id));if(!p)return;
  showOv('<h3>Proje açılıyor…</h3>');
  try{
    ensureAudio();if(playing)pause();
    const C=[],O=[],S=[];
    for(const c of p.clips)C.push(await unpack(c));
    for(const o of p.overlays)O.push(await unpack(o));
    for(const s of p.sounds){S.push(Object.assign(s,{buf:await actx.decodeAudioData(await(await getBlob(s.mid)).arrayBuffer())}));uid=Math.max(uid,s.id)}
    clips=C;overlays=O;sounds=S;Object.assign(music,p.music,{key:'',buf:null});
    if(p.music.mid){const b=await getBlob(p.music.mid);musicFile=b;b.mid=p.music.mid;music.fileBuf=await actx.decodeAudioData(await b.arrayBuffer())}else if(music.mode==='file')music.mode='none';
    aspect=p.aspect;$('#aspect').value=aspect;sel=0;selO=null;projId=id;setSize();refreshUI();seekTo(0);
    HIST.undo=[];HIST.redo=[];HIST.last=snap();HIST.sig=savedSig=sigOf();histBtns();remember(id);hideOv();
  }catch(e){console.log(e);hideOv();toast('Proje açılamadı')}
}
async function projectList(){
  const keys=await dbDo('projects','readonly',s=>s.getAllKeys()),all=await dbDo('projects','readonly',s=>s.getAll());
  const rows=all.map((p,i)=>({p,id:keys[i]})).sort((a,b)=>b.p.date-a.p.date).map(({p,id})=>`<div class="chips" style="justify-content:center"><button class="btn" data-open="${id}">${esc(p.name)} · ${p.clips.length} klip · ${new Date(p.date).toLocaleDateString('tr-TR')}</button><button class="btn" data-rm="${id}" style="color:#ff6b8b">Sil</button></div>`).join('');
  showOv('<h3>Projelerim</h3>'+(rows||'<p class="hint">Henüz proje yok</p>')+'<div class="chips" style="justify-content:center;margin-top:12px"><button class="btn pri" data-p="save">Yeni olarak kaydet</button><button class="btn" data-p="new">Boş proje</button><button class="btn" data-x="close">Kapat</button></div>');
  $('#ovBox').style.cssText='max-height:80vh;overflow-y:auto';
}
$('#ovBox').addEventListener('click',async e=>{
  const b=e.target.closest('button');if(!b)return;
  if(b.dataset.open)openProject(b.dataset.open);
  if(b.dataset.rm&&confirm('Proje silinsin mi?')){await dbDo('projects','readwrite',s=>s.delete(b.dataset.rm));projectList()}
  if(b.dataset.p==='save'){if(!clips.length)return toast('Önce medya ekle');showOv('<h3>Kaydediliyor…</h3>');try{projId='p'+Date.now();await saveProject(projId,'Proje '+new Date().toLocaleTimeString('tr-TR',{hour:'2-digit',minute:'2-digit'}));hideOv();toast('Proje kaydedildi')}catch(err){hideOv();toast('Kaydedilemedi: depolama dolu olabilir')}}
  if(b.dataset.p==='new'){if(playing)pause();clips=[];overlays=[];sounds=[];music.mode='none';sel=-1;selO=null;curT=0;projId='p'+Date.now();hideOv();refreshUI()}
});
$('#tools').insertAdjacentHTML('afterbegin','<button data-tool="projects">📁 Projeler</button>');
$('#tools').addEventListener('click',e=>{if(e.target.closest('button')?.dataset.tool==='projects'){if(playing)pause();projectList()}});
/* otomatik kayıt */
setInterval(async()=>{
  if(playing||exporting||saving||tdrag||cdrag||!clips.length)return;const s=sigOf();if(s===savedSig)return;
  try{const old=await dbDo('projects','readonly',x=>x.get(projId));await saveProject(projId,old?old.name:'Son çalışma');savedSig=s}catch(e){console.log(e)}
},4000);
/* açılışta son çalışmayı geri getir */
dbDo('projects','readonly',s=>s.get(lastId())).then(p=>{if(p&&!clips.length)openProject(lastId())}).catch(e=>console.log(e));
drawTabs();drawTL();renderPanel();

/* ================= 100 yeni geçiş ================= */
const addTx=(cat,id,n,f)=>{if(!TCATS.includes(cat))TCATS.push(cat);T(cat,id,n,f);TRANS_IDS.push(id)};
const under=(g,img)=>g.drawImage(img,0,0);
/* Karo: 6 sıra × 3 biçim × 2 boy = 36 */
const ORD=[['rnd','Karışık',(x,y,nx,ny)=>rnd(y*nx+x+7)],['lr','Soldan',(x,y,nx)=>x/(nx-1)],['tb','Üstten',(x,y,nx,ny)=>y/(ny-1)],['dg','Çapraz',(x,y,nx,ny)=>(x+y)/(nx+ny-2)],['co','Merkezden',(x,y,nx,ny)=>Math.hypot(x/(nx-1)-.5,y/(ny-1)-.5)/.71],['ei','Kenardan',(x,y,nx,ny)=>1-Math.hypot(x/(nx-1)-.5,y/(ny-1)-.5)/.71]];
[['s','büyük',4,7],['k','küçük',8,14]].forEach(([sz,szn,nx,ny])=>ORD.forEach(([ok,on,ord])=>[['fade','beliren'],['grow','büyüyen'],['flip','dönen']].forEach(([st,stn])=>
  addTx('Karo',`karo_${sz}_${ok}_${st}`,`${on} ${stn} ${szn}`,(g,A,B,p,e,W,H)=>{
    under(g,A);const w=W/nx,h=H/ny;
    for(let y=0;y<ny;y++)for(let x=0;x<nx;x++){
      const q=clamp((p-ord(x,y,nx,ny)*.65)/.35,0,1);if(q<=0)continue;
      if(st==='fade'){g.globalAlpha=q;part(g,B,x*w,y*h,w,h,x*w,y*h,w+1,h+1);g.globalAlpha=1}
      else{const kw=q,kh=st==='grow'?q:1;part(g,B,x*w,y*h,w,h,x*w+w*(1-kw)/2,y*h+h*(1-kh)/2,w*kw+1,h*kh+1)}
    }
  }))));
/* Şerit: 2 yön × 3 sayı × 3 biçim = 18 */
[['v','Dikey'],['h','Yatay']].forEach(([o,on])=>[4,8,16].forEach(n=>[['same','akış'],['alt','zıt'],['stag','sıralı']].forEach(([m,mn])=>
  addTx('Şerit',`serit_${o}${n}_${m}`,`${on} ${n} ${mn}`,(g,A,B,p,e,W,H)=>{
    under(g,B);const vert=o==='v',s=(vert?W:H)/n,L=vert?H:W;
    for(let i=0;i<n;i++){
      const q=m==='stag'?ease(clamp((p-i/n*.5)/.5,0,1)):e,off=q*L*(m==='alt'&&i%2?-1:1);
      if(vert)part(g,A,i*s,0,s,H,i*s,off,s+1,H);else part(g,A,0,i*s,W,s,off,i*s,W,s+1);
    }
  }))));
/* Şekil: 5 şekil × 3 dizilim = 15 */
const sub=(g,type,cx,cy,r)=>{
  if(type==='circle'){g.moveTo(cx+r,cy);g.arc(cx,cy,r,0,7)}
  else if(type==='square')g.rect(cx-r,cy-r,r*2,r*2);
  else if(type==='diamond'){g.moveTo(cx,cy-r*1.4);g.lineTo(cx+r*1.4,cy);g.lineTo(cx,cy+r*1.4);g.lineTo(cx-r*1.4,cy);g.closePath()}
  else if(type==='star'){for(let i=0;i<10;i++){const a=-Math.PI/2+i*Math.PI/5,rr=(i%2?.6:1.4)*r;g[i?'lineTo':'moveTo'](cx+Math.cos(a)*rr,cy+Math.sin(a)*rr)}g.closePath()}
  else{const S=r*2.4,y=cy-S/2;g.moveTo(cx,y+S*.3);g.bezierCurveTo(cx,y,cx-S*.5,y,cx-S*.5,y+S*.3);g.bezierCurveTo(cx-S*.5,y+S*.6,cx,y+S*.8,cx,y+S);g.bezierCurveTo(cx,y+S*.8,cx+S*.5,y+S*.6,cx+S*.5,y+S*.3);g.bezierCurveTo(cx+S*.5,y,cx,y,cx,y+S*.3);g.closePath()}
};
[['circle','Daire'],['square','Kare'],['diamond','Elmas'],['star','Yıldız'],['heart','Kalp']].forEach(([k,kn])=>[['one','dev',1,1],['mid','yağmuru',3,5],['many','deseni',6,10]].forEach(([m,mn,nx,ny])=>
  addTx('Şekil',`sekil_${k}_${m}`,`${kn} ${mn}`,(g,A,B,p,e,W,H)=>{
    under(g,A);if(p<=0)return;g.save();g.beginPath();
    if(m==='one')sub(g,k,W/2,H/2,Math.hypot(W,H)*1.1*e);
    else{const w=W/nx,h=H/ny;for(let y=0;y<ny;y++)for(let x=0;x<nx;x++)sub(g,k,(x+.5)*w,(y+.5)*h,Math.max(w,h)*1.5*clamp(p*1.4-rnd(y*nx+x)*.4,0,1))}
    g.clip();under(g,B);g.restore();
  })));
/* Açılı silme: 8 yön */
[['Sağa',0],['Sağ alta',45],['Aşağı',90],['Sol alta',135],['Sola',180],['Sol üste',225],['Yukarı',270],['Sağ üste',315]].forEach(([n,deg])=>
  addTx('Açılı',`aci_${deg}`,`${n} silme`,(g,A,B,p,e,W,H)=>{
    under(g,A);const a=deg*Math.PI/180,D=Math.hypot(W,H);g.save();g.translate(W/2,H/2);g.rotate(a);g.beginPath();g.rect(-D/2,-D/2,D*e,D);g.rotate(-a);g.translate(-W/2,-H/2);g.clip();under(g,B);g.restore();
    if(e>0&&e<1){g.save();g.translate(W/2,H/2);g.rotate(a);g.fillStyle='rgba(255,255,255,.8)';g.fillRect(-D/2+D*e-3,-D/2,6,D);g.restore()}
  }));
/* 3D: 6 */
addTx('3D & Yeni','cube_r','Küp (ters yatay)',(g,A,B,p,e,W,H)=>{part(g,B,0,0,W,H,0,0,W*e,H);part(g,A,0,0,W,H,W*e,0,W*(1-e),H)});
addTx('3D & Yeni','cube_d','Küp (ters dikey)',(g,A,B,p,e,W,H)=>{part(g,B,0,0,W,H,0,0,W,H*e);part(g,A,0,0,W,H,0,H*e,W,H*(1-e))});
[['st_l','Esneterek sola',0,1],['st_r','Esneterek sağa',0,-1],['st_u','Esneterek yukarı',1,1],['st_d','Esneterek aşağı',1,-1]].forEach(([id,n,vert,dir])=>addTx('3D & Yeni',id,n,(g,A,B,p,e,W,H)=>{
  const L=vert?H:W,k=1+Math.sin(e*Math.PI)*.6,o=-dir*e*L;
  [[A,o],[B,o+dir*L]].forEach(([img,at])=>{g.save();g.translate(W/2+(vert?0:at),H/2+(vert?at:0));g.scale(vert?1/Math.sqrt(k):k,vert?k:1/Math.sqrt(k));g.drawImage(img,-W/2,-H/2);g.restore()});
}));
/* Uçuş: 7 */
const fly=(id,n,move)=>addTx('Uçuş',id,n,(g,A,B,p,e,W,H)=>{
  under(g,B);const nx=5,ny=8,w=W/nx,h=H/ny;
  for(let y=0;y<ny;y++)for(let x=0;x<nx;x++){const i=y*nx+x,[dx,dy,r,s]=move(e,x/(nx-1)-.5,y/(ny-1)-.5,i,W,H);if(s<=0)continue;g.save();g.globalAlpha=1-e*e;g.translate(x*w+w/2+dx,y*h+h/2+dy);g.rotate(r);g.scale(s,s);g.drawImage(A,x*w,y*h,w,h,-w/2,-h/2,w+1,h+1);g.restore()}
});
fly('ucus_down','Dökülme',(e,ux,uy,i,W,H)=>[0,e*e*H*(1+rnd(i)),e*(rnd(i)-.5)*3,1]);
fly('ucus_up','Yükselme',(e,ux,uy,i,W,H)=>[0,-e*e*H*(1+rnd(i)),e*(rnd(i)-.5)*3,1]);
fly('ucus_left','Rüzgâr sola',(e,ux,uy,i,W)=>[-e*e*W*(1+rnd(i)*1.5),(rnd(i+2)-.5)*e*W*.4,-e*2,1]);
fly('ucus_right','Rüzgâr sağa',(e,ux,uy,i,W)=>[e*e*W*(1+rnd(i)*1.5),(rnd(i+2)-.5)*e*W*.4,e*2,1]);
fly('ucus_boom','Patlama',(e,ux,uy,i,W,H)=>[ux*e*W*2.5,uy*e*H*2,(rnd(i)-.5)*e*6,1+e*.5]);
fly('ucus_in','İçe çekilme',(e,ux,uy,i,W,H)=>[-ux*e*W,-uy*e*H,e*4,1-e]);
fly('ucus_spin','Girdap',(e,ux,uy,i,W,H)=>{const x=ux*W,y=uy*H,a=e*3,k=1-e;return[(x*Math.cos(a)-y*Math.sin(a))*k-x,(x*Math.sin(a)+y*Math.cos(a))*k-y,a,k]});

/* ================= 100 geçiş düzeni: 23 yeni tema × 4 tempo + 8 hazır ================= */
const THEMES=[['Nişan','#f6d365,#fda085','sekil_heart','fade','duygusal','sparkle'],['Bebek','#a1c4fd,#c2e9fb','sekil_circle','door','sakin','none'],['Tatil','#43cea2,#185a9d','aci_','serit_h8','eglenceli','none'],['Deniz','#2193b0,#6dd5ed','ripple','serit_h16','sakin','none'],['Doğa','#56ab2f,#a8e063','karo_k_co_fade','aci_','sakin','none'],['Gece','#0f2027,#2c5364','karo_k_rnd_fade','st_','sinematik','bokeh'],['Şehir','#485563,#29323c','serit_v8','cube_','enerjik','none'],['Spor','#f12711,#f5af19','st_','ucus_left','enerjik','flash'],['Dans','#fc466b,#3f5efb','karo_s_rnd_flip','serit_v16','enerjik','flash'],['Moda','#232526,#414345','serit_v4','flipy','enerjik','none'],['Yemek','#ff9966,#ff5e62','sekil_circle','karo_s_lr_grow','eglenceli','none'],['Kış','#83a4d4,#b6fbff','ucus_down','karo_k_tb_fade','sakin','snow'],['İlkbahar','#fbc2eb,#a6c1ee','sekil_diamond','ripple','sakin','sparkle'],['Yaz','#f7971e,#ffd200','sekil_star','aci_','eglenceli','leak'],['Sonbahar','#b24a00,#f0a500','ucus_down','ucus_right','duygusal','leak'],['Retro','#a8763e,#6f1d1b','blinds','polaroid','eglenceli','vhs'],['Oyun','#7f00ff,#00ffa3','karo_s_dg_grow','karo_k_ei_flip','enerjik','glitch'],['Gizem','#141e30,#243b55','ucus_in','ucus_spin','sinematik','vignette'],['Enerji','#ff0844,#ffb199','ucus_boom','st_','enerjik','flash'],['Zarif','#bdc3c7,#2c3e50','aci_','serit_h4','duygusal','none'],['Mezuniyet','#1f4037,#99f2c8','door','sekil_star','eglenceli','confetti'],['Aile','#eacda3,#d6ae7b','polaroid','flipx','duygusal','none'],['Aşk','#ee0979,#ff6a00','sekil_heart','karo_k_co_grow','duygusal','hearts']];
const TEMPOS=[['Yavaş',4,1.2],['Orta',2.8,.9],['Hızlı',1.8,.6],['Ritim',1.1,.4]];
LAYOUTS.forEach(l=>l[8]='Seçkin');
THEMES.forEach(([n,col,p1,p2,mu,fx])=>TEMPOS.forEach(([tn,dur,td],ti)=>{
  const pool=[p1,p2].flatMap(p=>TRANS_IDS.filter(id=>id.startsWith(p)));
  const tr=[];for(let i=0;i<Math.min(4,pool.length);i++)tr.push(pool[Math.floor((i+ti/4)*pool.length/Math.min(4,pool.length))%pool.length]);
  LAYOUTS.push([`${n} · ${tn}`,col,dur,td,tr,ti<2?['zoomin','zoomout','panl','panr']:['pulse','zoomin','shake'],[fx,'none'],mu,tn]);
}));
let lcat='Seçkin';
const render2=renderPanel;
renderPanel=function(){
  render2();
  const box=$('#panel .tpl');if(selO||tab!=='trans'||!box)return;
  box.innerHTML=LAYOUTS.map((l,i)=>l[8]===lcat?`<button data-pa="layout${i}" style="background:linear-gradient(135deg,${l[1]})">${l[0]}<small>${l[4].length} geçiş · ${l[2]} sn</small></button>`:'').join('');
  box.previousElementSibling.textContent=LAYOUTS.length+' hazır geçiş düzeni';
  box.insertAdjacentHTML('beforebegin','<div class="chips">'+['Seçkin',...TEMPOS.map(t=>t[0])].map(k=>`<button class="chip ${k===lcat?'on':''}" data-lc="${k}">${k}</button>`).join('')+'</div>');
};
$('#panel').addEventListener('click',e=>{const k=e.target.closest('button')?.dataset.lc;if(k){lcat=k;renderPanel()}});
drawTabs();drawTL();renderPanel();
