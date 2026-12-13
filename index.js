import app from "./worker.js";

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
    if (req.method === "POST") {
      const ip = req.headers.get("cf-connecting-ip") || "?";
      const path = new URL(req.url).pathname;
      if (path !== "/api/chat") {
        if (limited("all:" + ip, 120, 60000)) return tooMany();
        if (path === "/api/register" && limited("reg:" + ip, 30, 600000)) return tooMany();
      }
    }
    return app.fetch(req, env, ctx);
  },
};
