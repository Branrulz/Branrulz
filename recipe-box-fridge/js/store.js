/*
 * Recipe storage for the fridge.
 *
 * Uses the same recipe format as the Android app and web version
 * ({ id, title, category, servings, time, color, ingredients[], steps[],
 * notes, updated, from[] }) so cards can be synced or imported later.
 *
 * Written in plain ES2017 (no ?. or ??) for older Tizen browsers.
 */
var Store = (function () {
  "use strict";

  var KEY = "recipe-box-fridge:v1";
  var COLORS = ["white", "yellow", "pink", "blue", "green"];

  var SAMPLES = [
    {
      id: "sample-pancakes", title: "Buttermilk Pancakes", category: "Breakfast", servings: "4", time: "25 min", color: "yellow",
      ingredients: ["2 cups flour", "2 tbsp sugar", "2 tsp baking powder", "1/2 tsp baking soda", "1/2 tsp salt", "2 cups buttermilk", "2 eggs", "3 tbsp melted butter"],
      steps: ["Whisk the dry ingredients in a large bowl.", "In another bowl, whisk buttermilk, eggs and butter.", "Pour wet into dry and stir until just combined (lumps are fine). Let the batter rest 5 minutes.", "Heat a greased griddle over medium heat.", "Pour 1/4 cup batter per pancake; flip when bubbles form, about 2 minutes.", "Cook until golden on the second side."],
      notes: "Let the batter rest 5 minutes for fluffier pancakes."
    },
    {
      id: "sample-chili", title: "Weeknight Chili", category: "Dinner", servings: "6", time: "45 min", color: "white",
      ingredients: ["1 lb ground beef", "1 onion, diced", "3 cloves garlic", "2 tbsp chili powder", "1 tsp cumin", "1 can (28 oz) crushed tomatoes", "2 cans kidney beans, drained", "Salt & pepper"],
      steps: ["Brown the beef with the onion in a large pot.", "Add garlic, chili powder and cumin; cook 1 minute.", "Stir in tomatoes and beans.", "Simmer 30 minutes, stirring now and then.", "Season with salt and pepper to taste."],
      notes: "Even better the next day.", from: ["Grandma Jo"]
    },
    {
      id: "sample-cookies", title: "Chocolate Chip Cookies", category: "Dessert", servings: "24 cookies", time: "30 min", color: "pink",
      ingredients: ["1 cup butter, softened", "3/4 cup sugar", "3/4 cup brown sugar", "2 eggs", "1 tsp vanilla", "2 1/4 cups flour", "1 tsp baking soda", "1 tsp salt", "2 cups chocolate chips"],
      steps: ["Preheat oven to 375°F.", "Cream butter and both sugars.", "Beat in eggs and vanilla.", "Mix in flour, baking soda and salt.", "Fold in chocolate chips.", "Drop spoonfuls onto a baking sheet; bake 9 to 11 minutes."],
      notes: ""
    }
  ];

  function str(v) { return v == null ? "" : String(v).trim(); }

  function list(v) {
    var arr = Array.isArray(v) ? v : str(v).split("\n");
    return arr.map(str).filter(function (s) { return s.length > 0; });
  }

  function newId() {
    return "r" + Date.now().toString(36) + Math.random().toString(36).slice(2, 8);
  }

  function normalize(r) {
    r = r || {};
    // A deleted card is kept as a small marker so the deletion can sync to other devices.
    if (r.deleted === true) return { id: str(r.id) || newId(), deleted: true, updated: typeof r.updated === "number" ? r.updated : Date.now() };
    return {
      id: str(r.id) || newId(),
      title: str(r.title) || "Untitled",
      category: str(r.category),
      servings: str(r.servings),
      time: str(r.time),
      color: COLORS.indexOf(r.color) >= 0 ? r.color : "white",
      ingredients: list(r.ingredients),
      steps: list(r.steps),
      notes: str(r.notes),
      updated: typeof r.updated === "number" ? r.updated : Date.now(),
      from: list(r.from).slice(-30)
    };
  }

  var recipes = load();
  var listeners = [];

  function changed() { listeners.forEach(function (fn) { fn(); }); }
  function live(r) { return !r.deleted; }

  function load() {
    try {
      var raw = window.localStorage.getItem(KEY);
      if (raw) return JSON.parse(raw).map(normalize);
    } catch (e) { /* storage unavailable or damaged: start from samples */ }
    return SAMPLES.map(normalize);
  }

  function save() {
    try { window.localStorage.setItem(KEY, JSON.stringify(recipes)); } catch (e) { /* ignore */ }
  }

  /** "From Jo", "From Jo · passed along by Sam → Alex", or "" for your own cards. */
  function fromLine(r) {
    var c = r.from || [];
    if (!c.length) return "";
    var rest = c.slice(1);
    var line = "From " + c[0];
    if (rest.length > 3) line += " · passed along by … → " + rest.slice(-3).join(" → ");
    else if (rest.length) line += " · passed along by " + rest.join(" → ");
    return line;
  }

  function metaLine(r) {
    var parts = [];
    if (r.servings) parts.push("Serves " + r.servings);
    if (r.time) parts.push("⏱ " + r.time);
    return parts.join(" · ");
  }

  function find(id) { for (var i = 0; i < recipes.length; i++) if (recipes[i].id === id) return recipes[i]; return null; }

  function put(rec) {
    var found = false;
    recipes = recipes.map(function (x) { if (x.id === rec.id) { found = true; return rec; } return x; });
    if (!found) recipes.push(rec);
  }

  return {
    all: function () { return recipes.filter(live); },
    get: function (id) { var r = find(id); return r && live(r) ? r : null; },
    upsert: function (r) {
      var rec = normalize(r);
      put(rec);
      save();
      changed();
      return rec;
    },
    remove: function (id) {
      put({ id: id, deleted: true, updated: Date.now() });
      save();
      changed();
    },
    /** Every card (deleted ones too) edited on this fridge after the given time, for sending to the sync service. */
    changedSince: function (t) { return recipes.filter(function (r) { return r.updated > t; }); },
    /** Takes a card from the sync service unless this fridge has a newer edit. Returns true if anything changed. */
    applyRemote: function (list) {
      var any = false;
      list.forEach(function (raw) {
        var r = normalize(raw);
        var mine = find(r.id);
        if (!mine || r.updated > mine.updated) { put(r); any = true; }
      });
      if (any) { save(); changed(); }
      return any;
    },
    onChange: function (fn) { listeners.push(fn); },
    categories: function () {
      var seen = {};
      recipes.filter(live).forEach(function (r) { if (r.category) seen[r.category] = true; });
      return Object.keys(seen).sort();
    },
    matches: function (r, q) {
      if (!q) return true;
      q = q.toLowerCase();
      return [r.title, r.category, r.notes].concat(r.ingredients, r.steps).join(" ").toLowerCase().indexOf(q) >= 0;
    },
    list: list,
    normalize: normalize,
    fromLine: fromLine,
    metaLine: metaLine
  };
})();
