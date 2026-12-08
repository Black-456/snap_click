<<<<<<< HEAD
# SnapFix – Photo-to-Solution Helper (Android, Java)

Two features, done well:

1. **Snap & Diagnose** – take a photo (or pick one from the gallery) of anything broken — a leaking tap, an error screen, a sick plant — and Google Gemini identifies the problem, its likely cause, severity and a safety warning.
2. **Fix Checklist** – a step-by-step repair guide you tick off as you go. Progress is saved, so you can close the app and tap **Continue last fix** later.

## Setup (5 minutes)

1. **Get a free Gemini API key** at https://aistudio.google.com/apikey
2. **Open the project:** Android Studio → *File → Open* → select the `SnapFix` folder. Let Gradle sync (first time takes a few minutes).
3. **Add your key** — either way works:
   - In Android Studio open `local.properties` (project root) and add a line:
     `GEMINI_API_KEY=AIza...your key...`  then *Build → Rebuild Project*, **or**
   - Run the app and tap the 🔑 key icon (top right) and paste the key.
4. **Run** on a real phone (best for the camera) or an emulator.

## Project structure

```
app/src/main/java/com/snapfix/app/
  MainActivity.java    → Feature 1: camera/gallery, note, "Diagnose" button, loading screen, errors
  GeminiClient.java    → Calls Gemini generateContent with the photo; asks for strict JSON; model fallback
  ImageUtils.java      → Fixes rotation, resizes to 1024px, compresses, Base64-encodes
  FixResult.java       → Parses the AI's JSON (title, severity, tools, steps…)
  ResultActivity.java  → Diagnosis card, safety warning, tools chips, progress bar
  StepAdapter.java     → Feature 2: tick-off checklist (RecyclerView)
  FixStore.java        → Saves last fix, checklist progress and API key (SharedPreferences)
```

## Notes

- **Models:** the app tries `gemini-3.5-flash-lite`, then `gemini-3.8-flash`, then `gemini-3.1-flash-lite`. If Google renames models, edit the `MODELS` list at the top of `GeminiClient.java`. (Older Gemini 2.5 models no longer work for newly created keys.)
- **Free tier limits:** if you see "Free limit reached", wait a minute and try again.
- **Security:** `local.properties` is git-ignored, so your key won't be uploaded to GitHub. For a real Play Store release you'd call Gemini from your own server instead of putting the key in the app.
- Built with: AGP 8.5.2, Gradle 8.7, compileSdk 34, minSdk 26 (Android 8+), Java 17, Material 3, OkHttp.

## Ideas to extend later
- Speak the steps aloud with Android `TextToSpeech`
- Hindi / Marathi output (add "Reply in Hindi" to the prompt)
- "Ask a follow-up" button on a step that's unclear
=======
# snap_click
>>>>>>> 396529846bc4e78a19c7ea3cd2f6a57e89d255e0
