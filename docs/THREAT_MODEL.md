# Threat model

## Assets
Exchange API credentials, AI provider credentials, portfolio and trading history, local model files and integrity metadata, backups, strategy configuration and audit records.

## Threat actors and failure sources
Malicious apps with normal sandbox access, device loss, rooted or modified environments, phishing and clipboard leakage, malicious news/model prompt injection, compromised dependencies, network interception attempts, corrupted storage, accidental exports and unauthorized physical access.

## Security boundaries
- Android application sandbox and private internal storage.
- Keystore-protected cryptographic keys.
- Biometric-gated protected operations.
- TLS-validated remote provider connections.
- Strict separation between AI advisory interfaces and deterministic trading/risk controls.
- Explicit export and backup boundaries.

## Residual risks
A compromised/rooted OS, accessibility abuse, malicious firmware, physical coercion, exchange-side compromise and vulnerabilities in native model runtimes cannot be fully eliminated by app code. The app must expose security posture, fail closed for protected functions and avoid claiming absolute security.

## Required release evidence
Threat-model review, dependency/SBOM review, static analysis, secret scan, backup/restore test, authentication tests, network tests, native library review, release signing verification and physical-device validation.
