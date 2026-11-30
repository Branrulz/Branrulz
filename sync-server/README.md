# Recipe Box sync service 🔄

Keeps Recipe Box in step between your **phones** ([Android app](../recipe-box-android/)) and your **fridge** ([Family Hub app](../recipe-box-fridge/)). It runs on **Cloudflare Workers**, with recipes stored in Cloudflare's **D1** database.

## How it works
- **Link once:** the fridge creates your household's *kitchen box* and shows an 8-character code. On a phone, choose **⋯ → Link to fridge** and type the code.
  - Codes last 10 minutes and work once.
  - Each linked device gets its own secret key. Only a fingerprint (SHA-256 hash) of each key is stored.
- **Then it's automatic:** each device sends the cards it changed and fetches cards changed elsewhere. That happens every 30 seconds while the app is open, and about 1.5 seconds after you change something.
- **Newest edit wins** if two devices change the same card. Deleted cards are passed along too, so a card deleted on one device disappears on the others.

## Put it online (about 10 minutes, free)
You need [Node.js](https://nodejs.org) on your computer and a free [Cloudflare account](https://dash.cloudflare.com/sign-up).

1. Sign in to Cloudflare from this folder. This opens your browser:
   ```bash
   cd sync-server
   ```
   ```bash
   npx wrangler login
   ```
2. Create the database:
   ```bash
   npx wrangler d1 create recipe-box-sync
   ```
   Copy the `database_id` it prints into `wrangler.toml`, replacing `REPLACE_WITH_YOUR_DATABASE_ID`.
3. Set up the tables:
   ```bash
   npx wrangler d1 execute recipe-box-sync --remote --file=schema.sql
   ```
4. Deploy:
   ```bash
   npx wrangler deploy
   ```
   It prints your service's address, something like `https://recipe-box-sync.<your-name>.workers.dev`. Open `<that address>/v1/health` in a browser; it should say `{"ok":true}`.
5. Tell the apps where it is:
   - **Fridge:** put the address in `recipe-box-fridge/js/config.js` as `syncUrl`.
   - **Phone:** either type it in the app under **⋯ → Link to fridge → Change sync service address**, or build it in by adding `recipeBoxSyncUrl=https://...` to `recipe-box-android/gradle.properties`.

### Cost
A household is small: a fridge syncing every 30 seconds all day makes a few thousand requests a day. That fits easily within Cloudflare's free tier for Workers and D1 (check Cloudflare's current limits). If you publish the app to lots of households, plan for Cloudflare's paid plan.

## Try it on your own computer
```bash
npm run dev
```
That runs the service at `http://localhost:8787`, storing data in `dev.sqlite` and using Node's built-in SQLite instead of D1. Point the fridge app at it for testing.

## Tests
```bash
npm test
```
The tests cover linking, sharing both ways, newest edit wins, deletions, single-use and expiring codes, boxes staying private from each other, size limits, paging, and access from the fridge's browser. They run the real database queries on Node's built-in SQLite, which is what D1 is built on.

The phone app has its own test against a running service:
```bash
SYNC_TEST_URL=http://localhost:8787 ./gradlew testDebugUnitTest
```
Run it from `recipe-box-android`.

## API
| Request | What it does |
|---|---|
| `POST /v1/boxes` → `{token}` | Create a kitchen box (the fridge does this) |
| `POST /v1/pair-codes` → `{code, expiresInSeconds}` | 🔑 Get a code for a phone to join |
| `POST /v1/pair` `{code}` → `{token}` | Join a box with a code |
| `POST /v1/changes` `{recipes:[…]}` → `{cursor}` | 🔑 Send changed cards (up to 200 at a time) |
| `GET /v1/changes?since=N` → `{recipes, cursor, more}` | 🔑 Fetch cards changed since `N` |
| `GET /v1/health` | Check it's running |

🔑 = needs `Authorization: Bearer <token>`. Cards use the same JSON format as the apps' exports. A deleted card is sent as `{id, deleted: true, updated}`.

## Files
- `src/handler.js`: the service. It uses standard web requests, so it runs on Workers and in Node.
- `src/store-d1.js`: database queries
- `src/worker.js`: Cloudflare entry point
- `schema.sql`: tables
- `dev-server.js`: run it locally
- `test/`: tests, plus a stand-in for D1 built on Node's SQLite
