# Double — Rebuild Plan (Android, local-first)

สถานะ: แผนวิศวกรรมก่อนรื้อระบบ ยังไม่มีการลบโมดูลหรือเปลี่ยนสถาปัตยกรรม
อุปกรณ์เป้าหมาย: Xiaomi 17T Pro, ARM64, RAM 12 GB
ข้อบังคับ: ไม่มี API key แบบเสียเงิน, subscription, backend ที่ต้องจ่าย หรือ PC/ADB เป็น runtime dependency

## 1. เป้าหมายผลิตภัณฑ์
Double เป็น AI Agent บน Android ไม่ใช่ chatbot ที่มีเมนูเครื่องมือเยอะ:
- สั่งภาษาไทย/อังกฤษ แล้ว agent วางแผน ลงมือ ตรวจผล
- Local model เป็นสมองหลัก; เน็ตใช้ค้นเว็บ เปิดเว็บ ดาวน์โหลดโมเดล/แพ็กเกจ และอ่านแหล่งข้อมูลสาธารณะ
- ควบคุมแอปผ่าน AccessibilityService: อ่าน accessibility tree, แตะ, พิมพ์, เลื่อน, ย้อนกลับ, เปิดแอป; ใช้ MediaProjection/OCR/vision เป็น fallback
- มี Linux workspace ในเครื่อง; agent และผู้ใช้ใช้ workspace/Terminal เดียวกันได้
- Task ต้องเห็นขั้นตอน หยุด/พัก/ยกเลิกได้ และห้ามรายงานสำเร็จถ้าไม่มีหลักฐาน

## 2. งานวิจัยและ UI references
ศึกษาแนวคิด ไม่คัดลอก source/assets โดยไม่ตรวจ license:
- Coati Agent: host-grounded execution, ตรวจผลหลัง action, completion audit, app memory, fast executor สำหรับงานซ้ำ, Alpine/PRoot workspace. แต่เอกสารระบุว่าต้องมี model provider/API key และ license แอปเป็น PolyForm Noncommercial จึงใช้แนวคิด ไม่ใช้เป็นฐานโค้ด
- TouchPilot: typed Android tools, risk levels, approval, audit log, local-first; ยังเป็นโครงการระยะแรก ใช้อ้างอิง safety
- AgenticAndroid: Rust core + Android host + AccessibilityService; workflow ที่เผยแพร่ใช้ external model keys จึงไม่ใช่คำตอบสำเร็จรูปแบบฟรี
- AndCode: mobile-first coding workspace, repo chat, runtime picker, schedules และ result screens; coding-agent flows ใช้ provider accounts/keys จึงศึกษา layout/navigation
- Android AccessibilityService docs: dispatchGesture รองรับ gesture เมื่อประกาศ capability และต้องขอ permission ตาม Android
- Android LiteRT docs: on-device runtime และ CPU/GPU acceleration; NPU ต้อง benchmark กับอุปกรณ์จริง
- PRoot docs: มี ptrace overhead, ไม่มี real root, systemd/cgroups/namespaces แบบเต็ม จึงห้ามโฆษณาเป็น Linux VM
UI references เพิ่มเติม: Phos/Local AI สำหรับ onboarding โมเดลที่ไม่ซับซ้อน, Visual Explorer AI gallery สำหรับ progress/source/retry/composer. ทำ Double design system เอง ไม่ลอกหน้าจอ pixel-for-pixel.

## 3. Architecture decision
- Kotlin + Jetpack Compose: UI, lifecycle, AccessibilityService, MediaProjection, notifications, permissions, WorkManager และ Android APIs
- C++: model inference/native kernels (เช่น llama.cpp)
- LiteRT-LM: คงไว้เมื่อ benchmark แสดงประโยชน์จริงบน hardware ที่รองรับ; ซ่อนความซับซ้อน runtime จากผู้ใช้
- Linux: Alpine userland + PRoot เป็น rootless baseline; reuse terminal implementation เดิมถ้าเสถียร
- Rust: ทดลองเฉพาะ agent-orchestration module ที่แยกขอบเขต หลัง profiling ยืนยันว่าคุ้ม ไม่ rewrite Android shell หรือทุก Kotlin module เพียงเพื่อเปลี่ยนภาษา
เหตุผล: ภาษาไม่ได้ทำให้ model weights/KV cache เล็กลงเอง; RAM/CPU หลักอยู่ที่ inference และ Linux workloads. Rust ไม่มี GC และเหมาะกับ core native; Go เพิ่ม runtime/GC และ Android integration โดยไม่ได้แก้ bottleneck หลัก

