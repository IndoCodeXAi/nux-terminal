# Nux Terminal

Android Terminal Emulator terinspirasi dari Termux, dibangun sebagai APK asli (native) untuk arsitektur **ARM64 (arm64-v8a)**. Tidak membutuhkan root, tidak bergantung pada aplikasi Termux yang sudah terinstal, dan dapat dibangun secara otomatis melalui GitHub Actions.

## Fitur

- **Terminal interaktif asli**: Eksekusi perintah shell Android melalui `/system/bin/sh`, bukan simulasi tampilan.
- **Perintah Linux standar**: `ls`, `cd`, `pwd`, `mkdir`, `rm`, `cp`, `mv`, `cat`, dan lain-lain.
- **Multi-sesi**: Buka beberapa sesi terminal secara berdampingan.
- **Riwayat perintah**: Lihat riwayat perintah per sesi dengan perintah `history`.
- **Salin dan tempel**: Dukungan clipboard standar Android.
- **Auto-scroll**: Output terminal discroll otomatis ke bawah.
- **Keyboard terminal**: Tombol kontrol (CTRL, ALT, ESC, TAB, panah) melalui papanketik layar.
- **Desain modern**: Background gelap, teks hijau terminal, font monospace, toolbar minimalis.
- **Status lingkungan**: Tampilkan informasi sesi dan arsitektur.
- **Pengaturan**: Panel pengaturan dasar (tema, font, dll.).
- **Offline**: Semua logika berjalan di dalam APK, tidak memerlukan koneksi internet untuk menjalankan perintah dasar.

## Arsitektur

- **Bahasa**: Kotlin + Android SDK (minSdk 24, targetSdk 34).
- **Arsitektur CPU**: `arm64-v8a` (ARM64) sebagai target utama.
- **Mesin terminal**: `ProcessBuilder` memanggil `/system/bin/sh` dengan input/output stream terpisah, sehingga perintah benar-benar dieksekusi oleh shell sistem.
- **Lingkungan Linux (proot)**: Abstraksi `LinuxEnvironment` siap diintegrasikan dengan binary `proot` + rootfs Alpine/Debian untuk dukungan `apk`, `apt`, `bash`, `nano`, `vi` (masih dalam tahap persiapan, memerlukan unduhan rootfs tambahan).

## Struktur Proyek

```
nux-terminal/
├── .github/workflows/build.yml       # GitHub Actions CI
├── app/
│   ├── build.gradle                  # Konfigurasi modul app (ARM64, SDK 34)
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/nuxterminal/app/
│       │   ├── MainActivity.kt       # UI terminal + executor perintah
│       │   └── (TerminalSession, LinuxEnvironment dalam MainActivity.kt)
│       ├── res/
│       │   ├── drawable/             # Ikon launcher (vector)
│       │   ├── mipmap-anydpi-v26/    # Ikon adaptif
│       │   └── values/               # styles, colors, strings
│       └── ...
├── build.gradle                      # Konfigurasi project root
├── settings.gradle
├── gradle.properties
├── gradlew                           # Gradle wrapper
├── gradle/wrapper/gradle-wrapper.properties
└── README.md
```

## Build via GitHub Actions

Setiap `push` ke branch `main` akan memicu workflow `.github/workflows/build.yml`:

1. Checkout repository.
2. Setup JDK 17 (Temurin).
3. Setup Gradle 8.7.
4. Terima lisensi Android SDK.
5. Pasang platform Android 34 (best effort).
6. Jalankan `gradle assembleDebug` → menghasilkan APK Debug.
7. Upload APK sebagai artifact `NuxTerminal-APK`.

## Cara Mendapatkan APK

1. Buka tab **Actions** di repositori GitHub ini.
2. Pilih workflow run yang berhasil (berwarna hijau).
3. Geser ke bawah ke bagian **Artifacts**.
4. Unduh `NuxTerminal-APK` → berisi `app-debug.apk`.
5. Pindahkan ke Android, enable *Install from unknown sources*, lalu pasang.

## Optimasi untuk Perangkat Rendah

- Target RAM: 3 GB.
- CPU contoh: Snapdragon 439.
- Tidak menggunakan library berat (tanpa WebView terminal, tanpa framework UI eksternal).
- Ukuran APK dikecilkan dengan hanya menyertakan ABI `arm64-v8a`.

## Pengembangan Lanjutan

Untuk dukungan penuh distribusi Linux (Alpine/Debian) dengan package manager `apk` / `apt`, perlu:

1. Menambahkan binary `proot` yang dikompilasi untuk `arm64-v8a` ke dalam `app/src/main/assets/` atau unduhan internal.
2. Menyertakan rootfs minimal Alpine/Debian ARM64.
3. Memperluas `LinuxEnvironment` untuk menjalankan `proot` dengan rootfs tersebut.
4. Menambahkan terminal emulator asli (PTY) menggunakan native code (C/C++ via NDK) untuk dukungan interaktif penuh (bash, nano, vi).

## Lisensi

MIT
