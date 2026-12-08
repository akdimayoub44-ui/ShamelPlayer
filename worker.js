const TRIAL_DAYS = 7;
const DAY = 864e5;

const json = (o, s = 200) =>
  new Response(JSON.stringify(o), { status: s, headers: { "content-type": "application/json; charset=utf-8" } });
const page = (h) => new Response(h, { headers: { "content-type": "text/html; charset=utf-8" } });

function normMac(m) {
  const c = String(m || "").toUpperCase().replace(/[^0-9A-F]/g, "");
  return c.length === 12 ? c.match(/../g).join(":") : "";
}
function statusOf(d) {
  if (d.expires === null) return "active";
  if (Date.now() >= d.expires) return "expired";
  return d.paid ? "active" : "trial";
}
const view = (d, mac) => ({ mac, status: statusOf(d), expires: d.expires, playlists: d.playlists });
const save = (env, mac, d) => env.DB.put("dev:" + mac, JSON.stringify(d));

async function auth(env, mac, key) {
  const fk = "fail:" + mac;
  const fails = parseInt((await env.DB.get(fk)) || "0");
  if (fails >= 5) return { err: json({ error: "Too many attempts, try again in 15 minutes" }, 429) };
  const raw = await env.DB.get("dev:" + mac);
  const d = raw ? JSON.parse(raw) : null;
  if (!d || d.key !== String(key)) {
    await env.DB.put(fk, String(fails + 1), { expirationTtl: 900 });
    return { err: json({ error: "Invalid MAC or device key" }, 401) };
  }
  return { d };
}

