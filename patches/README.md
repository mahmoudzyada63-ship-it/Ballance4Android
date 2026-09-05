# Android Fork Patch Manifest

تُسجل هذه الملفات التعديلات المحلية اللازمة لبناء Ballanced داخل حزمة Android. لا تتضمن أي أصل من أصول Ballance ولا أي مخرجات بناء.

| المصدر | الإصدار المرجعي | ملف التعديل | الغرض |
|---|---:|---|---|
| `doyaGu/Ballanced`، فرع `sdl` | `0e38373` | `ballanced-android.patch` | تضمين SDL3 حين يكون هدفًا متاحًا، تعطيل staging/installation المكتبي على Android. |
| `Ballanced/Source/Player` | `6f3cb4f` | `player-android.patch` | إخراج `libmain.so`، توافق `SDL_main` والساعة، نافذة Android المرئية، واختيار/جدولة SDL الصحيحة بدل مسار سطح المكتب. |
| `Ballanced/Source/RenderEngine` | `626113c` | `renderengine-android.patch` | تمرير `ANativeWindow` من SDL3 إلى bgfx وإنفاذ OpenGLES؛ يترك bgfx ينشئ خيط العرض الداخلي القياسي. |
| `Ballanced/Source/VxMath` | `12f0834` | `vxmath-android.patch` | منع الربط الصريح مع `pthread` على Android. |
| SDL3 | `452c363` | لا تعديل | جسر Java/JNI القياسي لـ SDL3. |

طبّقها فقط بعد استنساخ الإصدارات المتوافقة أعلاه. يفضّل إجراء فحص قبل التطبيق:

```bash
ROOT="$(pwd)"
git -C "$ROOT/native/Ballanced" apply --check "$ROOT/patches/ballanced-android.patch"
git -C "$ROOT/native/Ballanced/Source/Player" apply --check --unidiff-zero "$ROOT/patches/player-android.patch"
git -C "$ROOT/native/Ballanced/Source/RenderEngine" apply --check --unidiff-zero "$ROOT/patches/renderengine-android.patch"
git -C "$ROOT/native/Ballanced/Source/VxMath" apply --check "$ROOT/patches/vxmath-android.patch"

git -C "$ROOT/native/Ballanced" apply "$ROOT/patches/ballanced-android.patch"
git -C "$ROOT/native/Ballanced/Source/Player" apply --unidiff-zero "$ROOT/patches/player-android.patch"
git -C "$ROOT/native/Ballanced/Source/RenderEngine" apply --unidiff-zero "$ROOT/patches/renderengine-android.patch"
git -C "$ROOT/native/Ballanced/Source/VxMath" apply "$ROOT/patches/vxmath-android.patch"
```

إذا اختلف الإصدار، راجع الفروق يدويًا بدل فرض تطبيق Patch؛ المقصود هو الحفاظ على Runtime static داخل `libmain.so` مع تجنب تغييرات منطق اللعبة والفيزياء.
