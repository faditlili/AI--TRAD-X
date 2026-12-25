# Android 17 / API 37 readiness

Android 17 is API level 37. The project compiles against API 37, but targetSdk remains 36 until the behavior changes below are tested.

- Mandatory adaptive/resizable behavior on large screens: test phones, tablets, foldables, freeform windows and desktop mode.
- Safer native dynamic code loading: native libraries loaded dynamically must meet Android 17 read-only requirements.
- Local network access restrictions: do not request local-network access unless a real feature requires it; prefer system-mediated pickers when applicable.
- Certificate transparency: test all TLS endpoints and certificate chains under Android 17 defaults.
- Direct NPU access: declare the NPU feature if the selected runtime directly accesses the NPU.
- AppFunctions: treat as experimental until stable; only consider safe, narrow, user-consented read-only capabilities.

Target SDK 37 only after compatibility, security and physical-device acceptance tests pass.
