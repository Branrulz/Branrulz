/*
 * Keeps the fridge's cards in step with the family's phones through the
 * Recipe Box sync service (see sync-server/).
 *
 * Linking: the fridge creates the household's "kitchen box" and shows an
 * 8-character code; a phone types it in to join. After that the fridge
 * sends cards edited here and fetches cards edited elsewhere, every 30
 * seconds and shortly after any change. Newest edit wins.
 *
 * Plain ES2017 + XMLHttpRequest for older Tizen browsers.
 */
var Sync = (function () {
  "use strict";

  var KEY = "recipe-box-fridge:sync";
  var EVERY_MS = 30000;
  var state = loadState(); // { token, cursor, pushedAt, lastOk }
  var running = false;
  var again = false;
  var pushTimer = null;
  var listeners = [];
  var lastError = "";

  function $(id) { return document.getElementById(id); }

  function baseUrl() {
    var u = (window.RECIPE_BOX_CONFIG && RECIPE_BOX_CONFIG.syncUrl) || "";
    try { u = localStorage.getItem("recipe-box-fridge:syncUrl") || u; } catch (e) { /* ignore */ }
    return u.replace(/\/+$/, "");
  }

  function loadState() {
    try { return JSON.parse(localStorage.getItem(KEY)) || {}; } catch (e) { return {}; }
  }

  function saveState() {
    try { localStorage.setItem(KEY, JSON.stringify(state)); } catch (e) { /* ignore */ }
    listeners.forEach(function (fn) { fn(); });
  }

  /** One request to the sync service. Calls back with (error, body). */
  function request(method, path, body, done) {
    var xhr = new XMLHttpRequest();
    xhr.open(method, baseUrl() + path, true);
    xhr.timeout = 15000;
    xhr.setRequestHeader("Content-Type", "application/json");
    if (state.token) xhr.setRequestHeader("Authorization", "Bearer " + state.token);
    xhr.onload = function () {
      var data = {};
      try { data = JSON.parse(xhr.responseText || "{}"); } catch (e) { /* ignore */ }
      if (xhr.status >= 200 && xhr.status < 300) done(null, data);
      else done({ status: xhr.status, message: data.error || "The sync service had a problem." });
    };
    xhr.onerror = xhr.ontimeout = function () { done({ status: 0, message: "Can't reach the internet right now." }); };
    xhr.send(body ? JSON.stringify(body) : null);
  }

  // ---------- Syncing ----------

  function syncNow() {
    if (!state.token || !baseUrl()) return;
    if (running) { again = true; return; }
    running = true;
    var startedAt = Date.now();
    var outgoing = Store.changedSince(state.pushedAt || 0).slice(0, 200);

    function finish(err) {
      running = false;
      if (err) {
        lastError = err.message;
        if (err.status === 401) { state.token = null; lastError = "The link to your phones stopped working. Link again."; }
      } else {
        lastError = "";
        state.lastOk = Date.now();
      }
      saveState();
      if (again) { again = false; syncNow(); }
    }

    function pull() {
      request("GET", "/v1/changes?since=" + (state.cursor || 0), null, function (err, data) {
        if (err) return finish(err);
        Store.applyRemote(data.recipes || []);
        state.cursor = data.cursor || state.cursor || 0;
        if (data.more) pull(); else finish(null);
      });
    }

    if (!outgoing.length) return pull();
    request("POST", "/v1/changes", { recipes: outgoing }, function (err) {
      if (err) return finish(err);
      // Anything edited while this was sending gets picked up next time.
      state.pushedAt = outgoing.length === 200 ? outgoing[outgoing.length - 1].updated : startedAt;
      pull();
    });
  }

  /** After a change on the fridge, sync soon (but not on every keystroke). */
  function soon() {
    if (pushTimer) clearTimeout(pushTimer);
    pushTimer = setTimeout(syncNow, 1500);
  }

  // ---------- Linking a phone ----------

  var codeTimer = null;

  function openLink() {
    $("linkOverlay").hidden = false;
    $("linkCode").textContent = "…";
    $("linkHint").textContent = "";
    if (!baseUrl()) {
      $("linkCode").textContent = "—";
      $("linkHint").textContent = "Syncing isn't set up yet: add the sync service address in js/config.js.";
      return;
    }
    var getCode = function () {
      request("POST", "/v1/pair-codes", null, function (err, data) {
        if (err) { $("linkCode").textContent = "—"; $("linkHint").textContent = err.message; return; }
        var c = data.code;
        $("linkCode").textContent = c.slice(0, 4) + "-" + c.slice(4);
        var left = data.expiresInSeconds;
        if (codeTimer) clearInterval(codeTimer);
        codeTimer = setInterval(function () {
          left--;
          if (left <= 0) { clearInterval(codeTimer); getCode(); return; } // fresh code when it runs out
          $("linkHint").textContent = "Code changes in " + Math.floor(left / 60) + ":" + (left % 60 < 10 ? "0" : "") + (left % 60);
        }, 1000);
      });
    };
    if (state.token) return getCode();
    request("POST", "/v1/boxes", null, function (err, data) {
      if (err) { $("linkCode").textContent = "—"; $("linkHint").textContent = err.message; return; }
      state.token = data.token;
      state.cursor = 0;
      state.pushedAt = 0; // first sync sends every card on the fridge
      saveState();
      getCode();
      syncNow();
    });
  }

  function closeLink() {
    $("linkOverlay").hidden = true;
    if (codeTimer) clearInterval(codeTimer);
    syncNow();
  }

  function statusText() {
    if (!state.token) return "";
    if (lastError) return "⚠ " + lastError;
    if (!state.lastOk) return "🔄 Syncing…";
    var mins = Math.floor((Date.now() - state.lastOk) / 60000);
    return "✓ Synced" + (mins >= 2 ? " " + mins + " min ago" : "");
  }

  function renderStatus() {
    $("syncStatus").textContent = statusText();
    $("linkBtn").textContent = state.token ? "📱 Link another phone" : "📱 Link a phone";
  }

  function init() {
    $("linkBtn").addEventListener("click", openLink);
    $("linkDone").addEventListener("click", closeLink);
    Store.onChange(soon);
    listeners.push(renderStatus);
    renderStatus();
    setInterval(function () { syncNow(); renderStatus(); }, EVERY_MS);
    document.addEventListener("visibilitychange", function () { if (!document.hidden) syncNow(); });
    syncNow();
  }

  document.addEventListener("DOMContentLoaded", init);
  return { syncNow: syncNow, linked: function () { return !!state.token; } };
})();
