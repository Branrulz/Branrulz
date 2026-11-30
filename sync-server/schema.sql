-- Recipe Box sync: one "kitchen box" per household, shared by its phones and fridge.
CREATE TABLE IF NOT EXISTS boxes (
  id      TEXT PRIMARY KEY,
  created INTEGER NOT NULL,
  rev     INTEGER NOT NULL DEFAULT 0  -- bumps on every change; devices ask for "changes since rev N"
);

-- One secret token per linked device. Only a SHA-256 hash is stored, never the token.
CREATE TABLE IF NOT EXISTS tokens (
  token_hash TEXT PRIMARY KEY,
  box_id     TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS recipes (
  box_id  TEXT NOT NULL,
  id      TEXT NOT NULL,
  data    TEXT NOT NULL,     -- the recipe card as JSON (same format as the apps' exports)
  updated INTEGER NOT NULL,  -- when it was last edited (ms); newest edit wins
  deleted INTEGER NOT NULL DEFAULT 0,
  rev     INTEGER NOT NULL,
  PRIMARY KEY (box_id, id)
);
CREATE INDEX IF NOT EXISTS recipes_by_rev ON recipes (box_id, rev);

-- Short-lived codes shown on the fridge so a phone can join the box.
CREATE TABLE IF NOT EXISTS pair_codes (
  code    TEXT PRIMARY KEY,
  box_id  TEXT NOT NULL,
  expires INTEGER NOT NULL
);
