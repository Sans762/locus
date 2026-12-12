# Double — new standalone Android app

This directory is an independent Android Gradle project. It does not import, include, rename, or depend on the Locus app modules.

- App: Double
- Application ID / namespace: `com.doubleassistant`
- Minimum Android: API 26
- Runtime target: Android phone only; no PC server and no root.

Build from repository root: `./gradlew -p double-app :app:assembleDebug`

This first milestone is only the native app shell. Local inference, persistent memory, Linux execution, voice and autonomous tools are not implemented yet. Do not present this shell as the completed assistant.
