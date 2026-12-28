# PiberyAi Agent (Android / Kotlin)

এটি একটি **প্রথম MVP starter project**। এতে আছে:
- Claude Messages API, OpenAI Responses API, Gemini generateContent API
- বাংলা/ইংরেজি speech-to-text (ডিভাইসের speech service-এর ওপর নির্ভরশীল)
- Android TextToSpeech
- API provider/model নির্বাচন
- YouTube খোলার এবং Alarm app-এ alarm সেটআপের demo intent

## গুরুত্বপূর্ণ সীমাবদ্ধতা ও নিরাপত্তা
- এটি এখনো পূর্ণ স্বয়ংক্রিয় phone-control agent নয়। AI উত্তর দেয়; ফোনের কাজের জন্য আলাদা, অনুমতিনির্ভর Android action modules যোগ করতে হবে।
- API key এই MVP-তে শুধু RAM-এ থাকে, অ্যাপ বন্ধ হলে আবার দিতে হবে। Key-টি সরাসরি ফোন থেকে provider-এ যায়। Production/public app-এ **নিজস্ব backend proxy** ব্যবহার করুন; APK-তে master API key কখনো embed করবেন না।
- Gemini key URL query parameter-এ যায়, তাই production-এ backend proxy বিশেষভাবে সুপারিশ করা হয়.
- বাংলা SpeechRecognizer/TTS সমর্থন Android-এর ইনস্টল করা speech engine ও voice data-এর ওপর নির্ভর করে। প্রয়োজনে Google speech services-এ Bengali voice data যোগ করুন।
- কোনো API key না থাকলে AI request হবে না। Claude/OpenAI/Gemini-এর API access ও billing আলাদা।
- এই project-এ call/SMS auto-send, Accessibility automation, background always-listening, file-system-wide access বা arbitrary app control নেই।

## ফাইল স্ট্রাকচার

```text
PiberyAiAgent/
├── settings.gradle.kts
├── build.gradle.kts
├── gradle.properties
├── README_BN.md
├── .github/workflows/android.yml
└── app/
    ├── build.gradle.kts
    └── src/main/
        ├── AndroidManifest.xml
        └── java/com/piberyai/agent/MainActivity.kt
```

## Build করার সবচেয়ে সহজ উপায়: GitHub Actions (ফোন থেকেও করা যায়)
1. ZIP extract করুন।
2. GitHub-এ নতুন repository তৈরি করুন।
3. এই project-এর সব ফাইল repository-তে upload করুন।
4. GitHub-এর **Actions** tab খুলুন; Android Debug APK workflow চলবে।
5. Workflow সফল হলে run-এর **Artifacts** থেকে `PiberyAi-debug-apk` ডাউনলোড করুন।
6. ZIP extract করে `app-debug.apk` ইনস্টল করুন। Android-এ “Install unknown apps” অনুমতি চাইতে পারে।

## Android Studio দিয়ে build
- JDK 17
- Android SDK Platform 36 এবং Build Tools
- Gradle 8.13
- Android Gradle Plugin 8.13.2
- Kotlin Android plugin 2.2.20

Project Android Studio-তে Open করে Gradle Sync দিন, তারপর:
`app > Tasks > build > assembleDebug`

APK path:
`app/build/outputs/apk/debug/app-debug.apk`

## Acode / Android phone
Acode মূলত code editor; এটি নিজে Android SDK/Gradle build environment নয়। Acode দিয়ে ফাইল edit করতে পারবেন, কিন্তু APK বানাতে GitHub Actions, Android Studio, অথবা Android SDK-সহ উপযুক্ত build environment ব্যবহার করুন। আপনার আগের Acode Alpine terminal-এ Node/npm আছে—এগুলো Android APK compile করার জন্য যথেষ্ট নয়।

## API key কোথা থেকে পাবেন
- Claude: https://console.anthropic.com/
- OpenAI: https://platform.openai.com/api-keys
- Gemini: https://aistudio.google.com/app/apikey

অ্যাপে Provider নির্বাচন করে নিজস্ব key ও model ID দিন। Model ID সময়ের সঙ্গে বদলাতে পারে; provider-এর dashboard/docs-এ বর্তমান model ID দেখে লিখুন।
