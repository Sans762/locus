# DoubleNext threat model

## Assets
User conversations, saved memories, imported model files, local files and Android app-launch capability.

## Trust boundaries
- The local model is untrusted input: it can emit malformed JSON, invented tool names, prompt-injection text or misleading content.
- Memory and tool output are untrusted data and must never modify tool permissions.
- Android intents may cross into other installed applications.
- Model files are user-selected data; the importer must not trust their name or reported size.

## Controls
- Allowlist-only tool registry.
- Strict JSON object parsing and canonical argument hashing.
- Bounded input/output size, per-tool timeout and a maximum of three tool rounds.
- All non-read-only tools require an explicit user approval.
- Approval is bound to the exact tool definition and canonical arguments.
- App launch accepts only a validated package name and uses PackageManager's launch intent.
- Model import enforces .gguf, 8 GB maximum, free-space reserve and SHA-256.
- App-private storage for imported models, chat, memories and audit.
- Audit events omit arguments and tool output.
- No INTERNET permission and no shell/accessibility/browser automation in the current build.

## Known gaps
- No sandboxed Linux process boundary yet.
- No encrypted export/restore.
- No device runtime fuzzing or penetration test.
- No native model sandbox beyond the app process; malformed model files can still crash native inference.
- User approval UI is implemented for app launch, but the complete phone permission and rollback model remains future work.
