// SPDX-License-Identifier: GPL-3.0-only
// Sony A6700 Powerful
// Copyright (C) 2026 Sony A6700 Powerful 贡献者
// https://github.com/xyzhangxin/sony-a6700-powerful/blob/b95dfd2188d948f2b3a71ce367b3de98b28f9752/web/online/app.js
// Upstream lines 2814–2840, 3371–3679 and 3705–3741. See ../../LICENSE.
// Sony Film, 2026-12-27: expose only the color fitter and PBLF v2 codec as a
// CommonJS module. Replace browser UI callbacks and use Node's SHA-256.
// No camera, network, device setup or pairing code is included.
'use strict';

const { createHash } = require('node:crypto');
const sha256Hex = bytes => createHash('sha256').update(bytes).digest('hex');
const isEn = () => false;
const lutName = name => name;
const lutText = zh => zh;

function parseLookV2(buf) {
  const fail = (zh,en) => { throw Error(isEn() ? en : zh); };
  if (buf.byteLength<=11246 || buf.byteLength>11486)
    fail('需要带图标和描述的新版 .pblook。','Use a v2 .pblook with icon and description.');
  const bytes=new Uint8Array(buf), dv=new DataView(buf), u32=i=>dv.getUint32(i,true);
  const decode=b=>new TextDecoder('utf-8',{fatal:true,ignoreBOM:true}).decode(b);
  function field(i,n) {
    const a=bytes.subarray(i,i+n), end=a.indexOf(0);
    if(end<1) fail('文件字段为空或过长','Missing or oversized field');
    return decode(a.subarray(0,end));
  }
  if (decode(bytes.subarray(0,8))!=='PBLF0001' || u32(8)!==2 || (u32(12)&31)!==31 ||
      u32(20)!==bytes.length || u32(172)!==494 || field(32,16)!=='ILCE-6700' || field(48,16)!=='2.00')
    fail('外观版本、机型或图标尺寸不匹配','Incorrect format, camera or icon size');
  let crc=0xffffffff;
  for(let i=64;i<bytes.length;i++){
    crc^=bytes[i];
    for(let j=0;j<8;j++) crc=(crc>>>1)^((crc&1)?0xedb88320:0);
  }
  if((~crc>>>0)!==u32(24)) fail('外观文件校验失败','Invalid checksum');
  const name=field(64,64), label=field(128,8), desc=decode(bytes.subarray(11246)), mask=bytes.subarray(192,686);
  if(!/[\u3400-\u4dbf\u4e00-\u9fff\u{20000}-\u{2fa1f}]/u.test(name) ||
     !/^[A-Z0-9][A-Z0-9+=-]{0,3}$/.test(label) || !desc.trim() ||
     /[\x00-\x1f\x7f-\x9f\u200b-\u200f\u2028-\u202e\u2060-\u206f\ufeff]/.test(name+desc+label) ||
     !mask.some(b=>b!==mask[0])) fail('请检查图标、中文名称、简称和描述','Check the icon, Chinese name, short label and description');
  return {name:lutName(name),label,desc,mask};
}

