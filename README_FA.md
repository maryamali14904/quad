# پروژه اندروید SALAVAT

این پروژه یک اپلیکیشن ساده و قابل کامپایل برای Android Studio / GitHub Actions است.
برنامه از طریق BLE به ESP32-S3 وصل می‌شود، سرویس Nordic UART را پیدا می‌کند و اعلان‌های TX را برای نمایش تله‌متری فعال می‌کند.

## ساخت APK با GitHub

1. فایل ZIP را استخراج کنید.
2. تمام محتویات پوشه `SALAVAT_Android_GitHub` را در یک مخزن GitHub آپلود کنید (فایل `.github/workflows/android.yml` نیز باید آپلود شود).
3. از زبانه **Actions** وارد گردش‌کار **Build SALAVAT Android APK** شوید.
4. روی **Run workflow** بزنید یا یک commit به شاخه `main`/`master` ارسال کنید.
5. پس از پایان موفق، در بخش Artifacts فایل `SALAVAT-debug-apk` را دانلود کنید.
6. فایل APK داخل ZIP آرتیفکت قرار دارد: `app-debug.apk`.

## ساخت محلی

نیازمند JDK 17 و Gradle 8.9 است. در ریشه پروژه اجرا کنید:

```bash
gradle assembleDebug
```

خروجی:
`app/build/outputs/apk/debug/app-debug.apk`

## سازگاری BLE

- نام دستگاه مورد انتظار: `SALAVAT` (همچنین نام قدیمی `Quadcopter_S3` برای اسکن پذیرفته می‌شود).
- Nordic UART Service: `6E400001-B5A3-F393-E0A9-E50E24DCCA9E`
- TX (اعلان داده از ESP32 به گوشی): `6E400003-B5A3-F393-E0A9-E50E24DCCA9E`
- اپلیکیشن برای دریافت داده، CCCD را روی TX فعال می‌کند.
- برنامه فقط نمایش تله‌متری است؛ کنترل موتور در آن پیاده‌سازی نشده است.

## قالب داده
اگر فریمور هر خط را با newline بفرستد، برنامه آن را جداگانه پردازش می‌کند. قالب مورد انتظار:
`time_ms,ax,ay,az,gx,gy,gz,temp`

## نکته
برای اندروید 12 به بالا، مجوزهای BLUETOOTH_SCAN و BLUETOOTH_CONNECT درخواست می‌شوند. در نسخه‌های قدیمی‌تر، مجوز مکان لازم است.
اگر نام BLE یا UUIDهای فریمور شما متفاوت است، مقادیر بالای `MainActivity.kt` را مطابق فریمور تغییر دهید.
