// Cloudflare Workers entry point. The D1 database is bound as DB in wrangler.toml.
import { handle } from "./handler.js";
import { D1Store } from "./store-d1.js";

export default {
  fetch(request, env) {
    return handle(request, new D1Store(env.DB));
  },
};
