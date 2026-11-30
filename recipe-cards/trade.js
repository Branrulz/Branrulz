// Send / receive a recipe between two phones.
// Sender: the open card is packed into a QR code shown on screen.
// Receiver: the camera reads that code when the phones are held together.
(() => {
  "use strict";

  const $ = (sel) => document.querySelector(sel);
  const PREFIX = "RC1:"; // marks our codes when the app isn't running from a web address
  const HASH = "#r=";    // when hosted, the code is a link so a plain camera app can open it too

  // ---------- Packing a recipe into short text ----------
  const toB64url = (bytes) => {
    let bin = "";
    for (const b of bytes) bin += String.fromCharCode(b);
    return btoa(bin).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
  };
  const fromB64url = (s) => {
    const bin = atob(s.replace(/-/g, "+").replace(/_/g, "/") + "===".slice((s.length + 3) % 4));
    return Uint8Array.from(bin, (c) => c.charCodeAt(0));
  };
  const canCompress = typeof CompressionStream === "function" && typeof DecompressionStream === "function";
  const pipe = async (bytes, stream) => new Uint8Array(await new Response(new Blob([bytes]).stream().pipeThrough(stream)).arrayBuffer());

  async function pack(r) {
    // Short keys keep the QR code small and easy to scan.
    const compact = { t: r.title, c: r.category, s: r.servings, m: r.time, o: r.color, i: r.ingredients, d: r.steps, n: r.notes };
    const bytes = new TextEncoder().encode(JSON.stringify(compact));
    if (canCompress) return "z" + toB64url(await pipe(bytes, new CompressionStream("deflate-raw")));
    return "j" + toB64url(bytes);
  }

  async function unpack(payload) {
    const kind = payload[0];
    let bytes = fromB64url(payload.slice(1));
    if (kind === "z") {
      if (!canCompress) throw new Error("This browser is too old to read that code. Try updating it.");
      bytes = await pipe(bytes, new DecompressionStream("deflate-raw"));
    } else if (kind !== "j") {
      throw new Error("That isn't a recipe code.");
    }
    const c = JSON.parse(new TextDecoder().decode(bytes));
    if (!c || typeof c.t !== "string") throw new Error("That isn't a recipe code.");
    return { title: c.t, category: c.c, servings: c.s, time: c.m, color: c.o, ingredients: c.i, steps: c.d, notes: c.n };
  }

  // Find our payload in whatever a QR code contained.
  function extractPayload(text) {
    const at = text.indexOf(HASH);
    if (at !== -1) return text.slice(at + HASH.length);
    if (text.startsWith(PREFIX)) return text.slice(PREFIX.length);
    return null;
  }

  // ---------- Send ----------
  const sendDialog = $("#sendDialog");
  const qrCanvas = $("#qrCanvas");
  const sendError = $("#sendError");

  function drawQR(text) {
    const qr = qrcode(0, "M"); // 0 = pick the smallest size that fits
    qr.addData(text);
    qr.make();
    const n = qr.getModuleCount();
    const quiet = 4;
    const cell = Math.max(4, Math.floor(640 / (n + quiet * 2)));
    const size = (n + quiet * 2) * cell;
    qrCanvas.width = qrCanvas.height = size;
    const ctx = qrCanvas.getContext("2d");
    ctx.fillStyle = "#fff";
    ctx.fillRect(0, 0, size, size);
    ctx.fillStyle = "#000";
    for (let r = 0; r < n; r++)
      for (let c = 0; c < n; c++)
        if (qr.isDark(r, c)) ctx.fillRect((c + quiet) * cell, (r + quiet) * cell, cell, cell);
  }

  $("#sendBtn").addEventListener("click", async () => {
    const r = RecipeBox.current();
    if (!r) return;
    $("#sendTitle").textContent = r.title;
    sendError.hidden = true;
    qrCanvas.hidden = false;
    try {
      const payload = await pack(r);
      const hosted = location.protocol === "https:" || location.protocol === "http:";
      drawQR(hosted ? location.origin + location.pathname + HASH + payload : PREFIX + payload);
    } catch (e) {
      qrCanvas.hidden = true;
      sendError.hidden = false;
      sendError.textContent = /overflow/i.test(String(e && e.message))
        ? "This recipe is too long to send by tapping. Use ⤓ Export card instead and send the file."
        : "Couldn't make a code for this card.";
    }
    sendDialog.showModal();
  });
  $("#closeSendBtn").addEventListener("click", () => sendDialog.close());

  // ---------- Receive ----------
  const receiveDialog = $("#receiveDialog");
  const video = $("#scanVideo");
  const scanCanvas = $("#scanCanvas");
  const scanStatus = $("#scanStatus");
  const acceptBtn = $("#acceptRecipeBtn");
  const closeReceiveBtn = $("#closeReceiveBtn");
  let stream = null;
  let scanning = false;
  let received = null;
  let lastScan = 0;

  function stopCamera() {
    scanning = false;
    if (stream) stream.getTracks().forEach((t) => t.stop());
    stream = null;
    video.srcObject = null;
  }

  function showStep(got) {
    $("#scanStep").hidden = got;
    $("#gotStep").hidden = !got;
    acceptBtn.hidden = !got;
    closeReceiveBtn.textContent = got ? "No thanks" : "Cancel";
  }

  function showReceived(recipe) {
    received = recipe;
    stopCamera();
    $("#gotTitle").textContent = recipe.title;
    $("#gotMeta").textContent = RecipeBox.metaText(recipe);
    const dup = RecipeBox.findByTitle(recipe.title);
    const warn = $("#gotWarn");
    warn.hidden = !dup;
    warn.textContent = dup ? `You already have a card called "${dup.title}". Adding keeps both.` : "";
    showStep(true);
    if (navigator.vibrate) navigator.vibrate(80);
    if (!receiveDialog.open) receiveDialog.showModal();
  }

  async function handleCode(text) {
    const payload = extractPayload(text);
    if (!payload) {
      scanStatus.textContent = "That QR code isn't a recipe card. Keep trying…";
      return false;
    }
    try {
      showReceived(await unpack(payload));
      return true;
    } catch (e) {
      scanStatus.textContent = e.message || "Couldn't read that code. Keep trying…";
      return false;
    }
  }

  function scanLoop(now) {
    if (!scanning) return;
    if (now - lastScan > 150 && video.readyState >= 2 && video.videoWidth) {
      lastScan = now;
      // Scale down big camera frames so scanning stays quick on phones.
      const scale = Math.min(1, 720 / Math.max(video.videoWidth, video.videoHeight));
      const w = Math.round(video.videoWidth * scale);
      const h = Math.round(video.videoHeight * scale);
      scanCanvas.width = w;
      scanCanvas.height = h;
      const ctx = scanCanvas.getContext("2d", { willReadFrequently: true });
      ctx.drawImage(video, 0, 0, w, h);
      const code = jsQR(ctx.getImageData(0, 0, w, h).data, w, h, { inversionAttempts: "dontInvert" });
      if (code && code.data) {
        handleCode(code.data).then((ok) => { if (!ok && scanning) requestAnimationFrame(scanLoop); });
        return;
      }
    }
    requestAnimationFrame(scanLoop);
  }

  async function startCamera() {
    if (!window.isSecureContext || !navigator.mediaDevices || !navigator.mediaDevices.getUserMedia) {
      scanStatus.textContent = "The camera only works when the app is opened from a web address (https://…).";
      return;
    }
    try {
      stream = await navigator.mediaDevices.getUserMedia({ video: { facingMode: "environment" }, audio: false });
      if (!receiveDialog.open) return stopCamera(); // closed while waiting for permission
      video.srcObject = stream;
      await video.play();
      scanning = true;
      scanStatus.textContent = "Looking for the recipe code…";
      requestAnimationFrame(scanLoop);
    } catch (e) {
      scanStatus.textContent =
        e && e.name === "NotAllowedError"
          ? "Camera permission was blocked. Allow the camera for this site, then try again."
          : "Couldn't start the camera on this device.";
    }
  }

  $("#receiveBtn").addEventListener("click", () => {
    received = null;
    showStep(false);
    scanStatus.textContent = "Starting camera…";
    receiveDialog.showModal();
    startCamera();
  });

  acceptBtn.addEventListener("click", () => {
    if (!received) return;
    const saved = RecipeBox.add(received);
    received = null;
    receiveDialog.close();
    RecipeBox.open(saved.id);
  });

  closeReceiveBtn.addEventListener("click", () => receiveDialog.close());
  receiveDialog.addEventListener("close", stopCamera);
  for (const d of [sendDialog, receiveDialog]) {
    d.addEventListener("click", (e) => { if (e.target === d) d.close(); });
  }

  // Someone scanned the code with their normal camera app: the link opens here.
  if (location.hash.startsWith(HASH)) {
    const payload = location.hash.slice(HASH.length);
    history.replaceState(null, "", location.pathname + location.search);
    unpack(payload).then(showReceived).catch(() => alert("That recipe link couldn't be read."));
  }

  // For tests and debugging.
  window.RecipeTrade = { pack, unpack, handleCode };
})();
