# Panda AI — Free-First Project Policy

Panda AI is intended to remain free to download and use. The project must not require a paid subscription, paid API key, or paid cloud service for its core functionality.

## Rules for every feature
- Prefer Android platform APIs and open-source libraries with permissive, compatible licenses.
- Do not add paid APIs, paid SDKs, subscriptions, credit systems, or hidden charges as required dependencies.
- Do not hard-code secrets or API keys in the Android application.
- Ask before adding any optional service that sends user data off-device.
- Explain limits honestly: free hosted AI services may have quotas, change their terms, or stop offering a free tier.
- Prefer an on-device/offline option where practical; disclose device, storage, speed, and model-quality limits.
- Camera and microphone features must be permission-gated and activated by a clear user action.

## Updates
- Publish source code and release APKs through this public GitHub repository and GitHub Releases at no charge.
- Keep release notes, version numbers, and checksums with each release.
- Do not promise automatic updates until a safe, tested update mechanism is implemented.
- Users can install release APKs manually; Android may ask them to approve installation from the chosen source.
- Never silently download or install application updates.

## Transparency
“Free” means no payment is required by the Panda AI project for its own core app features. It does not guarantee unlimited free access to third-party hosted AI services, internet connectivity, or data plans.

## Before merging a feature
Confirm that its required dependencies are free to use, its license is compatible, no paid key is required, privacy implications are documented, and a free fallback exists when practical.