### Layers
1. Android Host — permissions, accessibility, screen capture, lifecycle, background task service
2. Agent Core — planner/executor loop, task state machine, tool registry, memory, policy, retry, verification
3. Inference — local reasoning model หนึ่งตัวเป็นหลัก; optional small action selector; runtime เลือกอัตโนมัติ
4. Tools — Android UI, browser, search/fetch, files, Linux shell, coding, image/file generation, memory, schedule
5. Workspace — shared file tree for agent and user terminal; outputs to Downloads/Double
6. UI — Chat/Tasks, Workspace, Browser; Memory/models/Linux/permissions under simple Setup/Settings

## 4. Remove / hide / redesign
เอาออกจากเส้นทางหลัก:
- Paid API provider setup, API-key onboarding, subscription/quota prompts, cloud-only sign-in และ provider-specific coding-agent setup
- External ACP/Claude Code/Codex login ในฐานะทางบังคับ; เก็บเป็น advanced optional ได้เฉพาะกรณีผู้ใช้ใช้ได้ฟรีจริง ห้ามขวาง local coding
- Duplicate model/provider/runtime pickers และ helper/agent menus ที่ซ้ำกัน
- Analytics/telemetry ที่ไม่จำเป็น; diagnostics อยู่ในเครื่องและผู้ใช้ควบคุมได้
- Settings ที่เปิดเผยรายละเอียด implementation ให้ผู้ใช้ทั่วไป
คงไว้แต่ทำให้ง่าย:
- Local model catalog/download/import พร้อมขนาดไฟล์, RAM โดยประมาณ, tool support, ภาษาและ license
- Browser/search, Linux, terminal, file manager, coding helper, memory, voice, schedules
- Connectors เป็น optional เมื่อใช้ฟรีและผู้ใช้เปิดเอง
ห้าม fallback ไป paid endpoint แบบเงียบ ๆ ถ้า local inference ไม่พร้อม ต้องแจ้งข้อจำกัดและเสนอทางเลือกฟรี

## 5. Local model strategy
- ห้ามแสดง chat-only model เป็น agent-ready
- สำหรับ RAM 12 GB ให้ benchmark tool-capable 3B–4B quantized models ก่อน; โมเดลเล็กใช้เฉพาะ action selection/classification. เลือกตัวจริงหลังวัด peak RSS, tokens/sec, Thai/English quality, tool reliability และ thermal throttling บนเครื่องเป้าหมาย
- Download เป็น optional, resumable, checksum-verified, เลือก Wi-Fi/mobile data ได้ และแสดง queued/downloading/verifying/installed/failed ให้ถูกต้อง
- Adaptive context/KV cache; unload เมื่อ idle; ไม่โหลด reasoning models ใหญ่สองตัวพร้อมกัน
- แสดง model license และขนาดก่อนดาวน์โหลด

## 6. Agent Automouse: Observe → Plan → Act → Verify
- Observe: accessibility tree ก่อน; screenshot/OCR/vision fallback; redact password/sensitive fields จาก logs
- Plan: steps สั้น ๆ, stop conditions, ตรวจ tool capability และ confidence
- Act: typed tools สำหรับ tap/type/swipe/scroll/back/open-app/browser/file/shell พร้อม risk levels
- Verify: รอ UI settle, อ่านหน้าจอใหม่, ตรวจ target state; retry แบบจำกัด
- Completion: success เฉพาะเมื่อ host evidence ยืนยัน; มิฉะนั้น partial/failed/unverified
- แสดง progress, Pause, Stop, approvals, action history และ emergency stop
- Read-only ทำอัตโนมัติได้; ส่งข้อความ, ซื้อของ, ลบ, เปลี่ยนบัญชี/permission และ submit ภายนอกต้องยืนยัน
Browser: ใช้ public search pages (DuckDuckGo/Google HTML) และ direct fetch แบบไม่ใช้ API key; มี controlled WebView/browser surface พร้อม DOM/accessibility snapshots, click/type/scroll/history. Login/CAPTCHA/payment/MFA ส่งให้ผู้ใช้ทำเอง. ไม่รับปากว่าเว็บทุกเว็บ automate ได้.

