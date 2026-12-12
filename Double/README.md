# Double — independent Android AI agent

Double is a new Android application in this folder. It is not a renamed Locus app. The root Locus project is separate and must remain unchanged.

- Application ID: `ai.doubleassistant`
- Runtime target: Android phone itself; Xiaomi 17T Pro is the primary device target.
- Architecture and release gates: [REBUILD_PLAN.md](REBUILD_PLAN.md).

## Honest status

The current app is an early local-model chat foundation, not yet a complete AI agent. It does not yet include the full agent loop, persistent memory, general-purpose tools, voice or optional Linux workspace. No APK or device test is claimed until CI and device validation pass.

The LiteRT-LM stream adapter has been corrected to convert emitted `Message` chunks into text. CI must verify this change before it is treated as working.
