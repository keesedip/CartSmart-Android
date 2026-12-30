"use strict";

const http = require("http");

const PORT = Number(process.env.PORT || 8080);
const RELEASES_URL = "https://github.com/keesedip/CartSmart-Android/releases/latest";
const ANDROID_PACKAGE = "com.keesedip.cartsmart";
const RELEASE_CERT_SHA256 =
  "4F:54:0A:B9:80:4F:B5:7A:49:9C:81:01:47:87:E1:84:E4:C8:AF:2F:E8:35:06:DC:E8:E9:69:7D:A8:29:CC:4D";

const ASSET_LINKS_JSON = JSON.stringify(
  [
    {
      relation: ["delegate_permission/common.handle_all_urls"],
      target: {
        namespace: "android_app",
        package_name: ANDROID_PACKAGE,
        sha256_cert_fingerprints: [RELEASE_CERT_SHA256],
      },
    },
  ],
  null,
  2
);

const ROOM_REGEX = /^[A-Za-z0-9_]{8,32}$/;
const SECRET_REGEX = /^[A-Za-z0-9_]{16,64}$/;

function escapeHtml(value) {
  return String(value)
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}

function parseInvite(urlObj) {
  const pathname = urlObj.pathname.replace(/\/+$/, "");

  // Short path: /j/ROOMID-SECRET (or /j/CS-ROOMID-SECRET)
  if (pathname.startsWith("/j/")) {
    let token = decodeURIComponent(pathname.slice(3)).trim();
    if (token.toUpperCase().startsWith("CS-")) {
      token = token.slice(3);
    }
    const dash = token.indexOf("-");
    if (dash > 0) {
      const r = token.slice(0, dash).trim();
      const s = token.slice(dash + 1).trim();
      if (ROOM_REGEX.test(r) && SECRET_REGEX.test(s)) {
        return { roomId: r, secret: s };
      }
    }
    return null;
  }

  // Fallback query format: /join?r=...&s=...
  if (pathname === "/join") {
    const r = (urlObj.searchParams.get("r") || "").trim();
    const s = (urlObj.searchParams.get("s") || "").trim();
    if (ROOM_REGEX.test(r) && SECRET_REGEX.test(s)) {
      return { roomId: r, secret: s };
    }
  }

  return null;
}

