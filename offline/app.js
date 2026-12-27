// Sony Film • local preview and colour-file export. No camera or network APIs.
(() => {
  "use strict";
  const $ = id => document.getElementById(id);
  const {films, looks, cameras, sample} = JSON.parse($("data").textContent);
  const picks = looks.map(id => films.find(f => f.id === id));
  const specs = {
    "a6400": ["Extra-Menu", "2.00", "8 个 .bin，配合「载入 SD LUT 包」使用。",
      "A6400 需已有支持 FLUT v1 的 Extra-Menu。解压后取 A6400/LUT 中的色彩文件，先试 01NC.bin。"],
    "zv-e10": ["ZVE10-Plugin", "2.02 / 2.03", "一代专用。1 个 .zplook 内含 8 款。",
      "ZV-E10 一代需已有 ZVE10-Plugin。在 SD 卡的 ZVP 目录放入 SonyFilm.zplook，在插件的 SD 列表里选 SonyFilm。"],
    "a7c2": ["a7c2-tools", "2.01", "7 个 .a7look。黑白用机内 BW 配方。",
      "A7C II 请用 a7c2-tools 读取 .a7look，先选 01NC。黑白拟合有残色，请用第八款手调配方。"],
    "a6700": ["PowerBox", "2.00", "8 个 .pblook，使用 v2 格式。",
      "A6700 需已有 PowerBox。用「导入 LUT」选单个 .pblook 文件，先试 01NC。黑白拟合可能留有少量颜色。"]
  };
  const canvas = $("image"), ctx = canvas.getContext("2d", {willReadFrequently:true});
  const decode = value => Uint8Array.from(atob(value), c => c.charCodeAt(0));
  const label = f => f.title.startsWith(f.brand) ? f.title : f.brand + " " + f.title;
  const effect = (film, amount) => FilmEngine.create(decode(film.data), amount);
  const make = (type, text) => { const el=document.createElement(type); el.textContent=text; return el; };
  const tick = () => new Promise(ok => setTimeout(ok, 0));
  let body = "a6400", film = picks[0], all = false, original = false;
  let source, pixels, preview, thumb, request = 0, exporting = false, timer = 0, painting = 0;
  function message(text, duration=3000) {
    clearTimeout(timer);
    $("message").textContent=text;
    $("message").hidden=!text;
    if (duration && text) timer=setTimeout(()=>message(""), duration);
  }
  function paint() {
    if (!source) return;
    $("title").textContent = original ? "原图" : label(film);
    $("status").textContent = source.img.naturalWidth+" × "+source.img.naturalHeight+" · sRGB";
    $("percent").textContent = $("amount").value+"%";
    $("compare").setAttribute("aria-pressed", original);
    if (original) return ctx.putImageData(pixels,0,0);
    preview.data.set(pixels.data);
    effect(film, +$("amount").value)(preview.data);
    ctx.putImageData(preview, 0, 0);
  }
  function compare(value) {
    if (value !== original) { original=value; paint(); }
  }
  function drawThumb(c, f) {
    if (!thumb || c.dataset.ready) return;
    c.width=128; c.height=86;
    const target=c.getContext("2d"), small=target.createImageData(c.width,c.height);
    small.data.set(thumb.data);
    effect(f,100)(small.data);
    target.putImageData(small,0,0);
    c.dataset.ready="yes";
  }
  const observer = new IntersectionObserver(entries => {
    for (const e of entries) if (e.isIntersecting && e.target.isConnected) {
      drawThumb(e.target,e.target.film);
      observer.unobserve(e.target);
    }
  }, {root:$("list"),rootMargin:"100px"});
  function renderList() {
    observer.disconnect();
    const items = document.createDocumentFragment();
    const text = $("query").value.toLowerCase().trim(), brand=$("brand").value;
    for (const [idx,f] of (all ? films : picks).entries()) {
      if (all && ((brand && brand!==f.brand) ||
          !(label(f)+" "+f.en+(f.mono?" 黑白":"")).toLowerCase().includes(text))) continue;
      const row = make("button",""), c = document.createElement("canvas"), name = make("span",f.title);
      c.film=f;
      name.prepend(make("small",f.brand));
      row.className="row";
      row.dataset.id=f.id;
      row.setAttribute("aria-pressed",f===film);
      row.title=f.en;
      row.append(c,name);
      if (!all) row.append(make("i", body==="a7c2" && idx===7 ? "手调" : "0"+(idx+1)));
      row.onclick=()=>{
        const prev=$("list").querySelector('[aria-pressed="true"]');
        if(prev) prev.setAttribute("aria-pressed","false");
        row.setAttribute("aria-pressed","true");
        film=f;
        paint();
      };
      items.append(row);
      observer.observe(c);
    }
    if (!items.childElementCount) items.append(make("p","没有匹配的胶片，请换个名称或品牌。"));
    $("list").replaceChildren(items);
    $("list").scrollTop=0;
  }
  async function openPhoto(file) {
    if(exporting) return;
    if(file && !["image/jpeg","image/png"].includes(file.type)) {
      return message("请使用 JPEG 或 PNG，RAW 和 HEIF 需先转换。");
    }
    const token=++request;
    const url=file ? URL.createObjectURL(file) : sample, img=new Image();
    try {
      img.src=url;
      await img.decode();
      if(token!==request) return;
      const w=img.naturalWidth, h=img.naturalHeight, ratio=Math.min(1,1600/Math.max(w,h));
      const surface=document.createElement("canvas");
      surface.width=Math.max(1,Math.round(w*ratio)); surface.height=Math.max(1,Math.round(h*ratio));
      const g=surface.getContext("2d",{willReadFrequently:true});
      g.fillStyle="#fff";g.fillRect(0,0,surface.width,surface.height);
      g.drawImage(img,0,0,surface.width,surface.height);
      const data=g.getImageData(0,0,surface.width,surface.height);
      const mini=document.createElement("canvas");
      mini.width=128; mini.height=86;
      const m=mini.getContext("2d"), scale=Math.max(128/surface.width,86/surface.height);
      const mw=surface.width*scale,mh=surface.height*scale;
      m.drawImage(surface,(128-mw)/2,(86-mh)/2,mw,mh);
      thumb=m.getImageData(0,0,128,86);
      source={img, name:file ? file.name:"咖啡样片"};
      canvas.width=surface.width; canvas.height=surface.height;
      pixels=data; preview=ctx.createImageData(canvas.width,canvas.height);
      $("filename").textContent=source.name;
      $("filename").title=source.name;
      renderList(); paint(); message("");
    } catch (e) {
      if(token===request) message("照片读取失败，请检查格式或文件是否完整。");
    } finally {
      if(file) URL.revokeObjectURL(url);
    }
  }
  function download(blob,name) {
    const a=document.createElement("a");
    a.download=name;
    a.href=URL.createObjectURL(blob);
    document.body.append(a);
    a.click(); a.remove();
    setTimeout(()=>URL.revokeObjectURL(a.href),60000);
  }
  async function savePhoto() {
    if (exporting || !source) return;
    exporting=true; $("save").disabled=$("choose").disabled=true;
    const {img,name}=source, current=film, amount=+$("amount").value;
    const large=document.createElement("canvas");
    try {
      message("正在生成原尺寸 JPEG…",0);
      await tick();
      const w=img.naturalWidth, h=img.naturalHeight;
      large.width=w;large.height=h;
      const g=large.getContext("2d",{willReadFrequently:true});
      if (!g || !g.createImageData(1,1)) throw Error("Canvas");
      const apply=effect(current,amount);
      g.fillStyle="white"; g.fillRect(0,0,w,h);
      g.drawImage(img,0,0,w,h);
      for (let y=0;y<h;y+=384) {
        const stripe=g.getImageData(0,y,w,Math.min(384,h-y));
        apply(stripe.data); g.putImageData(stripe,0,y);
        await tick();
      }
      const result=await new Promise(ok=>large.toBlob(ok,"image/jpeg",0.96));
      if (!result || result.type!=="image/jpeg" || !result.size) throw Error("JPEG");
      const base=name.replace(/\.[^.]+$/,"");
      download(result,(base+"-"+label(current)+"-"+amount+".jpg").replace(/[\\/:*?"<>|]/g,"-"));
      message("已生成 "+w+" × "+h+" JPEG");
    } catch(e) {
      message("导出失败，浏览器可能无法处理此尺寸。请在电脑上重试。",5000);
    } finally {
      large.width=large.height=1;
      exporting=false; $("save").disabled=$("choose").disabled=false;
    }
  }
  function saveCube() {
    const n=33, rgba=new Uint8ClampedArray(4*n*n*n), amount=+$("amount").value;
    let p=0;
    for(let b=0;b<n;b++) for(let g=0;g<n;g++) for(let r=0;r<n;r++) {
      rgba[p++]=Math.round(255*r/32); rgba[p++]=Math.round(255*g/32);
      rgba[p++]=Math.round(255*b/32); rgba[p++]=255;
    }
    effect(film,amount)(rgba);
    const stem="SonyFilm-"+film.id+"-"+amount, vals=Array.from({length:256},(_,i)=>(i/255).toFixed(8));
    const lines=['TITLE "'+stem+'"',"# sRGB to sRGB | "+film.en,"LUT_3D_SIZE 33","DOMAIN_MIN 0 0 0","DOMAIN_MAX 1 1 1"];
    for(let i=0;i<rgba.length;i+=4) lines.push(vals[rgba[i]]+" "+vals[rgba[i+1]]+" "+vals[rgba[i+2]]);
    download(new Blob([lines.join("\n")+"\n"],{type:"text/plain"}),stem+".cube");
  }
  function switchMode(value) {
    all=value;
    $("all").setAttribute("aria-pressed",all);
    $("featured").setAttribute("aria-pressed",!all);
    $("find").hidden=!all;
    $("recipe").hidden=all;
    const camera=cameras[body], spec=specs[body];
    $("featured").textContent=body==="a7c2"?"7 款 + 1 手调":"机型包 · 8";
    Array.from($("bodies").children).forEach(b=>b.setAttribute("aria-pressed",b.value===body));
    $("usage").textContent=spec[3];
    $("compat").textContent=all ? "桌面调色 · sRGB" : spec[0]+" · 固件 "+spec[1];
    $("note").textContent=all ? "导出当前强度的 33 点 CUBE，仅供照片后期使用。" : spec[2]+" 包内为固定强度。";
    $("download").textContent=all?"导出当前 CUBE":"保存 "+camera.name+" 机型包";
    if (!all && !picks.includes(film)) film=picks[0];
    renderList(); paint();
  }
  function showRecipe() {
    const camera=cameras[body], row=camera.rows[+$("which").value];
    $("fields").replaceChildren(...camera.fields.map((key,i)=>{
      const entry=document.createElement("div");
      entry.append(make("dt",key),make("dd",row[i+1]));
      return entry;
    }));
    $("guideTitle").textContent=camera.name+" · 机内配方";
    $("start").textContent=camera.setup;
    $("steps").replaceChildren(...camera.steps.map(s=>make("li",s)));
    $("recall").replaceChildren(...camera.recall.map(s=>make("li",s)));
  }
  for(const [key, camera] of Object.entries(cameras)) {
    const button=make("button",camera.name);
    button.value=key;
    button.onclick=()=>{body=key;switchMode(false);};
    $("bodies").append(button);
  }
  for(const name of new Set(films.map(f=>f.brand))) $("brand").add(new Option(name,name));
  cameras[body].rows.forEach((row,index)=>$("which").add(new Option(row[0],index)));
  $("which").onchange=showRecipe;
  $("recipe").onclick=()=>{
    $("which").value=Math.max(0,picks.indexOf(film));
    showRecipe(); $("guide").showModal();
  };
  $("help").onclick=()=>$("about").showModal();
  for(const b of document.querySelectorAll("[data-close]")) b.onclick=()=>b.closest("dialog").close();
  $("download").onclick=()=>{
    if(all) return saveCube();
    const c=cameras[body];
    download(new Blob([decode(c.archive)],{type:"application/zip"}),c.filename);
  };
  $("featured").onclick=()=>switchMode(false);
  $("all").onclick=()=>switchMode(true);
  $("query").oninput=$("brand").onchange=renderList;
  $("choose").onclick=()=>$("input").click();
  $("input").onchange=()=>{const file=$("input").files[0]; if(file) openPhoto(file); $("input").value="";};
  $("save").onclick=savePhoto;
  $("amount").oninput=()=>{cancelAnimationFrame(painting); painting=requestAnimationFrame(paint);};
  for (const el of [$("compare"),canvas]) {
    el.onpointerdown=e=>{
      if(e.button!==0 || !e.isPrimary) return;
      el.setPointerCapture(e.pointerId); compare(true);
    };
    el.onpointerup=el.onlostpointercapture=el.onpointercancel=()=>compare(false);
  }
  window.addEventListener("blur",()=>compare(false));
  document.addEventListener("keydown",e=>{
    if (e.code!=="Space" || document.querySelector("dialog[open]") ||
        (e.target!==$("compare") && e.target.closest?.("input,select,button,summary,a"))) return;
    e.preventDefault(); compare(true);
  });
  document.addEventListener("keyup",e=>{if(e.code==="Space") compare(false);});
  window.addEventListener("dragover",e=>{e.preventDefault(); $("stage").classList.add("drop");});
  window.addEventListener("dragleave",()=>$("stage").classList.remove("drop"));
  window.addEventListener("drop",e=>{
    e.preventDefault(); $("stage").classList.remove("drop");
    if(e.dataTransfer.files[0]) openPhoto(e.dataTransfer.files[0]);
  });
  switchMode(false);
  openPhoto();
})();
