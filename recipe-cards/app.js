(() => {
  "use strict";

  const STORAGE_KEY = "recipe-cards:v1";

  const SAMPLE_RECIPES = [
    {
      title: "Buttermilk Pancakes",
      category: "Breakfast",
      servings: "4",
      time: "25 min",
      color: "yellow",
      ingredients: ["2 cups flour", "2 tbsp sugar", "2 tsp baking powder", "1/2 tsp baking soda", "1/2 tsp salt", "2 cups buttermilk", "2 eggs", "3 tbsp melted butter"],
      steps: ["Whisk the dry ingredients in a large bowl.", "In another bowl, whisk buttermilk, eggs and butter.", "Pour wet into dry and stir until just combined (lumps are fine).", "Heat a greased griddle over medium heat.", "Pour 1/4 cup batter per pancake; flip when bubbles form.", "Cook until golden on the second side."],
      notes: "Let the batter rest 5 minutes for fluffier pancakes.",
    },
    {
      title: "Weeknight Chili",
      category: "Dinner",
      servings: "6",
      time: "45 min",
      color: "white",
      ingredients: ["1 lb ground beef", "1 onion, diced", "3 cloves garlic", "2 tbsp chili powder", "1 tsp cumin", "1 can (28 oz) crushed tomatoes", "2 cans kidney beans, drained", "Salt & pepper"],
      steps: ["Brown the beef with the onion in a large pot.", "Add garlic, chili powder and cumin; cook 1 minute.", "Stir in tomatoes and beans.", "Simmer 30 minutes, stirring now and then.", "Season with salt and pepper to taste."],
      notes: "Even better the next day.",
    },
    {
      title: "Chocolate Chip Cookies",
      category: "Dessert",
      servings: "24 cookies",
      time: "30 min",
      color: "pink",
      ingredients: ["1 cup butter, softened", "3/4 cup sugar", "3/4 cup brown sugar", "2 eggs", "1 tsp vanilla", "2 1/4 cups flour", "1 tsp baking soda", "1 tsp salt", "2 cups chocolate chips"],
      steps: ["Preheat oven to 375°F.", "Cream butter and both sugars.", "Beat in eggs and vanilla.", "Mix in flour, baking soda and salt.", "Fold in chocolate chips.", "Drop spoonfuls onto a baking sheet; bake 9–11 minutes."],
      notes: "",
    },
  ];

  // ---------- State ----------
  let recipes = load();
  let currentId = null; // card open in the view dialog
  let editingId = null; // card open in the edit dialog (null = new)

  // ---------- Elements ----------
  const $ = (sel) => document.querySelector(sel);
  const grid = $("#grid");
  const emptyState = $("#emptyState");
  const search = $("#search");
  const categoryFilter = $("#categoryFilter");
  const categoryList = $("#categoryList");
  const viewDialog = $("#viewDialog");
  const flip = $("#flip");
  const viewFront = $("#viewFront");
  const viewBack = $("#viewBack");
  const editDialog = $("#editDialog");
  const editForm = $("#editForm");

  // ---------- Storage ----------
  function load() {
    try {
      const raw = localStorage.getItem(STORAGE_KEY);
      if (raw) return JSON.parse(raw).map(normalize);
    } catch (e) {
      console.warn("Could not read saved recipes", e);
    }
    return SAMPLE_RECIPES.map(normalize);
  }

  function save() {
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(recipes));
    } catch (e) {
      alert("Couldn't save to this browser's storage. Use Export to keep a copy.");
    }
  }

  function normalize(r) {
    const list = (v) => (Array.isArray(v) ? v : String(v || "").split("\n")).map((s) => String(s).trim()).filter(Boolean);
    return {
      id: r.id || newId(),
      title: String(r.title || "Untitled").trim(),
      category: String(r.category || "").trim(),
      servings: String(r.servings || "").trim(),
      time: String(r.time || "").trim(),
      color: ["white", "yellow", "pink", "blue", "green"].includes(r.color) ? r.color : "white",
      ingredients: list(r.ingredients),
      steps: list(r.steps),
      notes: String(r.notes || "").trim(),
      updated: r.updated || Date.now(),
    };
  }

  function newId() {
    return (crypto.randomUUID && crypto.randomUUID()) || "r" + Date.now().toString(36) + Math.random().toString(36).slice(2);
  }

  // ---------- Helpers ----------
  const esc = (s) => String(s).replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));

  // Each card gets a small, stable tilt so the desk looks hand-placed.
  function tiltFor(id) {
    let h = 0;
    for (const ch of id) h = (h * 31 + ch.charCodeAt(0)) | 0;
    return ((Math.abs(h) % 50) / 10 - 2.5).toFixed(1) + "deg";
  }

  function metaLine(r) {
    return [r.servings && `Serves ${esc(r.servings)}`, r.time && `⏱ ${esc(r.time)}`].filter(Boolean).join(" · ");
  }

  function titleRow(r, suffix = "") {
    return `<h2 class="card-title"><span>${esc(r.title)}${suffix}</span>${r.category ? `<span class="tag">${esc(r.category)}</span>` : ""}</h2>`;
  }

  // ---------- Rendering ----------
  function render() {
    const q = search.value.trim().toLowerCase();
    const cat = categoryFilter.value;

    const visible = recipes
      .filter((r) => !cat || r.category === cat)
      .filter((r) => !q || [r.title, r.category, r.notes, ...r.ingredients, ...r.steps].join(" ").toLowerCase().includes(q))
      .sort((a, b) => a.title.localeCompare(b.title));

    grid.innerHTML = visible
      .map((r) => {
        const meta = metaLine(r);
        return `
        <article class="card" tabindex="0" role="button" data-id="${esc(r.id)}" data-color="${r.color}" style="--tilt:${tiltFor(r.id)}"
                 aria-label="Open ${esc(r.title)}">
          ${titleRow(r)}
          ${meta ? `<p class="meta">${meta}</p>` : ""}
          ${r.ingredients.length ? `<ul>${r.ingredients.map((i) => `<li>${esc(i)}</li>`).join("")}</ul>` : `<p class="muted">No ingredients yet</p>`}
        </article>`;
      })
      .join("");

    emptyState.hidden = visible.length > 0;
    emptyState.innerHTML = recipes.length
      ? "No cards match your search."
      : "No cards here yet. Click <strong>+ New card</strong> to write one.";

    renderCategories();
  }

  function renderCategories() {
    const cats = [...new Set(recipes.map((r) => r.category).filter(Boolean))].sort();
    const selected = categoryFilter.value;
    categoryFilter.innerHTML =
      `<option value="">All categories</option>` + cats.map((c) => `<option ${c === selected ? "selected" : ""}>${esc(c)}</option>`).join("");
    if (selected && !cats.includes(selected)) categoryFilter.value = "";
    categoryList.innerHTML = cats.map((c) => `<option value="${esc(c)}">`).join("");
  }

  // ---------- View dialog ----------
  function openView(id) {
    const r = recipes.find((x) => x.id === id);
    if (!r) return;
    currentId = id;
    const meta = metaLine(r);

    viewFront.dataset.color = viewBack.dataset.color = r.color;
    viewFront.innerHTML = `
      ${titleRow(r)}
      ${meta ? `<p class="meta">${meta}</p>` : ""}
      <p class="section-label">Ingredients</p>
      ${r.ingredients.length ? `<ul>${r.ingredients.map((i) => `<li>${esc(i)}</li>`).join("")}</ul>` : `<p class="muted">None listed</p>`}`;
    viewBack.innerHTML = `
      ${titleRow(r, ' <span class="muted" style="font-size:1.2rem">(back)</span>')}
      <p class="section-label">Directions</p>
      ${r.steps.length ? `<ol>${r.steps.map((s) => `<li>${esc(s)}</li>`).join("")}</ol>` : `<p class="muted">None listed</p>`}
      ${r.notes ? `<p class="section-label">Notes</p><p class="notes">${esc(r.notes)}</p>` : ""}`;

    flip.dataset.color = r.color;
    setFlipped(false);
    viewFront.scrollTop = viewBack.scrollTop = 0;
    if (!viewDialog.open) viewDialog.showModal();
  }

  // ---------- Edit dialog ----------
  function openEdit(id = null) {
    editingId = id;
    const r = id ? recipes.find((x) => x.id === id) : null;
    const f = editForm.elements;
    f.title.value = r ? r.title : "";
    f.category.value = r ? r.category : "";
    f.servings.value = r ? r.servings : "";
    f.time.value = r ? r.time : "";
    f.ingredients.value = r ? r.ingredients.join("\n") : "";
    f.steps.value = r ? r.steps.join("\n") : "";
    f.notes.value = r ? r.notes : "";
    f.color.value = r ? r.color : "white";
    editForm.dataset.color = f.color.value;
    editDialog.showModal();
    f.title.focus();
  }

  editForm.addEventListener("change", (e) => {
    if (e.target.name === "color") editForm.dataset.color = e.target.value;
  });

  editForm.addEventListener("submit", (e) => {
    e.preventDefault();
    const data = Object.fromEntries(new FormData(editForm));
    if (!data.title.trim()) return;
    const recipe = normalize({ ...data, id: editingId || undefined, updated: Date.now() });
    if (editingId) {
      recipes = recipes.map((r) => (r.id === editingId ? recipe : r));
    } else {
      recipes.push(recipe);
    }
    save();
    render();
    editDialog.close();
    if (editingId && viewDialog.open) openView(editingId);
  });

  $("#cancelEditBtn").addEventListener("click", () => editDialog.close());

  // ---------- Wiring ----------
  grid.addEventListener("click", (e) => {
    const card = e.target.closest(".card");
    if (card) openView(card.dataset.id);
  });
  grid.addEventListener("keydown", (e) => {
    const card = e.target.closest(".card");
    if (card && (e.key === "Enter" || e.key === " ")) {
      e.preventDefault();
      openView(card.dataset.id);
    }
  });

  $("#newBtn").addEventListener("click", () => openEdit());
  // Tap the folded corner (or double-click the card) to flip it over.
  const flipBtn = $("#flipBtn");
  function setFlipped(on) {
    flip.classList.toggle("flipped", on);
    flipBtn.querySelector(".flip-label").textContent = on ? "↺ Ingredients" : "Directions ↻";
    flipBtn.setAttribute("aria-label", on ? "Flip card back to ingredients" : "Flip card to see directions");
  }
  const toggleFlip = () => setFlipped(!flip.classList.contains("flipped"));
  flipBtn.addEventListener("click", toggleFlip);
  flip.addEventListener("dblclick", (e) => { if (!e.target.closest(".flip-corner")) toggleFlip(); });
  // Expand the open card to fill the screen; remembered between visits.
  const EXPAND_KEY = "recipe-cards:expanded";
  const expandBtn = $("#expandBtn");
  function setExpanded(on) {
    viewDialog.classList.toggle("expanded", on);
    expandBtn.setAttribute("aria-pressed", String(on));
    expandBtn.textContent = on ? "⤡ Shrink" : "⤢ Expand";
    expandBtn.title = on ? "Back to normal size (F)" : "Fill the screen (F)";
    try { localStorage.setItem(EXPAND_KEY, on ? "1" : "0"); } catch (e) {}
  }
  try { setExpanded(localStorage.getItem(EXPAND_KEY) === "1"); } catch (e) { setExpanded(false); }
  expandBtn.addEventListener("click", () => setExpanded(!viewDialog.classList.contains("expanded")));
  viewDialog.addEventListener("keydown", (e) => {
    if (e.target.closest("input, textarea") || e.ctrlKey || e.metaKey || e.altKey) return;
    if (e.key === "f" || e.key === "F") setExpanded(!viewDialog.classList.contains("expanded"));
  });

  $("#editBtn").addEventListener("click", () => openEdit(currentId));
  $("#closeViewBtn").addEventListener("click", () => viewDialog.close());
  $("#printBtn").addEventListener("click", () => window.print());
  $("#deleteBtn").addEventListener("click", () => {
    const r = recipes.find((x) => x.id === currentId);
    if (!r || !confirm(`Throw away the "${r.title}" card?`)) return;
    recipes = recipes.filter((x) => x.id !== currentId);
    save();
    render();
    viewDialog.close();
  });

  // Click on the dark backdrop closes a dialog.
  for (const d of [viewDialog, editDialog]) {
    d.addEventListener("click", (e) => {
      if (e.target === d) d.close();
    });
  }

  search.addEventListener("input", render);
  categoryFilter.addEventListener("change", render);

  // ---------- Export / import ----------
  const plural = (n) => `${n} card${n === 1 ? "" : "s"}`;
  const slug = (s) => s.toLowerCase().replace(/[^a-z0-9]+/g, "-").replace(/^-|-$/g, "") || "recipe";

  function download(filename, data) {
    const blob = new Blob([JSON.stringify(data, null, 2)], { type: "application/json" });
    const a = Object.assign(document.createElement("a"), { href: URL.createObjectURL(blob), download: filename });
    document.body.appendChild(a);
    a.click();
    a.remove();
    setTimeout(() => URL.revokeObjectURL(a.href), 1000);
  }

  // Whole box
  $("#exportBtn").addEventListener("click", () => {
    if (!recipes.length) return alert("There are no cards to export yet.");
    const date = new Date().toISOString().slice(0, 10);
    download(`recipe-box-${date}.json`, { app: "recipe-cards", version: 1, exported: new Date().toISOString(), recipes });
  });

  // Single card, so one recipe can be shared
  $("#exportOneBtn").addEventListener("click", () => {
    const r = recipes.find((x) => x.id === currentId);
    if (r) download(`${slug(r.title)}.json`, { app: "recipe-cards", version: 1, exported: new Date().toISOString(), recipes: [r] });
  });

  // Accepts: a whole-box export, a single-card export, a bare list, or a single recipe object.
  function extractRecipes(data) {
    if (Array.isArray(data)) return data;
    if (data && Array.isArray(data.recipes)) return data.recipes;
    if (data && typeof data === "object" && data.title) return [data];
    throw new Error("No recipe cards found in this file.");
  }

  $("#importLabel").addEventListener("keydown", (e) => {
    if (e.key === "Enter" || e.key === " ") {
      e.preventDefault();
      $("#importInput").click();
    }
  });

  $("#importInput").addEventListener("change", async (e) => {
    const file = e.target.files[0];
    e.target.value = ""; // allow importing the same file again
    if (!file) return;
    try {
      const incoming = extractRecipes(JSON.parse(await file.text()))
        .filter((r) => r && typeof r === "object")
        .map(normalize);
      if (!incoming.length) throw new Error("No recipe cards found in this file.");

      const byId = new Map(recipes.map((r) => [r.id, r]));
      const updates = incoming.filter((r) => byId.has(r.id)).length;
      const added = incoming.length - updates;

      if (updates && !confirm(`This file has ${plural(incoming.length)}. ${plural(updates)} already in your box will be replaced with the imported version. Continue?`)) return;

      for (const r of incoming) byId.set(r.id, r);
      recipes = [...byId.values()];
      save();
      render();
      alert(`Imported ${plural(incoming.length)}: ${added} new, ${updates} updated.`);
    } catch (err) {
      alert("That file couldn't be imported. " + (err instanceof SyntaxError ? "It isn't a valid recipe file." : err.message));
    }
  });

  // Small API used by trade.js (send/receive between phones).
  window.RecipeBox = {
    current: () => recipes.find((x) => x.id === currentId) || null,
    findByTitle: (t) => recipes.find((x) => x.title.toLowerCase() === String(t).trim().toLowerCase()) || null,
    add(r) {
      const recipe = normalize({ ...r, id: newId(), updated: Date.now() });
      recipes.push(recipe);
      save();
      render();
      return recipe;
    },
    open: (id) => openView(id),
    metaText: (r) => [r.servings && `Serves ${r.servings}`, r.time && `⏱ ${r.time}`].filter(Boolean).join(" · "),
  };

  render();
})();