function renderInvitePage(invite) {
  const valid = invite !== null;
  const r = valid ? invite.roomId : "";
  const s = valid ? invite.secret : "";
  const code = valid ? `CS-${r}-${s}` : "";
  const customSchemeUrl = valid
    ? `cartsmart://join?r=${encodeURIComponent(r)}&s=${encodeURIComponent(s)}`
    : RELEASES_URL;
  const androidIntentUrl = valid
    ? `intent://join?r=${encodeURIComponent(r)}&s=${encodeURIComponent(s)}` +
      `#Intent;scheme=cartsmart;package=${ANDROID_PACKAGE};S.browser_fallback_url=${encodeURIComponent(RELEASES_URL)};end`
    : RELEASES_URL;

  return `<!DOCTYPE html>
<html lang="de">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <meta name="referrer" content="no-referrer" />
  <meta name="theme-color" content="#1fa368" />
  <title>CartSmart – Gemeinsame Einkaufsliste</title>
  <style>
    :root {
      --bg1: #e6f1ec;
      --bg2: #f0f5f6;
      --card: rgba(255, 255, 255, 0.80);
      --border: rgba(255, 255, 255, 0.94);
      --text: #131b17;
      --muted: #53635c;
      --emerald: #1fa368;
      --emerald-deep: #198754;
      --code-bg: rgba(19, 27, 23, 0.06);
    }
    @media (prefers-color-scheme: dark) {
      :root {
        --bg1: #0a1014;
        --bg2: #0e171d;
        --card: rgba(23, 34, 41, 0.84);
        --border: rgba(255, 255, 255, 0.14);
        --text: #edf4f1;
        --muted: #a9bac3;
        --code-bg: rgba(255, 255, 255, 0.08);
      }
    }
    * { box-sizing: border-box; }
    body {
      margin: 0;
      min-height: 100vh;
      display: flex;
      align-items: center;
      justify-content: center;
      padding: 20px;
      font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
      color: var(--text);
      background:
        radial-gradient(circle at 88% 8%, rgba(31, 163, 104, 0.24), transparent 52%),
        radial-gradient(circle at 12% 88%, rgba(47, 163, 168, 0.20), transparent 52%),
        linear-gradient(155deg, var(--bg1), var(--bg2));
    }
    .card {
      width: 100%;
      max-width: 420px;
      padding: 28px 22px;
      border-radius: 26px;
      background: var(--card);
      border: 1px solid var(--border);
      backdrop-filter: blur(18px);
      -webkit-backdrop-filter: blur(18px);
      box-shadow: 0 14px 40px rgba(0, 0, 0, 0.12);
      text-align: center;
    }
    .icon {
      width: 64px;
      height: 64px;
      margin: 0 auto 14px;
      border-radius: 18px;
      display: flex;
      align-items: center;
      justify-content: center;
      font-size: 34px;
      background: linear-gradient(135deg, rgba(31, 163, 104, 0.22), rgba(25, 135, 84, 0.08));
      border: 1px solid rgba(31, 163, 104, 0.35);
    }
    h1 {
      margin: 0 0 8px;
      font-size: 1.35rem;
      font-weight: 800;
      letter-spacing: -0.02em;
    }
    p {
      margin: 0 0 18px;
      font-size: 0.94rem;
      line-height: 1.45;
      color: var(--muted);
    }
    .btn {
      display: block;
      width: 100%;
      padding: 14px 18px;
      border-radius: 16px;
      border: none;
      font-size: 1rem;
      font-weight: 700;
      text-decoration: none;
      cursor: pointer;
    }
    .btn-primary {
      background: linear-gradient(90deg, var(--emerald), var(--emerald-deep));
      color: #ffffff;
      box-shadow: 0 6px 18px rgba(31, 163, 104, 0.32);
      margin-bottom: 12px;
    }
    .btn-secondary {
      background: var(--code-bg);
      color: var(--text);
      border: 1px solid var(--border);
      font-size: 0.92rem;
      margin-bottom: 12px;
    }
    .code-box {
      padding: 11px 12px;
      border-radius: 14px;
      background: var(--code-bg);
      font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
      font-size: 0.85rem;
      font-weight: 700;
      word-break: break-all;
      margin-bottom: 12px;
      user-select: all;
    }
    .download {
      display: inline-block;
      margin-top: 6px;
      font-size: 0.86rem;
      color: var(--emerald);
      font-weight: 600;
      text-decoration: none;
    }
    .status {
      font-size: 0.82rem;
      color: var(--emerald);
      min-height: 1.2em;
      margin-bottom: 6px;
      font-weight: 600;
    }
    .error { color: #db4437; }
  </style>
</head>
<body>
  <main class="card">
    <div class="icon">🛒</div>
    <h1>CartSmart Live-Liste</h1>
    ${
      valid
        ? `<p>Tippe unten auf den Button, um der gemeinsamen Einkaufsliste direkt in CartSmart beizutreten.</p>
    <a id="open-app-btn" class="btn btn-primary" href="${escapeHtml(androidIntentUrl)}">In CartSmart öffnen</a>
    <div class="code-box">${escapeHtml(code)}</div>
    <button id="copy-btn" class="btn btn-secondary" type="button">Einladungscode kopieren</button>
    <div id="copy-status" class="status"></div>
    <a class="download" href="${RELEASES_URL}">CartSmart noch nicht installiert? APK herunterladen →</a>
    <script>
      (function () {
        var isAndroid = /Android/i.test(navigator.userAgent);
        var openBtn = document.getElementById("open-app-btn");
        if (!isAndroid) openBtn.href = ${JSON.stringify(customSchemeUrl)};
        document.getElementById("copy-btn").addEventListener("click", function () {
          var status = document.getElementById("copy-status");
          if (navigator.clipboard && navigator.clipboard.writeText) {
            navigator.clipboard.writeText(${JSON.stringify(code)}).then(function () {
              status.textContent = "✓ Code kopiert – in CartSmart unter Teilen → Beitreten einfügen";
            }).catch(function () {
              status.textContent = "Bitte den Code oben markieren und kopieren.";
            });
          } else {
            status.textContent = "Bitte den Code oben markieren und kopieren.";
          }
        });
        if (isAndroid) {
          setTimeout(function () { window.location.href = ${JSON.stringify(customSchemeUrl)}; }, 120);
        }
      })();
    </script>`
        : `<p class="error">Dieser Einladungslink ist leider unvollständig oder ungültig.</p>
    <a class="btn btn-primary" href="${RELEASES_URL}">CartSmart Android herunterladen</a>`
    }
  </main>
</body>
</html>`;
}

const server = http.createServer((req, res) => {
  const urlObj = new URL(req.url || "/", `http://${req.headers.host || "localhost"}`);
  const path = urlObj.pathname;

  if (path === "/healthz") {
    res.writeHead(200, { "Content-Type": "text/plain; charset=utf-8" });
    res.end("ok");
    return;
  }

  if (path === "/.well-known/assetlinks.json") {
    res.writeHead(200, {
      "Content-Type": "application/json; charset=utf-8",
      "Cache-Control": "public, max-age=3600",
    });
    res.end(ASSET_LINKS_JSON);
    return;
  }

  if (path.startsWith("/j/") || path === "/join" || path === "/join/") {
    const invite = parseInvite(urlObj);
    res.writeHead(invite ? 200 : 400, {
      "Content-Type": "text/html; charset=utf-8",
      "Referrer-Policy": "no-referrer",
      "Cache-Control": "no-store",
    });
    res.end(renderInvitePage(invite));
    return;
  }

  res.writeHead(302, { Location: RELEASES_URL });
  res.end();
});

server.listen(PORT, "0.0.0.0", () => {
  console.log(`cartsmart-link listening on port ${PORT}`);
});
