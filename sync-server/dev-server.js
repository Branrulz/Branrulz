// Runs the sync service on your own computer, for testing:  npm run dev
// Phones and the fridge can reach it at http://<this computer's IP>:8787 on the same Wi-Fi.
import { createServer } from "node:http";
import { handle } from "./src/handler.js";
import { D1Store } from "./src/store-d1.js";
import { openD1 } from "./test/d1-shim.js";

const port = Number(process.env.PORT || 8787);
const store = new D1Store(openD1(process.env.DB_FILE || "dev.sqlite"));

createServer(async (req, res) => {
  const chunks = [];
  for await (const c of req) chunks.push(c);
  const body = chunks.length ? Buffer.concat(chunks) : undefined;
  const request = new Request(`http://localhost:${port}${req.url}`, {
    method: req.method,
    headers: req.headers,
    body: req.method === "GET" || req.method === "HEAD" ? undefined : body,
  });
  const response = await handle(request, store);
  res.writeHead(response.status, Object.fromEntries(response.headers));
  res.end(Buffer.from(await response.arrayBuffer()));
}).listen(port, () => console.log(`Recipe Box sync running at http://localhost:${port}`));
