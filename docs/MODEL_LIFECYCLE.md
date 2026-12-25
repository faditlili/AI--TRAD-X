# Local model lifecycle

Model import is not model trust. Verify file size, format metadata, SHA-256 checksum, expected architecture, tokenizer files, runtime compatibility and ABI before loading.

The lifecycle is discover -> verify -> ready -> load -> inference -> unload. On failure, unload partial state and quarantine the artifact. A memory arbiter reserves RAM for Android and the UI. One heavyweight model is active by default. Thermal pressure, low battery and memory pressure can pause or unload inference.

GGUF and MLC are separate backends. Never assume that a model package built for one runtime can be loaded by another. Native runtime loading requires ABI and platform validation.
