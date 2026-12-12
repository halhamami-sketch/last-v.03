# تطبيق طباعة ملصقات الأسعار – Rongta RP310

## البناء عبر GitHub دون Android Studio
1. أنشئ مستودعاً جديداً على GitHub.
2. فك ضغط الملف وارفع **كل محتويات هذا المجلد** إلى جذر المستودع، بما فيها المجلد المخفي `.github`.
3. تأكد أن المسار في GitHub هو `.github/workflows/android.yml` وليس داخل مجلد فرعي إضافي.
4. افتح تبويب Actions، واختر `Build Android APK` ثم `Run workflow`، أو ادفع Commit جديداً إلى main/master.
5. بعد نجاح التشغيل افتح نتيجة التشغيل، وانزل إلى Artifacts، ثم نزّل `RongtaLabelAndroid-debug-apk`.
6. فك ضغط ملف Artifact لتحصل على `app-debug.apk`.

## ما تم الحفاظ عليه
- ملف `app/src/main/assets/index.html` هو نسخة ملف HTML الأصلي كما هو.
- لا يوجد خيار USB/OTG؛ الاتصال Bluetooth فقط.
- إعدادات الملصقات في HTML لم تُعدّل.

## تنبيه توافق الطابعة
المشروع يستخدم Bluetooth Classic SPP UUID القياسي. يجب أن تكون نسخة RP310 لديك تدعم SPP، ويجب إقران الطابعة من إعدادات Bluetooth في الهاتف قبل تشغيل التطبيق. لم يتم اختبار الطباعة الفعلية على جهازك.
