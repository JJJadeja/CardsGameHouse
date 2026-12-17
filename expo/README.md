# Club Regale Mobile (Expo.dev / EAS Build)

Run Club Regale on your physical Android or iPhone right away with **Expo Go**, or build a standalone installable `.apk` / iOS build in the cloud using **expo.dev** (EAS Build).

## Option 1: Instant Phone Test via Expo Go (Fastest)
1. Install **Expo Go** from the Google Play Store or Apple App Store on your phone.
2. From the `expo/` folder, install dependencies and start the tunnel:
   ```bash
   cd expo
   npm install
   npx expo start --tunnel
   ```
3. Scan the QR code shown in your terminal with your phone camera (iOS) or Expo Go (Android).

## Option 2: Build Installable APK on expo.dev (EAS Build)
1. Install the EAS CLI and log into your expo.dev account:
   ```bash
   npm install -g eas-cli
   eas login
   ```
2. Build an internal preview `.apk` you can download and install directly on any Android phone:
   ```bash
   cd expo
   npm install
   eas build --platform android --profile preview
   ```
3. When the cloud build completes, scan the QR code or open the expo.dev build link on your phone to install `ClubRegale.apk`.

## Switching Server URLs on Your Phone
Tap the **Device** button in the bottom-right corner of the app to switch between the Hosted Preview URL, Dev URL, or your computer's local Wi-Fi URL (`http://192.168.x.x:3000`), and lock Portrait / Landscape / Auto rotation.
