package com.example.workspace

object PcWorkspaceHtml {
  val HTML: String = """
<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="utf-8" />
<meta name="viewport" content="width=device-width,initial-scale=1" />
<title>Veil · PC Workspace</title>
<style>
  :root {
    --bg: #0f1018; --surface: #171926; --surface2: #1f2233;
    --border: rgba(255,255,255,0.09); --text: #f3f4f8; --muted: #9aa0b4;
    --accent: #7c6df6; --accent-soft: rgba(124,109,246,0.16);
    --green: #22c55e; --danger: #f87171;
  }
  * { box-sizing: border-box; margin: 0; padding: 0; }
  body {
    background: var(--bg); color: var(--text);
    font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
    min-height: 100vh; display: flex; flex-direction: column;
  }
  .gate {
    position: fixed; inset: 0; background: rgba(12,13,20,0.96);
    display: flex; align-items: center; justify-content: center; z-index: 50; padding: 20px;
  }
  .gate.hidden { display: none; }
  .gate-card {
    width: 100%; max-width: 390px; background: var(--surface);
    border: 1px solid var(--border); border-radius: 22px; padding: 28px;
    box-shadow: 0 20px 60px rgba(0,0,0,0.5);
  }
  .badge {
    display: inline-flex; align-items: center; gap: 7px; font-size: 12px;
    font-weight: 600; color: var(--accent); background: var(--accent-soft);
    padding: 5px 11px; border-radius: 99px; margin-bottom: 14px;
  }
  .dot { width: 8px; height: 8px; border-radius: 50%; background: var(--green); }
  .dot.warn { background: #f59e0b; }
  .conn-tag { font-size: 11px; font-weight: 600; color: var(--muted); background: var(--bg); padding: 3px 8px; border-radius: 99px; border: 1px solid var(--border); }
  h1 { font-size: 21px; font-weight: 700; margin-bottom: 6px; }
  p.sub { font-size: 13px; color: var(--muted); line-height: 1.5; margin-bottom: 18px; }
  input[type="text"], textarea {
    width: 100%; background: var(--bg); color: var(--text);
    border: 1px solid var(--border); border-radius: 13px; padding: 12px 14px;
    font: inherit; outline: none; transition: border-color .15s;
  }
  input[type="text"]:focus, textarea:focus { border-color: var(--accent); }
  .pass-input { text-transform: uppercase; letter-spacing: 2px; font-weight: 700; text-align: center; font-size: 17px; }
  .btn {
    display: inline-flex; align-items: center; justify-content: center; gap: 6px;
    border: 1px solid var(--border); background: var(--surface2); color: var(--text);
    border-radius: 11px; padding: 8px 13px; font-size: 12.5px; font-weight: 600;
    cursor: pointer; transition: opacity .15s, border-color .15s; text-decoration: none;
  }
  .btn:hover { border-color: rgba(255,255,255,0.22); }
  .btn.primary { background: var(--accent); border-color: transparent; color: #fff; }
  .btn.danger { color: var(--danger); border-color: rgba(248,113,113,0.28); background: rgba(248,113,113,0.1); }
  .btn.full { width: 100%; padding: 12px; font-size: 14px; margin-top: 12px; border-radius: 13px; }
  .btn.sm { padding: 5px 10px; font-size: 11.5px; border-radius: 9px; }
  .err { color: var(--danger); font-size: 12.5px; margin-top: 10px; min-height: 18px; }
  header {
    display: flex; align-items: center; justify-content: space-between; gap: 12px;
    padding: 14px 22px; border-bottom: 1px solid var(--border); background: var(--surface);
    position: sticky; top: 0; z-index: 10; flex-wrap: wrap;
  }
  .brand { display: flex; align-items: center; gap: 10px; font-weight: 700; font-size: 15.5px; }
  .head-right { display: flex; align-items: center; gap: 8px; }
  .tabs { display: flex; gap: 6px; background: var(--bg); padding: 4px; border-radius: 13px; }
  .tab {
    border: none; background: transparent; color: var(--muted); padding: 7px 14px;
    border-radius: 10px; font-size: 13px; font-weight: 600; cursor: pointer;
  }
  .tab.active { background: var(--accent-soft); color: var(--accent); }
  main { flex: 1; width: 100%; max-width: 860px; margin: 0 auto; padding: 18px 18px 120px; }
  .banner {
    font-size: 12px; color: var(--muted); background: var(--surface);
    border: 1px solid var(--border); border-radius: 12px; padding: 9px 13px; margin-bottom: 14px;
    display: flex; align-items: center; justify-content: space-between; gap: 10px;
  }
  .stream-list, .notes-grid { display: flex; flex-direction: column; gap: 11px; }
  .bubble {
    background: var(--surface); border: 1px solid var(--border);
    border-radius: 16px; padding: 13px 15px; position: relative;
  }
  .bubble.pc { border-color: rgba(124,109,246,0.38); }
  .bubble-head {
    display: flex; align-items: center; justify-content: space-between; gap: 8px; margin-bottom: 8px;
  }
  .meta { font-size: 11.5px; color: var(--muted); display: flex; align-items: center; gap: 7px; }
  .pill { font-size: 10.5px; font-weight: 700; padding: 2px 8px; border-radius: 99px; background: var(--accent-soft); color: var(--accent); }
  .actions { display: flex; align-items: center; gap: 6px; position: relative; flex-wrap: wrap; }
  .msg-text { white-space: pre-wrap; word-break: break-word; font-size: 14px; line-height: 1.52; }
  .msg-img { max-width: 100%; max-height: 440px; border-radius: 12px; display: block; margin-top: 4px; background: var(--bg); object-fit: contain; }
  .menu {
    position: absolute; right: 0; top: 32px; background: var(--surface2);
    border: 1px solid var(--border); border-radius: 12px; padding: 5px;
    min-width: 140px; box-shadow: 0 12px 30px rgba(0,0,0,0.45); z-index: 20; display: none;
  }
  .menu.open { display: block; }
  .menu button {
    width: 100%; text-align: left; background: none; border: none; color: var(--text);
    padding: 8px 10px; border-radius: 8px; font-size: 12.5px; cursor: pointer;
  }
  .menu button:hover { background: rgba(255,255,255,0.07); }
  .menu button.danger { color: var(--danger); }
  .composer-wrap {
    position: fixed; left: 0; right: 0; bottom: 0; background: rgba(15,16,24,0.94);
    border-top: 1px solid var(--border); padding: 12px 16px; backdrop-filter: blur(10px);
  }
  .composer {
    max-width: 860px; margin: 0 auto; display: flex; align-items: flex-end; gap: 8px;
  }
  .composer textarea { min-height: 44px; max-height: 130px; resize: vertical; }
  .note-card {
    background: var(--surface); border: 1px solid var(--border);
    border-radius: 16px; padding: 14px 16px;
  }
  .note-title { font-size: 15px; font-weight: 700; margin-bottom: 6px; }
  .note-body { font-size: 13.5px; color: var(--muted); white-space: pre-wrap; word-break: break-word; line-height: 1.55; }
  .empty { text-align: center; color: var(--muted); padding: 48px 16px; font-size: 13.5px; }
  .toast {
    position: fixed; left: 50%; bottom: 86px; transform: translateX(-50%);
    background: var(--surface2); border: 1px solid var(--border); color: var(--text);
    padding: 8px 15px; border-radius: 99px; font-size: 12.5px; font-weight: 600;
    opacity: 0; pointer-events: none; transition: opacity .18s; z-index: 60;
  }
  .toast.show { opacity: 1; }
  .hidden { display: none !important; }
</style>
</head>
<body>
<div id="gate" class="gate">
  <div class="gate-card">
    <div class="badge"><span class="dot"></span>Veil Live Workspace</div>
    <h1>Enter Session Password</h1>
    <p class="sub">Enter the 8-character code shown on your phone. This session stays strictly in RAM and wipes automatically after 30 min idle or on stop.</p>
    <input id="passInput" class="pass-input" type="text" placeholder="V8K2-9MP4" autocomplete="off" />
    <button id="unlockBtn" class="btn primary full">Unlock Workspace</button>
    <div id="gateErr" class="err"></div>
  </div>
</div>

<header>
  <div class="brand"><span id="connDot" class="dot"></span><span>Veil PC Workspace</span><span id="connTag" class="conn-tag hidden"></span></div>
  <div class="tabs">
    <button id="tabStream" class="tab active">Live Stream</button>
    <button id="tabNotes" class="tab">Unlocked Notes</button>
  </div>
  <div class="head-right">
    <button id="clearAllBtn" class="btn sm danger hidden">Clear All</button>
    <button id="lockBtn" class="btn sm">Lock</button>
  </div>
</header>

<main>
  <section id="panelStream">
    <div class="banner">
      <span>Temporary RAM stream · Messages are NOT saved to Notes unless you click ⋮ → Add to Note · Images up to 8 MB (zero gallery trace).</span>
    </div>
    <div id="streamList" class="stream-list"></div>
  </section>
  <section id="panelNotes" class="hidden">
    <div class="banner">
      <span>Read-only view of normal unlocked notes. Hidden Stealth Vault, Biometric, and PIN-locked notes are strictly excluded.</span>
    </div>
    <div id="notesList" class="notes-grid"></div>
  </section>
</main>

<div id="composerWrap" class="composer-wrap">
  <div class="composer">
    <input id="fileInput" type="file" accept="image/png,image/jpeg,image/webp,image/gif,image/bmp" class="hidden" />
    <button id="imgBtn" class="btn" title="Send image (max 8 MB)">Image</button>
    <textarea id="msgInput" rows="1" placeholder="Type, paste, or drop an image (max 8 MB) to send to phone..."></textarea>
    <button id="sendBtn" class="btn primary">Send</button>
  </div>
</div>

<div id="toast" class="toast"></div>

<script>
(() => {
  let token = "";
  let pollTimer = null;
  let lastRenderKey = "";
  let activeTab = "stream";
  let consecutivePollFailures = 0;
  let isPolling = false;
  const MAX_IMG = 8 * 1024 * 1024;

  const $ = (id) => document.getElementById(id);
  const gate = $("gate"), passInput = $("passInput"), gateErr = $("gateErr");
  const streamList = $("streamList"), notesList = $("notesList");
  const panelStream = $("panelStream"), panelNotes = $("panelNotes"), composerWrap = $("composerWrap");
  const clearAllBtn = $("clearAllBtn"), connDot = $("connDot"), connTag = $("connTag");
  const toastEl = $("toast");

  function setConnWarning(failCount) {
    if (failCount > 0) {
      connDot.classList.add("warn");
      connTag.textContent = "Reconnecting (" + failCount + "/3)…";
      connTag.classList.remove("hidden");
    } else {
      connDot.classList.remove("warn");
      connTag.textContent = "";
      connTag.classList.add("hidden");
    }
  }

  function showToast(msg) {
    toastEl.textContent = msg;
    toastEl.classList.add("show");
    clearTimeout(showToast._t);
    showToast._t = setTimeout(() => toastEl.classList.remove("show"), 2200);
  }

  function lockSession(reason) {
    token = "";
    lastRenderKey = "";
    consecutivePollFailures = 0;
    isPolling = false;
    setConnWarning(0);
    clearInterval(pollTimer);
    pollTimer = null;
    streamList.textContent = "";
    notesList.textContent = "";
    clearAllBtn.classList.add("hidden");
    gateErr.textContent = reason || "";
    passInput.value = "";
    gate.classList.remove("hidden");
    passInput.focus();
  }

  async function api(path, opts = {}) {
    const headers = Object.assign({}, opts.headers || {});
    if (token) headers["Authorization"] = "Bearer " + token;
    const res = await fetch(path, Object.assign({}, opts, { headers }));
    if (res.status === 401) {
      lockSession("Session ended or locked from phone.");
      throw new Error("Unauthorized");
    }
    return res;
  }

  async function unlock() {
    gateErr.textContent = "";
    const pw = passInput.value.trim();
    if (!pw) { gateErr.textContent = "Enter the session password."; return; }
    try {
      const res = await fetch("/api/auth", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ password: pw })
      });
      const data = await res.json();
      if (!res.ok || !data.token) {
        gateErr.textContent = data.error || "Invalid password.";
        return;
      }
      token = data.token;
      consecutivePollFailures = 0;
      setConnWarning(0);
      gate.classList.add("hidden");
      await refreshState();
      pollTimer = setInterval(refreshState, 2200);
    } catch (_) {
      gateErr.textContent = "Cannot reach phone. Ensure PC Workspace is ON.";
    }
  }

  function imageUrl(imageId, isDownload = false) {
    const base = "/api/image/" + encodeURIComponent(imageId) + "?token=" + encodeURIComponent(token);
    return isDownload ? (base + "&download=1") : base;
  }

  async function copyImageById(imageId) {
    try {
      const res = await api(imageUrl(imageId, false));
      const blob = await res.blob();
      if (navigator.clipboard && window.ClipboardItem) {
        let pngBlob = blob;
        if (blob.type !== "image/png") {
          const bmp = await createImageBitmap(blob);
          const canvas = document.createElement("canvas");
          canvas.width = bmp.width; canvas.height = bmp.height;
          canvas.getContext("2d").drawImage(bmp, 0, 0);
          pngBlob = await new Promise((r) => canvas.toBlob(r, "image/png"));
        }
        await navigator.clipboard.write([new ClipboardItem({ "image/png": pngBlob })]);
        showToast("Image copied to clipboard");
        return;
      }
      showToast("Clipboard image unsupported here — use Download");
    } catch (_) {
      showToast("Clipboard blocked on HTTP — use Download");
    }
  }

  function copyText(text) {
    if (navigator.clipboard && navigator.clipboard.writeText) {
      navigator.clipboard.writeText(text).then(() => showToast("Copied")).catch(() => fallbackCopy(text));
    } else { fallbackCopy(text); }
  }

  function fallbackCopy(text) {
    const ta = document.createElement("textarea");
    ta.value = text; ta.style.position = "fixed"; ta.style.opacity = "0";
    document.body.appendChild(ta); ta.select();
    try { document.execCommand("copy"); showToast("Copied"); } catch (_) {}
    ta.remove();
  }

  function extFromMime(mime) {
    if (mime === "image/png") return "png";
    if (mime === "image/webp") return "webp";
    if (mime === "image/gif") return "gif";
    if (mime === "image/bmp" || mime === "image/x-ms-bmp") return "bmp";
    return "jpg";
  }

  function formatSize(bytes) {
    if (!bytes || bytes <= 0) return "";
    const kb = Math.max(1, Math.round(bytes / 1024));
    return kb >= 1024 ? (kb / 1024).toFixed(1) + " MB" : kb + " KB";
  }

  function formatTime(ts) {
    try { return new Date(ts).toLocaleTimeString([], { hour: "2-digit", minute: "2-digit" }); }
    catch (_) { return ""; }
  }

  function closeMenus() {
    document.querySelectorAll(".menu.open").forEach((el) => el.classList.remove("open"));
  }

  function renderStream(messages) {
    streamList.textContent = "";
    if (!messages.length) {
      clearAllBtn.classList.add("hidden");
      const empty = document.createElement("div");
      empty.className = "empty";
      empty.textContent = "No stream messages yet. Send a prompt, link, or image below.";
      streamList.appendChild(empty);
      return;
    }
    clearAllBtn.classList.remove("hidden");
    messages.forEach((m) => {
      const card = document.createElement("div");
      card.className = "bubble " + (m.sender === "PC" ? "pc" : "phone");

      const head = document.createElement("div");
      head.className = "bubble-head";
      const meta = document.createElement("div");
      meta.className = "meta";
      const pill = document.createElement("span");
      pill.className = "pill";
      pill.textContent = m.sender;
      const time = document.createElement("span");
      const sizeStr = m.imageId ? formatSize(m.imageSize) : "";
      time.textContent = sizeStr ? (formatTime(m.timestamp) + " · " + sizeStr) : formatTime(m.timestamp);
      meta.append(pill, time);

      const actions = document.createElement("div");
      actions.className = "actions";
      if (m.imageId) {
        const cpImg = document.createElement("button");
        cpImg.className = "btn sm"; cpImg.textContent = "Copy Image";
        cpImg.onclick = () => copyImageById(m.imageId);
        const dlImg = document.createElement("a");
        dlImg.className = "btn sm";
        dlImg.textContent = "Download";
        dlImg.href = imageUrl(m.imageId, true);
        dlImg.setAttribute("download", "veil_image_" + m.imageId + "." + extFromMime(m.imageMime));
        actions.append(cpImg, dlImg);
      } else {
        const cp = document.createElement("button");
        cp.className = "btn sm"; cp.textContent = "Copy";
        cp.onclick = () => copyText(m.text || "");
        actions.append(cp);
      }

      const quickDel = document.createElement("button");
      quickDel.className = "btn sm danger";
      quickDel.title = "Delete message";
      quickDel.textContent = "🗑️";
      quickDel.onclick = async () => {
        try {
          const r = await api("/api/stream/" + encodeURIComponent(m.id), { method: "DELETE" });
          if (r.ok) { showToast("Deleted"); refreshState(); }
        } catch (_) {}
      };
      actions.append(quickDel);

      const more = document.createElement("button");
      more.className = "btn sm"; more.textContent = "⋮";
      const menu = document.createElement("div");
      menu.className = "menu";
      const addNoteBtn = document.createElement("button");
      addNoteBtn.textContent = "Add to Note";
      addNoteBtn.onclick = async () => {
        closeMenus();
        try {
          const r = await api("/api/stream/" + encodeURIComponent(m.id) + "/save-note", { method: "POST" });
          if (r.ok) { showToast("Saved to Veil Notes"); refreshState(); }
        } catch (_) {}
      };
      const delBtn = document.createElement("button");
      delBtn.className = "danger"; delBtn.textContent = "Delete";
      delBtn.onclick = async () => {
        closeMenus();
        try {
          const r = await api("/api/stream/" + encodeURIComponent(m.id), { method: "DELETE" });
          if (r.ok) { showToast("Removed from stream"); refreshState(); }
        } catch (_) {}
      };
      menu.append(addNoteBtn, delBtn);
      more.onclick = (ev) => { ev.stopPropagation(); const wasOpen = menu.classList.contains("open"); closeMenus(); if (!wasOpen) menu.classList.add("open"); };
      actions.append(more, menu);
      head.append(meta, actions);
      card.append(head);

      if (m.imageId) {
        const img = document.createElement("img");
        img.className = "msg-img";
        img.alt = "Shared workspace image";
        img.src = imageUrl(m.imageId, false);
        card.append(img);
      } else {
        const body = document.createElement("div");
        body.className = "msg-text";
        body.textContent = m.text || "";
        card.append(body);
      }
      streamList.appendChild(card);
    });
  }

  function renderNotes(notes) {
    notesList.textContent = "";
    if (!notes.length) {
      const empty = document.createElement("div");
      empty.className = "empty";
      empty.textContent = "No unlocked notes available.";
      notesList.appendChild(empty);
      return;
    }
    notes.forEach((n) => {
      const card = document.createElement("div");
      card.className = "note-card";
      const head = document.createElement("div");
      head.className = "bubble-head";
      const titleWrap = document.createElement("div");
      titleWrap.className = "meta";
      const title = document.createElement("div");
      title.className = "note-title";
      title.style.marginBottom = "0";
      title.style.color = "var(--text)";
      title.textContent = n.title || "Untitled note";
      titleWrap.append(title);
      if (n.isPinned) {
        const pinPill = document.createElement("span");
        pinPill.className = "pill";
        pinPill.textContent = "Pinned";
        titleWrap.append(pinPill);
      }
      const cp = document.createElement("button");
      cp.className = "btn sm"; cp.textContent = "Copy";
      cp.onclick = () => copyText([n.title, n.body].filter(Boolean).join("\n\n"));
      head.append(titleWrap, cp);
      const body = document.createElement("div");
      body.className = "note-body";
      body.textContent = n.body || "";
      card.append(head, body);
      notesList.appendChild(card);
    });
  }

  async function refreshState() {
    if (!token || isPolling) return;
    isPolling = true;
    try {
      const res = await api("/api/poll");
      if (!res.ok) {
        consecutivePollFailures += 1;
        setConnWarning(consecutivePollFailures);
        if (consecutivePollFailures >= 3 && token) {
          lockSession("Disconnected from phone.");
        }
        return;
      }
      consecutivePollFailures = 0;
      setConnWarning(0);
      const data = await res.json();
      const key = JSON.stringify(data);
      if (key === lastRenderKey) return;
      lastRenderKey = key;
      renderStream(data.messages || []);
      renderNotes(data.notes || []);
    } catch (_) {
      if (token) {
        consecutivePollFailures += 1;
        setConnWarning(consecutivePollFailures);
        if (consecutivePollFailures >= 3) {
          lockSession("Disconnected from phone.");
        }
      }
    } finally {
      isPolling = false;
    }
  }

  async function clearAllStream() {
    if (!token) return;
    try {
      const r = await api("/api/stream", { method: "DELETE" });
      if (r.ok) {
        showToast("Stream cleared");
        refreshState();
      }
    } catch (_) {}
  }

  async function sendText() {
    const text = $("msgInput").value.trim();
    if (!text) return;
    $("msgInput").value = "";
    try {
      const r = await api("/api/stream", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ text })
      });
      if (r.ok) refreshState();
    } catch (_) {}
  }

  async function uploadImageFile(file) {
    if (!file) return;
    if (file.size > MAX_IMG) { showToast("Image exceeds 8 MB limit"); return; }
    const mime = file.type || "image/jpeg";
    try {
      const r = await api("/api/upload-image", {
        method: "POST",
        headers: { "Content-Type": mime },
        body: file
      });
      if (r.ok) { showToast("Image sent"); refreshState(); }
      else { showToast("Could not upload image"); }
    } catch (_) {
      showToast("Could not upload image");
    }
  }

  $("unlockBtn").onclick = unlock;
  passInput.addEventListener("keydown", (e) => { if (e.key === "Enter") unlock(); });
  $("lockBtn").onclick = () => lockSession("Locked.");
  clearAllBtn.onclick = clearAllStream;
  $("sendBtn").onclick = sendText;
  $("msgInput").addEventListener("keydown", (e) => { if (e.key === "Enter" && !e.shiftKey) { e.preventDefault(); sendText(); } });
  $("msgInput").addEventListener("paste", (e) => {
    const items = e.clipboardData && e.clipboardData.items;
    if (!items) return;
    for (const it of items) {
      if (it.type && it.type.startsWith("image/")) {
        e.preventDefault();
        uploadImageFile(it.getAsFile());
        return;
      }
    }
  });
  $("imgBtn").onclick = () => $("fileInput").click();
  $("fileInput").onchange = (e) => { uploadImageFile(e.target.files[0]); e.target.value = ""; };
  document.addEventListener("dragover", (e) => { if (token) e.preventDefault(); });
  document.addEventListener("drop", (e) => {
    if (!token || activeTab !== "stream") return;
    const files = e.dataTransfer && e.dataTransfer.files;
    if (files && files.length > 0 && files[0].type.startsWith("image/")) {
      e.preventDefault();
      uploadImageFile(files[0]);
    }
  });
  $("tabStream").onclick = () => {
    activeTab = "stream";
    $("tabStream").classList.add("active"); $("tabNotes").classList.remove("active");
    panelStream.classList.remove("hidden"); panelNotes.classList.add("hidden"); composerWrap.classList.remove("hidden");
  };
  $("tabNotes").onclick = () => {
    activeTab = "notes";
    $("tabNotes").classList.add("active"); $("tabStream").classList.remove("active");
    panelNotes.classList.remove("hidden"); panelStream.classList.add("hidden"); composerWrap.classList.add("hidden");
  };
  document.addEventListener("click", closeMenus);
  passInput.focus();
})();
</script>
</body>
</html>
""".trimIndent()
}
