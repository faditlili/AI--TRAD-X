# Model runtime

Defines a backend-neutral model lifecycle. GGUF and MLC adapters must be separate implementations with explicit ABI, tokenizer, model metadata, cancellation, memory-budget and unload behavior. Never load an unverified model artifact. The current runtime is a contract-level foundation, not a bundled inference engine.


## Artifact loading safeguards

- The runtime verifies that the artifact is a readable local file, its actual byte length matches the declared size, and its SHA-256 matches the manifest before unloading an already active model.
- The granted memory budget must be positive and at least as large as the artifact. The device-level arbiter remains responsible for producing a conservative budget.
- A failed native backend initialization triggers best-effort backend unload and leaves the runtime without an active model. A failed unload also clears the active reference so inference fails closed.
- Re-loading is a no-op only for an exactly identical artifact descriptor, not merely a matching ID.
- This is still a backend-neutral lifecycle. No GGUF/MLC native library, model weights, or production inference adapter is included yet.
