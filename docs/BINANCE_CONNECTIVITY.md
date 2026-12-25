# Binance market connectivity

Public market-data access uses HTTPS REST and read-only WebSocket streams. No exchange API key is required for public klines. Trading credentials are not part of the market-data client.

- REST requests are bounded by timeouts and the provider's maximum page size.
- HTTP 429/418 and Retry-After must feed the provider backoff/rate-limit policy.
- WebSocket sessions are lifecycle-owned, use ping frames and explicit reconnect policy.
- The kline closed flag is preserved. Open candles cannot be used for close-based strategy decisions.
- Reconnect resumes from the persisted checkpoint and performs REST backfill before declaring the feed healthy.
- Never log full response payloads or credentials.
