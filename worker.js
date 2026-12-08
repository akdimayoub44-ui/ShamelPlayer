const TRIAL_DAYS = 7;
const WHATSAPP = "212766829137";
const PLANS = [{ id: "6m", price: 3, days: 180 }, { id: "1y", price: 5, days: 365 }];
// Tried in order: the second is used if the first one fails or is retired.
const AI_MODELS = ["@cf/google/gemma-4-26b-a4b-it", "@cf/meta/llama-3.3-70b-instruct-fp8-fast"];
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
      if (p === "/") return page(site(pickLang(req)));
      if (p === "/admin") return page(ADMIN);
      return new Response("Not found", { status: 404 });
    }
    if (req.method !== "POST") return json({ error: "method" }, 405);

    let b;
    try { b = await req.json(); } catch (e) { return json({ error: "bad json" }, 400); }
    if (p === "/api/chat") return chat(req, env, b);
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
.lang a{font-size:13px;color:#888;padding:4px 7px}.lang a.on{color:#fff;font-weight:700}
.plans{display:grid;grid-template-columns:repeat(auto-fit,minmax(150px,1fr));gap:12px;max-width:520px;margin:0 auto}
.plan{text-align:center;display:flex;flex-direction:column;gap:6px;align-items:center}.plan.best{border-color:#e50914;box-shadow:0 0 30px rgba(229,9,20,.25)}
.price{font-size:42px;font-weight:900;direction:ltr}.wa{background:linear-gradient(90deg,#25d366,#128c4b)}
.methods{display:flex;flex-wrap:wrap;gap:8px;justify-content:center;margin:18px 0 8px}
@media(max-width:430px){nav .logo span{display:none}nav .logo{font-size:18px}.lang a{padding:4px 5px}nav .pill{padding:4px 10px;font-size:13px;white-space:nowrap}}
#fab{position:fixed;bottom:18px;right:18px;z-index:20;border-radius:99px;box-shadow:0 8px 30px rgba(0,0,0,.6)}
#chat{position:fixed;bottom:80px;right:12px;left:12px;max-width:400px;margin-left:auto;height:min(480px,70vh);z-index:21;background:#101018;border:1px solid #2a2a36;border-radius:18px;display:flex;flex-direction:column;overflow:hidden}
#chat header{padding:10px 14px;background:#1a1a22;display:flex;justify-content:space-between;text-align:start}
#msgs{flex:1;overflow-y:auto;padding:12px;display:flex;flex-direction:column;gap:8px}
.m{padding:8px 12px;border-radius:12px;background:#22222e;max-width:85%;align-self:flex-start;white-space:pre-wrap;overflow-wrap:anywhere;font-size:14px}.m.me{background:#a50811;align-self:flex-end}
#chat form{display:flex;gap:6px;padding:8px;align-items:center}#chat input{margin:0;min-width:0}#chat form button{padding:11px 16px}
</style>`;

const T = {
 "en": {
  "dir": "ltr",
  "title": "SHAMEL Player | Media player for Android TV",
  "account": "My account",
  "h1a": "Your player on the ",
  "h1b": "big screen",
  "h1c": "modern and simple",
  "intro": "SHAMEL Player is a media player for Android TV: live TV, movies and series from your own playlists, easy to use with the remote.",
  "download": "⬇ Download APK",
  "add_btn": "Add your playlist",
  "features_h": "Features",
  "features": [
   [
    "📺",
    "Live, movies, series",
    "Each section is organised in rows by group."
   ],
   [
    "🔗",
    "M3U and Xtream",
    "Add your playlist by link or Xtream Codes."
   ],
   [
    "🎮",
    "Remote control",
    "Switch channels without leaving the player."
   ],
   [
    "⭐",
    "My List",
    "Save favourites and continue watching."
   ],
   [
    "🔎",
    "Search",
    "Search by name inside your playlist."
   ],
   [
    "💬",
    "Subtitles",
    "Choose the subtitles that come with the video."
   ]
  ],
  "start_h": "How to start",
  "steps": [
   [
    "Install the app",
    "Download the APK and install it on Android TV or a TV box."
   ],
   [
    "Get MAC and key",
    "They appear on the TV when you open the app."
   ],
   [
    "Add your playlist",
    "Sign in here with MAC and key, then add the link."
   ],
   [
    "Watch",
    "Reopen the app and your playlist is there."
   ]
  ],
  "price_h": "Activate the player",
  "trial": "Free 7-day trial, then choose a plan.",
  "p6m": "6 months",
  "p1y": "1 year",
  "buy": "Buy on WhatsApp",
  "pay_note": "Message us on WhatsApp with your MAC address. We send you the payment details, then activate your device.",
  "methods": [
   "PayPal",
   "Bank transfer",
   "Cash Plus / Wafacash (Morocco)"
  ],
  "wa_msg": "Hello, I want to activate SHAMEL Player. Plan: {plan} (${price}). My MAC: ",
  "login_hint": "Enter the details shown on your TV",
  "key_ph": "Device Key (6 digits)",
  "login": "Sign in",
  "status": "Status",
  "expires": "Expires",
  "lists": "Your playlists",
  "add_h": "Add a playlist",
  "name_ph": "Name",
  "save": "Save",
  "delete": "Delete",
  "faq_h": "Questions",
  "faq": [
   [
    "Does the app include channels or movies?",
    "No. SHAMEL is only a media player. Add playlists that you have the right to use. Activation pays for the player, not for content."
   ],
   [
    "How long is the trial?",
    "7 days, starting the first time the app runs on the device."
   ],
   [
    "Which devices work?",
    "Android TV and TV boxes with Android 7 or newer."
   ],
   [
    "I see an HTTP error on a channel",
    "It usually comes from the playlist server, not the player. Try another channel or contact your provider."
   ]
  ],
  "footer": "SHAMEL Player is a media player. It does not provide any content.",
  "chat_btn": "💬 Help",
  "chat_title": "AI assistant",
  "chat_hello": "Hi! Ask me anything about SHAMEL Player. Do not send passwords here.",
  "chat_ph": "Your question...",
  "send": "Send",
  "chat_fail": "The assistant is not available right now. Contact us on WhatsApp."
 },
 "ar": {
  "dir": "rtl",
  "title": "SHAMEL Player | مشغل وسائط للتلفاز",
  "account": "حسابي",
  "h1a": "مشغلك على ",
  "h1b": "التلفاز",
  "h1c": "بشكل عصري",
  "intro": "SHAMEL Player مشغل وسائط لـ Android TV: بث مباشر، أفلام ومسلسلات من لوائحك الخاصة، بواجهة سهلة بالريموت.",
  "download": "⬇ تحميل APK",
  "add_btn": "أضف لائحتك",
  "features_h": "مميزات المشغل",
  "features": [
   [
    "📺",
    "بث مباشر وأفلام ومسلسلات",
    "كل قسم منظم في صفوف حسب المجموعات."
   ],
   [
    "🔗",
    "M3U و Xtream",
    "أضف لائحتك برابط أو بمعلومات Xtream Codes."
   ],
   [
    "🎮",
    "تحكم بالريموت",
    "تنقل بين القنوات وأنت داخل المشغل."
   ],
   [
    "⭐",
    "قائمتي",
    "احفظ المفضلة وأكمل ما كنت تشاهده."
   ],
   [
    "🔎",
    "البحث",
    "ابحث بالاسم داخل لائحتك."
   ],
   [
    "💬",
    "الترجمة",
    "اختر الترجمة المتوفرة مع الفيديو."
   ]
  ],
  "start_h": "كيف تبدأ؟",
  "steps": [
   [
    "ثبّت التطبيق",
    "حمّل ملف APK وثبته على Android TV أو TV Box."
   ],
   [
    "خذ MAC والمفتاح",
    "يظهران على شاشة التلفاز عند فتح التطبيق."
   ],
   [
    "أضف لائحتك",
    "ادخل هنا بالـ MAC والمفتاح وأضف الرابط."
   ],
   [
    "شاهد",
    "أعد فتح التطبيق وستجد لائحتك."
   ]
  ],
  "price_h": "تفعيل المشغل",
  "trial": "تجربة مجانية 7 أيام، ثم اختر الباقة.",
  "p6m": "6 أشهر",
  "p1y": "سنة",
  "buy": "اشتر عبر واتساب",
  "pay_note": "راسلنا على واتساب مع عنوان MAC. نرسل لك معلومات الدفع ثم نفعل جهازك.",
  "methods": [
   "PayPal",
   "تحويل بنكي",
   "Cash Plus / Wafacash (المغرب)"
  ],
  "wa_msg": "السلام، أريد تفعيل SHAMEL Player. الباقة: {plan} (${price}). عنوان MAC: ",
  "login_hint": "أدخل المعلومات الظاهرة على التلفاز",
  "key_ph": "Device Key (6 أرقام)",
  "login": "دخول",
  "status": "الحالة",
  "expires": "ينتهي",
  "lists": "لوائحك",
  "add_h": "أضف لائحة",
  "name_ph": "الاسم",
  "save": "حفظ",
  "delete": "حذف",
  "faq_h": "أسئلة شائعة",
  "faq": [
   [
    "هل التطبيق يوفر قنوات أو أفلام؟",
    "لا. SHAMEL مشغل وسائط فقط. أضف اللوائح التي لديك الحق في استعمالها. ثمن التفعيل للمشغل وليس للمحتوى."
   ],
   [
    "ما هي مدة التجربة؟",
    "7 أيام تبدأ من أول تشغيل للتطبيق على الجهاز."
   ],
   [
    "ما هي الأجهزة المدعومة؟",
    "Android TV و TV Box بنظام Android 7 أو أحدث."
   ],
   [
    "ظهر خطأ HTTP عند تشغيل قناة؟",
    "غالباً المشكل من سيرفر اللائحة وليس من المشغل. جرب قناة أخرى أو تواصل مع صاحب اللائحة."
   ]
  ],
  "footer": "SHAMEL Player مشغل وسائط ولا يوفر أي محتوى.",
  "chat_btn": "💬 مساعدة",
  "chat_title": "المساعد الذكي",
  "chat_hello": "مرحبا! اسألني عن SHAMEL Player. لا ترسل كلمات السر هنا.",
  "chat_ph": "سؤالك...",
  "send": "إرسال",
  "chat_fail": "المساعد غير متاح حاليا. تواصل معنا على واتساب."
 },
 "fr": {
  "dir": "ltr",
  "title": "SHAMEL Player | Lecteur multimédia pour Android TV",
  "account": "Mon compte",
  "h1a": "Votre lecteur sur ",
  "h1b": "la télé",
  "h1c": "moderne et simple",
  "intro": "SHAMEL Player est un lecteur multimédia pour Android TV : direct, films et séries depuis vos propres playlists, facile à la télécommande.",
  "download": "⬇ Télécharger l’APK",
  "add_btn": "Ajouter une playlist",
  "features_h": "Fonctionnalités",
  "features": [
   [
    "📺",
    "Direct, films, séries",
    "Chaque section est classée en rangées par groupe."
   ],
   [
    "🔗",
    "M3U et Xtream",
    "Ajoutez votre playlist par lien ou Xtream Codes."
   ],
   [
    "🎮",
    "Télécommande",
    "Changez de chaîne sans quitter le lecteur."
   ],
   [
    "⭐",
    "Ma liste",
    "Gardez vos favoris et reprenez la lecture."
   ],
   [
    "🔎",
    "Recherche",
    "Cherchez par nom dans votre playlist."
   ],
   [
    "💬",
    "Sous-titres",
    "Choisissez les sous-titres fournis avec la vidéo."
   ]
  ],
  "start_h": "Comment commencer",
  "steps": [
   [
    "Installez l’application",
    "Téléchargez l’APK et installez-le sur Android TV ou une box."
   ],
   [
    "Notez MAC et clé",
    "Ils s’affichent sur la télé à l’ouverture."
   ],
   [
    "Ajoutez votre playlist",
    "Connectez-vous ici avec MAC et clé, puis ajoutez le lien."
   ],
   [
    "Regardez",
    "Rouvrez l’application : votre playlist est là."
   ]
  ],
  "price_h": "Activer le lecteur",
  "trial": "Essai gratuit de 7 jours, puis choisissez une offre.",
  "p6m": "6 mois",
  "p1y": "1 an",
  "buy": "Acheter sur WhatsApp",
  "pay_note": "Écrivez-nous sur WhatsApp avec votre adresse MAC. Nous envoyons les informations de paiement puis activons votre appareil.",
  "methods": [
   "PayPal",
   "Virement bancaire",
   "Cash Plus / Wafacash (Maroc)"
  ],
  "wa_msg": "Bonjour, je veux activer SHAMEL Player. Offre : {plan} (${price}). Mon MAC : ",
  "login_hint": "Saisissez les informations affichées sur la télé",
  "key_ph": "Device Key (6 chiffres)",
  "login": "Connexion",
  "status": "Statut",
  "expires": "Expire",
  "lists": "Vos playlists",
  "add_h": "Ajouter une playlist",
  "name_ph": "Nom",
  "save": "Enregistrer",
  "delete": "Supprimer",
  "faq_h": "Questions",
  "faq": [
   [
    "L’application contient-elle des chaînes ou des films ?",
    "Non. SHAMEL est seulement un lecteur. Ajoutez des playlists que vous avez le droit d’utiliser. L’activation paie le lecteur, pas le contenu."
   ],
   [
    "Combien dure l’essai ?",
    "7 jours à partir du premier lancement sur l’appareil."
   ],
   [
    "Quels appareils ?",
    "Android TV et box avec Android 7 ou plus récent."
   ],
   [
    "Erreur HTTP sur une chaîne ?",
    "Elle vient en général du serveur de la playlist, pas du lecteur. Essayez une autre chaîne ou contactez votre fournisseur."
   ]
  ],
  "footer": "SHAMEL Player est un lecteur multimédia. Il ne fournit aucun contenu.",
  "chat_btn": "💬 Aide",
  "chat_title": "Assistant IA",
  "chat_hello": "Bonjour ! Posez vos questions sur SHAMEL Player. N’envoyez pas de mots de passe ici.",
  "chat_ph": "Votre question...",
  "send": "Envoyer",
  "chat_fail": "L’assistant n’est pas disponible. Contactez-nous sur WhatsApp."
 }
};

function pickLang(req) {
  const q = new URL(req.url).searchParams.get("lang");
  if (T.hasOwnProperty(q)) return q;
  const a = (req.headers.get("accept-language") || "").slice(0, 2).toLowerCase();
  return T.hasOwnProperty(a) ? a : "en";
}

const SYSTEM = `You are the support assistant of SHAMEL Player, a media player app for Android TV and TV boxes (Android 7+).
Facts:
- Free trial: 7 days from first launch. Activation prices: $3 for 6 months, $5 for 1 year. It pays for the player only.
- To buy: send the TV's MAC address on WhatsApp +212766829137. Payment: PayPal, bank transfer, or Cash Plus / Wafacash (Morocco). Activation is done by a person after payment.
- Setup: install the APK from this website, open it, note MAC and 6-digit Device Key, sign in under "My account" on this website, add an M3U URL or Xtream Codes, reopen the app.
- Remote in the player: up/down changes channel; left is favourite (live) or back 10s (movies); right is picture size (live) or forward 10s; OK shows info or pauses; long OK opens subtitles.
- HTTP errors such as 502 on a channel usually come from the playlist provider's server.
Rules: answer in the user's language, briefly. The app contains no channels or movies: never provide, sell or suggest channel lists, IPTV subscriptions or pirated content. Never ask for passwords or card numbers. Never invent features, prices, refunds or promises. If you do not know, or the question is about a payment or activation, send the user to WhatsApp.`;

const hits = new Map(); // best effort limit per visitor, per Worker instance
async function chat(req, env, b) {
  const ip = req.headers.get("cf-connecting-ip") || "?";
  const now = Date.now();
  if (hits.size > 5000) hits.clear();
  const recent = (hits.get(ip) || []).filter((t) => now - t < 60000);
  if (recent.length >= 8) return json({ error: "slow down" }, 429);
  hits.set(ip, [...recent, now]);
  const history = (Array.isArray(b.messages) ? b.messages : []).slice(-6)
    .filter((m) => m && (m.role === "user" || m.role === "assistant") && typeof m.content === "string")
    .map((m) => ({ role: m.role, content: m.content.slice(0, 600) }));
  if (!history.length) return json({ error: "empty" }, 400);
  for (const model of AI_MODELS) {
    try {
      const r = await env.AI.run(model, {
        messages: [{ role: "system", content: SYSTEM }, ...history],
        max_tokens: 500,
        max_completion_tokens: 500,
        chat_template_kwargs: { enable_thinking: false },
      });
      const reply = String(r?.choices?.[0]?.message?.content || r?.response || "").trim();
      if (reply) return json({ reply });
    } catch (e) {
      console.log("AI error", model, String(e));
    }
  }
  return json({ error: "unavailable" }, 503);
}

function site(lang) {
  const t = T[lang];
  const wa = (text) => "https://wa.me/" + WHATSAPP + (text ? "?text=" + encodeURIComponent(text) : "");
  const features = t.features.map(([i, h, d]) => `<div class="box"><em>${i}</em><h3>${h}</h3><p>${d}</p></div>`).join("");
  const steps = t.steps.map(([h, d], n) => `<div class="box"><div class="num">${n + 1}</div><h3>${h}</h3><p>${d}</p></div>`).join("");
  const faq = t.faq.map(([q, a]) => `<details><summary>${q}</summary><p>${a}</p></details>`).join("");
  const plans = PLANS.map((p) => {
    const name = t["p" + p.id];
    const msg = t.wa_msg.replace("{plan}", name).replace("{price}", p.price);
    return `<div class="box plan${p.id === "1y" ? " best" : ""}"><h3>${name}</h3><div class="price">$${p.price}</div><a class="btn wa" href="${wa(msg)}">${t.buy}</a></div>`;
  }).join("");
  const langs = [["en", "EN"], ["ar", "ع"], ["fr", "FR"]].map(([c, n]) => `<a class="${c === lang ? "on" : ""}" href="/?lang=${c}">${n}</a>`).join("");
  const L = JSON.stringify({ del: t.delete, fail: t.chat_fail, hello: t.chat_hello, wa: wa("") });
  return `<!doctype html><html lang="${lang}" dir="${t.dir}"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><meta name="theme-color" content="#07070b"><meta name="description" content="${t.intro}"><title>${t.title}</title>${CSS}</head>
<body>
<nav><div class="wrap"><div class="logo">SHAMEL<span>PLAYER</span></div><div class="lang">${langs}</div><a class="pill" href="#account">${t.account}</a></div></nav>
<header><div class="wrap">
<h1>${t.h1a}<b>${t.h1b}</b><br>${t.h1c}</h1>
<p>${t.intro}</p>
<div class="btns"><a class="btn" href="https://github.com/akdimayoub44-ui/ShamelPlayer/releases/latest/download/ShamelPlayer.apk">${t.download}</a><a class="btn ghost" href="#account">${t.add_btn}</a></div>
<div class="tv"><div class="logo">SHAMEL</div><div class="row"><i></i><i></i><i></i><i></i></div><div class="row"><i style="background:#23232f;outline:0"></i><i></i><i></i><i></i></div></div>
</div></header>
<main class="wrap">
<section><h2>${t.features_h}</h2><div class="grid">${features}</div></section>
<section><h2>${t.start_h}</h2><div class="grid">${steps}</div></section>
<section id="price"><h2>${t.price_h}</h2><p class="muted" style="text-align:center;margin-bottom:14px">${t.trial}</p><div class="plans">${plans}</div>
<div class="methods">${t.methods.map((m) => `<span class="pill">${m}</span>`).join("")}</div><p class="muted" style="text-align:center">${t.pay_note}</p></section>
<section id="account"><div class="card">
<h2>${t.account}</h2><p class="muted" style="text-align:center;margin-bottom:10px">${t.login_hint}</p>
<div id="login">
<input id="mac" placeholder="MAC  (EA:0A:3E:DC:9D:09)" autocapitalize="characters">
<input id="key" placeholder="${t.key_ph}" inputmode="numeric" maxlength="6">
<button onclick="login()">${t.login}</button><div class="err" id="err"></div>
</div>
<div id="panel" hidden>
<p>${t.status}: <span class="gold" id="st"></span> &nbsp;|&nbsp; ${t.expires}: <span id="exp"></span></p>
<h3>${t.lists}</h3><ul id="list"></ul>
<h3>${t.add_h}</h3>
<input id="name" placeholder="${t.name_ph}">
<select id="type" onchange="tg()"><option value="m">M3U URL</option><option value="x">Xtream Codes</option></select>
<div id="bm"><input id="url" placeholder="http://..."></div>
<div id="bx" hidden><input id="host" placeholder="http://host:port"><input id="u" placeholder="Username"><input id="p" placeholder="Password"></div>
<button onclick="add()">${t.save}</button><div class="err" id="err2"></div>
</div>
</div></section>
<section><h2>${t.faq_h}</h2>${faq}</section>
</main>
<footer><div class="wrap">${t.footer}<br><a href="${wa("")}" dir="ltr">WhatsApp +212 766 829 137</a></div><div style="height:60px"></div></footer>
<button id="fab" onclick="toggleChat()">${t.chat_btn}</button>
<div id="chat" hidden><header><b>${t.chat_title}</b><span onclick="toggleChat()" style="cursor:pointer;padding:0 8px">✕</span></header><div id="msgs"></div>
<form onsubmit="ask(event)"><input id="q" placeholder="${t.chat_ph}" maxlength="600" autocomplete="off" dir="auto"><button>${t.send}</button></form></div>
<script>
var L=${L};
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
    var b=document.createElement("button");b.textContent=L.del;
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
var H=[],busy=false;
function say(text,me){var d=document.createElement("div");d.className="m"+(me?" me":"");d.dir="auto";d.textContent=text;$("msgs").appendChild(d);$("msgs").scrollTop=1e9;return d}
function toggleChat(){$("chat").hidden=!$("chat").hidden;if(!$("msgs").children.length)say(L.hello)}
async function ask(e){
  e.preventDefault();var q=$("q").value.trim();if(!q||busy)return;
  busy=true;$("q").value="";say(q,true);var w=say("...");H.push({role:"user",content:q});
  try{var j=await api("/api/chat",{messages:H.slice(-6)});w.textContent=j.reply;H.push({role:"assistant",content:j.reply})}
  catch(x){H.pop();w.textContent=L.fail+" ";var a=document.createElement("a");a.href=L.wa;a.textContent="WhatsApp ↗";a.style.textDecoration="underline";w.appendChild(a)}
  busy=false;$("msgs").scrollTop=1e9;
}
</script></body></html>`;
}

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