function colorTools() {
  'use strict';
  const clip=(x,lo=0,hi=1)=>Math.max(lo,Math.min(hi,x));
  const round=x=>x-Math.floor(x)===0.5 ? Math.floor(x)+(Math.floor(x)&1) : Math.round(x);
  const linear=x=>x<=0.04045?x/12.92:((x+0.055)/1.055)**2.4;
  const srgb=x=>x<=0.0031308?12.92*x:1.055*x**(1/2.4)-0.055;
  const dot=(a,b)=>a[0]*b[0]+a[1]*b[1]+a[2]*b[2];
  const luma=a=>dot(a,[.2126,.7152,.0722]);
  const spread=a=>Math.max(...a)-Math.min(...a);
  function median(a) {
    if(!a.length)return 0;
    a.sort((x,y)=>x-y);
    return (a[a.length>>1]+a[(a.length-1)>>1])/2;
  }
  // PBLF v2, 2.00, native-v2. Only the neutral matrix, chroma and curve
  // coefficients used by the offline compiler. Verified by test_lut_cube.py.
  async function profile() {
    const bytes=Uint8Array.from(atob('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'),c=>c.charCodeAt(0));
    const stream=new Blob([bytes]).stream().pipeThrough(new DecompressionStream('gzip'));
    const result=new Uint8Array(await new Response(stream).arrayBuffer());
    if(result.length!==8704)throw Error('profile');
    return result;
  }

  let english=false;
  function fail(zh,en){throw Error(english?en:zh);}
  function parse(text){
    let size=0,table,count=0,title='',clipped=0;
    const domain=new Map();
    let line=1;
    const bad=()=>fail('第 '+line+' 行数据格式错误。','Invalid data on line '+line+'.');
    function numbers(words,n){
      if(words.length!==n||words.some(x=>!/^[-+]?(?:\d+\.?\d*|\.\d+)(?:e[-+]?\d+)?$/i.test(x)))bad();
      const values=words.map(Number);
      if(values.some(x=>!Number.isFinite(x)||Math.abs(x)>65536))bad();
      return values;
    }
    // Bound allocation before splitting user-controlled text into individual lines.
    for(const match of text.matchAll(/[^\r\n]+|\r\n|[\r\n]/g)){
      const row=match[0];
      if(row[0]==='\n'||row[0]==='\r'){line++;continue;}
      if(row.length>4096)bad();
      const str=row.trim();
      if(!str||str.startsWith('#'))continue;
      if(/^TITLE\s/.test(str)){
        const m=str.match(/^TITLE\s+(?:"([^"]*)"|([^"#]+?))\s*(?:#.*)?$/);
        if(!m||count)bad();
        title=(m[1]||m[2]||'').trim();continue;
      }
      const words=str.split('#',1)[0].trim().split(/\s+/),key=words[0];
      if(key==='LUT_1D_SIZE')fail('暂不支持 1D 或混合 LUT。','1D and shaper LUTs are not supported.');
      if(key==='LUT_3D_SIZE'){
        if(table||words.length!==2||!['17','33','65'].includes(words[1]))
          fail('请选择单个 17³、33³ 或 65³ 的 3D LUT。','Choose one 17³, 33³ or 65³ 3D LUT.');
        size=Number(words[1]);table=new Float64Array(3*size**3);continue;
      }
      if(['DOMAIN_MIN','DOMAIN_MAX','LUT_3D_INPUT_RANGE'].includes(key)){
        if(count||domain.has(key))bad();
        domain.set(key,numbers(words.slice(1),key==='LUT_3D_INPUT_RANGE'?2:3));continue;
      }
      if(!table||count>=table.length)bad();
      for(const v of numbers(words,3)){if(v<0||v>1)clipped++;table[count++]=v;}
    }
    if(!table||count!==table.length)fail('色彩数据不完整。','Incomplete LUT data.');
    const range=domain.get('LUT_3D_INPUT_RANGE');
    const low=domain.get('DOMAIN_MIN')||Array(3).fill(range?.[0]??0);
    const high=domain.get('DOMAIN_MAX')||Array(3).fill(range?.[1]??1);
    if((range&&domain.size!==1)||high.some((v,i)=>v-low[i]<1e-12))
      fail('输入范围冲突或无效。','Invalid or conflicting input range.');
    function lookup(rgb){
      const [r,g,b]=rgb.map((v,i)=>clip((v-low[i])/(high[i]-low[i]))*(size-1));
      const x=Math.floor(r),y=Math.floor(g),z=Math.floor(b),i=3*(x+size*(y+size*z));
      const dx=x<size-1?3:0,dy=y<size-1?size*3:0,dz=z<size-1?size*size*3:0;
      const a=r-x,c=g-y,d=b-z;
      const pair=k=>table[k]*(1-a)+table[k+dx]*a;
      const plane=k=>pair(k)*(1-c)+pair(k+dy)*c;
      return [0,1,2].map(j=>clip(plane(i+j)*(1-d)+plane(i+j+dz)*d));
    }
    return {size,title,lookup,clipped:clipped>0||low.some(v=>v>0)||high.some(v=>v<1)};
  }

  function lab(rgb){
    const a=rgb.map(linear);
    const f=t=>t>(6/29)**3?Math.cbrt(t):t/(3*(6/29)**2)+4/29;
    const x=f(dot(a,[.4124564,.3575761,.1804375])/.95047);
    const y=f(dot(a,[.2126729,.7151522,.072175]));
    const z=f(dot(a,[.0193339,.119192,.9503041])/1.08883);
    return [116*y-16,500*(x-y),200*(y-z)];
  }
  // CIEDE2000, used for the two-decimal quality field of the offline format.
  function deltaE([l,a,b],[m,u,v]){
    const rad=Math.PI/180,cos=t=>Math.cos(t*rad),sin=t=>Math.sin(t*rad);
    const factor=q=>Math.sqrt(q**7/(q**7+25**7));
    const gain=1+.5*(1-factor((Math.hypot(a,b)+Math.hypot(u,v))/2));
    const c=Math.hypot(a*gain,b),d=Math.hypot(u*gain,v),C=(c+d)/2;
    const h=(Math.atan2(b,a*gain)/rad+360)%360,k=(Math.atan2(v,u*gain)/rad+360)%360;
    const dh=!c||!d?0:k-h>180?k-h-360:k-h< -180?k-h+360:k-h;
    const H=!c||!d?h+k:(h+k+(Math.abs(h-k)<=180?0:h+k<360?360:-360))/2;
    const T=1-.17*cos(H-30)+.24*cos(2*H)+.32*cos(3*H+6)-.2*cos(4*H-63);
    const L2=((l+m)/2-50)**2,dl=(m-l)/(1+.015*L2/Math.sqrt(20+L2));
    const dc=(d-c)/(1+.045*C),dj=2*Math.sqrt(c*d)*sin(dh/2)/(1+.015*C*T);
    return Math.sqrt(Math.max(0,dl*dl+dc*dc+dj*dj-2*factor(C)*sin(60*Math.exp(-(((H-275)/25)**2)))*dc*dj));
  }

  // Solve (X'X + .01 I) M' = X'Y + .01 I, with three right-hand sides.
  function matrix(rows){
    const a=[0,1,2].map(i=>Array.from({length:6},(_,j)=>i===j%3?.01:0));
    for(const row of rows){
      const x=row.x.map(linear),xy=x.concat(row.dst.map(linear));
      for(let i=0;i<3;i++)for(let j=0;j<6;j++)a[i][j]+=x[i]*xy[j];
    }
    for(let k=0;k<3;k++){
      const pivot=a[k][k];
      for(let j=0;j<6;j++)a[k][j]/=pivot;
      for(let i=0;i<3;i++)if(i!==k){
        const w=a[i][k];
        for(let j=0;j<6;j++)a[i][j]-=w*a[k][j];
      }
    }
    return [3,4,5].map(j=>a.map(row=>row[j]));
  }
  function cell(rgb){
    const [r,g,b]=rgb;
    return round(luma(rgb)*4)*81+round((r-g+1)*4)*9+round((b-(r+g)/2+1)*4);
  }
  function fit(cube,base){
    const rows=[];
    function sample(src){
      const dst=cube.lookup(src),lum=luma(src);
      rows.push({src,dst,lum,delta:luma(dst)-lum});
    }
    for(let i=0;i<729;i++)sample([Math.floor(i/81)/8,Math.floor(i/9)%9/8,i%9/8]);
    for(let i=0;i<=32;i++)sample([i/32,i/32,i/32]);
    const bins=[0];
    for(let i=1;i<16;i++){
      const diffs=rows.filter(r=>Math.abs(r.lum-i/16)<=.045).map(r=>r.delta);
      bins.push(clip(i/16+median(diffs),bins[i-1],1));
    }
    bins.push(1);
    const tone=x=>{const j=Math.min(15,Math.floor(x*16));return bins[j]+(bins[j+1]-bins[j])*(x*16-j);};
    for(const row of rows)row.x=row.src.map(tone);
    const M=matrix(rows);
    const predict=x=>{const y=x.map(linear);return M.map(row=>srgb(clip(dot(y,row))));};
    const payload=new Uint8Array(10560),view=new DataView(payload.buffer);
    payload.set(base.subarray(0,576),1216);payload.set(base.subarray(0,640),1792);
    payload.set(base.subarray(640),2496);
    const coeff=[M[0][1],M[0][2],M[1][0],M[1][2],M[2][0],M[2][1]].map(x=>clip(round(-1024*x),-512,512));
    for(let i=0;i<576;i++){
      const at=1216+2*i;
      view.setInt16(at,clip(view.getInt16(at,true)+coeff[i%6],-32768,32767),true);
    }
    for(let col=0;col<14;col++){
      const start=2496+col*576,end=view.getUint32(start+512,true);
      let prev=view.getUint32(start,true);
      for(let j=1;j<128;j++){
        const offset=start+4*j,gain=clip(tone(j/128)*128/j,.4,2);
        prev=clip(round(view.getUint32(offset,true)*gain),prev,end);
        view.setUint32(offset,prev,true);
      }
    }
    const ratios=[],counts=new Uint16Array(405),sums=new Float64Array(1215);
    for(const row of rows){
      row.pred=predict(row.x);
      const s=spread(row.pred);
      if(s>.12)ratios.push(spread(row.dst)/s);
      const k=cell(row.src);counts[k]++;
      for(let j=0;j<3;j++)sums[k+j*405]+=row.dst[j]-row.pred[j];
    }
    const sat=ratios.length?clip(median(ratios),.5,1.5):1;
    payload.set(base.subarray(576,640),2432);
    for(const offset of [2368,2432])for(let j=8;j<16;j+=2)
      view.setInt16(offset+j,clip(round(view.getInt16(offset+j,true)*sat),-32768,32767),true);
    for(let i=0;i<sums.length;i++)payload[i]=clip(round(sums[i]/(counts[i%405]||1)*126),-63,63);
    const grid=new Int8Array(payload.buffer,0,1215);
    function estimate(rgb,pred=predict(rgb.map(tone))){
      const k=cell(rgb);
      return pred.map((v,i)=>clip(v+grid[k+405*i]/126));
    }
    const mean=rows.reduce((total,r)=>total+deltaE(lab(r.dst),lab(estimate(r.src,r.pred))),0)/rows.length;
    return {payload,estimate,error:round(Number(mean.toFixed(4))*100)};
  }

  // Same software approximation as lut_studies.display_cube, evaluated on the
  // actual packed coefficients. The camera's interpolation is not calibrated.
  function stencil(rgb){
    const [r,g,b]=rgb;
    const y=4*luma(rgb),u=4*(1+r-g),v=4*(1+b-(r+g)/2);
    const i=Math.min(3,Math.floor(y)),j=Math.min(7,Math.floor(u)),k=Math.min(7,Math.floor(v));
    const a=y-i,c=u-j,d=v-k;
    const p=(1-a)*(1-c),q=(1-a)*c,s=a*(1-c),t=a*c;
    return {start:i*81+j*9+k,w:[p*(1-d),p*d,q*(1-d),q*d,s*(1-d),s*d,t*(1-d),t*d]};
  }
  const corners=[0,1,9,10,81,82,90,91];
  function decodeFit(payload,base){
    const view=new DataView(payload.buffer,payload.byteOffset,payload.byteLength);
    const st=new DataView(base.buffer,base.byteOffset,base.byteLength);
    const grid=new Int8Array(payload.buffer,payload.byteOffset,1215);
    const coeff=[0,2,4,6,8,10].map(i=>(view.getInt16(1216+i,true)-st.getInt16(i,true))/1024);
    const sat=median([8,10,12,14].map(i=>view.getInt16(2368+i,true)/st.getInt16(576+i,true)));
    const curve=Array.from({length:129},(_,i)=>
      i/128*view.getUint32(2496+i*4,true)/Math.max(1,st.getUint32(640+i*4,true)));
    function tone(x){
      const f=x*128,i=Math.min(127,Math.floor(f));
      return curve[i]+(f-i)*(curve[i+1]-curve[i]);
    }
    function native(rgb){
      const [r,g,b]=rgb.map(tone),[a,c,d,e,f,h]=coeff;
      const x=[r+a*(r-g)+c*(r-b),g+d*(g-r)+e*(g-b),b+f*(b-r)+h*(b-g)];
      const y=luma(x);
      return x.map(z=>clip(y+(z-y)*sat));
    }
    function estimate(rgb,{start,w}=stencil(rgb)){
      const x=native(rgb);
      for(let j=0;j<8;j++){
        const i=start+corners[j],v=w[j]/126;
        x[0]+=grid[i]*v;x[1]+=grid[i+405]*v;x[2]+=grid[i+810]*v;
      }
      return x.map(v=>clip(v));
    }
    return {grid,native,estimate};
  }

  // Weighted, damped least squares over the eight surrounding grid nodes.
  // The row-sum preconditioner bounds each update even near sparse gamut edges.
  function solveGrid(rows,model){
    const sum=new Float64Array(1215),mass=new Float64Array(405),step=new Float64Array(1215);
    const goals=rows.map(({src,dst,weight,start,w})=>{
      const y=model.native(src);
      for(let j=0;j<8;j++)mass[start+corners[j]]+=weight*w[j];
      return dst.map((v,i)=>(v-y[i])*126);
    });
    for(let pass=0;pass<20;pass++){
      step.fill(0);
      for(let n=0;n<rows.length;n++){
        const {start,w,weight}=rows[n];
        let [a,b,c]=goals[n];
        for(let j=0;j<8;j++){
          const k=start+corners[j];
          a-=w[j]*sum[k];b-=w[j]*sum[k+405];c-=w[j]*sum[k+810];
        }
        for(let j=0;j<8;j++){
          const k=start+corners[j],s=weight*w[j];
          step[k]+=s*a;step[k+405]+=s*b;step[k+810]+=s*c;
        }
      }
      for(let i=0;i<1215;i++)
        sum[i]=clip(sum[i]+(step[i]-.08*sum[i])/(mass[i%405]+.08),-63,63);
    }
    for(let i=0;i<1215;i++)model.grid[i]=round(sum[i]);
  }

  function fitFine(cube,base){
    const original=fit(cube,base).payload,rows=[],validation=[];
    function sample(group,src,weight){
      const dst=cube.lookup(src);
      group.push({src,dst,lab:lab(dst),weight,...stencil(src)});
    }
    for(let r=0;r<=16;r++)for(let g=0;g<=16;g++)for(let b=0;b<=16;b++){
      const rgb=[r/16,g/16,b/16];
      const warm=r>g&&g>b&&r-b<=9;
      sample(rows,rgb,spread(rgb)<.13?3:warm?1.8:1);
    }
    for(let i=1;i<128;i++)if(i%8)sample(rows,[i/128,i/128,i/128],3);
    // Separate selection points, disjoint from the training lattice.
    for(let r=0;r<10;r++)for(let g=0;g<10;g++)for(let b=0;b<10;b++)
      sample(validation,[(r+.35)/10,(g+.45)/10,(b+.55)/10],1);
    for(let i=0;i<64;i++)sample(validation,Array(3).fill((i+.25)/64),1);
    let best;
    function score(payload,refine){
      const model=decodeFit(payload,base);
      if(refine)solveGrid(rows,model);
      const errors=validation.map(row=>deltaE(row.lab,lab(model.estimate(row.src,row)))).sort((a,b)=>a-b);
      const mean=errors.reduce((a,b)=>a+b,0)/errors.length;
      const objective=mean+.2*errors[Math.floor(.95*errors.length)];
      if(!Number.isFinite(objective))throw Error('Invalid fit');
      if(!best||objective<best.objective)
        best={payload,estimate:model.estimate,error:round(mean*100),objective,refined:refine};
    }
    score(original,false);
    if(best.objective<1e-7)return best;
    score(original.slice(),true);
    // Keep native ST axis offsets until their illuminant/sector map is measured.
    // Test a neutral-derived monotone tone with three strengths of matrix/CC1.
    const gains=[1];
    let last=0;
    for(let i=1;i<128;i++){
      last=Math.max(last,luma(cube.lookup(Array(3).fill(i/128))));
      gains.push(clip(last*128/i,.4,2));
    }
    for(const strength of [0,.5,1]){
      const payload=original.slice(),v=new DataView(payload.buffer),st=new DataView(base.buffer);
      for(let col=0;col<14;col++){
        const start=2496+col*576,source=640+col*576,end=st.getUint32(source+512,true);
        let prev=st.getUint32(source,true);
        for(let i=1;i<128;i++){
          prev=clip(round(st.getUint32(source+4*i,true)*gains[i]),prev,end);
          v.setUint32(start+4*i,prev,true);
        }
      }
      function blend(from,to){
        const x=st.getInt16(from,true);
        v.setInt16(to,round(x+(v.getInt16(to,true)-x)*strength),true);
      }
      for(let i=0;i<1152;i+=2)blend(i%576,1216+i);
      for(const start of [2368,2432])for(let j=8;j<16;j+=2)blend(576+j,start+j);
      score(payload,true);
    }
    return best;
  }
  return {parse, profile, fitFine, decodeFit, lab, deltaE};
}