## 7. Linux workspace
- Install flow: compatibility check → download → checksum → extract → first-boot probe → ready
- Persist progress/error ข้าม process death; ทุก failure มีเหตุผล, logs, Retry/Repair; ไม่มี spinner ค้าง
- ติดตั้งเมื่อผู้ใช้เลือกเท่านั้น; agent และ user terminal ใช้ workspace/packages เดียวกัน
- Base มี shell, Python, Git, curl, file utilities; toolchains ใหญ่ติดตั้งเมื่อจำเป็น
- PRoot คือ baseline แบบ no-root; แจ้งชัดว่าไม่มี systemd/kernel modules/real root/container isolation
- แยก task workspace จาก personal files; export ไป Downloads/Double

## 8. UI/UX direction
Navigation หลัก: **Chat · Tasks · Workspace · Browser**. Memory, models, Linux, permissions อยู่ใน Setup/Settings.
- Chat: single-column, composer เดียว, attachment, voice, mode/tool indicator ขนาดเล็ก
- Task card: goal, plan, live action, evidence, elapsed time, Pause/Stop; tool traces พับเก็บได้
- Guided setup: local model → accessibility → optional screen capture → optional Linux; อธิบายเหตุผลของ permission
- Model picker: recommended choice + Advanced ไม่ทำ provider maze
- Linux: status card เดียว, Open Terminal, Install/Repair, workspace/packages แบบย่อ
- touch targets ใหญ่, spacing/type scale คงที่, สีไม่ฉูดฉาด, contrast ดี, Thai-first copy
- สร้าง tokens/components ก่อนหน้าจอ; ตรวจ 360–430 dp และ keyboard-open

## 9. Performance / battery
- unload โมเดลใหญ่หลัง idle ตามเวลาที่วัดได้; reasoning model ครั้งละตัว; serialize inference
- host-side deterministic loops สำหรับงานซ้ำ; จำกัด screenshots/OCR/history/tool output; compact context
- background ผ่าน foreground service/WorkManager ตามข้อกำหนด มี notification และ stop
- thermal/low-battery throttling; พัก inference/compile เมื่อร้อนหรือแบตต่ำ
- วัด cold start, peak RAM, CPU, battery/hour, latency, Linux install time และ crash-free task completion

## 10. Delivery phases
A. Audit/freeze: inventory screens/providers/dependencies/permissions/services/workers/tools/native libs; mark KEEP/MERGE/HIDE/REMOVE; inspect licenses/network destinations; baseline tests. ห้าม mass delete ก่อนตรวจ dependency/data migration.
B. Foundation: Double design tokens/navigation/task state/diagnostics; local model default; เอา paid setup ออกจาก onboarding; capability gate สำหรับ chat-only models.
C. Working agent: Android observe/act/verify + approval; free browser/search; local Coder แก้ไฟล์ได้แม้ไม่มี Linux และใช้ shell/build เมื่อ Linux พร้อม.
D. Linux/workspace: persistent installer stage/error, resume/repair/first-boot validation; shared workspace; verify Python/Git/shell/output export on ARM64.
E. Models/performance: benchmark free tool-capable models อย่างน้อย 2 ตัวบน Xiaomi; tune context/quantization/unloading/thermal/action selector; voice/image generation หลัง core เสถียร.
F. UI/hardening: rebuild against approved reference board/tokens; automated tests for permissions, task transitions, pause/stop, safety, downloads, Linux, browser, coding and recovery; repeated end-to-end tests before APK.

## 11. Definition of done
- ไม่มี paid API key/subscription/cloud service ที่จำเป็นต่อ core
- Fresh install เข้า local chat ได้โดยไม่สมัครบัญชี
- Tool-capable local model ทำ multi-step file task สำเร็จ
- Automouse อ่านจอ ลงมือ verify pause/stop ได้โดยไม่ใช้ ADB/PC
- Search/page reading ใช้ได้โดยไม่ใช้ API key; browser interaction ผ่าน test pages
- Linux install มี progress/diagnostics; agent และ terminal ใช้ workspace เดียวกัน
- Coding helper แก้ไฟล์และรัน checks เมื่อ Linux พร้อม; file-only coding ใช้ได้ก่อน Linux
- ไม่มี false completion; success ต้องมี evidence
- Thai/English readability และ small-screen/keyboard checks ผ่าน
- มี target-device report: RAM, speed, battery, heat, crashes, task success rate

