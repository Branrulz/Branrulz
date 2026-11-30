import { test } from "node:test";
import assert from "node:assert/strict";
import { handle, LIMITS } from "../src/handler.js";
import { D1Store } from "../src/store-d1.js";
import { openD1 } from "./d1-shim.js";

/** A fake device talking to the service. */
function setup() {
  const store = new D1Store(openD1());
  let clock = 1_000_000;
  const call = async (method, path, { token, body } = {}) => {
    const headers = { "Content-Type": "application/json" };
    if (token) headers.Authorization = `Bearer ${token}`;
    const res = await handle(new Request(`https://sync.test${path}`, { method, headers, body: body ? JSON.stringify(body) : undefined }), store, clock);
    return { status: res.status, body: await res.json(), headers: res.headers };
  };
  return { call, tick: (ms) => (clock += ms) };
}

async function linkFridgeAndPhone(call) {
  const fridge = (await call("POST", "/v1/boxes")).body.token;
  const { code } = (await call("POST", "/v1/pair-codes", { token: fridge })).body;
  const phone = (await call("POST", "/v1/pair", { body: { code: code.slice(0, 4) + "-" + code.slice(4).toLowerCase() } })).body.token;
  return { fridge, phone };
}

const card = (id, updated, extra = {}) => ({ id, title: `Card ${id}`, updated, ingredients: ["salt"], steps: ["stir"], ...extra });

test("a phone links to the fridge with the code and they share cards both ways", async () => {
  const { call } = setup();
  const { fridge, phone } = await linkFridgeAndPhone(call);
  assert.ok(fridge && phone && fridge !== phone, "each device gets its own token");

  await call("POST", "/v1/changes", { token: phone, body: { recipes: [card("a", 10, { from: ["Grandma Jo"] }), card("b", 10)] } });
  const onFridge = (await call("GET", "/v1/changes?since=0", { token: fridge })).body;
  assert.deepEqual(onFridge.recipes.map((r) => r.id).sort(), ["a", "b"]);
  assert.deepEqual(onFridge.recipes.find((r) => r.id === "a").from, ["Grandma Jo"], "the card arrives whole");

  await call("POST", "/v1/changes", { token: fridge, body: { recipes: [card("c", 20)] } });
  const onPhone = (await call("GET", `/v1/changes?since=${onFridge.cursor}`, { token: phone })).body;
  assert.deepEqual(onPhone.recipes.map((r) => r.id), ["c"], "only what changed since last time");
});

test("the newest edit wins, whichever arrives first", async () => {
  const { call } = setup();
  const { fridge, phone } = await linkFridgeAndPhone(call);
  await call("POST", "/v1/changes", { token: phone, body: { recipes: [card("a", 50, { title: "Phone edit (newer)" })] } });
  await call("POST", "/v1/changes", { token: fridge, body: { recipes: [card("a", 40, { title: "Fridge edit (older)" })] } });
  const all = (await call("GET", "/v1/changes?since=0", { token: fridge })).body.recipes;
  assert.equal(all.length, 1);
  assert.equal(all[0].title, "Phone edit (newer)");
});

test("deleting a card reaches the other device", async () => {
  const { call } = setup();
  const { fridge, phone } = await linkFridgeAndPhone(call);
  await call("POST", "/v1/changes", { token: phone, body: { recipes: [card("a", 10)] } });
  const first = (await call("GET", "/v1/changes?since=0", { token: fridge })).body;
  await call("POST", "/v1/changes", { token: phone, body: { recipes: [{ id: "a", updated: 20, deleted: true }] } });
  const next = (await call("GET", `/v1/changes?since=${first.cursor}`, { token: fridge })).body;
  assert.equal(next.recipes.length, 1);
  assert.equal(next.recipes[0].deleted, true);
});

test("pairing codes are single-use and expire after 10 minutes", async () => {
  const { call, tick } = setup();
  const fridge = (await call("POST", "/v1/boxes")).body.token;
  const { code, expiresInSeconds } = (await call("POST", "/v1/pair-codes", { token: fridge })).body;
  assert.equal(expiresInSeconds, 600);
  assert.match(code, /^[A-HJKMNP-Z2-9]{8}$/);
  assert.equal((await call("POST", "/v1/pair", { body: { code } })).status, 200);
  assert.equal((await call("POST", "/v1/pair", { body: { code } })).status, 404, "second use fails");

  const late = (await call("POST", "/v1/pair-codes", { token: fridge })).body.code;
  tick(LIMITS.pairCodeSeconds * 1000 + 1);
  assert.equal((await call("POST", "/v1/pair", { body: { code: late } })).status, 404, "expired");
  assert.equal((await call("POST", "/v1/pair", { body: { code: "SHORT" } })).status, 400);
});

test("boxes are private: tokens only see their own box", async () => {
  const { call } = setup();
  const a = await linkFridgeAndPhone(call);
  const b = await linkFridgeAndPhone(call);
  await call("POST", "/v1/changes", { token: a.phone, body: { recipes: [card("secret", 1)] } });
  assert.equal((await call("GET", "/v1/changes?since=0", { token: b.fridge })).body.recipes.length, 0);
  assert.equal((await call("GET", "/v1/changes?since=0", { token: "not-a-real-token-at-all-123" })).status, 401);
  assert.equal((await call("GET", "/v1/changes?since=0")).status, 401);
});

test("bad cards are refused and big boxes come back in pages", async () => {
  const { call } = setup();
  const { phone } = await linkFridgeAndPhone(call);
  assert.equal((await call("POST", "/v1/changes", { token: phone, body: { recipes: [{ title: "no id" }] } })).status, 400);
  assert.equal((await call("POST", "/v1/changes", { token: phone, body: { recipes: [card("big", 1, { notes: "x".repeat(LIMITS.recipeBytes) })] } })).status, 400);

  const many = Array.from({ length: 200 }, (_, i) => card(`c${i}`, 1));
  await call("POST", "/v1/changes", { token: phone, body: { recipes: many } });
  await call("POST", "/v1/changes", { token: phone, body: { recipes: many.slice(0, 50).map((c) => ({ ...c, id: c.id + "x" })) } });
  const page1 = (await call("GET", "/v1/changes?since=0", { token: phone })).body;
  assert.equal(page1.recipes.length, LIMITS.changesPerPage);
  assert.equal(page1.more, true);
  const page2 = (await call("GET", `/v1/changes?since=${page1.cursor}`, { token: phone })).body;
  assert.equal(page2.recipes.length, 50);
  assert.equal(page2.more, false);
});

test("browsers on the fridge can call it (CORS)", async () => {
  const { call } = setup();
  const res = await call("GET", "/v1/health");
  assert.equal(res.headers.get("Access-Control-Allow-Origin"), "*");
  const pre = await handle(new Request("https://sync.test/v1/changes", { method: "OPTIONS" }), new D1Store(openD1()));
  assert.equal(pre.status, 204);
  assert.match(pre.headers.get("Access-Control-Allow-Headers"), /Authorization/);
});