function cubeMask(label){
  const glyphs={"A":[14,17,17,31,17,17,17],"B":[30,17,17,30,17,17,30],"C":[15,16,16,16,16,16,15],"D":[30,17,17,17,17,17,30],"E":[31,16,16,30,16,16,31],"F":[31,16,16,30,16,16,16],"G":[15,16,16,23,17,17,14],"H":[17,17,17,31,17,17,17],"I":[31,4,4,4,4,4,31],"J":[7,2,2,2,18,18,12],"K":[17,18,20,24,20,18,17],"L":[16,16,16,16,16,16,31],"M":[17,27,21,17,17,17,17],"N":[17,25,21,19,17,17,17],"O":[14,17,17,17,17,17,14],"P":[30,17,17,30,16,16,16],"Q":[14,17,17,17,21,18,13],"R":[30,17,17,30,20,18,17],"S":[15,16,16,14,1,1,30],"T":[31,4,4,4,4,4,4],"U":[17,17,17,17,17,17,14],"V":[17,17,17,17,17,10,4],"W":[17,17,17,17,21,27,17],"X":[17,17,10,4,10,17,17],"Y":[17,17,10,4,4,4,4],"Z":[31,1,2,4,8,16,31],"0":[14,19,21,21,25,17,14],"1":[4,12,4,4,4,4,14],"2":[14,17,1,6,8,16,31],"3":[30,1,1,14,1,1,30],"4":[2,6,10,18,31,2,2],"5":[31,16,30,1,1,17,14],"6":[14,16,30,17,17,17,14],"7":[31,1,2,4,8,8,8],"8":[14,17,17,14,17,17,14],"9":[14,17,17,15,1,1,14],"+":[0,4,4,31,4,4,0],"=":[0,0,31,0,31,0,0],"-":[0,0,0,31,0,0,0]};
  const mask=new Uint8Array(494),scale=label.length<=2?2:1;
  const x=Math.floor((26-(6*label.length-1)*scale)/2),y=Math.floor((19-7*scale)/2);
  [...label].forEach((letter,n)=>glyphs[letter]?.forEach((bits,j)=>{
    for(let i=0;i<5;i++)if(bits&(16>>i))for(let dy=0;dy<scale;dy++)
      mask.fill(255,(y+j*scale+dy)*26+x+(6*n+i)*scale,(y+j*scale+dy)*26+x+(6*n+i+1)*scale);
  }));
  return mask;
}

