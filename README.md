# LumenTV

LumenTV adalah aplikasi Android untuk menonton channel TV streaming gratis dari seluruh
dunia. Tanpa login, tanpa iklan, tanpa analytics. Antarmuka Bahasa Indonesia, berjalan di
HP Android dan Google TV / Android TV.

Data channel berasal dari API publik [iptv-org](https://github.com/iptv-org/iptv) dan
disimpan di dalam APK supaya daftar channel bisa dibuka tanpa menunggu jaringan.

## Fitur v1

- Beranda berisi kategori dan negara, dengan jumlah channel pada setiap kartu.
- Daftar channel per kategori dan per negara, plus pencarian nama channel dan nama alternatif.
- Favorit dan riwayat tonton disimpan lokal memakai SharedPreferences.
- Player HLS berbasis Media3 ExoPlayer: indikator buffering, pemilihan stream, pindah otomatis
  ke stream cadangan (maksimal 3 per channel), tombol kembali, dan penanda channel yang
  streamnya pernah gagal total.
- Satu codebase, dua layout: Compose for TV (`androidx.tv:tv-material`, fokus D-pad dan fokus
  awal eksplisit) untuk TV, Material3 untuk HP.

## Stack dan keputusan SDK

| Komponen | Versi |
| --- | --- |
| Gradle | 8.9 |
| Android Gradle Plugin | 8.7.3 |
| Kotlin / Compose compiler | 2.0.21 |
| Compose BOM | 2024.12.01 |
| Compose for TV | 1.0.0 |
| Media3 | 1.5.0 |
| Coil | 2.7.0 |
| compileSdk / targetSdk | 35 |
| minSdk | 24 |

`minSdk 24` dipilih karena Compose, Media3, dan Compose for TV mendukung API 21+, sementara
Android TV yang masih dipakai sehari-hari umumnya API 24+. `compileSdk`/`targetSdk 35`
dipakai karena Media3 1.5 dan Compose 1.7 sudah stabil di API 35, dan persyaratan targetSdk
Play Store 2025 juga 35. Tidak ada API 36 yang dibutuhkan aplikasi ini.

## Build lokal

Prasyarat: JDK 21, Android SDK platform 35, dan build-tools. Build dan test resmi proyek ini
dijalankan di GitHub Actions karena sandbox pengembangan tidak menyediakan JDK/Android SDK.

```bash
./gradlew assembleDebug
./gradlew assembleRelease      # menghasilkan app-release-unsigned.apk tanpa keystore
./gradlew testDebugUnitTest
./gradlew lintDebug
```

`assembleRelease` menandatangani APK hanya jika variabel lingkungan keystore tersedia:

| Variabel | Isi |
| --- | --- |
| `KEYSTORE_PATH` | path absolut ke file keystore (PKCS12) |
| `KEYSTORE_PASSWORD` | password keystore |
| `KEY_ALIAS` | alias kunci, `lumentv` |
| `KEY_PASSWORD` | password kunci |

Tanpa keempat variabel itu, build release tetap berhasil dan menghasilkan
`app-release-unsigned.apk`.

## Regenerasi data channel

Script `tools/fetch_channels.py` mengunduh `channels.json`, `streams.json`, `categories.json`,
`countries.json`, `languages.json`, `logos.json`, dan `feeds.json`, lalu:

1. Membuang stream yang URL-nya bukan http/https dengan akhiran `.m3u8`, `.mpd`, atau `.ts`.
2. Membuang channel tanpa stream valid, channel NSFW, dan channel yang sudah tutup.
3. Menyimpan maksimal 3 stream per channel, diurutkan kualitas tertinggi lalu URL.
4. Mengambil logo PNG/JPEG/WEBP terbesar yang masih dipakai, bahasa utama dari feed utama
   (fallback ke bahasa negara), serta nama kategori dalam Bahasa Indonesia.
5. Menulis JSON padat ke `app/src/main/assets/channels.json` dengan urutan stabil (nama lalu
   id channel), plus ringkasan kategori dan negara di blok `stats`.

```bash
python3 tools/fetch_channels.py
python3 tools/fetch_channels.py --generated-at 2026-01-01   # stempel tanggal tetap
```

Hasil saat ini: 10.183 channel, 13.793 stream, 30 kategori, 182 negara, ukuran sekitar 4 MB.

## Ikon dan banner

Ikon adaptive (foreground gradien, background, monochrome untuk Android 13+), ikon legacy
untuk launcher lama, dan banner TV 320x180 dirender ulang dengan:

```bash
pip install pillow
python3 tools/render_brand_assets.py
```

## Pasang APK

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Untuk Google TV / Android TV: aktifkan ADB debugging, sambungkan lewat jaringan
(`adb connect <ip-tv>:5555`), lalu jalankan perintah yang sama. Alternatif tanpa ADB:
salin APK ke TV lewat USB atau aplikasi pengirim file, buka dengan file manager TV, dan
izinkan pemasangan dari sumber tidak dikenal.

## CI

- `.github/workflows/ci.yml`: JDK 21 temurin, cache Gradle, `assembleDebug`,
  `assembleRelease`, `testDebugUnitTest`, `lintDebug`. Bila repository secret
  `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, dan `KEY_PASSWORD` tersedia, keystore
  di-decode ke `$RUNNER_TEMP` lalu APK release ditandatangani di runner. Mengunggah APK debug,
  APK release (bertanda tangan bila secret ada), laporan test, dan laporan lint.
- `.github/workflows/emulator.yml`: dua AVD dengan `reactivecircus/android-emulator-runner@v2`,
  yaitu Android TV `x86_64` dan HP `google_apis` API 34 `x86_64`. Menjalankan
  `connectedDebugAndroidTest`, mengambil screenshot dan logcat (termasuk saat gagal), lalu
  mengunggahnya sebagai artifact. Workflow hanya dipicu oleh PR yang menyentuh kode aplikasi,
  push ke `main`, atau dispatch manual, dan memakai concurrency per branch.

Catatan checkout: repositori ini memakai objek git SHA-256, sedangkan `git init` di runner
masih membuat repositori SHA-1. Workflow menjalankan
`git config --global init.defaultObjectFormat sha256` sebelum checkout, dan PR melakukan
checkout branch head (bukan commit merge sintetis) supaya langkah checkout tidak gagal.

Catatan matriks emulator: Google tidak menyediakan image `system-images;android-34;android-tv;x86_64`.
Daftar image android-tv di `https://dl.google.com/android/repository/sys-img/android-tv/sys-img2-3.xml`
hanya memuat `x86` dan `arm64-v8a` untuk API 34, sedangkan `x86_64` baru tersedia mulai API 36.
Karena itu AVD TV memakai image API 36 `x86_64` (target `android-tv`, profil `tv_1080p`);
aplikasi tetap `targetSdk 35`. AVD HP tetap API 34 `google_apis` `x86_64` sesuai rencana.

## Test

- Unit test (`app/src/test`): validasi aset katalog asli (jumlah channel, stream 1..3, format
  URL, ringkasan kategori/negara, urutan stabil, id unik) serta logika indeks kategori/negara,
  pencarian, favorit/riwayat, dan pemilihan stream cadangan.
- Instrumented test (`app/src/androidTest`): alur beranda -> kategori -> daftar channel ->
  kembali, dan pemutaran HLS lokal yang dibundel di `androidTest/assets` sampai state siap lalu
  ditutup. Test tidak memakai stream internet.

## Batasan yang diketahui

- Playback hanya untuk HLS/DASH/TS seperti yang ada di katalog; beberapa stream iptv-org
  memakai referer atau user-agent khusus (sudah disimpan dan dikirim bila ada), sebagian tetap
  mati karena penyedia memblokir atau mematikan stream.
- Banyak stream memakai HTTP biasa, sehingga manifest mengizinkan cleartext traffic. Ini
  konsekuensi memutar channel gratis, bukan pilihan untuk aplikasi produksi umum.
- Tidak ada EPG, login, iklan, analytics, background playback, atau pengaturan parental.
- Nama negara memakai nama iptv-org (Inggris) kecuali negara dengan katalog besar yang sudah
  dipetakan ke Bahasa Indonesia; nama kategori sudah dipetakan.
- Favorit dan riwayat hilang jika data aplikasi dibersihkan; belum ada sinkronisasi cloud.
- APK release ditandatangani dengan kunci LumenTV (SHA-256 `1A:D2:33:12:25:8D:88:7B:19:94:CB:FA:ED:CB:7E:C4:57:84:9B:A2:7C:C9:A2:8A:13:34:FB:67:78:B3:4C:96`); kunci ini harus dipakai untuk semua update agar bisa menimpa instalasi lama.
- Belum diuji sideload di perangkat fisik; verifikasi hanya di emulator.
