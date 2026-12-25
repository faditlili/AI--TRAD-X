# Open-source evaluation register

No dependency is approved by popularity alone. Review license and notices, release cadence, maintenance, source and test quality, Android/JVM/NDK compatibility, ABI coverage, transitive dependencies, security posture and runtime footprint.

Candidates:
- MLC LLM: preserve compatible model packaging; verify Android runtime and device GPU behavior.
- llama.cpp: evaluate JNI/NDK ABI and memory lifecycle for GGUF.
- ta4j: inspect Java baseline and D8/Android compatibility before adoption.
- Room / SQLCipher: compare migration, encryption, backup and key lifecycle.
- WorkManager: durable deferrable jobs only, not perpetual WebSocket sessions.
- ConnectivityManager / Android Keystore: prefer platform primitives.

Decision states: ADOPT, ADAPT, REFERENCE_ONLY, REJECT, PENDING_REVIEW. Record exact upstream revision and license before vendoring.
