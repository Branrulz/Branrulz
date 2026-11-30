/*
 * Recipe Box for Samsung Family Hub: screens, cards and editing.
 * Plain ES2017 for older Tizen browsers (no ?. ?? or Object.fromEntries).
 */
var App = (function () {
  "use strict";

  function $(id) { return document.getElementById(id); }

  function esc(s) {
    return String(s).replace(/[&<>"']/g, function (c) {
      return { "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c];
    });
  }

  var state = { screen: "home", currentId: null, editingId: null, category: "", checked: {} };

  // ---------- Screens ----------
  var SCREENS = ["home", "view", "cook", "edit"];

  function show(name) {
    state.screen = name;
    SCREENS.forEach(function (s) { $(s).hidden = s !== name; });
    renderTimers();
  }

  // ---------- Desk ----------
  function tiltFor(id) {
    var h = 0;
    for (var i = 0; i < id.length; i++) h = (h * 31 + id.charCodeAt(i)) | 0;
    return ((Math.abs(h) % 50) / 10 - 2.5).toFixed(1);
  }

  function titleRow(r, suffix) {
    return '<h2 class="card-title"><span class="t">' + esc(r.title) + (suffix || "") + "</span>" +
      (r.category ? '<span class="tag">' + esc(r.category) + "</span>" : "") + "</h2>";
  }

  function renderHome() {
    var q = $("search").value.trim();
    var cats = Store.categories();
    if (state.category && cats.indexOf(state.category) < 0) state.category = "";

    $("chips").innerHTML = cats.length
      ? ['<button class="btn' + (state.category ? "" : " on") + '" data-cat="">All</button>']
        .concat(cats.map(function (c) {
          return '<button class="btn' + (state.category === c ? " on" : "") + '" data-cat="' + esc(c) + '">' + esc(c) + "</button>";
        })).join("")
      : "";

    var visible = Store.all()
      .filter(function (r) { return !state.category || r.category === state.category; })
      .filter(function (r) { return Store.matches(r, q); })
      .sort(function (a, b) { return a.title.toLowerCase() < b.title.toLowerCase() ? -1 : 1; });

    $("grid").innerHTML = visible.map(function (r) {
      var meta = Store.metaLine(r);
      return '<div class="desk-card" style="-webkit-transform:rotate(' + tiltFor(r.id) + 'deg);transform:rotate(' + tiltFor(r.id) + 'deg)">' +
        '<article class="card" data-id="' + esc(r.id) + '" data-color="' + r.color + '" role="button" aria-label="Open ' + esc(r.title) + '">' +
        titleRow(r) +
        (meta ? '<p class="meta">' + esc(meta) + "</p>" : "") +
        "<ul>" + r.ingredients.map(function (i) { return "<li>" + esc(i) + "</li>"; }).join("") + "</ul>" +
        "</article></div>";
    }).join("");

    $("empty").hidden = visible.length > 0;
    $("empty").textContent = Store.all().length ? "No cards match your search." : "No cards yet. Tap + New card to write one.";
  }

  // ---------- One card ----------
  function openCard(id) {
    var r = Store.get(id);
    if (!r) return;
    if (state.currentId !== id) state.checked = {};
    state.currentId = id;
    renderCard();
    $("flip").className = "flip";
    $("front").scrollTop = 0;
    $("back").scrollTop = 0;
    show("view");
  }

  function dogEar(label) {
    return '<div class="dog-ear" data-flip="1" role="button" aria-label="Flip card"><span class="lbl">' + label + '</span><span class="ear"></span></div>';
  }

  function renderCard() {
    var r = Store.get(state.currentId);
    if (!r) return;
    var meta = Store.metaLine(r);
    var from = Store.fromLine(r);
    $("front").setAttribute("data-color", r.color);
    $("back").setAttribute("data-color", r.color);

    $("front").innerHTML = titleRow(r) +
      (meta ? '<p class="meta">' + esc(meta) + "</p>" : "") +
      '<p class="label">Ingredients <span class="hint">(tap to check off)</span></p>' +
      (r.ingredients.length
        ? '<ul class="check-list">' + r.ingredients.map(function (ing, i) {
          return '<li data-check="' + i + '"' + (state.checked[i] ? ' class="done"' : "") + ">" + esc(ing) + "</li>";
        }).join("") + "</ul>"
        : '<p class="muted">None listed</p>') +
      (from ? '<p class="from">✉ ' + esc(from) + "</p>" : "") +
      dogEar("Directions ↻");

    $("back").innerHTML = titleRow(r, ' <span class="muted" style="font-size:.5em">(back)</span>') +
      '<p class="label">Directions</p>' +
      (r.steps.length ? "<ol>" + r.steps.map(function (s) { return "<li>" + esc(s) + "</li>"; }).join("") + "</ol>" : '<p class="muted">None listed</p>') +
      (r.notes ? '<p class="label">Notes</p><p class="muted"><i>' + esc(r.notes) + "</i></p>" : "") +
      dogEar("↺ Ingredients");

    $("cookBtn").disabled = r.steps.length === 0;
  }

  // ---------- Edit ----------
  function openEdit(id) {
    state.editingId = id || null;
    var r = id ? Store.get(id) : null;
    var f = $("editForm").elements;
    f.title.value = r ? r.title : "";
    f.category.value = r ? r.category : "";
    f.servings.value = r ? r.servings : "";
    f.time.value = r ? r.time : "";
    f.ingredients.value = r ? r.ingredients.join("\n") : "";
    f.steps.value = r ? r.steps.join("\n") : "";
    f.notes.value = r ? r.notes : "";
    var color = r ? r.color : "white";
    Array.prototype.forEach.call(f.color, function (el) { el.checked = el.value === color; });
    $("editForm").setAttribute("data-color", color);
    $("categoryList").innerHTML = Store.categories().map(function (c) { return '<option value="' + esc(c) + '">'; }).join("");
    show("edit");
    $("editForm").scrollTop = 0;
  }

  function saveEdit() {
    var f = $("editForm").elements;
    if (!f.title.value.trim()) { f.title.focus(); return; }
    var color = "white";
    Array.prototype.forEach.call(f.color, function (el) { if (el.checked) color = el.value; });
    var existing = state.editingId ? Store.get(state.editingId) : null;
    var saved = Store.upsert({
      id: existing ? existing.id : undefined,
      from: existing ? existing.from : [],
      title: f.title.value, category: f.category.value, servings: f.servings.value, time: f.time.value,
      ingredients: f.ingredients.value, steps: f.steps.value, notes: f.notes.value,
      color: color, updated: Date.now()
    });
    renderHome();
    openCard(saved.id);
  }

  // ---------- Confirm ----------
  var onConfirm = null;
  function ask(text, yes) {
    $("confirmText").textContent = text;
    onConfirm = yes;
    $("confirm").hidden = false;
  }

  // ---------- Timers (shown on every screen) ----------
  function renderTimers() {
    var html = Timers.running().map(function (t) {
      var left = (t.endsAt - Date.now()) / 1000;
      return '<span class="timer-chip' + (t.ringing ? " ringing" : "") + '">⏱ ' + esc(t.label) +
        "<b>" + (t.ringing ? "Done!" : Timers.clock(left)) + '</b><span class="x" data-stop="' + t.id + '" role="button" aria-label="Stop timer">✕</span></span>';
    }).join("");
    ["timerBarHome", "timerBarView", "timerBarCook"].forEach(function (id) { $(id).innerHTML = html; });
  }

  Timers.onChange(function (running, newlyDone) {
    renderTimers();
    if (newlyDone.length) {
      $("alarmText").textContent = newlyDone.map(function (t) { return t.label; }).join(", ") + " — time's up!";
      $("alarm").hidden = false;
    }
  });

  // ---------- Clock ----------
  function tickClock() {
    var d = new Date();
    var h = d.getHours() % 12 || 12;
    var m = d.getMinutes();
    $("clock").textContent = h + ":" + (m < 10 ? "0" : "") + m;
  }

  // ---------- Wiring ----------
  function init() {
    $("grid").addEventListener("click", function (e) {
      var card = e.target.closest(".card");
      if (card) openCard(card.getAttribute("data-id"));
    });
    $("chips").addEventListener("click", function (e) {
      var b = e.target.closest("[data-cat]");
      if (!b) return;
      var c = b.getAttribute("data-cat");
      state.category = state.category === c ? "" : c;
      renderHome();
    });
    $("search").addEventListener("input", renderHome);
    $("newBtn").addEventListener("click", function () { openEdit(null); });

    $("flip").addEventListener("click", function (e) {
      if (e.target.closest("[data-flip]")) { $("flip").classList.toggle("flipped"); return; }
      var li = e.target.closest("[data-check]");
      if (li) {
        var i = li.getAttribute("data-check");
        state.checked[i] = !state.checked[i];
        li.classList.toggle("done", !!state.checked[i]);
      }
    });
    $("closeViewBtn").addEventListener("click", function () { show("home"); });
    $("editBtn").addEventListener("click", function () { openEdit(state.currentId); });
    $("deleteBtn").addEventListener("click", function () {
      var r = Store.get(state.currentId);
      if (!r) return;
      ask('Throw away the "' + r.title + '" card?', function () {
        Store.remove(r.id);
        renderHome();
        show("home");
      });
    });
    $("cookBtn").addEventListener("click", function () { if (window.Cook) Cook.start(state.currentId); });

    $("editForm").addEventListener("change", function (e) {
      if (e.target.name === "color") $("editForm").setAttribute("data-color", e.target.value);
    });
    $("editForm").addEventListener("submit", function (e) { e.preventDefault(); saveEdit(); });
    $("saveBtn").addEventListener("click", saveEdit);
    $("cancelEditBtn").addEventListener("click", function () {
      if (state.editingId && Store.get(state.editingId)) show("view"); else show("home");
    });

    $("confirmNo").addEventListener("click", function () { $("confirm").hidden = true; onConfirm = null; });
    $("confirmYes").addEventListener("click", function () {
      $("confirm").hidden = true;
      var fn = onConfirm; onConfirm = null;
      if (fn) fn();
    });

    document.addEventListener("click", function (e) {
      var x = e.target.closest("[data-stop]");
      if (x) Timers.stop(parseInt(x.getAttribute("data-stop"), 10));
    });
    $("alarmOk").addEventListener("click", function () { $("alarm").hidden = true; Timers.stopRinging(); });

    // Tizen hardware/back key: go back a screen instead of closing the app.
    document.addEventListener("tizenhwkey", function (e) {
      if (e.keyName !== "back") return;
      if (!$("alarm").hidden) { $("alarm").hidden = true; Timers.stopRinging(); }
      else if (!$("confirm").hidden) $("confirm").hidden = true;
      else if (state.screen === "cook") Cook.stop();
      else if (state.screen === "edit") $("cancelEditBtn").click();
      else if (state.screen === "view") show("home");
      else { try { tizen.application.getCurrentApplication().exit(); } catch (err) { /* not on Tizen */ } }
    });

    // Cards can change from a phone at any time: redraw whatever is showing.
    Store.onChange(function () {
      renderHome();
      if (state.screen === "view") {
        if (Store.get(state.currentId)) renderCard(); else show("home");
      }
    });

    tickClock();
    setInterval(tickClock, 15000);
    renderHome();
    show("home");
  }

  return { init: init, show: show, openCard: openCard, esc: esc, renderTimers: renderTimers, state: state };
})();

document.addEventListener("DOMContentLoaded", App.init);
