# CardsGameHouse — Deckhouse Card Table

63 classic Indian, casino, patience, and party card games in one adaptive web, Expo, and native Android Jetpack Compose collection.

## Mobile & APK Builds
- **Native Android (Kotlin + Jetpack Compose):** Source lives under `android/`.
- **Automated APK Workflow:** `.github/workflows/build-android-apk.yml` compiles `app-debug.apk` on pushes to `main` and publishes it under GitHub Actions Artifacts (`deckhouse-debug-apk`).
- **Expo / EAS Wrapper:** Source lives under `expo/` with `.github/workflows/eas-build.yml`.
