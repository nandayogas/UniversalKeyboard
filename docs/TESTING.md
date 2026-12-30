# Laporan Pengujian — Universal Keyboard v0.1.0

## Teruji

- Unit test inti (21 test) dikompilasi dengan Kotlin compiler 2.0.21 dan
  dijalankan dengan JUnit 4.13.2: **OK (21 tests)**.
  - Modifier state machine: one-shot, double-tap lock, slow tap off, Caps toggle.
  - Shortcut plan: Ctrl+A/C/V/X context menu, Ctrl+Z/Y/S/F key event + meta,
    Ctrl+Panah word nav, Shift seleksi, Home/End baris & dokumen, offset kata.
  - Integritas teks besar: checksum SHA-256 round-trip 100 KB / 500 KB / 1 MB,
    chunked paste menyambung byte-identical, chunk tidak membelah surrogate
    pair emoji, counter karakter/kata/baris, batas 5 MB, deteksi duplikat hash.
  - Macro expansion + validasi; layout PC memuat Esc/Tab/Caps/Ctrl/Alt/Fn,
    F1–F12, Ins/Home/PgUp/Del/End/PgDn; layout programming memuat semua simbol.
- CI GitHub Actions menjalankan `testDebugUnitTest` + `assembleDebug`
  (bukti build APK; lihat run di repo).

## BELUM DITES

- Build Gradle lokal di VM pengembangan: daemon Gradle tidak bisa jalan
  (socket diblokir) dan unduhan distribusi wrapper terhalang proxy, jadi
  bukti build adalah CI.
- Instalasi dan pemakaian di perangkat Android nyata (Android 10–15):
  mengaktifkan IME, mengetik di WhatsApp/Chrome/Docs/aplikasi coding,
  shortcut di aplikasi nyata, paste 100 KB–1 MB ke aplikasi tujuan.
- Performa di RAM 4 GB dan konsumsi baterai jangka panjang.
