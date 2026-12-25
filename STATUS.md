# Repository status

## Implemented in the foundation
- Project README and safety principles.
- Gradle multi-module settings.
- Kotlin/JVM contracts for candle validation, integrity inspection, SMA, risk gate, paper orders, advisory AI and audit records.
- Compose-first Android activity with Material 3, edge-to-edge and system dynamic color.
- Initial security and device telemetry contracts.
- Architecture, Android experience, security, device integration, data-integrity and risk-boundary documentation.
- Android Gradle Plugin/Kotlin toolchain upgraded for Android 17 SDK compilation.

## Build configuration
- compileSdk 37; targetSdk 36 pending Android 17 behavior-change and device validation.
- AGP 9.5.0; Gradle wrapper distribution configured for 9.6.0; JDK 17.
- Compose BOM 2026.09.00; Material 3 and adaptive/navigation dependencies.

## Not verified
- Gradle wrapper scripts/JAR are not yet committed.
- Dependency resolution and compilation have not been run.
- Unit and integration tests have not been executed.
- Android installation, native model loading, biometric flows, encryption, thermal and memory behavior have not been tested on a physical device.
- No exchange live-order integration exists.

## Safety
Live trading is not implemented. Risk defaults to disabled. AI remains advisory-only.
