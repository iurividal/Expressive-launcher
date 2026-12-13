# Kumo — Cloudflare Workers AI Backend

Open-source Cloudflare Worker powering **Kumo** inside Expressive Launcher.

## Architecture & Security

- Uses Cloudflare **Workers AI Binding** (`env.AI`) — zero API keys or secrets are embedded in the Android APK or Git history.
- Uses **Cloudflare KV** (`env.AI_LIMITS`) to enforce:
  - A hard global daily budget cap (`8,500 Neurons/day`, safely below Cloudflare's `10,000 free Neurons/day`) so the Worker never incurs paid charges.
  - Per-client sliding minute and daily rate limits using hashed IPs (`SHA-256`, no raw IPs stored).
- Streams normalized Server-Sent Events (`emotion`, `delta`, `tool_call`, `done`, `error`) using `@cf/google/gemma-4-26b-a4b-it` with automatic fallbacks.

## Self-Hosting

1. Install Wrangler: `npm install -g wrangler`
2. Log in: `wrangler login`
3. Create KV namespace: `wrangler kv namespace create expressive-ai-limits`
4. Put the returned namespace ID into `wrangler.jsonc`
5. Deploy: `wrangler deploy`
6. Optionally enter your Worker URL in **Expressive Launcher → Settings → Kumo**.
