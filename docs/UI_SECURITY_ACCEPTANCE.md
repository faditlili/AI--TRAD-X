# UI and security acceptance checklist

- [ ] Compose-first UI; no new legacy View-based screens.
- [ ] Material 3 design tokens and adaptive layouts.
- [ ] Correct edge-to-edge, system-bar and IME insets.
- [ ] Dynamic color and manual theme selection.
- [ ] Font scaling, TalkBack, contrast and focus navigation.
- [ ] Responsive phone, tablet, foldable, freeform and multi-window behavior.
- [ ] Biometric/device credential gate for protected vault operations.
- [ ] Keystore-backed encryption keys; report hardware backing capability.
- [ ] AES-GCM authenticated encryption with nonce discipline.
- [ ] No secrets in logs, backups, clipboard or analytics.
- [ ] Explicit component export policy and least-privilege permissions.
- [ ] Backup restore staging, integrity verification and rollback.
- [ ] Thermal/memory-aware model scheduling.
- [ ] Connectivity callbacks and validated-internet handling.
- [ ] User-visible, policy-compliant background sessions only.
- [ ] Security tests, dependency audit and release signing review.
- [ ] Android 17/API 37 behavior-change and native-library tests before targetSdk 37.
