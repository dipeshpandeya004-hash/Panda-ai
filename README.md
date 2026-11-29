# Panda AI

Panda AI is an Android personal-assistant starter built with Kotlin and Jetpack Compose.

## First milestone
- Dark chat interface
- Text-to-speech playback
- Android speech-recognition handoff
- Runtime camera and microphone permission requests
- CameraX preview shown only after camera permission is granted

## Build
Open this repository in Android Studio with JDK 17 and Android SDK 35. Allow Gradle sync, then run the app on an Android 7.0+ device or emulator.

## Current limitations
Chat responses are local placeholders; no AI model or backend is connected yet. Voice input currently opens Android's speech-recognition activity and does not yet insert its transcript into chat. Camera preview stays on-device and is not uploaded.

## Next milestone
Connect an AI model through a secure backend. Never embed private API keys in the Android app. Then add in-app speech transcription, conversation state, tests, and polished permission rationale screens.

Application ID: com.dipesh.pandaai
