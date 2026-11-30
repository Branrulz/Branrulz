/**
 * Storage on Cloudflare D1 (SQLite). Every write is a small batch, which D1
 * runs as one transaction.
 */
export class D1Store {
  constructor(db) {
    this.db = db;
  }

  async createBox(id, tokenHash, now) {
    await this.db.batch([
      this.db.prepare("INSERT INTO boxes (id, created, rev) VALUES (?, ?, 0)").bind(id, now),
      this.db.prepare("INSERT INTO tokens (token_hash, box_id) VALUES (?, ?)").bind(tokenHash, id),
    ]);
  }

  async addToken(boxId, tokenHash) {
    await this.db.prepare("INSERT INTO tokens (token_hash, box_id) VALUES (?, ?)").bind(tokenHash, boxId).run();
  }

  async boxByTokenHash(hash) {
    return this.db
      .prepare("SELECT boxes.id AS id, boxes.rev AS rev FROM tokens JOIN boxes ON boxes.id = tokens.box_id WHERE tokens.token_hash = ?")
      .bind(hash)
      .first();
  }

  async putPairCode(code, boxId, expires, now) {
    await this.db.batch([
      this.db.prepare("DELETE FROM pair_codes WHERE expires < ? OR box_id = ?").bind(now, boxId),
      this.db.prepare("INSERT INTO pair_codes (code, box_id, expires) VALUES (?, ?, ?)").bind(code, boxId, expires),
    ]);
  }

  /** Uses up a pairing code. Returns the box id, or null if the code is wrong or expired. */
  async takePairCode(code, now) {
    const row = await this.db.prepare("SELECT box_id FROM pair_codes WHERE code = ? AND expires >= ?").bind(code, now).first();
    if (!row) return null;
    await this.db.prepare("DELETE FROM pair_codes WHERE code = ?").bind(code).run();
    return row.box_id;
  }

  async recipeCount(boxId) {
    const row = await this.db.prepare("SELECT COUNT(*) AS n FROM recipes WHERE box_id = ?").bind(boxId).first();
    return row ? row.n : 0;
  }

  /**
   * Saves each incoming card unless the box already has a newer edit of it.
   * Every saved card gets the next revision number, so devices can fetch
   * "everything since revision N". (A skipped card just leaves a harmless gap.)
   */
  async applyChanges(boxId, recipes) {
    const statements = [];
    for (const r of recipes) {
      statements.push(
        this.db.prepare(
          `INSERT INTO recipes (box_id, id, data, updated, deleted, rev)
           VALUES (?1, ?2, ?3, ?4, ?5, (SELECT rev + 1 FROM boxes WHERE id = ?1))
           ON CONFLICT (box_id, id) DO UPDATE SET
             data = excluded.data, updated = excluded.updated, deleted = excluded.deleted, rev = excluded.rev
           WHERE excluded.updated > recipes.updated`,
        ).bind(boxId, r.id, JSON.stringify(r), r.updated, r.deleted ? 1 : 0),
        this.db.prepare("UPDATE boxes SET rev = rev + 1 WHERE id = ?").bind(boxId),
      );
    }
    if (statements.length) await this.db.batch(statements);
    const row = await this.db.prepare("SELECT rev FROM boxes WHERE id = ?").bind(boxId).first();
    return row ? row.rev : 0;
  }

  async changesSince(boxId, since, limit) {
    const res = await this.db
      .prepare("SELECT data, rev FROM recipes WHERE box_id = ? AND rev > ? ORDER BY rev LIMIT ?")
      .bind(boxId, since, limit)
      .all();
    return res.results || [];
  }
}
