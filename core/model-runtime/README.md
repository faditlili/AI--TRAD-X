# Model runtime

Defines a backend-neutral model lifecycle. GGUF and MLC adapters must remain separate implementations with explicit ABI, tokenizer, model metadata, cancellation, memory-budget and unload behavior. Never load an unverified model artifact. This module does not currently bundle a native inference engine or claim production inference support.

## GGUF import validation

- Import streams the source into app-private storage while calculating SHA-256; the staged copy is flushed, made read-only, atomically moved into a content-addressed path, and verified again before a backend can receive it.
- GGUF v2/v3 validation parses bounded metadata values and tensor descriptors rather than accepting the 24-byte fixed header alone.
- The parser validates UTF-8 strings, unique metadata/tensor names, scalar and array types, alignment metadata, supported tensor block types, dimension arithmetic, tensor offset alignment, non-overlapping tensor ranges and file bounds.
- Unknown metadata/tensor types, unsupported tensor encodings, truncated values, excessive counts, overflow, invalid alignment and malformed payload ranges fail closed. The supported tensor type table is intentionally explicit; unsupported newer encodings must not be silently treated as valid.
- SHA-256 proves byte identity, not model provenance or safety. A structurally valid GGUF is not automatically trusted or executable.

## Runtime lifecycle safeguards

- The runtime publishes IDLE, LOADING, READY, GENERATING, UNLOADING and FAILED states. Rejected device-policy or memory-budget requests are observable instead of silently leaving an old state on screen.
- If a replacement model fails to initialize, the runtime best-effort unloads the partial backend and restores the previous model. A successful restoration remains READY while retaining the replacement error for diagnosis.
- The granted memory budget must include resident weights, KV cache, workspace, GPU reservation and safety margin from a validated model manifest or backend profile. File size alone is not a sufficient estimate.
- Missing memory, thermal or power telemetry fails closed. The Android production path must use the device-aware overload.
- Cache retention/eviction and crash recovery are storage-layer responsibilities and are not claimed here.

## Explicit capability boundary

No GGUF/MLC native library, tokenizer runtime, model weights or production inference adapter is included yet. AI Studio therefore reports inference unavailable even when a GGUF file passes structural and checksum validation. Import success must never be displayed as model READY.
