/**
 * Recipe Box sync service.
 *
 * A household's phones and fridge share one "kitchen box". The fridge creates
 * the box and shows a pairing code; a phone trades the code for the box's
 * secret token. After that, each device sends the cards it changed and asks
 * for everything changed since it last looked. If two devices edit the same
 * card, the newest edit wins.
 *
 *   POST /v1/boxes        → { token }                      create a box
 *   POST /v1/pair-codes   → { code, expiresInSeconds }     (token) code for a phone to join
 *   POST /v1/pair         { code } → { token }             join a box
 *   POST /v1/changes      { recipes: [...] } → { cursor }  (token) send changed cards
 *   GET  /v1/changes?since=N → { recipes, cursor, more }   (token) fetch changes
 *   GET  /v1/health       → { ok: true }
 *
 * Uses only the standard web Request/Response API, so the same code runs on
 * Cloudflare Workers and in Node (dev server and tests).
 */

export const LIMITS = {
  recipeBytes: 64 * 1024,
  recipesPerRequest: 200,
  recipesPerBox: 5000,
  changesPerPage: 200,
  pairCodeSeconds: 10 * 60,
};

// No 0/O, 1/I/L: easy to read off a fridge and type on a phone.
const CODE_ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";

const CORS = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
  "Access-Control-Allow-Headers": "Authorization, Content-Type",
  "Access-Control-Max-Age": "86400",
};

function json(status, body) {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json; charset=utf-8", "Cache-Control": "no-store", ...CORS },
  });
}

const fail = (status, error) => json(status, { error });

function randomBytes(n) {
  const b = new Uint8Array(n);
  crypto.getRandomValues(b);
  return b;
}

function base64url(bytes) {
  let s = "";
  for (const b of bytes) s += String.fromCharCode(b);
  return btoa(s).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}

const hex = (bytes) => Array.from(bytes, (b) => b.toString(16).padStart(2, "0")).join("");

async function sha256(text) {
  return hex(new Uint8Array(await crypto.subtle.digest("SHA-256", new TextEncoder().encode(text))));
}

function newPairCode() {
  // 8 characters from 31 symbols ≈ 850 billion combinations, valid for 10 minutes, usable once.
  const bytes = randomBytes(8);
  let code = "";
  for (const b of bytes) code += CODE_ALPHABET[b % CODE_ALPHABET.length];
  return code;
}

/** "abcd-efgh", "ABCD EFGH" → "ABCDEFGH" */
export function cleanCode(input) {
  return String(input || "").toUpperCase().replace(/[^A-Z0-9]/g, "");
}

async function readJson(request, maxBytes) {
  const text = await request.text();
  if (text.length > maxBytes) throw new HttpError(413, "Too much data in one request.");
  try {
    return text ? JSON.parse(text) : {};
  } catch {
    throw new HttpError(400, "That wasn't valid JSON.");
  }
}

class HttpError extends Error {
  constructor(status, message) {
    super(message);
    this.status = status;
  }
}

async function authenticate(request, store) {
  const header = request.headers.get("Authorization") || "";
  const token = header.startsWith("Bearer ") ? header.slice(7).trim() : "";
  if (token.length < 20) throw new HttpError(401, "This device isn't linked to a kitchen box.");
  const box = await store.boxByTokenHash(await sha256(token));
  if (!box) throw new HttpError(401, "This device's link has stopped working. Link it again.");
  return box;
}

/** Checks one incoming card; the service only needs its id, edit time and whether it was deleted. */
function validRecipe(r) {
  if (!r || typeof r !== "object" || Array.isArray(r)) return null;
  if (typeof r.id !== "string" || !r.id || r.id.length > 100) return null;
  if (typeof r.updated !== "number" || !isFinite(r.updated) || r.updated < 0) return null;
  const clean = { ...r, deleted: r.deleted === true };
  if (JSON.stringify(clean).length > LIMITS.recipeBytes) return null;
  return clean;
}

export async function handle(request, store, now = Date.now()) {
  if (request.method === "OPTIONS") return new Response(null, { status: 204, headers: CORS });
  const url = new URL(request.url);
  const route = `${request.method} ${url.pathname.replace(/\/+$/, "")}`;

  try {
    switch (route) {
      case "GET /v1/health":
        return json(200, { ok: true });

      case "POST /v1/boxes": {
        const token = base64url(randomBytes(32));
        await store.createBox(hex(randomBytes(16)), await sha256(token), now);
        return json(201, { token });
      }

      case "POST /v1/pair-codes": {
        const box = await authenticate(request, store);
        const code = newPairCode();
        await store.putPairCode(code, box.id, now + LIMITS.pairCodeSeconds * 1000, now);
        return json(200, { code, expiresInSeconds: LIMITS.pairCodeSeconds });
      }

      case "POST /v1/pair": {
        const body = await readJson(request, 1024);
        const code = cleanCode(body.code);
        if (code.length !== 8) return fail(400, "Pairing codes are 8 letters and numbers.");
        const boxId = await store.takePairCode(code, now);
        if (!boxId) return fail(404, "That code didn't work. Codes last 10 minutes and work once — get a new one on the fridge.");
        // Each linked device gets its own token for the same box.
        const token = base64url(randomBytes(32));
        await store.addToken(boxId, await sha256(token));
        return json(200, { token });
      }

      case "POST /v1/changes": {
        const box = await authenticate(request, store);
        const body = await readJson(request, LIMITS.recipeBytes * LIMITS.recipesPerRequest);
        if (!Array.isArray(body.recipes)) return fail(400, "Expected { recipes: [...] }.");
        if (body.recipes.length > LIMITS.recipesPerRequest) return fail(413, `Send at most ${LIMITS.recipesPerRequest} cards at a time.`);
        const recipes = body.recipes.map(validRecipe);
        if (recipes.some((r) => !r)) return fail(400, "One of the cards was missing its id or edit time, or was too big.");
        if ((await store.recipeCount(box.id)) + recipes.length > LIMITS.recipesPerBox) return fail(413, "This kitchen box is full.");
        const cursor = await store.applyChanges(box.id, recipes);
        return json(200, { cursor });
      }

      case "GET /v1/changes": {
        const box = await authenticate(request, store);
        const since = Math.max(0, parseInt(url.searchParams.get("since") || "0", 10) || 0);
        const rows = await store.changesSince(box.id, since, LIMITS.changesPerPage + 1);
        const more = rows.length > LIMITS.changesPerPage;
        const page = rows.slice(0, LIMITS.changesPerPage);
        return json(200, {
          recipes: page.map((row) => JSON.parse(row.data)),
          cursor: page.length ? page[page.length - 1].rev : since,
          more,
        });
      }

      default:
        return fail(404, "Not found.");
    }
  } catch (e) {
    if (e instanceof HttpError) return fail(e.status, e.message);
    console.error(e);
    return fail(500, "Something went wrong on the sync service.");
  }
}
