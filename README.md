# sifo AI — Android AI Assistant

**sifo AI** is a native Android AI assistant built with Kotlin, Jetpack Compose, Material 3, Room, DataStore, and **Firebase AI Logic** (Gemini API protected by Firebase App Check).

## Highlights

- **Secure Gemini Streaming**: Streams responses in real time using the official Firebase AI Logic SDK (`Firebase.ai`) with App Check attestation — **no Gemini API key is ever hardcoded inside the APK**.
- **Configurable Gemini Models**: Switch live between:
  - `gemini-4-hydrogen` (default, `ThinkingLevel.LOW`, automatic failover to `gemini-3.5-flash-lite`)
  - `gemini-3.8-flash` (`ThinkingLevel.LOW`, automatic failover to `gemini-3.5-flash-lite`)
  - `gemini-3.5-flash-lite` (`ThinkingLevel.MINIMAL`, fastest low-latency option)
- **Rich Markdown & Code Blocks**: Renders headings, bold/italic/strikethrough, inline code, links, lists, blockquotes, dividers, and syntax-highlighted **always-LTR** code blocks with one-tap copy buttons.
- **Full Arabic & English + Instant RTL**: Localized strings (`values/strings.xml` and `values-ar/strings.xml`), bundled **Plus Jakarta Sans**, **Cairo**, and **JetBrains Mono** fonts, and live RTL/LTR switching inside Settings.
- **Local Persistence & Privacy**: Chat history is stored strictly on-device in **Room**; preferences (theme, language, selected model, custom instructions) are stored in **DataStore**. Private conversation content is never logged.
- **Full Chat Controls**: New chat, grouped searchable history, rename & delete conversations, copy replies, regenerate last reply, stop streaming (keeping partial output), retry failed messages, and clear all history.

## Project Architecture

```text
app/src/main/java/com/example/
├── MainActivity.kt              # App Check init with launch Intent + Compose NavHost
├── SifoApplication.kt           # Shared AppContainer host
├── data/
│   ├── local/                   # Room entities, DAO, SifoDatabase, SettingsDataStore
│   ├── remote/                  # AppCheckInitializer, GeminiAiDataSource (streaming + failover)
│   └── repository/              # ChatRepositoryImpl, SettingsRepositoryImpl
├── di/
│   └── AppContainer.kt          # Constructor dependency injection container
├── domain/
│   ├── model/                   # Conversation, ChatMessage, AiModelOption, AppSettings, StreamChunk
│   ├── repository/              # ChatRepository, SettingsRepository interfaces
│   └── usecase/                 # ManageConversationsUseCase, StreamChatReplyUseCase
└── ui/
    ├── chat/                    # ChatScreen, ChatViewModel
    ├── components/              # MarkdownText, MessageBubble, ChatComposer, SifoAvatar, Dialogs, LocaleProvider
    ├── history/                 # HistoryScreen, HistoryViewModel
    ├── settings/                # SettingsScreen, SettingsViewModel
    └── theme/                   # Color.kt, Theme.kt, Type.kt
```

## Security & Backend Integration

1. **Firebase AI Logic (Current Default)**
   - Calls go through Firebase AI Logic with Firebase App Check attestation (`DebugAppCheckProviderFactory` in debug builds, `RecaptchaAppCheckProviderFactory` in release builds).
   - No `GEMINI_API_KEY` is stored in `.env`, `BuildConfig`, source code, or the APK.
   - Ensure `app/google-services.json` and `app/src/main/res/values/firebase_applet_config.xml` match your Firebase project.
   - In debug builds, the runtime passes `FIREBASE_APPCHECK_DEBUG_TOKEN` via launch `Intent` extras to `configureAppCheck(this, intent)` in `MainActivity.onCreate()`.
2. **Release App Check Setup**
   - In Google Cloud Console, go to **Security → reCAPTCHA Enterprise**, create an Android key for package `com.aistudio.sifoai.krvqmx`, and place its site key in `recaptcha_site_key` inside `app/src/main/res/values/firebase_applet_config.xml`.
3. **Optional Custom Proxy Backend**
   - To route requests through your own backend server (e.g., Cloud Run / Node.js) instead of Firebase AI Logic, replace `GeminiAiDataSource.streamChat(...)` with an SSE/streaming client calling your authenticated HTTPS endpoint. The domain and UI layers stay untouched.

## Building & Running

### Prerequisites
- Android Studio (latest stable supporting AGP 9.x / Kotlin 2.4.x)
- JDK 17+ (configured via Android Studio)
- Valid `app/google-services.json` with Firebase AI Logic enabled

### Debug Build
```bash
./gradlew :app:assembleDebug
```

### Release APK
Configure your signing keystore environment variables and build:
```bash
export KEYSTORE_PATH=/path/to/your-upload-key.jks
export STORE_PASSWORD=your_store_password
export KEY_PASSWORD=your_key_password
./gradlew :app:assembleRelease
```
The signed APK will be output to `app/build/outputs/apk/release/app-release.apk`.

### Automatic APK Build on GitHub Actions
Push this repository to GitHub and open the **Actions** tab:
1. Add the repository secret **`GOOGLE_SERVICES_JSON`** (**Settings → Secrets and variables → Actions → New repository secret**) containing the full JSON contents of your `app/google-services.json` (for package `com.aistudio.sifoai.krvqmx`). The workflow validates the JSON and `package_name` automatically and stops instead of uploading an unconfigured APK.
   - Optional: for release builds without `app/src/main/res/values/firebase_applet_config.xml`, add **`RECAPTCHA_SITE_KEY`**.
   - Optional: to build a UI-only APK without Firebase via **Run workflow**, check `allow_missing_firebase`.
2. The workflow `.github/workflows/build-apk.yml` runs unit tests and compiles the debug APK automatically on every push to `main`/`master` (or manually via **Run workflow**).
3. Download **`sifo-AI-debug-apk`** from the workflow run's **Artifacts** section, unzip it, and install `app-debug.apk` on your Android device.
   - If App Check enforcement is enabled on your Firebase project, inspect Logcat (`DebugAppCheckProvider`) on the debug build and register the printed debug token under **Firebase Console → App Check → Apps → Manage debug tokens**.
4. Optional: add repository secrets `RELEASE_KEYSTORE_BASE64`, `STORE_PASSWORD`, and `KEY_PASSWORD` to also produce a signed **`sifo-AI-release-apk`** artifact.

### Note on Dependency Injection & SDK Version
- This project uses a lightweight constructor-injection container (`di/AppContainer.kt`) instead of Hilt to stay cleanly aligned with the project's Gradle/AGP 9.1.1 + Kotlin 2.4.21 version catalog.
- `minSdk` is kept at `24` for broad device compatibility (including Android 8.0 / API 26+ devices).
