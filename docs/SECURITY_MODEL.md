# Security model

- Never commit credentials, exchange secrets, signing keys, personal data or model weights.
- Scope exchange API keys to minimum permissions; withdrawal permission is not required.
- Use Android Keystore-backed key protection where supported.
- Treat model output, news and remote responses as untrusted.
- Validate network and persisted input at module boundaries.
- Audit security-sensitive transitions without logging secrets.
- Authenticate and encrypt backups; validate integrity before restore.
- Release builds must not be debuggable or contain test credentials.
