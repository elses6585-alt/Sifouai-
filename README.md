# sifo AI — Lightweight Android APK

**sifo AI** packages the standalone `sifo-ai.html` Gemini chat app inside an ultra-lightweight Android `WebView` APK — **no Firebase setup, no `google-services.json`, no App Check, and no GitHub Secrets required**.

## Features
- **Bring Your Own Gemini API Key**: Prompts on first run, stores the key only on your device (`localStorage`), and lets you change or delete it anytime. No key is hardcoded in the APK.
- **Models**: `4 Hydrogen` (`gemini-flash-lite-latest`) and `4 Helium` (`gemini-flash-latest`).
- **Streaming + Stop Button**: Live SSE streaming with abort control and automatic retry on HTTP `503`.
- **Rich Markdown**: Headings, lists, blockquotes, links, and always-LTR fenced code blocks with one-tap copy (backed by native Android `ClipboardManager`).
- **Saved Chats & Memory**: Full conversation context, side-menu chat history, rename, delete.
- **Native Android Integrations**:
  - Image attachments via the zero-permission Android **Photo Picker**
  - Voice input via Android speech recognition (**`RecognizerIntent`**)
  - Dark (`#0c0814`) & Light themes synced with Android status/navigation bars
  - Arabic & English UI with automatic per-message RTL/LTR
  - Native Back button closes open menus/modals before exiting

## Build APK on GitHub Actions
1. Push/sync this repository to GitHub.
2. Open the **Actions** tab and wait for **`Build sifo AI APK`** to finish.
3. Download **`sifo-AI-debug-apk`** from **Artifacts**, unzip it, and install **`app-debug.apk`**.

No Firebase files or repository secrets are required for the debug APK. Optional release signing secrets: `RELEASE_KEYSTORE_BASE64`, `STORE_PASSWORD`, and `KEY_PASSWORD`.

## Local Build
```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
```
