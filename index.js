import app from "./worker.js";
import { TV_HTML, TV_CSS } from "./tv.js";

// Best-effort limits per visitor (per Worker instance). They stop a script
// from filling the free KV write quota with fake devices.
const seen = new Map();
function limited(key, max, ms) {
  const now = Date.now();
  if (seen.size > 5000) seen.clear();
  const recent = (seen.get(key) || []).filter((t) => now - t < ms);
  if (recent.length >= max) return true;
  recent.push(now);
  seen.set(key, recent);
  return false;
}

const reply = (msg, status) =>
  new Response(JSON.stringify({ error: msg }), {
    status,
    headers: { "content-type": "application/json; charset=utf-8" },
  });
const tooMany = () => reply("Too many requests, try again later", 429);

function normMac(m) {
  const c = String(m || "").toUpperCase().replace(/[^0-9A-F]/g, "");
  return c.length === 12 ? c.match(/../g).join(":") : "";
}

const MAX_NEW_DEVICES_PER_IP_PER_DAY = 15;

async function handle(req, env, ctx) {
  const url = new URL(req.url);
  const path = url.pathname;
  const ip = req.headers.get("cf-connecting-ip") || "?";
  let mac = "";
  let isNew = false;

  if (req.method === "POST") {
    if (path === "/api/chat") {
      // one shared ceiling for the free AI quota, on top of the per-visitor limit
      if (limited("chat:all", 200, 3600000)) return tooMany();
    } else {
      if (limited("all:" + ip, 120, 60000)) return tooMany();
      if (path === "/api/register" && limited("reg:" + ip, 30, 600000)) return tooMany();
      if (path.startsWith("/api/admin/") && limited("adm:" + ip, 10, 600000)) return tooMany();
    }

    if (path === "/api/register") {
      const b = await req.clone().json().catch(() => null);
      mac = normMac(b && b.mac);
      if (mac) {
        // the 6 digit key can not be guessed: 5 wrong keys lock this device for 15 minutes
        const fails = parseInt((await env.DB.get("fail:" + mac)) || "0");
        if (fails >= 5) return reply("Too many attempts, try again in 15 minutes", 429);
        isNew = !(await env.DB.get("dev:" + mac));
        if (isNew) {
          const n = parseInt((await env.DB.get("nd:" + ip)) || "0");
          if (n >= MAX_NEW_DEVICES_PER_IP_PER_DAY) return reply("Too many new devices from this network today", 429);
        }
      }
    }
  }

  const res = await app.fetch(req, env, ctx);

  if (mac && path === "/api/register") {
    if (res.status === 409) {
      const fails = parseInt((await env.DB.get("fail:" + mac)) || "0");
      await env.DB.put("fail:" + mac, String(fails + 1), { expirationTtl: 900 });
    } else if (res.status === 200 && isNew) {
      const n = parseInt((await env.DB.get("nd:" + ip)) || "0");
      await env.DB.put("nd:" + ip, String(n + 1), { expirationTtl: 86400 });
    }
  }

  // An expired device gets no playlists from the server, so removing the check in the app gains nothing.
  if (req.method === "POST" && res.status === 200 && (path === "/api/register" || path === "/api/sync")) {
    const text = await res.text();
    const h = new Headers(res.headers);
    h.delete("content-length");
    try {
      const o = JSON.parse(text);
      if (o && o.status === "expired") o.playlists = [];
      return new Response(JSON.stringify(o), { status: 200, headers: h });
    } catch (e) {
      return new Response(text, { status: 200, headers: h });
    }
  }

  // Home page: fill the empty tiles of the player preview.
  if (req.method === "GET" && path === "/") {
    const html = await res.text();
    const out = html
      .replace(/<div class="tv">[\s\S]*?<\/div><\/div>/, TV_HTML)
      .replace("</head>", TV_CSS + "</head>");
    const h = new Headers(res.headers);
    h.delete("content-length");
    return new Response(out, { status: res.status, headers: h });
  }
  return res;
}

// Security headers on every answer.
function secure(res) {
  const h = new Headers(res.headers);
  h.set("x-content-type-options", "nosniff");
  h.set("x-frame-options", "DENY");
  h.set("referrer-policy", "no-referrer");
  h.set("strict-transport-security", "max-age=31536000");
  h.set("permissions-policy", "camera=(), microphone=(), geolocation=()");
  return new Response(res.body, { status: res.status, statusText: res.statusText, headers: h });
}

export default {
  async fetch(req, env, ctx) {
    return secure(await handle(req, env, ctx));
  },
};
