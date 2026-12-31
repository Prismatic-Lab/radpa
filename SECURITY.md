# Security policy · سیاست امنیتی

<div dir="rtl">

ردپا با پیامک SOS و موقعیت مکانی سروکار دارد، پس مشکل امنیتی برای ما جدی است.

## گزارش آسیب‌پذیری
مشکل امنیتی را در Issues عمومی ننویسید. از بخش **Security → Report a vulnerability** همین مخزن گزارش خصوصی بفرستید. معمولاً ظرف یک هفته جواب می‌دهیم.

## نسخه‌های پشتیبانی‌شده
فقط آخرین نسخهٔ منتشرشده در Releases.

## بررسی اصالت فایل نصب
- هر APK در GitHub Actions از همین کد ساخته می‌شود و فایل `SHA256SUMS.txt` کنارش است.
- منشأ ساخت هر APK با GitHub Attestations تأیید می‌شود:
  `gh attestation verify radpa-X.Y.Z.apk --repo Prismatic-Lab/radpa`
- اثر انگشت SHA-256 گواهی امضا:
  `FA:D4:4E:A4:8A:56:0B:8B:F4:71:BB:D9:3A:E9:DD:94:0E:D2:FA:11:1E:95:BD:F5:64:35:A5:18:85:66:15:2F`

APKی که از جای دیگری گرفته‌اید و این امضا را ندارد نصب نکنید.

</div>

Report vulnerabilities privately via GitHub's "Report a vulnerability" (Security tab). Only the latest release is supported. Release APKs are built by GitHub Actions, ship with `SHA256SUMS.txt`, carry build-provenance attestations, and are signed with the certificate whose SHA-256 is shown above.
