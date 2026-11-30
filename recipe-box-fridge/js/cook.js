/*
 * Cooking mode: one step at a time in big writing, with timers found in the
 * step and the screen kept awake. Plain ES2017 for older Tizen browsers.
 */
var Cook = (function () {
  "use strict";

  function $(id) { return document.getElementById(id); }
  var recipe = null;
  var step = 0;
  var wakeLock = null;

  function start(id) {
    recipe = Store.get(id);
    if (!recipe || !recipe.steps.length) return;
    step = 0;
    $("cookTitle").textContent = recipe.title;
    renderIngredients();
    $("cookIngredients").hidden = true;
    $("ingredientsBtn").classList.remove("on");
    render();
    App.show("cook");
    keepAwake(true);
  }

  function stop() {
    keepAwake(false);
    if (recipe) App.openCard(recipe.id);
    recipe = null;
  }

  function render() {
    var total = recipe.steps.length;
    var text = recipe.steps[step];
    $("stepCount").textContent = "Step " + (step + 1) + " of " + total;
    $("stepText").textContent = text;
    $("stepTimers").innerHTML = Timers.find(text).map(function (t) {
      return '<button class="btn btn-primary" data-seconds="' + t.seconds + '" data-label="' + App.esc(t.label) + '">⏱ Start ' + App.esc(t.label) + " timer</button>";
    }).join("");
    var dots = "";
    for (var i = 0; i < total; i++) dots += '<span class="' + (i === step ? "on" : "") + '"></span>';
    $("dots").innerHTML = dots;
    $("prevStepBtn").disabled = step === 0;
    $("nextStepBtn").textContent = step === total - 1 ? "✓ Finished!" : "Next ▶";
  }

  function renderIngredients() {
    var checked = App.state.checked;
    $("cookIngredients").innerHTML = "<h3>Ingredients</h3>" +
      '<ul class="check-list">' + recipe.ingredients.map(function (ing, i) {
        return '<li data-check="' + i + '"' + (checked[i] ? ' class="done"' : "") + ">" + App.esc(ing) + "</li>";
      }).join("") + "</ul>";
  }

  function next() {
    if (step < recipe.steps.length - 1) { step++; render(); }
    else stop();
  }

  function prev() {
    if (step > 0) { step--; render(); }
  }

  /** Keeps the fridge screen on while cooking (Tizen power API, or the web Wake Lock API elsewhere). */
  function keepAwake(on) {
    try {
      if (window.tizen && tizen.power) {
        if (on) tizen.power.request("SCREEN", "SCREEN_NORMAL");
        else tizen.power.release("SCREEN");
        return;
      }
    } catch (e) { /* not allowed on this device */ }
    try {
      if (on && navigator.wakeLock && navigator.wakeLock.request) {
        navigator.wakeLock.request("screen").then(function (l) { wakeLock = l; }, function () {});
      } else if (!on && wakeLock) {
        wakeLock.release();
        wakeLock = null;
      }
    } catch (e) { /* not supported */ }
  }

  function init() {
    $("nextStepBtn").addEventListener("click", next);
    $("prevStepBtn").addEventListener("click", prev);
    $("exitCookBtn").addEventListener("click", stop);
    $("ingredientsBtn").addEventListener("click", function () {
      var panel = $("cookIngredients");
      panel.hidden = !panel.hidden;
      $("ingredientsBtn").classList.toggle("on", !panel.hidden);
    });
    $("cookIngredients").addEventListener("click", function (e) {
      var li = e.target.closest("[data-check]");
      if (!li) return;
      var i = li.getAttribute("data-check");
      App.state.checked[i] = !App.state.checked[i];
      li.classList.toggle("done", !!App.state.checked[i]);
    });
    $("stepTimers").addEventListener("click", function (e) {
      var b = e.target.closest("[data-seconds]");
      if (!b) return;
      Timers.start(parseInt(b.getAttribute("data-seconds"), 10), recipe.title + ": " + b.getAttribute("data-label"));
      b.disabled = true;
      b.textContent = "⏱ Timer started";
    });
    // Swipe left/right to change steps.
    var startX = null;
    $("cookCard").addEventListener("touchstart", function (e) { startX = e.touches[0].clientX; }, { passive: true });
    $("cookCard").addEventListener("touchend", function (e) {
      if (startX === null) return;
      var dx = e.changedTouches[0].clientX - startX;
      startX = null;
      if (Math.abs(dx) > 80) { if (dx < 0) next(); else prev(); }
    });
    document.addEventListener("visibilitychange", function () {
      if (!document.hidden && recipe) keepAwake(true);
    });
  }

  document.addEventListener("DOMContentLoaded", init);
  return { start: start, stop: stop };
})();
