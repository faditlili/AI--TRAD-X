# Model runtime

Defines a backend-neutral model lifecycle. GGUF and MLC adapters must be separate implementations with explicit ABI, tokenizer, model metadata, cancellation, memory-budget and unload behavior. Never load an unverified model artifact. The current runtime is a contract-level foundation, not a bundled inference engine.
