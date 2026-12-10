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
      if (p === "/og.jpg") return new Response(Uint8Array.from(atob(OG), (c) => c.charCodeAt(0)), { headers: { "content-type": "image/jpeg", "cache-control": "public, max-age=86400" } });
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
.price{font-size:42px;font-weight:900;direction:ltr}.code{font:900 54px/1 monospace;letter-spacing:6px;direction:ltr;color:#fff;background:#1a1a22;border:2px dashed #e50914;border-radius:14px;padding:14px 22px;display:inline-block;margin:10px 0}
.wa{background:linear-gradient(90deg,#25d366,#128c4b)}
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
  "tv_h": "Install on your TV",
  "tv_a": "Open the <b>Downloader</b> app on your TV, type this code and press Go:",
  "tv_l": "Downloader code",
  "tv_n": "No Downloader yet? Install it free from the Play Store on Android TV, or use the APK button above.",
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
  "tv_h": "ثبّت على التلفاز",
  "tv_a": "افتح تطبيق <b>Downloader</b> على التلفاز، ثم اكتب هذا الرمز واضغط Go:",
  "tv_l": "رمز Downloader",
  "tv_n": "ما عندك Downloader؟ ثبّته مجاناً من Play Store على Android TV، أو استعمل زر APK فوق.",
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
  "tv_h": "Installer sur la télé",
  "tv_a": "Ouvrez l’application <b>Downloader</b> sur la télé, tapez ce code puis appuyez sur Go :",
  "tv_l": "Code Downloader",
  "tv_n": "Pas encore Downloader ? Installez-le gratuitement depuis le Play Store sur Android TV, ou utilisez le bouton APK ci-dessus.",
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
  return `<!doctype html><html lang="${lang}" dir="${t.dir}"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><meta name="theme-color" content="#07070b"><meta name="description" content="${t.intro}"><meta property="og:type" content="website"><meta property="og:title" content="SHAMEL Player"><meta property="og:description" content="${t.intro}"><meta property="og:image" content="https://shamel.solor482.workers.dev/og.jpg"><meta name="twitter:card" content="summary_large_image"><title>${t.title}</title>${CSS}</head>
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
<section id="tv"><div class="card" style="text-align:center"><h2>${t.tv_h}</h2><p class="muted">${t.tv_a}</p><div class="code">4307817</div><p class="muted">${t.tv_n}</p></div></section>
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

const OG = "/9j/4AAQSkZJRgABAQAAAQABAAD/4gHYSUNDX1BST0ZJTEUAAQEAAAHIAAAAAAQwAABtbnRyUkdCIFhZWiAH4AABAAEAAAAAAABhY3NwAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAQAA9tYAAQAAAADTLQAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAlkZXNjAAAA8AAAACRyWFlaAAABFAAAABRnWFlaAAABKAAAABRiWFlaAAABPAAAABR3dHB0AAABUAAAABRyVFJDAAABZAAAAChnVFJDAAABZAAAAChiVFJDAAABZAAAAChjcHJ0AAABjAAAADxtbHVjAAAAAAAAAAEAAAAMZW5VUwAAAAgAAAAcAHMAUgBHAEJYWVogAAAAAAAAb6IAADj1AAADkFhZWiAAAAAAAABimQAAt4UAABjaWFlaIAAAAAAAACSgAAAPhAAAts9YWVogAAAAAAAA9tYAAQAAAADTLXBhcmEAAAAAAAQAAAACZmYAAPKnAAANWQAAE9AAAApbAAAAAAAAAABtbHVjAAAAAAAAAAEAAAAMZW5VUwAAACAAAAAcAEcAbwBvAGcAbABlACAASQBuAGMALgAgADIAMAAxADb/2wBDAAYEBQYFBAYGBQYHBwYIChAKCgkJChQODwwQFxQYGBcUFhYaHSUfGhsjHBYWICwgIyYnKSopGR8tMC0oMCUoKSj/2wBDAQcHBwoIChMKChMoGhYaKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCgoKCj/wAARCAJ2BLADASIAAhEBAxEB/8QAHAABAQACAwEBAAAAAAAAAAAAAAEFBgIEBwMI/8QAVhABAAEDAgMCBwgPBQYFAgcAAAECAwQFEQYSIQcxE0FRYXGBsRQWIjVyksHRCBUyNDdSU1RzdYKRobLhMzZCdLMjOJPT8PEXJENiwlaiJURXY4Oj0v/EABsBAQEBAAMBAQAAAAAAAAAAAAABAgMEBQYH/8QAOxEBAAEDAQQGCAUEAgIDAAAAAAECAxEEBRIhMQYTMkFRcRQ0YXKhscHRFTNSgZEiQlPhQ/AjghZiov/aAAwDAQACEQMRAD8A/Lywiw0CwiwKpAQjSgCioqNKsIsCiwiwjQqKKKio0KiiiwiwNKQEIqgDSwqQooqKy0LCLAqgDSwECKsKkKNCoqKACqqKjRCpCikKipLSgCqANLCpCoosIsDQqKiioo0oCKoA0sKkKihAQNKqCKqooosIQjSgCiAIAiogAykhIqSIqSMoAqIAMoioqCKgyIqKgioMygCogAyOKoIJKpKsiKkiIArIioJIkqkqiEhIygCsyiKggioIJKpKsoAqSkhIMpKLKKgioMyIqCCKiskosoIIqKyiKggArKACSkosorIioILCLACwiwSqkAjSgCioqNKsIsCiwiwjQqKKKio0KiiiwiwNKQEIqgDSwqQooqKy0LCLAqgDSwJCoqwri5CioqNAAqwqQqNEKkKKKio0oAqgDSwqQIqqgNKqKiioDTkJCiqJCoqwIqNKAKoQI0sK4qKoAoAgAKCSIIASIgCsoCCAJKsgJIkiAqCKgygCoJISMygCogAyiKipIkqkjIkqkiIArIioJIiuKoEiSMgCsyiLKCCKggkqkqygCokhIMpKLKKgioMyIqCCKiskoSCCLLirIioIAKygAkpKLKKyIqCCwiwAsIsEqoCNKAKKiwjSkBAqkBCNKqAqqijQqLCKLCLAqkBCNKANLCooosIsMqLCLA0oBKkKkKjQ5OKiqsIQjSgCrCpCo0QqKKKiwNKAirAkKKsCQqNKAKqoI0oAqwqKNCoqKLCKiqIo0KgiqAKoiiqIAAgAAggCAIqCKgyIqKgkqiogAyIAiAKyhIggSJKsgAiIsoqCSqDIkqkiIArJKEgiIqKyJKpIgArKSiyghKLKKyIriJIArKACJKLKKgioMiKioIqDKSEgkpKLKKyIqCACsoioISiyisiLKCCwhAKQECuQio0oAosIsI0LCLAqkAiqANKqKKLCLCNCwiwKoCNKAKOTisDSrCLCKLCCNOQiiioqNCwiwKpAQjSgCrCuKiqqLCNCwiwKoCNCoooqLCNKIoqiKKoCNCwiwKoCKoA0sCKiqIooqCKoigACgIIqAoAggCCACogAyOKyioACICKyIqCCLKCCKisgAiSiyisiLKCCCDIAqJISCJKLKKyIqCSIqKySioIShIrI4qggArKACJKKisyIsoIIqKygAiACJKLKKyIsoMgCpKIqCJICskoSCBAQCkAKqoqNLAkKKLCLCKLCLA0oCKoQDSrCECqsIQjSqgK5AI0oAosIsDSkBCKoCKqoo0LCLCKLCLA0oCKoA0KiwKpAQiqANKqQqKLCEDSrCAqqiooqA0sKiooAKsKijQqCKoAqiKiqICqAAAAAAIAAggAqCAIIqKiACCKgyICoIqDJKAISgKgipIygCokgCIiyisgAiADKSgKkkosoMiKiogAykgKkpKLKCACsoAIiKiskoSCCArKACIAMoioqEosoMgJKpIioIgCspISCBAAoAqwqQqKQqQo0LCKiioo0oQCrAQI0pACqQCNKAKsKkKikKkKNCwiiqAjShAirCpCjQQCKoA0qpCikKkKiiwgNOQioqiQo0sK4qiqAKokKNLAioqgCqIoqiKjQsICuQkKKKgiqAKpuggogKoigCAKICACggCAIqEoAgAIgIrIAIhIggCSqAAyJIggCSrICCCAqCSqSMiKkqiADKSAIJISqIBIygCokoqKyJKoIIqSMoAqIAMoAqISEiIArKIqCCKgzIkqkqgipIygCogAgAChAKsKkKikKiigCNKqQCrCpCjRCpCoqiKNKAirAQDSwqQqKKijQAKsKkKikKkKjQqKKoA0okKirCuKjSqhCKoAqwqQqNCosCiwgK5CKjQqECqsICqqKiioDSqgiqAKKgK5CAqgIKICqIAogCiAKIAACAgoIAgAIIAggKggDJKAIICoAghKArIioIJKoIgCsiLKCCSIrISJIgAqIioMiSqCCKkqygCoIqDIkqiogEiIAMoCKgkqgyJKpKoIAygAgioqCSEjKAKiACAAEKkKBCoqNKqECqANLAQIqwqKNCosIoqKNEKkKikKkKKOUOKwNKQEIqgDSwqKKKiwiiwio0oiiioqNCwiwKpAIqgDQqLAqkAiqEA0sK4qiqAKoiiiosI0oiiioCqqCKoAoACiArkIbiqJuBlQEMgJuGVE3FAQEAAABBAEEBUAQQRUEARWQAQQQQAVEAGURZRUABEAGUlFlFQRUEARWSUVBBFlFZElXEQAVECQZEJRUElUGQEEEVFQRZQZEVFRCQkZQBUEJBlEVBBJVJVkAAAAhUUBYRYRpSAgVQBVEVGlWEIFVYQhGlVAVVRRoWEWEUWEUVQEaUAUWEWBpSARVARVVIUaCARVAFVUhRohUVFABVVIVGhUIFVYQFchFRQAaUIBVgRYRVEUUVAVRFFUQQUAUAAAFAAAAABAAAQEARRUAQBBAkQQAVEAEEVBklAVBCQQRUEQBWRJVBBFSVRABlJAEEVJVEAGUkBUSUWUEAFZQARJRUVkRZQQRUVBAGSUAQQlFZAQQAVlJAERFlBBFRWQAAABYQgFWEIJVyEVGlEhRRYRYRRYRRpQEVQgGlIAVSARpQBVhUhUUhUUaFQFchIVFWBFRoVFgVQBVgRUaFRYFUgEVQBoVFFURUVRFFFRRpRFRRUBVAFURUVRAVQAUQFURQFQRVEAUQBRAFQAARRRAQAEBAAEEAFQQBAEEEVFQBBkBBBFRUAJESQBlEWUVAkQQAVlEWUEElUEASVZQBUEVBBFSRlAFRABlAFRAJEQAZSUVFQlFlBkBJVBFQQlAVklCQQAAAAIAFAFWFSFRSFRRoVBFVUgFcoEhRohUVFFRRpRIVFWBIUVVcVgaUCEVQBpYVxUVVhBFUBGlVIUUWEEVR2sHAyc2f9hbmafHVPSI9bNWOGp6TfyPTFFP0z9TirvUUcKpejpdl6vVRvWqJx48o+LXFbbTw7hR31XqvTVH1LVw9hT3Tep9FUfU4vTLb0v/AI1rcd38tRVsV/hrpM4+R6q6fpj6mGzMDJw5/wBvbmKfFVHWJ9bkovUV9mXQ1Oy9VpIzdo4ePOPg6wDldBYVxUVSGfx+H6b2PauTkVRz0xVtyd28el9Pe3R+c1fM/q686m3He9mnYWuqiKoo5+2Pu10bH73KPzmr5n9WvXaeS7XRvvyzMbt0XabnZl1tXs/UaOIm9TjPtifkgiuR01BsXvdo/Oavmf1cVd2m32nd0mgv6zPUxnHPjHf5tdVsPvdo/Oavmf1ca+H6aaKqvdFU7Rv9x/Vj0m34u5OwtdHHc+MfdgBFc7yBUEVRHO3TNy5TRT1qqmIj0jURMziEGwe96n84n5n9T3vU/nFXzP6uD0m34vX/AAPW/o+Mfdr42D3vU/nFXzP6nvep/OKvmf1PSbfifget/R8Y+7Xx9cqzOPk3LVXWaJ238r5OaJzGYeVVTNFU01c4FQVFEAVGY0/R6cvEovTemmat+nLv43Y979P5xV8z+rhnUW4nEy9O3sfV3aIrpp4Tx5x92vjYPe/T+cVfM/qe9+n84q+Z/VPSbfi3+B639Hxj7tfGwTw/Tt0yJ3+T/Vr9UTTVMTG0xO0t0XKbnZdTVaG/pMddTjPl9AQcjpgyWlaZ7uouV1XJoppnaNo33l3/AHvU/nFXzP6uKq/RTOJl6NnZOrv24uW6eE+2Pu15Gw+96n85q+Z/U971P5zV8z+rPpNvxcv4Frv0fGPu14bD73qfzmr5n9WEzbMY2VcsxVzck7b7bbt0XaK5xTLq6rZ2o0lMV3qcRPDnD4oDldAGex9Bpu49q57oqjnpirbl7t49Ln73aPzmr5n9XB6TbjverTsPW1RExRz9sfdro2L3u0/nNXzP6nvco/Oavmf1PSbfiv4Drv0fGPu1wbH73KPzmr5n9T3uUfnNXzP6npNvxT8A136PjH3a2Nj97dH5zV8z+qVcOURTM+6aukfif1X0m34pOwNd+j4x92uoI7DxQffBsRlZdqzNXLFc7b7b7M772qPzmr5n9XFXeotziqXf0uzNTrKZrs05iOHOI+bW0bL72qPzmr5n9XW1LQ6cPCuX4vzXNG3Tl233mI8rMam3VOIlzXdh621RNyqjhEZnjHd+7BoqS7Dx0AGSUAQRUlUEAQlAVkQlBABUEAZEJRUCRJGQEEARUElUGQElUEAZEAQSVRUEVJGUAVEAEAAAAAAWBIUCFRUaVYQgVQBpYARVVFgUWEIRpVQFVUUaFhFhFFhAVyCBGlEhRRYQFchFRpYEVFFRYFVndB0aMmmMjKifA/4aPxvPPmYvTMb3ZnWrP+GqfheiOst/ppiimKaYiKYjaIjxOnq700Ru085fUdHdlUaqqb96M008o8Z/0lFNNFMU0UxTTHSIiNohyB5j76IxwgHSvaphWappuZFEVR3xHXb9xZ1XCvVRTRkUbz3RO9Pta6urGcOv6Zp97c6ynPhmHdca6aa6ZprpiqmekxMbxLkMuxMZ4S1PXdK9yT4fHifATPWPxJ+phnoV63TetV27kb0VRtMNBybU2Mi5aq76Kppenpb01xu1c4fA9INm06S5F21GKau7wn/b5gO0+eb7p/3hjfoqfZDsOvp/3hjfoqfZDsPDq5y/WrH5VPlA0HJ++bvy59rfmgZP3zd+XPtdzRc5fM9Kexa85+jgA7749YegvPY73oTo63+39313Rb/l/wDX6j53/wCxufJn2Po+d/8AsbnyZ9joxzfWV9mWhgPbfk6iAqsnw9Y8NqFNUx8G3HN6/ExjZ+GrHg8Oq7MdblXT0R/1Lg1FW7RL1djafr9XTE8o4/x/vDMAPKfogJHWOig1viaxy5Fu9EdK42n0x/1/BhW363Y8Pp1zaPhUfDj1d/8ADdqG709NVvUY8HwW3tP1OqmqOVXH7qIOw8XKiAZbboHxXZ9NXtlkWO0D4rs+mr2yyLyLvbnzfpez/VbXux8gBxu4NQ1uz4HUrsR0iv4cev8Aru29geKLO9Fm9HimaJ9sfS7OlqxXjxeJt+x1ukmqOdM5+jX90H0xrU3si3ajvrqiHpTw4y+EppmqYpjnLbNEs+B021E99Uc8+v8Aps76UxFNMREbREbQrxqqt6Zl+oWLUWbdNuO6IgEVlzDTNZ+NMj5X0NzaXrPxpkfK+h29H25fN9JvV6Pe+kumCPRfEt5wPvHH/R0+x2HXwPvHH/R0+x2Hi1c5fqtj8unygB1Z1DEpmYnJtRMdJjmSImeS13aLfbmI83aHU+2OH+c2vnQfbHD/ADm186GtyrwcfpVj9cfzDtuNf3FXodb7Y4f5za+dCV6jhzRVtk2u78aCKKvBJ1VjHbj+YaMA9t+Uu9onxrjfK+hu7SNE+Ncb5X0N3ebre3Hk+46LerV+99IGN4h+J8j9n+aGSY3iH4nyP2f5ode126fOHt7R9Uu+7V8paUgPbflAkqggArKBKCBIggCSqEoCsgIIAghKKisiLKCCKioIAyShIIIqKyhICIAqCEgyiKggSJKsgAAAAAAACosALCLAqkIqNKEAosIsIosIo0oCKsBANKQAqgIqhANLCoooqEIqgDSwrisIqrCAqgIrO8IxE6jcme+LU7fvhtzSuGL0WtVoiZ2i5TNH0/Q3V5Wsj/yP0boxVFWixHdMjHcQV3LelXqrUzE9ImY8Ub9WRca6aa6ZpriKqZjaYnxutRVu1RL29Tam9aqt0ziZiYz5vORtOXw5ZrqmrGuza3/w1RvDGXtAzre/LTRcj/21fXs9anU26u9+cajYmtsTxozHjHH/AH8GU4e1KicOq3l36Karc7UzXVEbx62V934n51j/APEj62jX8W/j/wBtZuUeeqnaHycVWkormaol6NjpFqNLbps10Zmnxzlv3u/E/Osf/iR9bU9eqt16ncrs10101RE70zvHcxw3a08WqsxLrbR23Xr7UWq6IjE5USFdh4rfdP8AvDG/RU+yHYdfT/vDG/RU+yHYeHVzl+tWPyqfKBoGT983flz7W/tZvcP5Fd2uqLtraqqZ8f1Ozpa6aJnel4XSHR3tVTbizTnGfowSs173cj8ta/j9R73cj8ta/j9TuekW/F8x+Da3/HPwYV6E1eOHcj8ta/j9TaHU1VymvG7L6Xo9o7+l6zrqcZxj4j53/wCxufJn2Po+d/8AsbnyZ9jqRzfR19mWhiD235MoAq0UzXVTTTG8zO0Q3rGtRYx7dqnuopiGq6BY8NqNEzHwbcc8/R/Ft7oayvMxS+y6M6fdt1357+Eft/34D4Z13wOHeueOmidvT4n3YriS7yadyR33Koj1d/0Orbp3qoh72tvdTp67nhEu1pV3w2nWK/Hy8s+mOjtsJwve5sW7ametFW8eif8Asza3ad2uYY2de6/S26/Z8uEpMRMTE9Ylo+bZnHyrtqf8NW0ejxN5a3xPY5b9u/EdK45Z9Mf9fwc2krxXu+Ly+kWn6zTxdjnTPwn/ALDCAPSfEAANu0D4qs+mr2yyLHaB8VWfTV7ZZF493tz5v0zZ/qtr3Y+Q+GLd8JTdjx0XKqZ/f9Uw+7F6bd21PPsz+Nzx9P0JTTmJ9jV671d23H6pmPhn6Mo6er2fD6depiOsRzR6Y6u4k9Y2lKZ3ZiXLetxdt1W6uUxhoLK8N2fCZ/PPdbpmfXPT62OyrXgcm7a/EqmP4th4XtcuJcuz311beqP+8vTv14tzMd74LY+nmvXU0Vf28Z/b/bNA+WTd8Dj3bs/4KZqeXEZ4P0CqqKYmqeUPng3PDU3a/FNyqI9EdPodljeH9/tXbme+Zqn+Msk1cjFUw6+jrm5YornviJ/niNL1n40yPlfQ3RpetfGmR8r6HZ0fbl4nSf1ej3vpLpID0XxDesD7xxv0dPsdh18D7xxv0dPsh2HiVc5fq9j8qnygaBk/fN35c+1v7U72h5ld65VFNG01TMfC87taSummZ3pfP9I9Ne1FFuLVM1Yzy/ZiEZX7Q5v4tv5x9oc78W3853eut+L5T8L1n+Kr+GKRlvtDnfi2/nOrnadkYVFNV+KYiqdo2ndYu0TOIlx3NBqbVM1125iI9jpgkuR03e0T41xvlfQ3ho+h/G2N8r6G8PN1vbjyfc9FvVq/e+kDG8RfE+R+z/NDJMbxF8TZH7P80Ova/Mp84e3tH1S77tXylpIEvbfk6ACCBKogAySgKgkkoIAKggDIkqiogEiIAMoAqIBIiADKSioqCKggArKAghKArIiyggAAAAAAAAQAKAKqpCopCoo0AIqqkAqwqQo0KiwiioopCoqNEKiwKLCKKoCNKJCiioCuQkKikKio05UVVUV01UTtVTO8THilvOj6lRqGPE7xTepj4dH0x5miOdm7cs3IuWq6qK47piXDfsRdj2vX2TtWvZ1yZxmmecfWPa9IGsYPElURFOZb5v8A30dJ/czOPquFf25MiiJ8lc8s/wAXl12LlHOH3+l2vpNVH9FcRPhPCf8Avk7wlNUVRvTMTHlhXE9FJiJjaY3hjM7RMTJiZpp8Dc/Gojp64ZQaprqonNMuG/prWop3LtMTHtaHqGBewbvLej4M/c1x3S6rf8zGt5ePVZuxvTV4/JPlaLlWKsbIuWbn3VE7enzvT09/rYxPN8BtrZPoFcV2+NFXwnw+z5EA7DxG/af94Y36Kn2Q7Dr6f94Y36Kn2Q7Dw6ucv1ux+VT5QAMuYAAAAfO//Y3Pkz7H0fO//Y3Pkz7FjmxX2ZaCA9x+TKItMTVVERG8z0gWGz8MWOTFuXpjrcq2j0R/XdmnxxLMY+LatR/gpiPW+zxrlW/VNT9Q0On9G09Frwj49/xGtcU3d8izaj/DTzT6/wDs2VpWrXvD6jfr8XNyx6I6ObSU5rz4PK6R3+r0u5+qflx+ztcN3vB6hyTPS5TMevvbW0PGuzYyLd2O+iqJb3TMVUxMTvE9YXV04qirxcfRq/v2KrU/2z8J/wB5V0NbseH067ERvVR8OPV/Td30mImJie6XWpq3ZiYe9ftRet1W6uUxhoA++dZnGy7trxU1dPR4nwezE5jMPy6uibdU0Vc44ACstv4f+KrPpq9ssix3D/xVZ9NXtlkXj3e3Pm/Tdn+q2vdj5DXKLvgeJ69+6urkn1xG38dmxtP1qqbesXqqek01UzH7ocump3pmn2PO27dmxbtXY/trifhLcBws3Iu2aLlPdXTFUetzdd7kTFUZhqXEVrwep1zHdXTFX0fQ2HSbXgdNx6fHy80+vr9LG8S2JuXcSae+qfB+zb6WdpiKaYiO6I2h2btebVMPB2fper1+or8v/wBcVYviO94PTaqYnrcqin6foZRrPFN7mybVmO6inmn0z/2Y09O9ch29s3+p0dc988P5/wBMtoEbaTY/a/mlkHQ0P4qx/RPtl32LnbnzdnQRjS2o/wDrHyGla18aZHyvobq0rWvjTI+V9DsaPtz5PF6T+r0e99JdIEei+Hb3gfeGN+jp9kOw6+B94Y36On2Q7DxKucv1ix+VT5QAMuUAAYHi372sfLn2M8wHFv3tY+XPsc+n/Mh5W2/Ubnl9YaxID135m72h/G2N8r6G8NH0P42xvlfQ3h5ut7ceT7ror6tX730gY3iL4myP2f5oZJjeIvibI/Z/mh17X5lPnD2to+qXfdq+UtJlAe2/JwEVCUAQRUEASVZEBUAQQAESUVFZEWUEEVBBFRWRFlBBJVFQQJGUAEElUVBFSRlAFRJAEAAAAAAAAAAWBIUCFRYRpSAgVQBVEWEaVYcVgVQEVQgGlAFUBFUIBpYVxWBVVBFUAVVcVhGlAFZjStFq1DGm9Tfijaqadpp3dz3r1/nVPzP6vvwddicbIs+OmuKv3xt9DYXmXtRcormmJffbL2LodVpKLtVGZmOPGefLxav72K/zqn5n9WEzLE4uVds1TvNFW2/lehte4j0m5fue6sanmr22rojvnbxw1p9VVNWLkuHbGwLVvT7+jo/qiePGZ4NatXblqd7VyuifLTMwyWJrubYmIrri9T5K46/vYuumqiqaa6ZpqjviY2kopqrqimimaqp7oiN5d2qimuP6ofKWNVqNPV/4qpif+9zfdNzrefjRdtxNMxO1VM+KXbYnhzCuYeHV4aOW5cnm5fJDLPGuxTFcxTyfqOguXbmnorvxiqY4jU+LLcUZ1u5H+Ojr6Yn/ALNsavxfVE5GPT44omf3z/Ry6T8yHm9I4idDVM90x82AVB6z86b/AKf94Y36Kn2Q7Dr6f94Y36Kn2Q7Dwqucv1yx+VT5R8h5/lffN35c+16A8/yvvm78ufa7mi5y+Y6Vdi15z9HyAeg+MWO96I87jveiOhrf7f3fY9FP+X/1+o+d/wDsbnyZ9j6Pnf8A7G58mfY6Mc31lfZloCoPcfkqshoNjw+pW94+DR8OfV3fx2Y5s3C1jlx7t+Y61zyx6I/6/g4b9e5bmXp7H0/pGropnlHGf2Z0B5D9KHz8Ba/JUfNh9BcszTE84fLwFr8lb+bD6RERG0dIUMkUxHKABGmt8UWOW/avxHSuOWfTH/X8GDbjrdj3Rp12Ijeqj4cer+m7Td3qaWreox4PgOkGn6nVzXHKrj9/v+6iDsPDbfw/8VWfTV7ZZJjeH/imz6avbLJPHu9ufN+n7P8AVLXux8hp+v8Axtf/AGf5Ybg07X/je/8As/yw59H258nk9JvVafej5SznDd/wun8kz8K1VNPq74ZVqvDF/wAHnVWpnpcp/jHX621OPUUbtyXc2JqOv0dEzzjh/H+sPhlWIvzZ3/8ATuRX+7d9wcOe56cUREzVHORo2o3/AHRnXru+8VVdPR3Q27Vb/ufT71yJ2nl5Y9M9GkO9o6edT5PpRqONFiPOflH1bponxVj+ifbLvOjonxVj+ifbLvOnc7c+b6XQ+rW/dj5DSda+NMj5X0N2aTrXxrkfK+h2dH258nh9KPVqPe+kukCPRfDt80/7wxv0dPsh2HX0/wC8Mb9FT7Idh4lXOX6xY/Kp8oGg5Ndfum78Kr7ufH52/PP8n75u/Ln2u5oucvmelUzFFrHjP0cPCV/j1fvPCV/j1fvcUehh8ZvT4uU3K/xqv3pNVVX3UzPplAwk1TPeICsu9ofxtjfK+hvLRtD+Nsb5X0N5ebre3Hk+66K+rV+99IGN4i+Jsj9n+aGSY3iL4myP2f5oda1+ZT5w9vaPql33avlLSAHuPyZCRBAEkQAVBCUEAFZEAQSQVEAkRABlAFRABEAGRCUVAEEAFZSQBERUECRJVkAAAAAAAAAAAAWEIBVhAVyEVGlgSFFFhBFVUgFchIUaIVFhFFRRSFRRoVCEVVhAVyEhUUVFGgAVYVxVFZHQs2MHUKK652tV/Ar80eVvcTvG8dzzRn9C1z3PFOPlzM2Y6U1980+afM6Wr081/wBdPN9X0d2xRps6a/OKZ5T4T7fY20cLVyi7RFdqumuie6aZ3hzeY++iYmMw41UU1/dUxV6Y3Si3RR9xRTTv5I2cwym7Gc4AcbldNuia7lUU0x1mZnaIFmYiMysztG89zRtZyozNQuXKZ3oj4NPohkNd1qL9NWPhzPg56V193N5o8zAPS0tiaP66ub4TpDtajUzGnszmmOMz4z7FAdx8w9A0/wC8Mb9FT7Idh19P+8Mb9FT7Idh4VXOX67Y/Kp8o+Q8+yfvm78ufa9Bee5X3ze+XPtdzRc5fMdK+xa85+jgIr0HxZHe9FedR3vRXQ1v9v7vsein/AC/+v1Hzv/2Nz5M+x9Hzv/2Nz5M+x0Y5vra+zLz9XFXuvyNYjedo7294Fj3Nh2bPjppjf0+P+LUtDse6NStRMb00zzz6v67N1efrK+MUvs+i+mxTXfnv4R85+gCVTFNM1VTtERvLpPq+TXtZ1a/j51VrHrimmiIiekT173R+3ed+Vp+ZDoZN2b+Rcuz311TU+b1qLNEUxEw/N9TtXU3L1VVFyYiZnHGeTJ/bvO/K0/Mh98PWsqcq1F+5E25qiKvgxHRhTdZs0TGMOKjamrpqirrJnHtl6GOtp1/3Tg2bu+81U9fT3S7LyJjE4l+l264uURXTymMpMbxtPc0bPse5sy7a8VNXT0eJvTWuKbHLetX4jpVHLPpju/68ztaSvFe74vB6R6brNNF2OdM/CeH2YIB6T4RuHD3xTZ9NXtlkmN4e+KbPpq9ssk8a726vN+obO9Ute7HyGncQfG9/9n+WG4tN4g+N7/7P8sOfR9ufJ5HSb1Sn3o+Uupi3ZsZNq7HfRVEt8pmKqYqpneJjeJeety0G/wCH0y1vO9VHwJ9Xd/DZy6ynhFTz+jGoxXXYnv4x+3NkQHnvs2v8V39rdmxE9888+yPpa47+u3/D6ndmJ+DRPJHq/ru6D2LFO7biH5ntfUekauuqOUTiP24N00P4qx/kz7Zd90ND+Ksf0T7Zd95Vztz5v0LQ+rW/dj5DSdb+Ncj5X0N2aRrfxrk/K+h2dH258nh9KPVqPe+kukgPSfDN90/7wxv0VPsh2HX0/wC8Mb9FT7Idh4dXOX6zY/Kp8oAGXMAAPnkfe935M+x9HzyPve78mfYsc2LnZl52A95+Pu/ofxtjfK+hvLRdD+Nsb5X0N6ebre3Hk+76K+rV+99IAHSfUAAAANA1n41yv0kuk7ms/GuV+kl03vW+zD8f1nrFz3p+Ykq4tuqAKgioIAgyICoIsoIIqCCKisiSqCAJKoIAggDICKgioISgKyISCAAAAAAAAAAAAAAKJCirCuKoqqhAqgDSwIqKqwhAqgIqhANKAKoCKsCKKquKwNKAiqIooqArkJCor7Y2Texq+axdrtz/AO2e9lbPEmZRG1ym1c8807T/AAYQcddqivtQ7un1+p00Ys1zEefD+Gy08UVbfCxImfNc2+hZ4onbpif/ANn9GtDj9FteDvx0h2hy6z4U/ZnL3EeXXvFqm1bjyxG8/wAWLycvIyZ3v3q6/NM9I9Trq5KbVFHZh0r+0NTqeF25Mx8P45KA26gqCKzNniDKs2bdum3YmmimKY3pnfp63P3yZn5PH+bP1sIOLqLfg9Ona+tpjEXJZv3yZf5PH+bP1sPcqmuuqudt6p3nZwVqm3TR2YcGo1t/UxEXq5qwoitOsbs3748v8nY+bP1sIMV26a+1DtafWX9NnqappzzZv3xZf5Ox82frSviHLqpqpm3Y2mNvuZ+thVZ6i34Oz+L62f8AlkAcrznc07PuYFddVmi3VVVG29cTO38Xe98WX+TsfNn62FHHVaoqnMw7tnaOpsURRarmIZr3xZf5Ox82frcL+u5V6zXaqos0xXE0zNMTvt+9iBOotx3OWra2sqiYm5OJchDdyPPUQBkcDV8jCseCtU26qd9/hRPT+Ls++LL/ACdj5s/Www45s0TOZh37e09Xbpiii5MRDM++LL/J2Pmz9br52r382x4K9btRTvE70xO8T+9jhIs0ROYgubU1dymaK7kzEgDldDLJYWs5GJj02bdFqaad9pqid+s7+V9/fFl/k7HzZ+thhxTZomczDv0bU1dumKKbkxEMz74sv8nY+bP1sZmZNeXk13rkUxXVtvFPd0jZ8Rqm3TROaYcd/X6jUU7l2uZgd3TtTv4FNdNmKKormJmK4mdv4uiNVUxVGJcNm/csVxXbnEs174sv8nY+bP1nviy/ydj5s/Wwo4+ot+Dufi+t/wAsrVM1TMzO8z1mUQc2HnZZXE1vJxseizboszTRG0TVE7+19ffFl/k7HzZ+thRxTYtzOZh36dq6yimKabkxEM174sv8nY+bP1sVlX6snIrvXIiKq53mKe58hqm3TROaYcOo1+o1NMU3a5mIARt1GYs6/lWrNFum3YmmimKY3ifF63L3x5f5Ox82frYUcXUW/B6EbX1tMYi5LNe+PL/J2Pmz9Z748v8AJ4/zZ+thUPR7fgfjGt/yyzfvjy/yeP8ANn6098mX+Tx/mz9bCoej2/A/GNb/AJZZv3yZn5PH+bP1pXxFl10VUzbsbTG33M/WwovUW/Bmdsa2eHWyIDleY+uJfqxcii9bimaqJ3iKu5lvfLmfk8f5s/WwgxVaornNUO3p9fqNNTNNmuYiWb98uZ+Tx/mz9Z75cz8nj/Nn62DRn0e3+lz/AIzrv8ss575cz8nj/Nn6z3y5n5PH+bP1sGHo9v8ASn41rv8ALLOe+bM/JY/zavrT3zZn5LH+bV9bBi+j2/0p+Na7/LL65N6rIyLl6uIiqueaYjufISXNEYjEPMrqmuZqq5yICsAIIACCCKgCDIAIgCogEiIAMiCKgSIIAKggDIkiCAJKoACAAAAAAAAAAAAAACosALCArkIqNKJCiiwgiqqAqwqQo0KiwiioCqqAqrCCNKEAqwrisCqAiqAKLCArkJCooqAqgIqq4qKoAoqCKoiiioCuQgKoCAqAqiKAAKAAACqIAogCiAKIAogAAAAIAAAm4ioAAAgIKCAIAgioAgCKgCCAACArICCCAqAAiACCCKgAISgCCArIgCCEggkqioIAyIAgCSqAIISgKyIsoIAAAAAAAAAAAAAAAAAAoQCrCuKoqqhAqgCqIsI0pCKKoQCrAioqiKNKIqKKhAqqgK5CKiioCqAKKgK5CKiioCqAiqIoqiKKAIqiG4qgAogK5CG4qiKgACqIBlRAFE3NwUAUAAAAE3NxFEAUQAAABBFEFAQEABAQAAEARUAQQAEEBUAQQlAVAAQQBAEEEBUEAQBBAEVAEGQARJBFQBBABWRCQQQQQAlUQAQAAAAAAAAAAAAAAAAAAVCAVYQFVUhUVYEUaAEVVSAVYVCBVWEEaUAVRFFURUVRFgUVAVyEVFFQFUAUVAVyEhUUVAVRN1RRUBVVAVQADcEVRDcVR6/oPYDxNrXD+naxY1Xh+xi59ijItU5GRdprimqImImItzG/XxTLuXPscOMPB1VYuo8PZddMb+Ds5dyav424j+K4lx9dRHe8UVluJ+HNX4W1WvTtfwb2Fl09eW5HSqPLTVHSqPPEzDEI5InPFRG3Y3AOqZHZxlca0ZGFGlY1+Meu1NdXhpqmqmneI5eXbeuP8XlCaojm1MQ3GlE3DBlRHo0dkHEv/hz78+bB+13gPdPufwlfujwXNtzcvLy7bfC+6+58/Qwk1RTzedAIoPpjW6b2TatV3bdmmuuKZu3N+WiJnbmnaJnaO/pEz5m2dovZ7rPAV/Ap1avEycfOteFx8rDuVV2q48cRM0xO8RMT3d0wuEmqInDTwbP2e8E6vx5rv2q0OmzTcptzduXr9U02rVMeOqYiZ6ztEbRPWfSYJqiIzLWB3NawPtXq2Xge6sbLnGuTam/jVTVarmJ2maZmImY38ezpGFyo2js64J1Lj7X69I0e/h2cmixVkTVlV1U0ctM0xMb001Tv8KPE9Dn7HHiiJ2nXOF9/83d/5Rhiq7TTOJl4oPaqvsc+KKaZn7ecL9Ov33d/5TxQxgprirsyCNm7PeDdQ474ip0bSL2JZyptVXubKqqpo2p236001Tv18gszERmWtbo9tn7HDimJmJ1zheJjvj3Xd/5TB8WdhnGvDen3M6vExtRxLVM13LmBd8JNNMePlmIqmPREriWIvUTwy8uARsE3ANwBABUEABAEANxBAVAEEEBUABBAEAQQQFQBBAEEARUAJEEAQQkVlABEAEARUEVBklAVBCQQAAAAAAAAAAAAAAAAAAAAABRIUFgRYRpSAFUIBRYQRVVFGlgSFFFQRVVAVVQFUBFURRRUBXIRUUVAVQBRUBXIQRVAFURd0UABRAVyEBVAB7123/gS7LP8pH+lbeFYuTfxL9F/FvXLF6id6LluqaaqZ8sTHWH6Z484I4h417Gezazwzp/u25jYVFd2PDW7fLE2qIj7uqN+6e55pi9gXaLeyKLdzQ7ePRVO03bmbYmmnzzy1zP7olZiXDarpinEz4ty4nz7naD9jPb4g1mqL2taBnRjzlTHw7lM1UU7TPni5RM+Wad357e99q+bpPAXZXi9m2l51vP1a7fjJ1W7anemiqJirlnyTvFERHftT123h4GktWeU+GVe96P/ALoWufrOn/VsvA3vmj/7oWufrOn/AFbJC3e7zh4IG4jlAAZfhDQ7/EvFGl6Ni7xdzciizzRH3MTPwqvVG8+p+pqeMMGO3meBtqPe99qftLFj/B4Tk5/5f9n6XmX2Mun2NOyeI+ONTo/8loOFX4OZ/wAV2qmZnbz8sTH7cPJJ17Pniedf8L/+J+6/d3hP/wB3n59/3tRwcFUdZVMeHzfTjHQ73DPFOqaLk7zcwsiu1zT/AIqYn4NXrjafWw73H7JnT7GqV8N8daZR/wCT13Doi7t/hu00xMb+flnl/wD45eGpLlt1b1MSr9A9k2o4vab2fZnZxr96mnU8Sib+jZNzrNPLE7U/s7zG3jomY/wvz672iapmaJq+JqemXqrOZi3Iu2rkeKqJ/jHimPHBEldO9HtNQ0rO0/Wb+lZeNco1CzenHrsbb1c8TttER39e7bve9cSXbfYt2UW+HsSumOM+Ibfhc67RPwse1MTG0THkiZpjzzXVHibpi3OENft4PbRm002p07DqpzMOI33zKeWmj01RvtTv37256bPy9xpxJncXcTZ2tapVvkZVfNFET8G3THSminzRG0LycUVTdnE8o5+bCAMuxl7b9iL+FLI/Vl7+e28g1z461D/MXP5pev8A2Iv4Usj9WXv57bt6jwP2TXNQyq7/AGiZFu7Vdqmuj3PPwat53j7lrHB19+Kbk59jwcew69wZ2XYmh6hkaXx7fy9QtY9y5j482JiLtyKZmmjfl8c7Q8e3TDlprioeyfYofhat/wCSvf8AxeNbvZPsT/wtW/8AJXv/AIkc2bvYl5nxh/e3W/8APX/9SpuPYRxnqfDPaBo+Nj5N2dOz8m3iZGNNUzRVTcqinm5fFMTO+8dem3jltXEH2PvHGfr2pZdi1p3gcjJu3aObK2nlqrmY36eSWY4O7I7HZtqmLxZ2k61puNi6fX4fHxLFc113rtPWmOsRvMTtO1O++0d0LESxVcomnHN5r2+aHj8P9q+u4eDbpt4tdyjIoopjaKfCUU1zER4o5pq2jyPPmydo3E9zjLjXVdeuW5tRl3d7duZ60W6YimiJ8/LTG/n3a2kuSjMUxEgAoIACAgAIBugACoCAggKgAIIAgCCCAqAIIACCAqCAIIAgCKgCCCAMgCogAiIsoIAkqyAAAAAAAAAAAAAAAAAAAAAAAALCAKAKqpAirCoQKoA0oiwiqQiiqJCikKiwiioCqqAqgIqiKKKgK5CKiioCqIooAKquKoqiKKKgCiKigALuICv0V2t6vqWkdivZhVpWoZmDVcw4iuca/VamqItUbb8sxu8TucYcS3bdVFziLWK6Ko2mmrOuzEx6OZt/aNx9pfEvZ3wXoOBYzbeZotiLeRXeooi3XPJTT8CYqmZ60z3xDzNZcdunEcYWZmZmZmZmeszIgjlV73o/+6Drn6zp/wBWy8Ee1dnPaNwXpvZZkcH8Z6ZrGbav5dWRXGHTRFMxvRNPwvCU1b70rDju5mIx4vFR7Z9vewn/AOleKf8Aix/z2r9ompdmuZolm3wJomtYGqRkU1XLubXzUTa5at6Y/wBrV15ponu8U9UwsV5nGJedgyHDt3T7Ovafd1qi9c0y3forybdmmKq67cTE1UxEzEbzHTrPjRyZfo+eILHY12M8Maff0jF1LUtcmrMysXK+52mIq3qjaesRNqnafJPkah/474X/AOnnDP8Awqf/APLT+27jy12gcZ/bLBtZFnTbFijHxrV+IpriI61TMUzMRM1TPdM9Ih5+1M+DhotRMZq5y/UOPxDj9s3Y/wAUaVY0jE0zUtG5czExcX7mYiJqjljaOs7XKen40eV+X92+dinHVvs/42t6pl2797TrtmvHyrViImuqmY3iYiZiN4qpp757t2q8T3tNyeItSv6Hbv2tLu367mNbvUxTXRRM7xTMRMx0326T4kmctUU7kzEcmN3N0Ecj3nhz/dE4p/WtH+pjPB93pWk8e6Xh9hWtcF3bGbOqZubTk27tNFPgYpiu1O0zzc2/+zq/wz4nmiy47cTGc+Jubgjke2/Yi/hTyP1Ze/ntvH9c+OtQ/wAxc/mlu/YXxvpvAPGl3V9YsZl7Grw68eKcWimqvmqqomJ2qqpjb4M+NtmRxF2GZF+5eu8LcUTcuVTXVPhYjeZnef8A12ucOGZmmuZw8PHtn297Cf8A6V4p/wCLH/PeLZE25v3JsRNNqap5InvinfpumHJTVnucHsn2J/4Wrf8Akr3/AMXjbfuxHjLT+BOOKNZ1ezl3sWMe5Z5cWmmqverbbpVVTG3Tykc2bnGmYhg+LdTz6eK9appzcqKYzb0REXato/2k+d7J2XXrfal2SarwHqFymdb0qn3XpVy5PWaY7o3nxRMzRPkprjyPB9ezLeoa5qOZZiqm1kZNy9RFcbTEVVTMb+fqyXAPE+VwdxdpuuYW81YtyJuW4nbwtueldE+mmZ9E7T4lhKqc08ObBZFm7jX7li/bqt3rVU0V0VRtNNUTtMTHl3cG79sPEHDvFPGeRrXC+NnYtrMpivJtZduij/bd01U8tVXSY2mfPv5WjjUTmMggigAgCAqAqAIIqCAAKgCCKgCAIIICoAggAIICoIAgiyggCSqEgggCCACsiAIIEiIAqEoAgAAAAAAAAAAAAAAAAAAAAAAAAABCosALCArkIqKsCKNACKoiiqQiiqIoqiKiioCqqAqgIqiLAoqArkICqAiqICqAKKgCqgiqAKLugCiLuigAC7oCqIAquKgom5uKogCiAKIAogCiAKJubgAgmVEAVAAAEBNwF3QFQAAE3QRUBUAAAQQAEBAQQFQBBAAQQFQQBAEEAFRJAEEEEABAEVAEGRAVBJWUEAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAUSFAVFhGlIRRVEhRRUEVVQFVUBVAFURUUVAVVQFUBFUQFUAVVcVFURUUVAFEUUAFUQBVcVRVEUAAVdxAFEEVQ3NwAAyAAAAAAAAAAABkDc3AEAU3QVAAAEEVBAyqAqAAAIIqAIAgKgioACAgIACCAqCAIAggAIICoIAiACAIqAIIIsoIAisgAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAABAAoQCrCuKwiqQAqiQooqCKqoCqqAqgIqiKKKgKoAqiKiioCqAKogDkICqAiioAoiig53bVy1VEXaK6JmIqiKo23ie6XAXIqALuIIrkIBlRNwFAFAAAAyG4Bk3N3ZwMDM1G/4HT8TIyr22/g7Fua6tvLtDjm4eVgZFVjOxr2Nfp77d6iaKo9U9TBl8AAyABkAMAAAICKIKAggqAqAOdy1ctxTNyiqiKo5qeaNt48sBlwBBFQBAAAQVAQEAAEAQBBABUEAQCUEABBAVBAEEAQBFQkAQQQQAVEAEAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAFQBQBVVxVFVUBVAFFQRVVAVVQFUAVRBFVUBVEUVRAVQEFfpevSsTXezPS9D8FbjOytFt5GPO0RM126Lfj+VVT6pl+Z3u+ua773LPZXqFU7WIwvB3/0dVqxFX7t9/U1SxczOMPCqqZpqmmqJiqJ2mJjrD2nsG0uxhYGZrufapqnJv28DGiqO/eqOaY9cx82WodrvD1Wl8e36MS3NVnUZjIsRTG+81ztMR+1v08kw9A1G7b0LiHgDg7FqiYxLlGRk8vdVcneI/jNc+uCIxJXVvU8O95p2t000doutU0UxTTFyjaIjaPuKWM0PhPXtdteF0rS8nIs93hYp5aJ9FU7RLa+MNLp1rtuv6dcna3kZlqiuY7+Xkp5tvVu23tD07jrL1eMLhnDysPQsOmm3jU4l+m1FW0R8Kdqonv6RHmMZ4rFeIiHjWsaRqGi5c42q4d7Fv7bxTcp23jyxPdMeeHxwcLJ1DKoxsHHu5GRX0pt2qJqqn1Q9tztK1/VeynV7PGeLXGoab/5jEyLtVNVdVNMbzvMTO87RVEzPfvHkYbg3Ijg/smzuI8OiidWz7/uezdqp38HTE7fRVPnnbfuN1YucGl3+DuINGuYmXqmlZFjFm9RE3JiKop3qjv2mdvW2Pt45cbj+zVZoop5cW1VEcsbb81XiY7hTj/XLWv41Oq6hfz9PybsWsnHyaueiqiqdp2ie7bffpt3Mj9kD/fyj/J2/wCao4Y4GZ3oyxfaprGuatqeDPEemW9Ov27H+zt0RPwqZmfhbzM9N4naPEwmh8J67rtqbulaXk5Fnu8JFPLRM+SKp2iW7/ZC/wB6dL/V9H89bhXqPH/FenYFrRdOysDT7FqKKIwebHtXIjunmmY3jbaNt9uhMcVpqxTGGha3oWqaFeptavg38Suvfl8JT0q279p7p9TGvdNd0jXKexfUrfGM+E1DEvU3cau5ci7coo5qI61RvvPWuO+ekvCmaow1RXvQyGj6PqGs37tnS8W5k3bdE3a6aO+mmJiN/wCMMlpfBfEWq4EZun6Tk3sWfua4iI5vPTEzvPqbn9jxy++rU+f7j3BVv6OehrmrdonEOVqteRgajkYOLRVtj41irlt26I6U08sdJ2jbvXEYzKb1U1TENUy8a/h5FzHy7NyxftztXbuUzTVTPnie56Xxtbop7HeEK6aKYrquTvVEdZ6VOx2k10cT9nOgcWV2qKNR8JOLkTRG3N91G/76N4+U+PHH4GuDv0lXsqMYym9vY83n+iaDquu3qrekYF/Lqp+6m3T8Gn0z3R63Z1zhTXdBtRd1bTMjHszO3hJiKqN/JzRvG7Z+HNZ4wz+FbWicLadds49q5M15eFbqorrmfFVc32ievimJ6R4noHAeg8VRoeu4PGc3Lmn5GNMWqMnIi9XFW09YmJnaO6e/viNiKcrVcmnm8OxNE1LL0rI1LGw7t3Bxp2vXqesUT07/AN8Mc9K7D9StTrGfw/nTvhavj1Wppnu54ifbTNX8GvcPcK3svtCs8PZNMzNrKm3fnbb4FEzNU+uInb0wmPBrfxMxLD6rompaTZxbupYd3Gt5VPPZmvaOeNoneP3x+93NE4R1/W7HhtL0rJv2J7rvLy0T6Kp2iW8cW3rXGnbHiaVNW+n492nEiKZ2iaaN6rm3pmKo380M12gYHHudrdWPw/iZeHouJtbxaMS/TZiYiNubpVE+iPFGy7rPWTwjveO6tpedpGXVi6piXsW/HXku07bx5Y8seeH1xdD1PK0yrUcbCvXcOLsWJu0U7xzzMRFO3fv8KP3vYNc0vXNV7Jc/34YtVGq6ZX4bGv3Jpqqrt9N95pnyc0efaJdDgfVr2h9iWsajiU0TlWc6YtTXTFUUVVeCp5tp8cb7x54N3idZOODzTW+GtY0Kxj3tXwLuJbvzMW/CTG8zHf033jv8bHYWNezcuzi4tuq7kXq4ot0U99VU9IiHZ1bXNV1jl+2uo5eZFMzVTF67NcUzPftE9I9TpY9+7jX7d/Gu3LN63VFVFy3VNNVMx3TEx1iWXLGccXvHCuk8Q8LdmOTOkaXVb4iv5PwqaqIqrijeIidp6dI32ienWXjvFl/WMviHJq4h8JOrTNNN2mqmKZ3imIiNqekdNu56XOuat/4Gxn/bTO93e7uT3R7or8Jy83dzb77MX2P2qMzVNd4n1uq5nXNJxvdG96qa6pr2qmKt575im3MRv5Y8jc8cRDgpmac1S1W1wJxTdxPdNGh5s2tt+tG1Ux8mfhfwa5et3LN2u1eoqt3KJ5aqK42mmfJMS2rJ7ReKb+qTnRq+Taq5uamzbq2tUxv3cndMendsvazax9a4Y4d4us2aLOTm0+ByuSNoqriJ2n1TTXHo28jOI7nJvVRMRV3tHt8La5cnAi3peTXOfRNzG5ad/CUxETNUbeL4UdZ8rqa3pGfoed7j1XHqxsnlivkqmJnae6ekvXONuI8/QezXg6jSrs4+RlYVNNWRRHw6aIt0TNNM+LeZp32/FeO6hn5mpZHh9Qyr+Vf25fCX7k11beTeepMRBRVVVxl1t2/9i2lWszim5qObEe4dKsVZN2ao3jfaYp3/AI1fsvP3sGk6dmaJ2KZNzBxMi/qOu3Yp2s2prqps9Y6xEd00xV88pjiXJ4Y8XR7WrVnW+H+HuLsKzRaoyrfufIpojpTXEzMfxiuPVDzLFsXcrJtY+PRNy9dri3RRHfVVM7RH73r/AADpWo6v2ecQ8M6lgZdi5RHunCm/Zqoia+/liZj8amPnS804OiY4w0OJjaYz7H+pSsx3pROImPB9sbg7iHJ1LIwLGk5VeXj8vhqIp6W+aN43nujeJ373S1zQ9T0LJixq+FexLtUb0xcp6VR5p7p9T0ntk4s1XA4wydN0nMvYFi3Fu5dnGqm3VduTRT8KqqOs/B5Y27uj66hqV/irsMys7VqvD52mZlNui/VHwqvhURvP7Nzbz7GI5JFdXCZ73k+Dh5OoZVGNg493IyK+lNu1RNVU+qGwX+DuINGuYmXqmlZFjFm9RE3JiKop3qjv2mdvW3Tg3Ijg/smzuI8OiidWzr/uezdqp35KYnb6Kp887b9zXOFePtcta/jU6rqF/P0/JuxaycfJq56KqKp2naJ7tt9+m3cYiOa71U5wyHb3apo47t0WqKad8S30pjbrzVNXo4L4jr1KrAo0fKnLpoi5VRy/c0zMxEzPdG+098+Jtvbz+EOx/lbX81TPdunFWq6VruNpmk5VzCt149N+7csTyXLkzVVERNUddoin+MrMRmZlimqYimIeO5en5eJqVzT79iuM23c8FVZj4VXN3bdO+fQzlzgPim3ie6atDzfBbb7RRvVt8n7r+Dcey6unC0TibjXUInM1DEp5LFd6Zqnwkx1qmZ8czVTG/ftv5WqY/aLxVZ1SM6dYyblXNzTZrq3tTG/dyd0R6NkxHe1vVTOIapVE01TTVExVE7TE+Ju/aXrevavj6LTr+mWsCi3ZmrHminbwsTFO9XfO0dI6Mn22YGJXkaJxDgWotW9ZxvDV0R+PEUzvPnmK439D79t/3nwj+r49lBjGU3t6YloGh8P6trtyqjSNPyMvl+6qt0/Bp9NXdD0Psj4e1HRe0e1ja3gXMeuvEu1UxdpiYqjp1ie6fUyHaXrOVwLpGi8L8PXasOYxov5F+10rrmZmO/xbzFUz6vE+3YfxdqGra5c0vWsivNmizVexr16ea5bmNoqjmnrMTE+PyLERE4ZqqmaZnueP63ERrOfEdIjIufzS+vDmsXtB1rG1PFtWLt6xNU00X6ZqonemaesRMeXyvlrnx1qH+YufzS6LLk5w9x7O+0fUuJeLsLSs7TtIt49+Lk1VWbFUVRy0VVRtM1THfHkY3ibtW1fS+I9U0/H0zRarOLlXLNFVePXNU001TEb7Vx16Na7EfwlaV8m9/pVsFx7/AH44g/WF/wD1JazOHFuU72MN57HtVs6xxDr2karbteC1y3cuctNPSm51mqKd+74NVXzYeZ6rg3dM1PLwcmNr2NdqtV+mmdvofXQNTu6NrWDqOP8A2mNepuxH40RPWPXG8etvPbnp1qjiLD1vC2qw9Xx6b9Ncd01RERP76Zon1ynOGuVXm7fYnh4+DY17ijULdNeNp2NNFEVR0qrmOadvPtER+28xzcm5mZl/JvzE3b1yq5XMR31TO8+16lxhPvW7IdD0Kn4GZqtXuvJjx8vSrafPvNuP2ZeTLPglPGZkAZaBBQBBFQBBAEAFQQBBAEEAQAVEAEEEEAFQQBAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAACFQgFAFVUEVVQFUAUVBFVUBVEUVRFFFQRVAFUQBVQFV6p2v/ANyezv8AV8/6dh5U7eZqWdm2MazmZmTkWcanksW7t2qum1TtEbUxM/BjaI6R5ICYzMS964HpxOMeHOGdX1G5RF/hy7XTkTX46aaN6Zn91urfzVPOuH9Zr4g7ZMLVLm8e6M+KqInvpojpTHqpiIaXialnYeNkY+Jm5NixkRy3rdq7VTTdjbbaqInaY2me/wAr44uRexMi3fxb1yxftzzUXLdU01Uz5YmOsLlmKMZehcZ6pGi9tmRqNcTVRjZlq5XEd808lHNt59t2ydpOi8U5WsTrPCmbqGbo+dTTctxh5NU+DnaImIpie6dt94jxvGszKyM3JryMy/dyMiud67t2ua6qvF1messho/Ems6NRNGlanl4tues0W7kxTM+Xl7tzK7vLDctW4e4mwOCsjVuIddzMPnq8FRp+RfrqrvxPTbbm9PSY7ondleBrVHGHZdqPC1i7bo1bEve6ce3XO3PTvE+2ao828PL9T1XP1W9F7U83Jy7sd1V+5Ncx6N+58cTJv4eRRfxL12xfonem5armmqmfNMdYTK7szDe+FuzvWqdcsX9dw6tO0vEuReyb9+YinkpmJmI69Znu6O59kF/fyj/J2/5qmm6rxVrurY1GPqWq5eRYpmKooruTtvHdM+WfSx2oahmalkeH1HLyMu/tFPhL9yq5Vt5N567GYxiCInOZeq9t9WPTx9w/VmxE4sYtmbsT46PC1c38N2W7WcbjLL1yxHDnu+vRarFE2ftfXMUb+Pm5Z/dv0222eK6jqWdqd2m7qOZk5dyinkprv3arkxT37RMz3dZZDS+K9e0rG9zafq+bj4+20W6Ls8tPojxepd5NyYx7HrM6LnaJ2M8SWdZv+E1K9XRevW5ueEqtRM24ppqneeu0b+uHhrvVaxqdVjJsVajmTZyaue/bm/Vy3aunWqN9qp6R1nyOikzlumMZy9V+x2299mpc33PuCrf/AIlDBat2a6/a1Wq3pODXn6fdq58bKs1RNFduetMzO/Tpt3s39j1/efVf1fX/AD0NH03izX9Mwfcen6vmY+N4rdFyYin0eT1LwxGWeO9OG+9pngeGeAtC4Pi/Rd1Civ3Vlck7xTvzTt65rnbzU+d8+OPwNcHfpKvZU8vv3ruRervZFyu7drnequuqaqqp8szPe+1/Uc7IwrOHfzMm7iWetqxXdqqot/Jpmdo9SZaijGHtPEdOvZPZzwpHA3uj3F7niMqnBq2uc/LT38vX7rn328fe7XZToOt6dXqefxNevU5WRiVUWLGRemu7NETE1VzEzO0b8seXr6HiujcQavovN9qtRysSmqd6qbVyYpqnyzHdLlXxHrVeddzJ1bPjKu0eDruxkVxVVR+LMxPd5u5d6ObM25xh1dLzr2mali52NPLfx7tN2ifPTO79B6hOHpNWsdoWNycmZpdr3NE9/hq+nWPVb/8AueH8IcK6lxXmX8fS4sxVZt+ErqvV8tMRvEd+0+X+Etv7UNTxdN4d0Tg7TcujKpwKfCZd23VvTN3r8GJ9NVU7eLePHCU8IyV4qmIhp/B2sxo3F2m6pkzVVRavxXdnvmaZ6VT552mXpPaNoXFtzW7uqcNZmo5ukZu1217jyapijeOscsT3eOJjp1eMsvpHEutaNbm3peqZeNanr4O3dmKfTy926RPdLdVOZzDbtd4f4k03guvVOIddy8au9X4KjTr9+uqq7TO3f8LbyztMd0ep39H/AN33XP1hT/NZeb6lqedql/w2pZmRl3e6K71ya5j0b9yUajm0afXgUZmTTg3KuevHi7VFuqrp1mnfaZ6R180GU3ZmOLqgI5Hqk/7vtP6w/wDk6fYrqmFZ1HVdE1K5FrH1nH8BFdU7Rz7VREeuK6tvPtHjaD9sc77X+4PdmT7h5uf3N4WrwfN5eXfbd1V3uOWNzhMeLd8rsv4qs6tOFb02q9TzTFORTVHgqqfxt9+nonr5ma7WcnE0nh/QeD8S/Rfu6fT4XKronpFyYnp6d6qp28UTDTLXGXElrDjFt65qFNiI2imL9W8R5InviGCqqmqqaqpmapneZmesmY7iKapmJq7nqXar/cDgD/Jz/p2nljtZeo5uZj49jLzMm/Yx6eWzbu3aqqbUdI2piZ2iOkd3kdUmcytMbsYd/QNNu6zrWDp1j+0yb1NqJ2+5iZ6z6o3n1PV+0/jvVOG+ILWh8MZdOJiYGPbtV0xZor+FtvEb1Uz3U8sdPO8fwsvJwcmjJwsi9jZFG/Lds1zRVTvG07THWOkzDjlZF7LyLl/KvXL1+5PNXcuVTVVVPlmZ6yROISad6cy9K4Q7VOIquJtOo1rUov6dcvRbvUTYtURtV05t6aYnpMxPf4ny4n0T7RdtGFaop5cfJ1CxlWfk13ImY9VXNHqeau/l6zqeZk2MjL1HMv5FjabV27fqqqt7TvHLMzvHXr0XPim5ETmG2dtv4SdU+TZ/0qGY0D/d94k/WNH82O8zzszKz8mrIzsm9k5Fe3NdvVzXVO0bRvM9e5zt6jnW9Pu4FvMyaMG7Vz3Mam7VFuurp1mnfaZ6R+6DPHJu8Ijweo8D2qOMOy/UeF7F23Rq2Je9049uudueneJ9s1R5t4YThfs81qnW7F/XMOrTtMxLkXsm/fmIp5aZiZiOvWZ7ujRMTJv4eRRfxL12xfonem5armmqmfNMdYZXVeKtd1bGox9S1XLyLFMxVFFdydt47pnyz6TMd5uzGcd7de3n8IeP/lbX81R9kN/fnG/yNv8AnuPOs/UM3UciMjUMzIyr8RFMXL92quqIjujeZ3NR1DN1O/F/UszIy70U8sXL92q5VEeTeZ7uskzzSKcY9j0fshysTU9F1/hHMv0WLmpW+fGrrnpNzbbbzz0pnbx7SwmP2X8V3dWjCr02q1TzbVZFVVPgop/G5t+vojr5mlU1TTVFVMzFUTvEx3xLO3eM+JLuH7lua5qFViY2mJv1bzHkme+YMx3kxMTmltXbRqmFXl6RoGmXYvY+i4/gKrlM7xNe1MTHpiKI388zHidvtw+8+Ef1fHsoeVu1nalnahTZjPzMnJizTyWovXaq+SnyU7z0j0GeZFGMex69x9o2T2g6DovEvDtEZl+jHjHyseiqOeiqOvdPkmavVMTDtdivB2doWtValr1v3HevWqrGLjXJjwlfdVVVt4oiI26+X0b+O6PrWp6LdquaVn5OJVV914K5NMVemO6fW++TxNrmTqVOoXdWzpzaaeSm9Teqpqpp8cRMT0jzQuYzlmaZxu9zq658dah/mLn80ui5XK6rldVdyqaq6p3qqqneZnyy4suRvfYj+ErSvk3v9KtguPf78cQf5+//AKksRg5uVgZNGTg5N7GyKN+W7ZrmiqneNp2mOvdL55F67k37l7IuV3b1yqa67ldU1VVVT1mZme+Vzwwzj+rLg9q4KwqOPuzzTtLv1RVk6NqFvn3nrOPM9Y+bNUfsQ8Ud3TNW1HSqrlWmZ+XhVXIiK5x71Vvm27t+WY3InCVRmG0dsOt/bvjrOm3VvjYf/lLW3dtR91/901erZpS1VTVVNVUzNUzvMz3zLiTxI4RhUAAQEAAEAQBFQ3AEEAQQBABUEAQQBEAVBCQQAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAhUIBVQFVUEVVQFUSFFAEVRFFURRVEBVAQURRRUBVEUUVAFEVFABVEAUAUVAFEAchAVRBBRFAAFyAAAAAAAAAAAAAgiiAKIKAgIqAAAAICAAAIIqAqAICoAgCCAAgJuKAIIAggAIAioACCAIICoJICAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAEKhAKAKquKoqkAKoiigCKoiiqIAqoCqIooqCKoigKgKoiiioAoiigCAqAqjtaTRTc1XDouUxVRVeopqpnumJqjo2vtj0/E0zjzMxdOxrWNj027UxbtUxTTEzREz0gwm9xw0ofaxi5GRbu12LF27RZp57lVFE1RRT5ZmO6PS+IoPQe1zTMHTa+HftfiWcbw2m0XLngqIp56p8c+WXnxMYKZzGRXoHB+mYOT2ZcXZuRiWbmXjza8Deqoiare8xvtPidfsa07D1TjnHxtRxrOVjzZuTNu7TFVMzFPTpK4Texn2NHH31CmmjUMmiiIpppu1RER4o3ddGsqN/wBM0zBudiur6jXiWas+3qVNujImiOemna10ifJ1n97z8mMJFWVEZe3w9qFWjRqk0WLeJVTVXR4TIt0V3KaZ2qmmiZ5qoienSBcsSN/0DTMG92PcTahdxLNedYyrVNq/VRE10RNduJiJ8XfP73n5MJFWVEBVEAyogAD0DWdMwbXYzoOo28SzTnXs6u3cvxREV1UxN3pM+TpH7iISasPPwBQHbv6bmY+m4uoXseujDyZqps3Z7q5pnarb0SJl1BAFQAABAEBUBUAQFQBAEBUAQBN1RUAQEBAEAAEARUABBBBFQFQQBAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAABUAUAVRFRVEUVRCBVAAVBFVUBVEUVRAVQEBUBVEUBUBVEBVABX1xa7VvKs15FvwtmmuJrtxO3NTv1jfxbw+L641N2vJtU40VTfmuItxT3zVv028+4MrF/CyeLLF7S8ScLCrybc2sebk3JojeOnNPWWz9uv4R879Fa/kh3+3C/RjdouFfiKZvWsWxXeiPHXFVU+zlbDx5wFncc65Gv8N5un38HKsW5ia7sxMTEbbdInyR694axzhje5TLVeDOAOI9S0KvMw9Rx9NxdRpm1RavXZpnKp69NoienSe/07bNE1XT8rSdSyMDPtTayrFc0XKJnfafT44879F3OEsfJ07g61xBqmPhZ+iTTT4KzejlvRTttETO0xPwKZ328seSWr8edmfEPE/Fuoatj3dMt4t+qmLfNeq35KaYpiZ2p79o3Jp4JTc48Wvdt39pwt+qrbXdQ1ei7pmTf96+LjY+ZZt49nJptTFNFdE1c1VFW201Vd0/Jep9ofAuRxdOlTw7qOn5E6dY9xX4qvd007fixPXv3ie7oatwJfz+zzSuFcPU9Or1nTbvui9bm702rmuZjpG8fddJmOuxMTkiqIiGncDfgj429Nr2w6vYP+ETG/QXf5W98OcC39H4K1vh7UtS061qurzvj24u9J5IiY74iZ69+0TtDp8BcC5vAes3eIOJM3As4WNj1/wBndmZqmY226xHn9M7QYngTVGJeL6p8Z5f6av8Aml1t3PJuzfyLt2Y2m5XNW3k3ndk+FeH8zibV6NN06bMZFdNVcTdqmmnaI3nrESw5c4hu2kfgC1v9a0+yy13hjgLX+I8ecnBxItYcf/mMirwdE+iZ6z6Yh7VwN2e3MLgrI0LiXwVyi7nxlzRYrmYrpiKNqZmYjvmjr5mC474Q4t4kzKac7O0nTNDtTtZxoyKoot0x3TMcsRVVt6o8Wze64or4zEPKeK+D9Z4WmzOrY0U2b39net1xXRVPk3junzS79euzkcFY2JVw5byKMOivHjU7vPV4Oa6pq2iY2iJjm6RMz3+d6dqXC+Nr3Z5icM8Ka3g6lfwMqLl27dvd3Srfl5d9o3q6eLaJ6zLXOJ9M95PZRe0DUsvGu6pqGdF/wVmrm5aY5evWInb4Eddu+oxhYrzwnmx/DX4DOLf83Z/ntPO8PEyM2/FnDx72RemN4otUTXVt6IeldmNq1r/A3EvC1vKsY+oZVdu/Yi9VtFfLNM7fvojf0ti4A4Iu8Ba1XrfFOp6djY9u1Nu3FN2fhVVbR44jujfu3TGcLvbuXieNiZOVkxj4uPevZE77WrdE1VdO/pHVleE+Gc7ifW50rCrs2MqKKq590TVTEcvfE7RM7+p7Dw3wTb4J4ozuKNX1PEp0i3zzjVU1TNVXhJ2jfpt3Tt0md300fhe3wVxXrPF2fqGLOi1WrlzGmmveuubk80U+SZ74jaZ33gikm54PAqbNyvIizboquXZq5Ipojeap322iGQ1fh/V9GtWruq6bl4lu79xVetTTEz5PT5u9sfY9qenadx7jZWsV27Vuqiumi7c6U27lUdJmfF443871HVNP1yvgbi+OKtSwtTwqrM5GFeszE8tVO8x3RG3WKNo6+MinMLVXMTh+dxG18H8L2Nb0PiLU8rIu2relY8XaaLdMTNyqYqmInfuj4P8AFmIy1M4ao9M178A3Df6xue288ze8e8nO1nse4e0ezdsY+p03ZzKbWRVNPNTVNfTu3iYi5TPc1TDNc4xlonZxwjreby8Q6fn4mlY2JcmKMzKmNubunamYmJ79uvTqx3H3COrcOZVvL1O9j5dnOqquW8rHq3ouTPWem0bd+/k8j0vhjTfeBo2qYPHWp6Xe0fIjenT6Jm7crr6daaZiJiJ2jxd8RPTbr8uNuG9R7QsrFyOGdX0m/olizEY+NTXNubHSN+amInaem3XbaIiNo8d3eDG//V7HikYeVOHOXGNenEirkm9FueSKvJzd2/mbVqWoadm6Hnzh8P59vCoi1RiXJyrtyzh3N97k9fg717x0nuenYnBtmjs/vcE16vge+G9XObFqLm8U1RVT0npvttG3d5Z2nZ9NP4Ox8LgXJ4GytUxade1CKs6mmmqeWKqaqNo6xvt8GPFv91MR0N1Zrh4zHDObPCE8R+Fx/cMZHubk5qvCc3l22229bB0U1V1RTRE1VTO0REbzMvfqeC6LfZz7zsnVdPtcQXLnu2izN7pM83SPLtt0327/AEPh2b9m2Zwvr/2z169ptddFuaMS3FyZ5r0909YjujeOm89fMbp1kcXiufpGpadaouahp+Zi26+lNV+xVRFXomY6ui/Ql+nif3lcXR2iTje5Zx5qxJ3t/wBptVyxTy/+7k2367vz0kxhaasgCNAgCoAgCCKgAACAgobggioAggCACoCAAAggggAqCAIAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAKgCgCqIIrkIoG6oCqAKAIqiAqqgCm6KKohuKoAC7oIqiAKG4KzfCWh2tf1K5jX9UwtLt27U3Zv5dcU0TtNMbRv4/hb+qW96d7yOBL1ObOdVxLrdr4VmixTFNi3V4qt+sbx5d528kPKRYnCTGWR4g1fK13WcrU8+qKsjIr5qtukRHdER5oiIj1MegiqIouQABUAUQBRAVRBBRAH0qu3KqKaKq6pop7qZnpHoKr1yq1RbquVzbo3mmmap2p379ofMUb9oXAenZ2k42fqPF2kafTeo55s1VxVco800zVHV2+Kde4f0XhOvhrg29cyvdVcV5+dXTNM3YjupjeI6b+Tpt5d5l5sLlnGeatm4F4uv8KZuRXTjWszBy7fgsrFu/c3aevmnr1nxTG0z0awJyWePCXplHGnBunXpy9I4Ko93TO8Tk5E126J8sUzvH7ohpvFfEuo8UarVn6rdiqvblot09KLVP4tMeKP4sKLlIiIAEVaaqqKoqomaao6xMTtMOU3bk3PCTXVNzffmmeu/pcEBzu3K7tyq5drqrrqneaqp3mfW4xO07wgI7eTqObl2aLOVmZN61RO9NFy7VVTT6ImejqAABuAICKgAAKgJuAACAgICAAAgAqCbgIAggCAAKggCAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAKIoCoCqqCKpuAqiG4qgAAIqiKKKgCiKKKgCibqKAIC7oCqIAoi7gBuC5AAAAUQBRAFEAUQBRAAAAAADcMgboIogC7oAAAgCbqKm4CG4gCiAgIAACACoCAG4AggCG6AqAIIqAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAACiAKAKu4giuQgCqgKoiigAACKogCgCioCqboA5DioKIbiqIoAAACKABldzdAF3N0AXc3QBdzdAF3N0AAAyABkAEARRRNwFQBDcQBUAQDcAN0BAAABUAQFQBAQEBAABUBAQAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAVAFEUBUBVVxXdFURRRUAUQ3FUAAAUVBBRAVQNwAAyKgKogC7m6ALuIA5CAZUQDKiAuVEBMqIBlU3QBdzdAFEAVAAAEyBuAG6AKgCZAFAAQE3AXdAEAQQBAVAVAEEVAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAVAFE3UUXdAFEVFUQBTcBVEAUTdRQAAAUAQUQDK7m6AKICqIoAAAAAAAAAAAICiALuboCKgBkAAAUABAEBRAQAAEBAEBd0BUANwEAQAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA3VAFE3UAAVdxBFVUNwUQFUAMm6oAogKom5uCgBkAAAAAMAAYUAMAAYAAwAAgAAAGQN03BRAFTcBDcAMggIqG4AboAAKgCCKboAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAKgCiG4KAKAGBdxBFURdwUTcBRAFAFAAybm4Abm4Abm4Au5ugBubgBubgBubgAAGQEBRARRDcAN0BTdAABUAABNwRUAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAADdd0AUQBRN1AAFAAU3QMC7m6AKIIuVEAyogGVEAyogGVEAyogC7m6Cou5ugAAAAACbiKJuAqbgAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAABuu6ALuIAogCiAKJubgom5uCibm4KJubgom5uCiAKIApugC7puAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAP/9k=";
