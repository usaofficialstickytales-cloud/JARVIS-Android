# JARVIS Roadmap — staged delivery

No stage is considered complete merely because an APK compiles. Each stage needs a working test on the target POCO Android 14 phone.

## Stage 0 — Honest baseline (current)
- Keep the starter build only as a build pipeline smoke test.
- Mark missing features accurately.
- Do not ask the user to install placeholder builds as completed JARVIS.

## Stage 1 — Hands-free activation foundation
Goal: user can enable the listener once, then use the requested activation sequence without tapping a talk button.
1. Add a foreground microphone service with a persistent, clearly labelled notification and explicit start/stop controls only in setup.
2. Detect two claps locally using audio amplitude/peak timing with noise rejection and a cooldown.
3. After two claps, listen for the exact wake phrase "Hey Jarvis, wake up" using an offline keyword-spotting engine if it can run reliably on the target device.
4. On successful wake, give an audible acknowledgement and transition to the conversation listener.
5. Handle permission denial, service stop, microphone contention, screen-off behavior, battery restrictions, and recovery.
Acceptance: with screen on and then screen off, perform repeated tests in quiet and ordinary household noise; confirm no false wake storms, no stuck microphone, and show notification while listening. Do not claim screen-off support until verified.

## Stage 2 — Real hands-free voice conversation
1. Stream/capture user speech after wake and detect end-of-utterance.
2. Speech-to-text in Hinglish; prefer offline speech recognition where practical.
3. Connect a conversational brain. First evaluate a small local model on the phone; measure latency/RAM/battery. If it cannot meet usability, explain free-tier/cloud trade-offs before using any external service.
4. Speak responses through Android TTS, tune pitch/rate, and verify the installed engine's available voice.
5. Add follow-up conversation, interruption/stop-speaking, timeout, and return-to-wake mode.
Acceptance: user can ask and follow up with no screen taps; assistant hears, understands, and replies audibly.

## Stage 3 — Memory and book learning
1. Import page photos from camera/gallery.
2. OCR pages, preserve source/page references, and let user correct extraction errors.
3. Organize summaries, concepts, tags, and cross-links in a local searchable database.
4. Retrieve the knowledge in later answers with source references.
Acceptance: a photographed page can be found and accurately cited in a later question. This is a knowledge base, not model retraining.

## Stage 4 — Proactive status and task system
- Store tasks with status, due date, history, and failures.
- Generate truthful wake-up status reports from actual app records.
- Add reminders and multi-step workflows with approval before consequential actions.

## Stage 5 — Business intelligence and integrations
- Add JARVIS boardroom/advisor workflows, buyer-panel simulations, and business analysis.
- Add app integrations only when a free, supported, permission-safe method exists.

## Release rule
For every stage: build, inspect logs, test on the target phone, document limitations, and only then provide an APK. No artificial time promises; report the real build/test result.
