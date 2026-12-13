# Double Product Requirements

## Goal
A personal, phone-resident AI agent that can converse, remember, research and perform permitted tasks. It must remain useful when offline.

## Non-goals
- A generic cloud chatbot wrapper.
- A PC-hosted runtime.
- Unrestricted shell access or silent device control.
- Automatic self-modification of executable code.
- Claiming that a model has been trained or improved when only memories/prompts were updated.

## User-facing capabilities
### Conversation
- Streaming responses, stop generation, regenerate and conversation history.
- Thai/English language matching.
- Explicit model selection and model health diagnostics.
- Offline mode indicator and clear network boundary.

### Memory
- Explicit save, edit, delete, search and pin.
- Separate profile, episodic, project, skill and knowledge records.
- Source, timestamp, confidence and retention policy per record.
- Encrypted backup export/import with schema version and integrity check.

### Agent
- Understand request, produce plan, ask clarifying questions only when essential.
- Typed tools; no arbitrary model-generated shell commands.
- Risk-based approval before side effects.
- Progress, cancellation, timeout, rollback where supported, and audit history.
- Verify the real postcondition before reporting success.

### Voice
- Push-to-talk first; optional wake word only after power/privacy tests.
- Offline speech recognition and speech synthesis.
- Microphone permission visible and revocable.
- Audio is not retained by default.

### Research
- Disabled by default until user enables network access.
- Fetch only through a dedicated research module.
- Source citations and date metadata.
- Never send private memory or local files to a remote service by default.

### Device tools
- Android intents, share sheet, selected files, notifications and accessibility only through explicit user permissions.
- No hidden background control.
- Sensitive actions require confirmation.

### Linux workspace
- Bundled userland, not Termux.
- Rootless isolation, private workspace storage and explicit network toggle.
- Desktop GUI is a separate phase; terminal-only prototype must pass isolation tests first.
- No host Android filesystem access except user-granted folders.

## Quality attributes
- Cold start and model load time measured on target hardware.
- Memory ceiling, thermal throttling and battery drain measured under sustained inference.
- Crash-free lifecycle across background/foreground, process death and low-memory events.
- Offline acceptance suite.
- Accessibility, dynamic font size and one-handed operation.