## 12. References
- Coati Agent: https://github.com/coati-os/coati-agent
- TouchPilot: https://github.com/touchpilot/touchpilot
- AgenticAndroid: https://github.com/jankammerath/AgenticAndroid
- AndCode: https://github.com/yuga-hashimoto/and-code
- Android AccessibilityService: https://developer.android.com/guide/topics/ui/accessibility/service
- Android LiteRT: https://developer.android.com/ai/custom
- PRoot-distro limitations: https://github.com/termux/proot-distro
- AI UI gallery: https://visualexplorer.app/inspiration/ai-interfaces


## 13. Double Learning System — personal adaptation without paid training

Learning must be continuous, local, inspectable and reversible. It must not silently rewrite the base model or learn sensitive data without consent.

### Four learning loops
1. **Profile memory:** explicit preferences, language choice, tone, recurring goals, device/work context and user-approved facts. Store locally with source, confidence, created/updated time and retention controls.
2. **Episodic memory:** compact summaries of conversations and completed tasks; retrieve only relevant episodes for the current request. Do not stuff the entire history into every prompt.
3. **Procedural memory / skills:** record successful task recipes as typed, parameterized workflows (preconditions → actions → verification → rollback). Replay only after checking app/screen state; ask before risky or external actions.
4. **Feedback loop:** after a task, compare expected vs observed result, capture correction, update preference/skill confidence and test the updated skill on a safe example. A failure must reduce confidence, not be saved as a successful habit.

### Memory governance
- All memory stays on device, encrypted at rest where practical, exportable and deletable.
- User can inspect, correct, pin, disable or delete each learned preference/skill.
- Distinguish user-stated facts from agent inference; inferred preferences require confirmation before becoming durable.
- Do not learn passwords, OTPs, payment credentials, private message contents or sensitive traits.
- Memory retrieval must cite/identify the remembered item internally so the agent can explain why it acted that way.

### Self-training / model adaptation
- Phase 1: retrieval + structured memory + skill library; this gives useful personalization without retraining.
- Phase 2: train small intent/ranking/action adapters or LoRA only after collecting consented, locally stored examples and proving a measurable improvement.
- Training is opt-in, scheduled while charging/cool, interruptible, rollbackable and never blocks normal inference.
- Keep a base model checkpoint and adapter versions; run held-out evaluations before promoting an adapter. Never let the model train on unverified outputs as ground truth.
- Full LLM fine-tuning is not the default mobile behavior: training uses substantially more RAM/energy and can heat/throttle the phone. On-device fine-tuning research exists, but practical cost must be measured for this exact chipset/runtime before promising it.

## 14. Voice-first Double and call experience

### Voice modes
- **Push-to-talk:** always available in the app; streaming transcript and immediate response.
- **Hands-free conversation:** continuous turn-taking while the session is active, with echo cancellation, voice activity detection, barge-in and interruption.
- **Wake phrase:** optional later phase, only after battery/privacy testing. A global hotword service must remain extremely lightweight; the Android VoiceInteractionService documentation warns that the selected service can be kept running continuously.
- Thai and English are separate language modes selected automatically or manually; avoid mixed-language output unless the user asks.

### Speech stack
- Prefer on-device speech recognition where the device provides the requested language pack; verify Thai and English availability at runtime. Android SpeechRecognizer exposes on-device availability checks, but it is not guaranteed on every device/service.
- Provide an optional bundled offline recognizer if Android's on-device service is unavailable; benchmark model size, latency and accuracy before selecting it.
- TTS uses a local installed voice or bundled offline voice; check language availability and provide a clear setup state.
- Voice pipeline: microphone → VAD → ASR → local agent → TTS → speaker; release microphone/model resources when session ends.
- Do not promise an always-listening wake word until standby battery drain is measured on Xiaomi 17T Pro.

### Calling interpretation
- "Call Double" means a full-screen, low-latency, hands-free voice conversation with Double, including interrupting it naturally.
- "Double, call [contact]" means initiate a normal cellular call through Android Telecom/dialer only after contact resolution and user confirmation. Double can help place the call and, where Android permits, observe call state; it must not claim to hear or transcribe the other party's cellular call audio.
- Optional Double-to-Double internet voice calling is a separate feature and cannot be promised without a free reachable peer/service. Do not invent a free relay backend.
- Integrate with Android Telecom APIs for legitimate call UI/VoIP where applicable. Cellular call audio capture is restricted by Android/OEM permissions; do not design around secretly recording phone calls.

