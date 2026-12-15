# PantauCCTV

Aplikasi CCTV publik Indonesia: Android (native Java) + Desktop (Rust + egui).
Katalog ±3.467 CCTV dari sumber resmi pemda, struktur pulau → provinsi → kota,
Beranda personal, status online/offline, dan peta.

- `android/` — source Android v1.36 (build manual: aapt2/javac/d8, lihat `android/build.sh`)
- `desktop/` — source Desktop v1.26 (`cargo run --release`)

Catatan: repo ini hanya berisi source teks. Berkas biner rilis (APK, zip) tidak
ikut terunggah; ikon launcher PNG juga tidak termasuk. Keystore penandatanganan
sengaja tidak disimpan di repo.

Checksum rilis terakhir (15 Des 2026):
- `pantau-cctv.apk` v1.36 — sha256 `180d258aba8636abcae21a8b9e4205f88fda89274efbbdaa597c066317e36e8c`
