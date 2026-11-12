# جسر السيريال | Universal USB-Serial Bridge (`SerialBridge`)

تطبيق أندرويد مستقل وعام لتحويل ونقل منافذ `USB-Serial (OTG)` عبر الشبكة (`UDP Bridge`، `TCP Server`، `TCP Client`) مع دعم نفق **WireGuard VPN** الاختياري.

Standalone general-purpose Android application for bridging USB-Serial (`OTG`) adapters over the network (`UDP`, `TCP Server`, `TCP Client`) with optional **WireGuard VPN** integration.

---

## ✨ المزايا الرئيسية | Key Features

- **دعم شامل لبروتوكولات النقل الشبكي (`UDP / TCP Server / TCP Client`):**
  - تحويل ثنائي الاتجاه منخفض التأخير (`TCP_NODELAY`) بين منفذ الـ USB-Serial والشبكة.
- **الاكتشاف التلقائي المتعدد لأطراف UDP (`Auto-Learn Multi-Client UDP`):**
  - بث واستقبال بيانات السيريال تلقائياً لجميع الأجهزة المتصلة عبر نفق WireGuard أو الشبكة المحلية بمجرد إرسال أول حزمة دون الحاجة لتثبيت عنوان IP وحيد.
- **تحكم كامل بإعدادات المنفذ التسلسلي (`Serial Port Control`):**
  - ضبط `Baud Rate` (من `9600` حتى `921600`)، و`Data Bits`، و`Parity`، و`Stop Bits`، وإشارات `DTR / RTS`.
- **نسختا إنتاج مستقلتان (`Product Flavors`):**
  - `direct`: نسخة الاتصال الشبكي المباشر (`com.bridge.serial.direct`).
  - `wireguard`: نسخة مدعومة بعميل ومفاتيح WireGuard VPN (`com.bridge.serial.wg`).
- **المراقب الذاتي والنسخ الاحتياطي (`Connection Watchdog & JSON Backup/Restore`):**
  - إعادة ربط منفذ `USB-Serial` تلقائياً عند الاهتزاز أو الانقطاع، مع تصدير واستيراد كامل الإعدادات بصيغة JSON.

---

## 📦 نسخ الإنتاج الجاهزة | Release APKs

تتوفر نسخ الإنتاج الموقعة (`Direct` و `WireGuard`) في قسم **[Releases](https://github.com/connecttag/SerialBridge/releases)**.
