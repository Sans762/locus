# Third-party notices

Double's product logic, application UI, agent orchestration, memory schema and policy code are authored for this project.

The current Android shell uses the following upstream components. Versions are declared in Gradle build files; this notice must be updated whenever dependencies change.

| Component family | Purpose | License |
|---|---|---|
| Kotlin / Kotlin Gradle plugins | Language and compiler integration | Apache License 2.0 |
| Android Gradle Plugin | Android build tooling | Apache License 2.0 |
| AndroidX Activity and Lifecycle | Android lifecycle integration | Apache License 2.0 |
| Jetpack Compose UI, Foundation and Material 3 | Native Android interface toolkit | Apache License 2.0 |
| Gradle | Build system | Apache License 2.0 |
| LiteRT-LM Android | On-device language-model inference runtime; the application owns model selection, chat state, agent policy, and tool execution | Apache License 2.0 |

No third-party assistant application source, branding, product UI, or proprietary model weights are copied into Double. LiteRT-LM is used strictly as an inference engine; Double's runtime lifecycle, model import flow, UI, agent planning, approvals, memory and skills are project code. Model weights have separate model-card licenses and are not bundled in the APK.

Before adding a dependency, record its exact version, source URL, license, redistribution conditions, notices and any model-specific terms. A model's code license does not automatically cover its weights or training data.
