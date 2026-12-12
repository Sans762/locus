# Double — Android app (new native project)

This directory is a clean Android application project. It does not include, import, rename, or depend on the Locus application modules.

## Identity
- App name: Double
- Application ID: `com.doubleassistant`
- Namespace: `com.doubleassistant`
- Minimum Android: 8.0 (API 26)
- Runtime target: Android phone only; no PC server required.

## Build
From the repository root:
`./gradlew -p double-app :app:assembleDebug`

The first milestone is a native Compose shell with an explicit offline-first status. It does **not** claim that local inference, persistent memory, Linux execution, voice, or autonomous tool use are implemented yet. Those will be added as independently testable modules, beginning with an on-device inference adapter and permission-gated tool runtime.

## Design constraints
- No paid model API is required by the architecture.
- No root requirement.
- Do not silently send user content to a remote provider.
- Never display a fabricated model response when the on-device model is unavailable.
