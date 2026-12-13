# Security model

## Protected assets
Personal memories, conversations, imported models, local files, microphone audio, workspace data and device capabilities.

## Trust boundaries
- Model output is untrusted.
- Web pages and tool results are untrusted.
- Third-party native libraries are isolated behind narrow interfaces.
- Workspace processes are untrusted and must not access app secrets or arbitrary shared storage.

## Controls
- No arbitrary shell tool in the agent.
- Static allowlist of typed tools.
- Default-deny permissions and exact-action approval.
- App-private storage; Android Keystore-backed encryption for export keys.
- Content size limits, path normalization and archive traversal checks.
- Redacted audit logs; never log raw private prompts or tool payloads.
- Network disabled until user opt-in; research module cannot access memory store.
- Cancellation and resource quotas for all long-running operations.
- Dependency and model provenance manifest.

## Threats to test
Prompt injection, malicious web content, tool schema confusion, path traversal, symlink escape, archive bombs, denial of service, native crashes, model file corruption, unauthorized network access and stale approvals.
