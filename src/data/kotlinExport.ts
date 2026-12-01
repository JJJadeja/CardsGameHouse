export interface KotlinSourceFile {
  id: string;
  filename: string;
  packagePath: string;
  summary: string;
  code: string;
}

export const KOTLIN_SOURCE_FILES: KotlinSourceFile[] = [
  {
    id: 'github_apk',
    filename: 'build-android-apk.yml',
    packagePath: '.github/workflows/build-android-apk.yml',
    summary: 'GitHub Actions workflow that compiles the pure Kotlin Compose project into a downloadable app-debug.apk.',
    code: `name: Build Android APK

on:
  push:
    branches: [ main, master ]
  workflow_dispatch:

concurrency:
  group: build-android-\${{ github.ref }}
  cancel-in-progress: true

jobs:
  build-apk:
    runs-on: ubuntu-latest
    steps:
      - name: Checkout repository
        uses: actions/checkout@v4

      - name: Set up JDK 17
        uses: actions/setup-java@v4
        with:
          distribution: 'temurin'
          java-version: '17'

      - name: Accept Android SDK licenses
        run: |
          SDK_DIR="\${ANDROID_HOME:-\$ANDROID_SDK_ROOT}"
          if [ -n "\$SDK_DIR" ] && [ -d "\$SDK_DIR/cmdline-tools" ]; then
            yes | "\$SDK_DIR"/cmdline-tools/*/bin/sdkmanager --licenses >/dev/null 2>&1 || true
          fi

      - name: Set up Gradle
        uses: gradle/actions/setup-gradle@v4
        with:
          gradle-version: '8.10.2'

      - name: Build Debug APK
        working-directory: android
        run: gradle assembleDebug --no-daemon

      - name: Upload APK Artifact
        uses: actions/upload-artifact@v4
        with:
          name: deckhouse-debug-apk
          path: android/app/build/outputs/apk/debug/app-debug.apk`,
  },
  {
    id: 'gradle',
    filename: 'app/build.gradle.kts',
    packagePath: 'android/app/build.gradle.kts',
    summary: 'Pure Jetpack Compose + Material 3 + DataStore + WorkManager configuration with R8 shrinking.',
    code: `plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.deckhouse.cardtable"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.deckhouse.cardtable"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"
        resourceConfigurations += listOf("en")
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
    }
}`,
  },
  {
    id: 'main_activity',
    filename: 'MainActivity.kt',
    packagePath: 'android/app/src/main/java/com/deckhouse/cardtable/MainActivity.kt',
    summary: 'Entry point with WindowSizeClass Portrait/Landscape, AnimatedContent transitions, Wi-Fi NsdManager, and WorkManager.',
    code: `// Full file stored at android/app/src/main/java/com/deckhouse/cardtable/MainActivity.kt
// Download the complete ZIP or push to GitHub to compile app-debug.apk automatically.`,
  },
  {
    id: 'table_screen',
    filename: 'CardTableScreen.kt',
    packagePath: 'android/app/src/main/java/com/deckhouse/cardtable/ui/CardTableScreen.kt',
    summary: 'Spring-animated dealing transitions, LocalHapticFeedback, and adaptive Portrait & Landscape layouts.',
    code: `// Full file stored at android/app/src/main/java/com/deckhouse/cardtable/ui/CardTableScreen.kt
// Uses Animatable + spring(DampingRatioLowBouncy) inside graphicsLayer for 120Hz fluidity.`,
  },
  {
    id: 'wifi_direct',
    filename: 'WifiLocalLobbyManager.kt',
    packagePath: 'android/app/src/main/java/com/deckhouse/cardtable/network/WifiLocalLobbyManager.kt',
    summary: 'Zero-internet local Wi-Fi host & join using Android NsdManager service discovery and ServerSocket.',
    code: `// Full file stored at android/app/src/main/java/com/deckhouse/cardtable/network/WifiLocalLobbyManager.kt
// Broadcasts _deckhouse._tcp. on local Wi-Fi and resolves peer host/port automatically.`,
  },
  {
    id: 'ai_bot',
    filename: 'AdaptiveBotEngine.kt',
    packagePath: 'android/app/src/main/java/com/deckhouse/cardtable/engine/AdaptiveBotEngine.kt',
    summary: 'Strategic yet unpredictable AI bot using card-counted scoring and Boltzmann noise.',
    code: `// Full file stored at android/app/src/main/java/com/deckhouse/cardtable/engine/AdaptiveBotEngine.kt
// Adapts noiseAmplitude & bluffProbability across Casual, Tactical, and Grandmaster tiers.`,
  },
];
