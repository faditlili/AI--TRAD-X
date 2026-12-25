# Release checklist

- [ ] Repository tree and generated files reviewed.
- [ ] Gradle wrapper scripts and wrapper JAR generated and checked in.
- [ ] Gradle dependency locking and verification metadata enabled.
- [ ] Unit tests, Android lint, CodeQL and secret scan pass.
- [ ] Release build is non-debuggable and R8 optimized.
- [ ] No secrets, test endpoints or private model weights in the APK.
- [ ] APK signature and native ABI contents verified.
- [ ] Android 17 target behavior validated before targetSdk 37.
- [ ] Backup/restore and biometric lifecycle tested on physical devices.
- [ ] Memory, thermal, low battery and network handover tests pass.
- [ ] Release notes and known limitations documented.