function packCube(model,name,label,description){
  const utf=new TextEncoder(),title=utf.encode(name),desc=utf.encode(description);
  if(!/[\u3400-\u4dbf\u4e00-\u9fff\u{20000}-\u{2fa1f}]/u.test(name)||title.length>63)
    throw Error(lutText('名称需含中文，最多 63 字节。','Include Chinese characters in the name, up to 63 bytes.'));
  if(!/^[A-Z0-9][A-Z0-9+=-]{0,3}$/.test(label))
    throw Error(lutText('简称用 1～4 位字母或数字，非首位可用 + - =。','Use 1–4 letters or digits. + - = allowed after the first character.'));
  if(!description.trim()||desc.length>240)
    throw Error(lutText('请填写描述，最多 240 字节。','Enter a description, up to 240 bytes.'));
  if(model.payload.length!==10560||!Number.isFinite(model.error))throw Error('Invalid LUT');
  const buf=new Uint8Array(11246+desc.length),dv=new DataView(buf.buffer);
  const put=(i,s)=>buf.set(utf.encode(s),i),num=(i,n)=>dv.setUint32(i,n,true);
  put(0,'PBLF0001');num(8,2);num(12,31);num(16,2);num(20,buf.length);
  put(32,'ILCE-6700');put(48,'2.00');buf.set(title,64);put(128,label);put(136,'PBL_'+label);
  const hash=sha256Hex(new Uint8Array([...title,...model.payload]));
  buf.set(hash.slice(0,32).match(/../g).map(x=>parseInt(x,16)),152);
  num(168,model.error);num(172,494);buf.set(cubeMask(label),192);
  buf.set(model.payload,686);buf.set(desc,11246);
  let crc=0xffffffff;
  for(const b of buf.subarray(64)){
    crc^=b;
    for(let j=0;j<8;j++)crc=(crc>>>1)^((crc&1)?0xedb88320:0);
  }
  num(24,~crc);
  parseLookV2(buf.buffer);
  return buf;
}

module.exports = { ...colorTools(), packCube, parseLookV2 };
