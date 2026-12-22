# JARVIS Android — Development Project

This repository is an in-progress Android assistant, not a finished JARVIS release.

## Current prototype status
The first APK is only a UI/build smoke-test. It is button-driven and does not implement the requested clap activation, wake phrase, hands-free conversation, local AI brain, or book-learning knowledge base. Do not treat it as a usable release.

## Product requirements
- Android-first, tested on the user's POCO / Android 14 device.
- Activation sequence: detect two claps, then listen for the phrase "Hey Jarvis, wake up".
- Hands-free spoken conversation in Hinglish, with a deep male voice where the device TTS engine supports it.
- On wake, greet by local time and proactively speak a truthful status report: completed work, pending work, failures, today's plan, improvements, and newly added knowledge.
- Read book-page photos using OCR, organize and index the extracted material, connect concepts, and retrieve it later. This is a persistent knowledge base (RAG), not automatic retraining of the underlying language model.
- Later: local AI reasoning, task execution, business intelligence, and approved app integrations.
- Prefer free/open-source components. Do not add paid APIs or subscriptions.

## Android constraints
Continuous microphone listening requires explicit microphone permission and a foreground microphone service with a persistent notification. Android 14 and device battery management can restrict background startup and long-running capture. The app must explain these constraints and be tested on the target phone; never claim reliable always-on operation until verified.

## Development
See ROADMAP.md for staged milestones and acceptance checks. A successful APK build only proves that the code compiles; it does not prove that a feature works on the target phone.
