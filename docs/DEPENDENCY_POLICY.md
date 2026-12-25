# Dependency policy

- Prefer AndroidX and maintained upstream libraries.
- Pin exact versions and use Gradle dependency locking.
- Review license compatibility and include required notices.
- Inspect transitive dependencies, native ABIs and bundled assets.
- Avoid abandoned, unmaintained or opaque binaries.
- Require a test and rollback plan for runtime-critical dependencies.
- Keep AI and provider libraries outside deterministic risk code.
- Never add a dependency only to increase repository file count.
