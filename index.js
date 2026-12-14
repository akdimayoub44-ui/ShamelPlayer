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

const tooMany = () =>
  new Response(JSON.stringify({ error: "Too many requests, try again later" }), {
    status: 429,
    headers: { "content-type": "application/json; charset=utf-8" },
  });

export default {
  async fetch(req, env, ctx) {
    const url = new URL(req.url);
    if (req.method === "POST") {
      const ip = req.headers.get("cf-connecting-ip") || "?";
      if (url.pathname !== "/api/chat") {
        if (limited("all:" + ip, 120, 60000)) return tooMany();
        if (url.pathname === "/api/register" && limited("reg:" + ip, 30, 600000)) return tooMany();
      }
    }
    const res = await app.fetch(req, env, ctx);
    // An expired device gets no playlists from the server, so removing the check in the app gains nothing.
    if (req.method === "POST" && res.status === 200 && (url.pathname === "/api/register" || url.pathname === "/api/sync")) {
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
    if (req.method === "GET" && url.pathname === "/") {
      const html = await res.text();
      const out = html
        .replace(/<div class="tv">[\s\S]*?<\/div><\/div>/, TV_HTML)
        .replace("</head>", TV_CSS + "</head>");
      const h = new Headers(res.headers);
      h.delete("content-length");
      return new Response(out, { status: res.status, headers: h });
    }
    return res;
  },
};
