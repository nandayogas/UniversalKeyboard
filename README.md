# Universal Keyboard

Keyboard Android produktivitas yang menggabungkan keyboard smartphone dan PC:
tombol Ctrl/Alt/Fn/F1–F12, shortcut engine, macro, mode programming, dan
clipboard teks besar (sampai 5 MB per item) dengan verifikasi checksum SHA-256.

- Native Kotlin, Android Input Method Service (IME), minSdk 29 (Android 10+)
- Jetpack Compose untuk pengaturan dan tampilan keyboard
- Room/SQLite untuk clipboard & macro, DataStore untuk konfigurasi
- **Tanpa izin internet, tanpa root.** Ketikan tidak pernah meninggalkan perangkat.
- Riwayat clipboard mati otomatis di kolom password.

## Fitur

- **Mode**: Standar, PC (Esc/Tab/Caps/Insert/Home/End/PgUp/PgDn/panah/F1–F12),
  Kode (simbol programming), Produktif (clipboard/macro/shortcut cepat)
- **Modifier**: ketuk = aktif satu tombol, ketuk dua kali = terkunci
- **Shortcut**: Ctrl+A/C/V/X/Z/Y/S/F, Shift+Panah seleksi, Ctrl+Panah per kata,
  Home/End, Ctrl+Home/End — lewat InputConnection, kegagalan dilaporkan jujur
- **Clipboard besar**: riwayat, pin, favorit, pencarian, kategori, ganti nama,
  deteksi duplikat (hash), penghitung karakter/kata, checksum integritas,
  ekspor/impor backup JSON, tempel chunked async dengan progres
- **Macro**: CRUD + placeholder `{{date}}` `{{time}}` `{{clipboard}}`
- **Kustomisasi**: tema gelap/terang/transparan, warna aksen, tinggi/jarak/skala
  tombol, getar, suara, posisi toolbar, mode melayang yang bisa digeser

## Build

Butuh JDK 17 dan Android SDK 35.

```bash
./gradlew testDebugUnitTest   # unit test
./gradlew assembleDebug       # APK debug: app/build/outputs/apk/debug/
```

CI GitHub Actions (`.github/workflows/android.yml`) menjalankan unit test +
build debug APK dan mengunggah artifact `universal-keyboard-debug-apk`.

## Install & aktifkan (dari HP)

1. Download artifact APK dari GitHub Actions, ekstrak, install.
2. Buka aplikasi Universal Keyboard → **Aktifkan Universal Keyboard**
   (membuka Pengaturan → Keyboard di layar).
3. Kembali, ketuk **Pilih sebagai keyboard utama**, pilih Universal Keyboard.

## Rilis Play Store

Signing rilis memakai keystore milik pemilik sendiri. Salin
`keystore.properties.example` menjadi `keystore.properties` (tidak ikut git),
isi path dan password keystore Anda, lalu `./gradlew bundleRelease`.
Jangan pernah commit keystore atau password-nya.

## Keterbatasan jujur

- Tidak semua aplikasi mendukung semua shortcut; keyboard melaporkan hasilnya apa adanya.
- Tempel teks sangat besar bisa dibatasi aplikasi tujuan; proses chunked
  menampilkan progres dan titik kegagalan, tidak mengklaim sukses palsu.
- Mode melayang digeser di dalam area keyboard; Android tidak mengizinkan IME
  bebas melayang di atas aplikasi lain tanpa izin khusus.