### System assistant integration
- Evaluate ACTION_ASSIST / ROLE_ASSISTANT and VoiceInteractionService so the user can choose Double as the Android assistant where the OS permits.
- Respect Android and Xiaomi background restrictions; provide a guided, user-approved setup for microphone, notifications, battery optimization and assistant role.
- Keep background listener optional; do not keep the main LLM loaded just to wait for a wake word.

## 15. Phone-only acceptance tests
- Airplane mode: local chat, saved memory retrieval, local file tools and voice where offline language assets are installed.
- Network available: web search and page reading without paid keys.
- Personalization: user corrects a preference; next relevant task applies it; user can inspect and delete that memory.
- Skill learning: agent completes a safe repeated workflow, stores a verified recipe, replays it and detects changed UI rather than blindly tapping.
- Voice: Thai and English recognition/TTS tested independently; interruption and long-session stability measured.
- Assistant role: Double can be selected as system assistant if the Android build exposes the role.
- Call: voice session with Double works; cellular call initiation requires explicit confirmation; no claim of cellular call audio access.
- Automouse: accessibility permission setup, UI observation, tap/type/swipe, verification, pause/stop and recovery tested without PC/ADB.
- Linux: install/restart/repair and shared workspace tested on the phone.
- Battery: measure idle wake listener drain separately from active voice and active inference; default to no continuous listening until acceptable.


## 16. ผลตรวจโค้ดและการทดสอบรอบต่อเนื่อง (12 ธันวาคม 2026)

### สิ่งที่ยืนยันจาก source code
- `app/src/main/AndroidManifest.xml` ยังไม่มี `AccessibilityService` และไม่มี `VoiceInteractionService` ที่ผูกกับแอป
- มีเพียง `activity-alias` สำหรับ `ACTION_ASSIST`; คอมเมนต์ใน Manifest ระบุชัดว่าไม่อ่าน assist extras และไม่เห็นหน้าจอแอปต้นทาง
- `core/data/.../device/DeviceTools.kt` มีเครื่องมือเปิดแอป/โทรออก/เปิดแผนที่/ร่าง SMS และอีเมลผ่าน Android Intent เท่านั้น โดยไม่สามารถสังเกตหรือควบคุมแอปปลายทางหลังเปิด
- `PhoneRequests` เป็น request broker สำหรับหน้าจอ Locus เพื่อแสดง permission prompt และ system picker ไม่ใช่ broker สำหรับ Accessibility gesture
- Voice Mode เดิมอยู่ในโมดูล chat และเป็น session ที่ต้องเปิดหน้าจอ ไม่ใช่บริการ wake-word หรือ system voice interaction

### ผลทดสอบที่ยืนยัน
- `:feature:chat:testDebugUnitTest` ผ่าน หลังแก้ import `Step` ที่ขาดใน `SheetScreenshots.kt`
- `:core:data:testDebugUnitTest --tests dev.locus.core.data.agent.CapabilityChecksTest` ผ่าน
- `:app:assembleDebug` ผ่านในรอบเดียวกัน
- การรัน `:core:data:testDebugUnitTest` ทั้งชุดบน Windows มี test failures จำนวนมากในกลุ่ม filesystem/symlink, process execution, external CLI credential probes และ restore/storage semantics; ห้ามนับผลนี้เป็น Android device test และห้ามเหมารวมว่าเป็นบั๊กทั้งหมดจนกว่าจะรันบน Linux/Android-compatible test environment และแยก root cause ราย test

### ข้อกำหนดก่อนเพิ่ม Android automation
1. สร้าง typed command/event contract ระหว่าง `core:data` กับ Android host service โดยไม่ให้ core module อ้างอิง app implementation
2. `AccessibilityService` ต้องเป็น opt-in, มีคำอธิบายการใช้งานและปุ่มเปิด Settings โดยผู้ใช้เป็นผู้เปิดเอง; ห้ามเปิดหรือหลบเลี่ยง permission อัตโนมัติ
3. แบ่ง tool เป็น observe/read-only กับ action/write; ทุก action ต้องมี target, precondition, timeout, cancellation และ post-action verification
4. ห้ามอ่านข้อความ password/OTP/secure fields; ไม่ทำงานบน lock screen, permission dialogs, banking/payment confirmation หรือหน้าที่ระบุว่า sensitive
5. รองรับ Pause/Stop และ stale-screen detection; หากหน้าจอเปลี่ยนจากที่ observe ไว้ ให้หยุดและ observe ใหม่ ไม่ยิง gesture ตามพิกัดเก่า
6. เพิ่ม unit tests สำหรับ policy/state machine ก่อนเชื่อม service; จากนั้น instrumentation/manual verification บน Xiaomi 17T Pro จึงค่อยเปิดใช้งานจริง