export default {
  async fetch(req, env) {
    const p = new URL(req.url).pathname;
    if (req.method === "GET") {
      if (p === "/") return page(SITE);
      if (p === "/admin") return page(ADMIN);
      return new Response("Not found", { status: 404 });
    }
    if (req.method !== "POST") return json({ error: "method" }, 405);

    let b;
    try { b = await req.json(); } catch (e) { return json({ error: "bad json" }, 400); }
    const mac = normMac(b.mac);
    if (!mac) return json({ error: "Invalid MAC" }, 400);

    if (p === "/api/register") {
      const key = String(b.key || "");
      if (!/^\d{6}$/.test(key)) return json({ error: "Invalid key" }, 400);
      const raw = await env.DB.get("dev:" + mac);
      let d = raw ? JSON.parse(raw) : null;
      if (!d) {
        d = { key, created: Date.now(), expires: Date.now() + TRIAL_DAYS * DAY, paid: false, playlists: [] };
        await save(env, mac, d);
      } else if (d.key !== key) {
        return json({ error: "MAC registered with another key" }, 409);
      }
      return json(view(d, mac));
    }

    if (p === "/api/admin/activate") {
      if (!env.ADMIN_TOKEN || req.headers.get("authorization") !== "Bearer " + env.ADMIN_TOKEN)
        return json({ error: "unauthorized" }, 401);
      const raw = await env.DB.get("dev:" + mac);
      if (!raw) return json({ error: "Device not found (open the app on the TV first)" }, 404);
      const d = JSON.parse(raw);
      const s = String(b.days ?? "").trim();
      if (!/^\d{1,5}$/.test(s)) return json({ error: "Invalid days" }, 400);
      const days = Number(s);
      d.paid = true;
      if (days === 0) d.expires = null;
      else if (d.expires !== null) d.expires = Math.max(Date.now(), d.expires) + days * DAY;
      await save(env, mac, d);
      return json(view(d, mac));
    }

    const a = await auth(env, mac, b.key);
    if (a.err) return a.err;
    const d = a.d;

    if (p === "/api/sync") return json(view(d, mac));

    if (p === "/api/playlists/add") {
      const url = String(b.url || "").trim();
      const name = String(b.name || "Playlist").trim().slice(0, 40);
      if (!/^https?:\/\//i.test(url) || url.length > 2000) return json({ error: "Invalid URL" }, 400);
      if (d.playlists.length >= 10) return json({ error: "Max 10 playlists" }, 400);
      d.playlists.push({ id: crypto.randomUUID().slice(0, 8), name, url });
      await save(env, mac, d);
      return json(view(d, mac));
    }

    if (p === "/api/playlists/delete") {
      d.playlists = d.playlists.filter((x) => x.id !== b.id);
      await save(env, mac, d);
      return json(view(d, mac));
    }

    return json({ error: "not found" }, 404);
  },
};

const CSS = `<style>
*{box-sizing:border-box;margin:0;padding:0}html{scroll-behavior:smooth}
body{min-height:100vh;background:#07070b;color:#fff;font-family:system-ui,sans-serif;line-height:1.7;overflow-x:hidden}
[hidden]{display:none!important}a{color:inherit;text-decoration:none}
.wrap{width:100%;max-width:960px;margin:0 auto;padding:0 18px}
nav{position:sticky;top:0;z-index:9;background:rgba(7,7,11,.85);backdrop-filter:blur(12px);border-bottom:1px solid #1c1c26}
nav .wrap{display:flex;justify-content:space-between;align-items:center;height:60px}
.logo{color:#e50914;font-weight:900;font-size:22px;letter-spacing:3px;direction:ltr}.logo span{color:#fff;font-weight:300;font-size:13px;margin-left:6px}
.pill{border:1px solid #333;border-radius:99px;padding:5px 16px;font-size:14px}
header{text-align:center;padding:56px 0 40px;background:radial-gradient(ellipse at 50% 0,rgba(229,9,20,.35),transparent 70%)}
h1{font-size:clamp(30px,8vw,52px);line-height:1.35;font-weight:900}h1 b{color:#ff3b30}
header p{color:#b5b5c0;max-width:520px;margin:14px auto 26px}
.btns{display:flex;gap:10px;justify-content:center;flex-wrap:wrap}
.btn,button{display:inline-block;padding:13px 24px;border:0;border-radius:12px;background:linear-gradient(90deg,#ff3b30,#b0060f);color:#fff;font-weight:700;font-size:16px;font-family:inherit;cursor:pointer}
.ghost{background:#1a1a22;border:1px solid #333}
.tv{margin:38px auto 0;max-width:520px;aspect-ratio:16/9;border:6px solid #1d1d27;border-radius:16px;background:linear-gradient(135deg,#2a0508,#0d0d14 60%);padding:16px;display:flex;flex-direction:column;justify-content:flex-end;gap:8px;direction:ltr;box-shadow:0 24px 70px rgba(229,9,20,.25)}
.row{display:flex;gap:8px}.row i{flex:1;height:48px;border-radius:7px;background:#23232f}.row i:first-child{background:linear-gradient(135deg,#ff3b30,#7a0309);outline:2px solid #fff}
section{padding:38px 0}h2{font-size:25px;margin-bottom:18px;text-align:center}
.grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(150px,1fr));gap:12px}
.box{background:#12121a;border:1px solid #22222e;border-radius:16px;padding:18px}
.box em{font-style:normal;font-size:28px;display:block}.box h3{font-size:16px;margin:6px 0 2px}.box p,.muted{color:#9a9aa8;font-size:14px}
.num{width:34px;height:34px;border-radius:50%;background:#e50914;display:flex;align-items:center;justify-content:center;font-weight:800}
.card{width:100%;max-width:460px;margin:0 auto;background:#12121a;border:1px solid #2a2a36;border-radius:20px;padding:24px}
.card h2{margin-bottom:6px}
input,select{width:100%;padding:13px;margin:6px 0;border-radius:11px;border:1px solid #333;background:#1a1a22;color:#fff;font-size:16px;font-family:inherit}
input:focus,select:focus{outline:2px solid #e50914}
.card button{width:100%;margin-top:8px}
.card h3{margin:18px 0 8px}ul{list-style:none}
li{display:flex;gap:8px;align-items:center;justify-content:space-between;background:#1a1a22;border-radius:10px;padding:8px 12px;margin:6px 0}
.card li button{width:auto;margin:0;padding:5px 14px;background:#333;font-size:14px}
.err{color:#ff6b6b;min-height:24px;text-align:center}.gold{color:#ffc83d;font-weight:700}
details{background:#12121a;border:1px solid #22222e;border-radius:12px;padding:12px 16px;margin:8px 0}summary{font-weight:700;cursor:pointer}details p{color:#9a9aa8;margin-top:6px}
footer{border-top:1px solid #1c1c26;padding:26px 0;text-align:center;color:#777;font-size:13px}
</style>`;

const SITE = `<!doctype html><html lang="ar" dir="rtl"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><meta name="theme-color" content="#07070b"><title>SHAMEL Player | مشغل وسائط للتلفاز</title>${CSS}</head>
<body>
<nav><div class="wrap"><div class="logo">SHAMEL<span>PLAYER</span></div><a class="pill" href="#account">حسابي</a></div></nav>
<header><div class="wrap">
<h1>مشغلك على <b>التلفاز</b><br>بشكل عصري</h1>
<p>SHAMEL Player مشغل وسائط لـ Android TV: بث مباشر، أفلام ومسلسلات من لوائحك الخاصة، بواجهة سهلة بالريموت.</p>
<div class="btns"><a class="btn" href="https://github.com/akdimayoub44-ui/ShamelPlayer/releases/latest/download/ShamelPlayer.apk">⬇ تحميل APK</a><a class="btn ghost" href="#account">أضف لائحتك</a></div>
<div class="tv"><div class="logo">SHAMEL</div><div class="row"><i></i><i></i><i></i><i></i></div><div class="row"><i style="background:#23232f;outline:0"></i><i></i><i></i><i></i></div></div>
</div></header>
<main class="wrap">
<section><h2>مميزات المشغل</h2><div class="grid"><div class="box"><em>📺</em><h3>بث مباشر وأفلام ومسلسلات</h3><p>كل قسم منظم في صفوف حسب المجموعات.</p></div><div class="box"><em>🔗</em><h3>M3U و Xtream</h3><p>أضف لائحتك برابط أو بمعلومات Xtream Codes.</p></div><div class="box"><em>🎮</em><h3>تحكم بالريموت</h3><p>تنقل بين القنوات وأنت داخل المشغل.</p></div><div class="box"><em>⭐</em><h3>قائمتي</h3><p>احفظ المفضلة وأكمل ما كنت تشاهده.</p></div><div class="box"><em>🔎</em><h3>البحث</h3><p>ابحث بالاسم داخل لائحتك.</p></div><div class="box"><em>💬</em><h3>الترجمة</h3><p>اختر الترجمة المتوفرة مع الفيديو.</p></div></div></section>
<section><h2>كيف تبدأ؟</h2><div class="grid"><div class="box"><div class="num">1</div><h3>ثبّت التطبيق</h3><p>حمّل ملف APK وثبته على Android TV أو TV Box.</p></div><div class="box"><div class="num">2</div><h3>خذ MAC والمفتاح</h3><p>يظهران على شاشة التلفاز عند فتح التطبيق.</p></div><div class="box"><div class="num">3</div><h3>أضف لائحتك</h3><p>ادخل هنا بالـ MAC والمفتاح وأضف الرابط.</p></div><div class="box"><div class="num">4</div><h3>شاهد</h3><p>أعد فتح التطبيق وستجد لائحتك.</p></div></div></section>
<section id="account"><div class="card">
<h2>حسابي</h2><p class="muted" style="text-align:center;margin-bottom:10px">أدخل المعلومات الظاهرة على التلفاز</p>
<div id="login">
<input id="mac" placeholder="MAC  (EA:0A:3E:DC:9D:09)" autocapitalize="characters">
<input id="key" placeholder="Device Key (6 أرقام)" inputmode="numeric" maxlength="6">
<button onclick="login()">دخول</button><div class="err" id="err"></div>
</div>
<div id="panel" hidden>
<p>الحالة: <span class="gold" id="st"></span> &nbsp;|&nbsp; ينتهي: <span id="exp"></span></p>
<h3>اللوائح ديالك</h3><ul id="list"></ul>
<h3>زيد لائحة</h3>
<input id="name" placeholder="الاسم">
<select id="type" onchange="tg()"><option value="m">M3U URL</option><option value="x">Xtream Codes</option></select>
<div id="bm"><input id="url" placeholder="http://..."></div>
<div id="bx" hidden><input id="host" placeholder="http://host:port"><input id="u" placeholder="Username"><input id="p" placeholder="Password"></div>
<button onclick="add()">حفظ</button><div class="err" id="err2"></div>
</div>
</div></section>
<section><h2>أسئلة شائعة</h2><details><summary>هل التطبيق يوفر قنوات أو أفلام؟</summary><p>SHAMEL مشغل وسائط فقط. أضف اللوائح التي لديك الحق في استعمالها.</p></details><details><summary>ما هي مدة التجربة؟</summary><p>7 أيام مجانية تبدأ من أول تشغيل للتطبيق على الجهاز.</p></details><details><summary>ما هي الأجهزة المدعومة؟</summary><p>Android TV و TV Box بنظام Android 7 أو أحدث.</p></details><details><summary>ظهر خطأ HTTP عند تشغيل قناة؟</summary><p>غالباً المشكل من سيرفر اللائحة وليس من المشغل. جرب قناة أخرى أو تواصل مع صاحب اللائحة.</p></details></section>
</main>
<footer><div class="wrap">SHAMEL Player مشغل وسائط ولا يوفر أي محتوى.</div></footer>
<script>
var S={};
function $(i){return document.getElementById(i)}
async function api(path,body){
  var r=await fetch(path,{method:"POST",headers:{"content-type":"application/json"},body:JSON.stringify(body)});
  var j=await r.json().catch(function(){return{error:"Error"}});
  if(!r.ok)throw new Error(j.error||"Error");
  return j;
}
function tg(){var x=$("type").value==="x";$("bm").hidden=x;$("bx").hidden=!x}
async function login(){
  try{S={mac:$("mac").value,key:$("key").value};var d=await api("/api/sync",S);S.mac=d.mac;show(d)}
  catch(e){$("err").textContent=e.message}
}
function show(d){
  $("login").hidden=true;$("panel").hidden=false;
  $("st").textContent=d.status==="active"?"Active":d.status==="trial"?"Free Trial":"Expired";
  $("exp").textContent=d.expires?new Date(d.expires).toLocaleDateString():"Lifetime";
  var ul=$("list");ul.innerHTML="";
  d.playlists.forEach(function(p){
    var li=document.createElement("li");var s=document.createElement("span");s.textContent=p.name;
    var b=document.createElement("button");b.textContent="حذف";
    b.onclick=async function(){show(await api("/api/playlists/delete",{mac:S.mac,key:S.key,id:p.id}))};
    li.appendChild(s);li.appendChild(b);ul.appendChild(li);
  });
}
async function add(){
  $("err2").textContent="";
  try{
    var url=$("url").value.trim();
    if($("type").value==="x"){
      var h=$("host").value.trim().replace(/\\/+$/,"");
      if(!/^https?:\\/\\//i.test(h))h="http://"+h;
      url=h+"/get.php?username="+encodeURIComponent($("u").value.trim())+"&password="+encodeURIComponent($("p").value.trim())+"&type=m3u_plus&output=ts";
    }
    show(await api("/api/playlists/add",{mac:S.mac,key:S.key,name:$("name").value.trim()||"Playlist",url:url}));
    ["name","url","host","u","p"].forEach(function(i){$(i).value=""});
  }catch(e){$("err2").textContent=e.message}
}
</script></body></html>`;

const ADMIN = `<!doctype html><html lang="ar" dir="rtl"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>Admin</title>${CSS}
<body><div class="wrap" style="padding-top:40px"><div class="card"><h1>ADMIN</h1><p>تفعيل جهاز</p>
<input id="t" type="password" placeholder="Admin token">
<input id="mac" placeholder="MAC" autocapitalize="characters">
<input id="days" placeholder="عدد الأيام (0 = مدى الحياة)" inputmode="numeric">
<button onclick="go()">تفعيل</button><div class="err" id="r"></div></div></div>
<script>
async function go(){
  var r=await fetch("/api/admin/activate",{method:"POST",headers:{"content-type":"application/json","authorization":"Bearer "+document.getElementById("t").value},
    body:JSON.stringify({mac:document.getElementById("mac").value,days:document.getElementById("days").value})});
  var j=await r.json();
  document.getElementById("r").textContent=r.ok?("OK: "+j.status+" - "+(j.expires?new Date(j.expires).toLocaleDateString():"Lifetime")):j.error;
}
</script></body></html>`;
