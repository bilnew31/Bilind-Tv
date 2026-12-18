# Bilind TV — ڕێبەرێ دەستپێکرنێ

ئەڤ پرۆژەیە سێ بەشن، و هەمی ژ ئێک لیستا کەنالان (`channels.json`) کار دکەن:

```
bilind-tv/
├── web/                 ← ماڵپەڕ (موبایل، کۆمپیوتەر، براوزەرێ تیڤی)
│   ├── index.html       ← ئەپێ سەحکرنێ
│   ├── admin.html       ← پانێلا ئەدمینی (زێدەکرنا کەنالان)
│   └── channels.json    ← لیستا کەنالان
├── brand/               ← لۆگۆ، ئایکۆن و وێنەیێت Google Play
├── android/             ← ئەپێ ئەندرۆیدێ (موبایل + Android TV)
└── .github/workflows/   ← دروستکرنا APK ب خۆ ل سەر GitHub
```

> ⚠️ کەنالێت نوکە یێت **تاقیکرنێنە** (ڤیدیۆیێت نموونە). ئەوان ژێببە و کەنالێت خۆ زێدە بکە.

---

## پێنگاڤا ١: بەلاڤکرنا ماڵپەڕی (بێ بەرامبەر، ٥ خولەک)

1. بچە بۆ **app.netlify.com/drop** و ئەکاونتەکێ بێ بەرامبەر ڤەکە.
2. فۆلدەرێ **`web`** ڕاکێشە (drag) و ل ناڤ لاپەڕی بهێلە.
3. Netlify دێ لینکەکی دەتە تە، وەک: `https://bilind-tv-123.netlify.app`
4. ل **Site settings ← Change site name** ناڤی بکە `bilindtv` (ئەگەر بەردەست بیت).

نوکە ئەپ کار دکەت:
- ئەپ: `https://YOUR-SITE.netlify.app/`
- لیستا کەنالان: `https://YOUR-SITE.netlify.app/channels.json`
- ئەدمین: `https://YOUR-SITE.netlify.app/admin.html`

> 💡 پانێلا ئەدمینی چ تشتی ل سەر سێرڤەری ناگوهۆڕیت؛ تنێ فایلەکێ نوی بۆ تە دروست دکەت. لەوما کەس نەشێت کەنالێت تە بگوهۆڕیت. دیسا ژی دشێی ناڤێ `admin.html` بکەیە ناڤەکێ نهێنی.

## پێنگاڤا ٢: زێدەکرنا کەنالێت خۆ

1. `admin.html` ڤەکە.
2. ناڤ، پۆل، و **لینکێ پەخشێ (.m3u8)** بنڤیسە ← **تاقیکرنا لینکی** ← **پاشەکەفتکرن**.
3. ل دوماهیێ **⬇ دابەزاندنا channels.json** بکە.
4. فایلێ نوی ل ناڤ فۆلدەرێ `web` دانە و فۆلدەری دیسا ل Netlify ڕاکێشە (Deploys ← drag).

ماڵپەڕ و ئەپێ ئەندرۆیدێ هەردوو دێ ب خۆ لیستا نوی نیشان دەن، و پێدڤی ب نووکرنا ئەپی نینە.

**لینکێ پەخشێ ژ کیرێ؟** ژ خودانێ کەنالی (یێ تە بخۆ یان یێ تە مۆڵەت ژێ وەرگرتی) داخاز بکە: «لینکێ HLS / m3u8 یێ پەخشا ڕاستەوخۆ».
ئەگەر لینک ل ماڵپەڕی کار نەکەت بەلێ ل ئەندرۆیدێ کار بکەت، ئەگەرێ وێ **CORS** ـە: ژ خودانێ پەخشێ بخوازە `Access-Control-Allow-Origin` ڤەکەت.

## پێنگاڤا ٣: ئەپێ ئەندرۆیدێ

### الف) لینکی بگوهۆڕە
د فایلێ `android/app/build.gradle.kts` دا ئەڤێ دێڕێ ببینە و لینکێ ماڵپەڕێ خۆ بنڤیسە:
```kotlin
buildConfigField("String", "CHANNELS_URL", "\"https://YOUR-SITE.netlify.app/channels.json\"")
```

### ب) دروستکرنا APK — ڕێکا ئێکێ (ب ساناهیترین ڕێ، بێ Android Studio)
1. ئەکاونتەکێ **GitHub** ڤەکە ← **New repository** ← ناڤ: `bilind-tv`.
2. **Add file ← Upload files**: هەمی ناڤەڕۆکا فۆلدەرێ `bilind-tv` بار بکە (فۆلدەرێ `.github` ژی).
3. بچە بۆ تابا **Actions**. پشتی ٥ بۆ ٨ خولەکان دێ نیشانا ✅ دیار بیت.
4. ل سەر کارێ دوماهیێ کرتە بکە ← ل خوارێ **BilindTV-apk** دابەزینە. APK د ناڤدایە.

