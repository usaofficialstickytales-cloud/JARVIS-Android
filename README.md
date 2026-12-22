# JARVIS Android Starter (V1)

This is the first native Android project scaffold for the JARVIS assistant.

## Included in V1
- Android app shell
- Time-based greeting addressing the user as Sir
- Android speech recognition entry point (tap-to-talk)
- Android TextToSpeech output with a lower pitch/rate preference (actual voice depends on installed TTS engine)
- Basic local status report and note persistence using SharedPreferences

## Not yet implemented
- Always-on double-clap + wake phrase (requires a carefully designed foreground microphone service and device-specific testing)
- Local LLM integration
- Book-photo OCR and searchable knowledge base
- Autonomous multi-step task engine
- Integrations with other apps

## Build
Run `gradle assembleDebug` with JDK 17 and Android SDK 35. The GitHub Actions workflow in `.github/workflows/build-apk.yml` builds the debug APK and uploads it as an artifact.

This is source code, not a prebuilt APK. The first build must pass before an APK can be provided.