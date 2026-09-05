# Ballance4Android 📱🎱

[![Platform](https://img.shields.io/badge/Platform-Android%20(ARM64)-brightgreen.svg)](#)
[![License](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)
[![Engine](https://img.shields.io/badge/Engine-Virtools%202.1%20%2F%20Ballanced-orange.svg)](#)
[![Graphics](https://img.shields.io/badge/Graphics-bgfx%20(OpenGLES%203.0)-red.svg)](#)
[![Windowing](https://img.shields.io/badge/Windowing-SDL3-lightgrey.svg)](#)

[**العربية**](#-الوصف-باللغة-العربية) | [**English**](#-english-description)

---

## 📖 الوصف باللغة العربية

**Ballance4Android** هو مشروع مفتوح المصدر لنقل (Port) وتكييف لعبة الألغاز والفيزياء الكلاسيكية الشهيرة ثلاثية الأبعاد **Ballance** (المطورة أصلاً عام 2004 بواسطة Cyparade / Atari بتقنية Virtools) لتعمل على نظام **Android (ARM64)** باستخدام محرك **Ballanced** المعاد بناؤه بلغة C++17، ومكتبة **SDL3** لإدارة النوافذ، ومحرك الرسوميات الحديث **bgfx** عبر **OpenGLES 3.0**.

> [!NOTE]
> **طبيعة المشروع وسياق التطوير (Hobby Project & AI Crafting):**
> هذا المشروع هو **مشروع ترفيهي غير تجاري (Hobby / Recreational Project)** تم إنشاؤه بدافع الشغف بالألعاب الكلاسيكية، وتم إنجازه وتطويره بالكامل كبرمجة ثنائية متقدمة (Pair-Programming) بالتعاون مع المساعد البرمجي الذكي **Antigravity** (المطور بواسطة فريق Google DeepMind).
> 
> تم إجراء كافة عمليات التحليل الهندسي، وترقيع نواة المحرك (C++ Engine Patches)، وتصميم واجهات اللمس، وبناء حزم الأندرويد واختبارها على حاسوب محمول ذي موارد عتادية محدودة:
> - **طراز الحاسوب:** Dell Latitude 5490
> - **نظام التشغيل:** Microsoft Windows 10 Pro (64-bit) Version 22H2 (Build 19045)
> - **المعالج (CPU):** Intel(R) Core(TM) i5-8350U CPU @ 1.70GHz (4 Cores / 8 Threads)
> - **الذاكرة العشوائية (RAM):** 8 جيجابايت DDR4 (المتاح الفعلي أثناء جلسات البناء والتشغيل ~1.2 جيجابايت فقط!)
> - **معالج الرسوميات (GPU):** Intel(R) UHD Graphics 620
> 
> دفعتنا هذه القيود العتادية إلى هندسة حلول ذكية بالكامل لتفادي استهلاك الذاكرة: مثل نظام الاستيراد التدفقي للأصول (Streaming 64KB buffers)، وحظر خوادم Gradle الثقيلة عبر اسكريبت بناء فوري (`scripts/build_apk.py`) ينشئ الحزمة ويوقعها في 8 ثوانٍ فقط.

> [!IMPORTANT]
> **إخلاء مسؤولية وسياسة الأصول (Assets Policy):**
> هذا المستودع **لا يحتوي** على أي ملفات أو أصول خاصة بلعبة Ballance الأصلية (ملفات `.cmo`، `.tdb`، النماذج ثلاثية الأبعاد، الأصوات، الموسيقى). لاستخدام اللعبة، يجب على المستخدم امتلاك نسخة قانونية واستيراد ملفاتها مباشرة عبر واجهة التطبيق التفاعلية.

---

### ✨ مميزات المشروع
1. **تشغيل المحرك الأصلي (Native Execution):**
   - يعمل ككود محلي 64-bit (ARM64-v8a) دون محاكيات ثقيلة، مما يوفر أداءً سلساً واستهلاكاً منخفضاً للبطارية.
2. **استيراد الأصول الذكي (Built-in Asset Importer):**
   - استيراد ملفات اللعبة بضغطة زر إما بتحديد مجلد اللعبة عبر (Android Storage Access Framework) أو باختيار ملف `.zip`.
   - فك ضغط ونسخ تدفقي (Streaming I/O) خفيف الذاكرة يناسب الأجهزة المحدودة.
3. **طبقة تحكم لمس متطورة (Interactive Touch Overlay):**
   - دعم التبديل بين **عصا التحكم التناظرية (Analog Joystick)** و **أسهم التوجيه (D-pad)**.
   - **محرر أزرار تفاعلي حي (On-screen Layout Editor):** إمكانية سحب الأزرار لتغيير موقعها، وضبط حجمها وشفافيتها على الشاشة مباشرة.
   - أزرار دوران الكاميرا وزر الإيقاف وزر القفز/التحول (Space).
4. **نافذة تشخيص مدمجة (Diagnostics & Logs Viewer):**
   - إمكانية قراءة سجلات `Player.log` وسجلات تصيير الرسوميات مباشرة من داخل اللعبة لحل أي مشكلات في التوافق.

---

### 📂 بنية المستودع

```text
Ballance4Android/
├── android/            # مشروع أندرويد المستقل (Gradle + Android Studio)
│   └── app/            # كود Activity، واجهات اللمس، ومستورد الأصول
├── patches/            # التعديلات الأساسية على محرك C++ و SDL3
├── scripts/            # سكريبتات تحميل السورسات وتطبيق التعديلات تلقائياً
├── docs/               # تحقيقات الرندر والمعمارية البرمجية
├── ARCHITECTURE.md     # شرح هندسي عميق لطبقات الرسوميات والفيزياء
├── BUILD.md            # دليل التجميع والبناء خطوة بخطوة
└── LICENSE             # ترخيص المشروع
```

---

## 🌐 English Description

**Ballance4Android** is an open-source native Android port for the legendary 2004 3D puzzle-platformer **Ballance** (originally developed by Cyparade / Atari using the Virtools 2.1 engine).

Powered by **Ballanced** (the modern C++17 Virtools runtime reimplementation), **SDL3**, and **bgfx (OpenGLES 3.0)**, this port brings the authentic Ballance physics, camera mechanics, and audio to modern Android devices (ARM64-v8a).

> [!NOTE]
> **Hobbyist Nature & AI Pair-Programming Context:**  
> This is a **recreational, non-commercial hobby project** born out of nostalgia for classic physics-based gaming. It was created and engineered through pair-programming with **Antigravity** (Google DeepMind's advanced agentic AI coding assistant).  
> 
> The entire engineering workflow — including C++ engine patching, EGL rendering investigations, touch controls, and standalone APK packaging — was developed on a hardware-constrained laptop:
> - **Machine Model:** Dell Latitude 5490
> - **Operating System:** Microsoft Windows 10 Pro (64-bit) Version 22H2 (Build 19045)
> - **Processor (CPU):** Intel(R) Core(TM) i5-8350U @ 1.70GHz (4 Cores / 8 Threads)
> - **System Memory (RAM):** 8 GB DDR4 (with only ~1.2 GB free physical RAM during active builds!)
> - **Graphics (GPU):** Intel(R) UHD Graphics 620
> 
> Because of these strict memory limits, Antigravity specifically designed a 64 KB streaming asset importer and an instant zero-daemon standalone builder (`scripts/build_apk.py`) that packages the signed APK in under 10 seconds without memory exhaustion.

### Key Features
- **Authentic Physics:** Uses the original game rules and time chronos, ensuring ball handling, speed, and weights (Wood, Stone, Paper) behave exactly as in the PC original.
- **Zero-Asset Repository:** Compliant with open-source licensing. Does not redistribute copyrighted `.cmo`, `.tdb`, sound, or texture files.
- **In-App Asset Importer:** Easily import your PC installation files via folder picker or `.zip` file on initial startup.
- **Full Touch Controls & Live Editor:** Floating analog stick or classic D-pad, camera rotation triggers, and customizable on-screen position/scaling.
- **Diagnostics HUD:** Live viewing of `Player.log` and render pipeline status directly on the device.

---

## 🚀 Quick Start & Building

Detailed instructions are available in [**BUILD.md**](BUILD.md).

### 1. Clone Submodules & Apply Patches
```bash
# On Linux / macOS / Git Bash:
chmod +x scripts/setup_sources.sh
./scripts/setup_sources.sh

# On Windows (PowerShell):
.\scripts\setup_sources.ps1
```

### 2. Low-Memory Build Configuration
The project is pre-configured for low-resource environments (e.g., 8 GB RAM laptops). In `android/gradle.properties`:
```properties
org.gradle.jvmargs=-Xmx1536m -XX:MaxMetaspaceSize=384m
org.gradle.workers.max=1
org.gradle.parallel=false
```

### 3. Compile the APK
```bash
cd android
./gradlew :app:assembleDebug --no-daemon --max-workers=1
```

---

## 🎮 How to Supply Game Assets

1. Own a legal copy of **Ballance** for PC.
2. Locate the game files (`base.cmo`, `Database.tdb`, `3D Entities/`, `Sounds/`, `Textures/`, `Text/`).
3. Copy the folder to your phone, OR compress it into a `.zip` archive.
4. Launch **Ballance** on your Android device: the app will automatically prompt you to select the folder or `.zip` file.

---

## 🔬 Architecture & Investigations

For an in-depth explanation of:
- How `ANativeWindow` pointers are forwarded to `bgfx`.
- EGL surface ownership between SDL3 and bgfx.
- Context recovery on surface resize.
- Touch to virtual key event translation.

Please refer to:
- [**ARCHITECTURE.md**](ARCHITECTURE.md)
- [**docs/android-render-investigation.md**](docs/android-render-investigation.md)

---

## 📜 License & Acknowledgments
- **Antigravity (Google DeepMind):** Special acknowledgment to Antigravity for pairing on architecture analysis, C++ engine modifications, low-memory build tooling, and native debugging on the Dell Latitude 5490 (Intel Core i5-8350U, 8 GB RAM, Windows 10 Pro).
- The **Ballance4Android** Android harness and bridge are released under the [MIT License](LICENSE).
- Upstream **Ballanced** is licensed under GPL-3.0 / LGPL / MIT (see upstream repository).
- **SDL3** is licensed under the zlib License.
- **bgfx** is licensed under the BSD 2-Clause License.
- *Ballance* is a trademark/copyright of its respective owners (Atari / Cyparade). This project is not affiliated with or endorsed by Atari.
