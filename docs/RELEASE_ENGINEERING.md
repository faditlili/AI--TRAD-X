# Release engineering

## Build reproducibility
Pin Gradle, Android Gradle Plugin, Kotlin, Android SDK and all dependency versions. Use Gradle dependency locking and verification metadata before release. Do not use dynamic versions. Generate an SBOM and retain dependency/license scan results.

## Signing
Release signing credentials must be supplied through protected CI secrets or a local secure environment. Never commit keystores, passwords or signing properties. Keep upload and app-signing key responsibilities separate where applicable.

## Build variants
Debug builds may use local fixtures only. Release builds disable debugging, enable R8 optimization, exclude test endpoints and secrets, and fail if required production configuration is missing.

## Release gates
All JVM tests, Android lint, static analysis, secret scanning, dependency review, APK signature verification, native ABI inspection, backup/restore tests and physical-device smoke tests must pass. A green compile alone is insufficient.
