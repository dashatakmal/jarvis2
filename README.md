# Jarvis (rebuilt source)

## APK kaise banayein
**Option A - phone se, GitHub par (PC ke baghair):**
1. github.com par naya repository banao, is poore folder ki files upload karo (`.github` folder samet).
2. Repository ke "Actions" tab mein "Build APK" chalao (Run workflow).
3. Khatam hone par "Artifacts" se `Jarvis-APK` download karo, us mein `app-debug.apk` hai.

**Option B - Android Studio:** folder kholo, "Build > Build APK(s)".

## Pehli baar setup
1. App kholo > Settings: apni AI API key daalo (URL aur model bhi badal sakte ho).
2. "Enable service" > Accessibility mein Jarvis ON karo.
3. Mic dabao, permission Allow karo, bolo ya type karo.

## Notes
- API URL koi bhi OpenAI-compatible `/chat/completions` endpoint ho sakta hai (OpenAI, OpenRouter, Groq, Gemini-compat...).
- Misal: "WhatsApp kholo", "Chrome mein cricket score search karo", "neeche scroll karo", "screen parho".
