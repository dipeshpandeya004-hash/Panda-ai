# Panda AI

Panda AI is an Android personal-assistant starter built with Kotlin and Jetpack Compose.

## Free-first promise
Panda AI is designed to have no required paid subscription or paid API key. Updates will be published free through GitHub Releases. Third-party free AI services can have usage limits and are not guaranteed to remain free; see [FREE_POLICY.md](FREE_POLICY.md).

## First milestone
- Premium holographic home screen with animated neon-blue and purple assistant core, orbital rings, and a deep-space background
- Chat-first layout with secondary phone and app tools tucked behind a Tools control
- Text-to-speech playback with selectable English, Nepali, and Hindi voice languages (device voice data support varies)
- Stop-voice control for speech playback
- Per-assistant-message read-aloud buttons
- Android speech recognition with captured text inserted into the message composer, using the selected voice language
- Runtime camera and microphone permission requests
- CameraX preview shown only after camera permission is granted
- Chat history saved locally on the device, with a clear-chat action
- Animated holographic assistant core with pulsing glow, rotating orbital arcs, and an explicit AI-connection status
- Basic offline assistant replies for greetings, date/time, and app help (no API key or network required)
- Quick chat prompts and a visible offline/privacy status label
- User-controlled chat export to a plain-text file using Android's document picker
- Searchable launcher for apps that expose a normal Android launcher activity; users tap Open to launch an app
- Phone actions: open the dialer with a number, prepare an SMS draft in the user's messaging app, and open Wi-Fi, Bluetooth, or Panda AI app settings
- Calls and messages stay user-confirmed in Android's dialer or messaging app; Panda AI does not silently place calls or send texts

## Build
Open this repository in Android Studio with JDK 17 and Android SDK 35. Allow Gradle sync, then run the app on an Android 7.0+ device or emulator.

## Current limitations
Chat uses a small offline command engine for common greetings, date/time, and app-help requests. It is not a generative AI model; no AI model or backend is connected yet. Voice input uses Android's speech-recognition activity and inserts the recognized text into the message composer, using the selected language where supported. Text-to-speech offers English, Nepali, and Hindi selections; actual voice availability depends on installed Android language data. Chat history is stored locally on-device and can be exported by the user to a plain-text file using Android's document picker. Camera preview stays on-device and is not uploaded.

## Current AI status
The animated assistant core is a visual interface only. The chat uses a small rule-based offline command engine for common requests; it is not a generative language model. The app does not send chat or camera data to an AI server.

## Phone automation boundaries
Android does not allow ordinary apps to silently control every other app or bypass user consent. Phone Actions uses standard Android intents: calls open the system dialer, SMS opens the user's messaging app with a draft for review, and settings shortcuts open Android settings screens. No call-log, contacts, SMS-reading, accessibility, or background-monitoring permissions are requested. The app launcher lists apps that expose a standard launcher activity, using Android package-visibility queries rather than broad all-app access. Users must tap Open for each app. This is not unrestricted remote control of the phone.

## Next milestone
Connect an AI model through a secure backend. Never embed private API keys in the Android app. Next, add a real generative AI response engine with a privacy-safe free/on-device path, camera-based visual Q&A, tests, and polished permission rationale screens.

Application ID: com.dipesh.pandaai
