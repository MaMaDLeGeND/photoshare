# PhotoShare

**Turn an Android phone into a tiny local photo-gallery server for photographers.**

A customer joins your Wi-Fi hotspot, scans a QR code, picks the photos they want on their own phone, and downloads the originals as soon as you confirm payment. Everything stays on your local network — no cloud, no account, no internet required.

**فارسی:** [README.fa.md](README.fa.md)

---

## Download

| | |
|---|---|
| **Latest APK** | [PhotoShare-v0.12.1.apk](https://github.com/MaMaDLeGeND/photoshare/releases/download/v0.12.1/PhotoShare-v0.12.1.apk) |
| **All releases** | [github.com/MaMaDLeGeND/photoshare/releases](https://github.com/MaMaDLeGeND/photoshare/releases) |
| **In this branch** | [`dist/PhotoShare-v0.12.1.apk`](dist/PhotoShare-v0.12.1.apk) |
| **Requirements** | Android 8.0+ (API 26) |

> The repository is currently **private**, so the download links above require access to the repository. Make the repository public to share the APK with everyone.

## Features

- **Works offline** — the gallery is served over your local Wi-Fi/hotspot.
- **Two QR codes** — one to join the Wi-Fi, one to open the album.
- **Watermarked previews** — customers see previews; originals stay locked.
- **Payment gate** — originals are unlocked only after you confirm the payment.
- **Live pricing** — per-photo price and “for every N photos, M are free” discounts.
- **Payment alert** — a notification with a cha-ching sound when a customer submits a selection.
- **Flexible downloads** — individual originals or all selected photos as one ZIP.
- **Persian & English** — in-app language selector with automatic RTL/LTR layout.
- **New customer** — resets the album and invalidates the previous link.
- **Custom watermark** — text, position, count, spacing, and opacity.

## How it works

1. Open **Settings** and enter your hotspot name and password, card number, and price.
2. Tap **Start server**.
3. The customer scans the **Wi-Fi QR**, then the **album QR** (or opens the URL).
4. They select photos; you see the selection and the total price live.
5. After receiving the money, tap **Payment confirmed, send**.
6. The customer downloads individual photos or a ZIP.
7. When the session ends, tap **New customer** to start fresh.

## Build from source

Requirements: Android Studio (or Android SDK) and JDK 11+.

```bash
./gradlew :app:assembleDebug
```

On Windows:

```bat
gradlew.bat :app:assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

> If Gradle cannot find Java, point `JAVA_HOME` at Android Studio's bundled JBR, e.g. `C:\Program Files\Android\Android Studio\jbr`.

## Project layout

```
app/src/main/java/com/example/photoshare/
  MainActivity.kt      Photographer dashboard, QR codes, selection status
  SettingsActivity.kt  Hotspot, payment, watermark, pricing, language
  GalleryService.kt    Foreground service, notifications, payment chime
  GalleryServer.kt     Ktor local server and HTTP routes
  AlbumStore.kt        Album storage, photo import, preview generation
  AppSettings.kt       SharedPreferences-backed settings
  Watermark.kt         Watermark rendering
  L10n.kt              Persian/English locale handling
  Ui.kt                Programmatic UI helpers
  QrUtil.kt            QR generation
app/src/main/res/
  raw/gallery.html               Customer-facing gallery page
  values/strings.xml             Persian (default)
  values-en/strings.xml          English
```

## Tech stack

- **Kotlin** + Android SDK
- **Ktor (CIO)** — embedded HTTP server
- **ZXing** — QR code generation
- **Material Components** — dark theme UI

## Notes

- The application ID is `com.example.photoshare`.
- The `INTERNET` permission is used only to run the local server; photos are never uploaded anywhere.
- The app is designed for a phone acting as a Wi-Fi hotspot. The customer device must be on the same network.
- The app ships with Persian as the default language and can be switched to English in Settings.

## License

No license has been specified for this project.