### ج) ڕێکا دووێ: Android Studio
1. **Android Studio** دابەزینە (بێ بەرامبەرە).
2. **Open** ← فۆلدەرێ `android` هەلبژێرە ← چاڤەڕێ بە حەتا Gradle خلاس دبیت.
3. **Build ← Build App Bundle(s) / APK(s) ← Build APK(s)**.

### د) دانانا ل سەر تیڤی
- APK بکە ناڤ فلاشێ و ل تیڤی ب **File Manager** ڤەکە، یان
- ئەپێ **Downloader** ل سەر تیڤی دانە و لینکێ APK بنڤیسە.
- ل تیڤی دڤێت **Install unknown apps** بۆ وی ئەپی ڤەکەی.

**ڕیمۆت:** تیر = گەڕیان، OK = ڤەکرن، OK درێژ = دلخواز، ▲▼ / CH+ CH− = گوهۆڕینا کەنالی، Back = زڤڕین.

## پێنگاڤا ٤: بەلاڤکرن ل Google Play

1. ل **play.google.com/console** ئەکاونتێ دیڤلۆپەری ڤەکە (بهایەکێ ئێک جار ل دەستپێکێ).
2. ئاگەهداربە: بۆ ئەکاونتێت شەخسی یێت نوی، Google دخوازیت بەری بەلاڤکرنا گشتی، ئەپ بۆ ماوەیەکێ دگەل ژمارەیەکا تاقیکەران **(closed testing)** بهێتە تاقیکرن. هەژمار و ماوەیێ دروست ل Play Console بپشکنە.
3. ل Android Studio: **Build ← Generate Signed App Bundle** ← کلیلەکا نوی (keystore) دروست بکە.
   > 🔑 فایلێ keystore و پاسوۆردا وێ ل جهەکێ پارێزراو بهێلە. ئەگەر بەرزە بن، تو نەشێی ئەپی نوو بکەی.
4. ل Play Console: **Advanced settings ← Form factors ← Android TV** زێدە بکە، و وێنەیێت شاشەیا تیڤی و بانەرێ بار بکە.
5. ل بەشێ **App content**: پۆلیسیا تایبەتمەندیێ (Privacy Policy)، و بەلگەیێت مافێ کەنالان ئامادە بکە.

---

## لۆگۆ و وێنەیێت Google Play (فۆلدەرێ `brand`)

| فایل | ل کیرێ ب کار بینە |
|---|---|
| `play-icon-512.png` | Play Console ← **App icon** |
| `play-feature-1024x500.png` | Play Console ← **Feature graphic** |
| `tv-banner-1280x720.png` | Play Console ← **Android TV banner** |
| `logo-mark.png` / `logo-mark.svg` | فەیسبووک، ئینستاگرام، پرۆفایل |
| `logo-horizontal-dark.png` / `-light.png` | پۆستەر، ڤیدیۆ، ماڵپەڕ |

ئایکۆن و بانەرا تیڤی ب خۆ د ناڤ ئەپێ ئەندرۆیدێ دا هاتینە دانان.

## سیاسەتا تایبەتمەندیێ (Privacy Policy)

- لاپەڕ: `web/privacy.html` ← پشتی بەلاڤکرنێ: `https://YOUR-SITE.netlify.app/privacy.html`
- ⚠️ بەری بەلاڤکرنێ، `YOUR-EMAIL@example.com` ب ئیمەیلا خۆ بگوهۆڕە (دوو جه).
- ئەڤی لینکی ل Play Console ← **App content ← Privacy policy** دانە.

**بەرسڤێت فۆرما Data safety ل Play Console** (بۆ ئەڤێ وەشانێ، بێ ڕیکلام):
- Does your app collect or share user data? ← **No**
- Is data encrypted in transit? ← **Yes** (ئەگەر هەمی لینکێت تە https بن)
- Account deletion ← ئەپ ئەکاونتی نینە

> دەمێ ئەم AdMob زێدە دکەین، ئەڤ بەرسڤە دێ گوهۆڕن: Device or other IDs ← Collected and shared ← Advertising.

## قۆناغێت پاشەڕۆژێ (پشتی ئەڤێ وەشانێ)
- [ ] ڕیکلام: Google AdMob (ئەندرۆید) و AdSense (ماڵپەڕ)
- [ ] بەرنامەیێ پەخشێ (EPG)
- [x] ئایکۆن و دیزاینا پرۆفیشناڵ
- [x] سیاسەتا تایبەتمەندیێ
- [ ] ئەپێ iPhone و Apple TV
- [ ] پانێلا ئەدمینی ب داتابەیس (گوهۆڕین بێ دابەزاندنا فایلی)
