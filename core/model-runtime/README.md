# Model runtime

Defines a backend-neutral model lifecycle. GGUF and MLC adapters must be separate implementations with explicit ABI, tokenizer, model metadata, cancellation, memory-budget and unload behavior. Never load an unverified model artifact. The current runtime is a contract-level foundation, not a bundled inference engine.

## Artifact loading safeguards

- The runtime checks source readability, declared byte length, and SHA-256 while copying the artifact into a caller-provided app-private cache.
- The staged copy is flushed, made read-only, atomically moved into a content-addressed path, and verified again before a backend receives it. Existing cache entries are re-verified before reuse.
- The active model is not unloaded until staging and integrity verification succeed. This avoids a source-file mutation after initial verification from changing the bytes handed to the backend.
- The granted memory budget must be positive and at least as large as the artifact. The device-level arbiter remains responsible for producing a conservative budget that includes native runtime, KV cache, context and temporary buffers.
- A failed native backend initialization triggers best-effort backend unload and leaves the runtime without an active model. A failed unload also clears the active reference so inference fails closed.
- Re-loading is a no-op only for an exactly identical staged artifact descriptor.
- The cache directory must be private to the application. Cache retention/eviction and crash recovery are storage-layer responsibilities and are not claimed here.
- This is still a backend-neutral lifecycle. No GGUF/MLC native library, model weights, or production inference adapter is included yet.
