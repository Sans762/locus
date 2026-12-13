# Test strategy — test-first gates

## Unit tests
- Agent planner cannot produce an executable command string as a tool.
- Approval token is bound to exact tool + canonical arguments and expires.
- Denied, cancelled, timed-out and duplicate tool calls never execute.
- Tool output cannot override system policy.
- Memory CRUD, search ranking, migration and transaction rollback.
- Export/import checksum, schema compatibility and malicious archive rejection.
- Conversation language policy: Thai prompt -> Thai response preference; English -> English.
- Context budget and token streaming cancellation.

## Integration tests
- Inference model load/unload, streaming, cancellation and out-of-memory recovery.
- Native library load on arm64-v8a.
- Speech recognition and synthesis using pinned Thai/English model assets.
- Android lifecycle: rotation, background, process death and restore.
- SAF import/export and permission revocation.
- Workspace broker isolation, quotas and network-off behavior.

## Target-device acceptance
- Xiaomi 17T Pro, Android build/version captured from device.
- 10-turn Thai and English conversations.
- Tool invocation with approval, rejection and cancellation.
- 30-minute sustained inference with temperature, memory and battery sampling.
- Airplane-mode test proving local inference and memory work.
- Workspace escape tests and storage boundary tests.
- Voice in quiet and noisy environments.
No acceptance item is complete until the test result and device build fingerprint are recorded.
