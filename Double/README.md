# Double — rebuild status

**This folder is a superseded prototype, not the distributable Double application.**

The earlier standalone Compose shell was the wrong foundation: it duplicated only a tiny chat screen while this repository's root Android app already contains the agent, planning, tool execution, approvals, memory, browser, Linux workspace, terminal, model routing and test infrastructure.

The rebuild will transform the root application into Double in controlled, testable stages. The root app is the source of truth; do not install or distribute the prototype in this folder.

See [the full rebuild plan](REBUILD_PLAN.md) for product constraints, architecture, migration rules, release gates and the verified current status.

## Current prototype status

- Not a complete AI agent.
- Build currently fails: `LocalLlmRuntime.reply` expects `Flow<String>`, but LiteRT-LM emits `Flow<Message>`.
- No verified APK and no verified Xiaomi 17T Pro device test.