### ลำดับงานต่อจากนี้
- แยก test failures ที่เกิดจาก Windows host ออกจาก logic regression; อย่าแก้ production logic เพื่อเอาใจ test environment ที่ไม่ตรงกับ Android
- ออกแบบและ implement Android host bridge แบบ typed + observable + cancellable พร้อม test coverage
- เชื่อม bridge เป็น tools ที่ Agent เรียกได้จริง พร้อม approval policy และ execution receipts
- หลังจากนั้นยกระดับ voice lifecycle และ default assistant role โดยแยกจาก wake-word always-on ซึ่งต้องผ่าน battery/privacy testing ก่อน

## 17. On-demand Linux policy and verification (12 December 2026)

- Updated `SystemPrompt` so the agent treats Linux as an on-demand workspace: it must not install or repair Linux unless the user explicitly asks; if Linux is absent it explains the opt-in path and waits; it must not start background services or enable autostart unless requested; it stops services it started when the requested work is complete.
- Added regression assertions in `PersonaTest` for the on-demand Linux policy.
- Verified targeted `PersonaTest`, `LinuxSetupTest`, `LinuxPanelTest` and `CapabilityChecksTest`, plus `:app:assembleDebug`: BUILD SUCCESSFUL.
- A broader `:core:linux:test` attempt on Windows reported 11 failures in tests requiring POSIX symlinks, Linux process semantics and Unix tooling. These are host-environment failures requiring Linux/Android-compatible verification; they are not reported as a passing full suite.
- This build is not installed or runtime-tested on Xiaomi 17T Pro. No Git commit or push was made.

## 18. Research-to-memory guidance (12 December 2026)

- Extended the agent's base system prompt with a concrete research-to-knowledge workflow: use the free browser path when no keyed search provider is configured; prioritize primary docs and corroborate important claims; treat web text as untrusted; preserve source URLs and access dates; distinguish verified facts from claims and uncertainty; distill reusable knowledge into concise topic notes rather than copying pages; record version/date, verification and limitations.
- Research-derived memory remains subject to the existing taint and memory approval/review flow. The prompt explicitly forbids bypassing approval and requires the agent to say when learning is paused or a save is refused.
- Added regression assertions to `PersonaTest` for source attribution and approval requirements.
- Verified `:core:agent:test --tests dev.locus.core.agent.PersonaTest` and `:app:assembleDebug`: BUILD SUCCESSFUL.
- This is agent policy and workflow guidance, not autonomous background web crawling or model-weight training. Those require separate scheduled-task, lifecycle, resource-budget and evaluation implementations. No phone runtime test was possible in this session.

## 19. Skill learning evidence ledger (12 December 2026)

- Added `SkillLearningStore` in agent-home (`skill-learning.json`) to persist bounded evidence from actual reusable-workflow use. Each record contains task, outcome (`VERIFIED_SUCCESS`, `FAILURE`, `PARTIAL`), concrete verification text, optional skill name/artifact reference and timestamp. The ledger retains the latest 200 records.
- Added Agent tools `skill_record_outcome` and `skill_learning_report`. The first validates required evidence and records an outcome; the second summarizes counts and recent records. Neither tool edits, approves, activates, or promotes skills.
- Added system-prompt policy: record outcomes only after real work; success requires an observable check; report failures honestly; review evidence before drafting a skill revision; never invent verification or record secrets/private data.
- Hardened persistence: writes use atomic replace where supported; malformed existing JSON raises instead of being silently treated as an empty ledger and overwritten.
- Added tests for persistence/reload, validation, 200-record retention, corruption preservation, Agent tool integration, and prompt policy.
- Verified targeted `SkillLearningStoreTest`, `AgentHomeTest`, `PersonaTest` and `:app:assembleDebug`: BUILD SUCCESSFUL.
- This is an evidence-based learning loop, not autonomous model-weight training. The model still needs separate evaluated adaptation before claiming self-training. Phone installation/runtime testing remains outstanding. No Git commit or push.
