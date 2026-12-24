# AGENTS.md

Catatan kerja untuk agen yang mengerjakan repo ini. Isinya hal yang sudah diverifikasi, bukan
rencana. Perbarui bila menemukan fakta baru.

## Apa isi repo ini

Aplikasi Android LumenTV: pemutar channel TV streaming gratis dari seluruh dunia. Katalog
diambil dari API publik iptv-org dan dibundel sebagai aset. Satu codebase, dua layout
(Compose for TV dan Material3), player Media3.

Peta direktori:

| Path | Isi |
| --- | --- |
| `app/src/main/assets/channels.json` | katalog hasil generate, 10.183 channel |
| `app/src/main/java/com/rollinkxx/lumentv/data` | pembacaan katalog, indeks kategori/negara, favorit dan riwayat |
| `app/src/main/java/com/rollinkxx/lumentv/ui` | layar Compose: home, list, search, player, komponen |
| `app/src/test` | unit test JVM, termasuk validasi aset katalog asli |
| `app/src/androidTest` | instrumented test dengan HLS lokal di `androidTest/assets` |
| `tools/fetch_channels.py` | regenerate katalog, deterministik |
| `tools/render_brand_assets.py` | generate ikon adaptive, PNG legacy, banner TV |
| `.github/workflows/ci.yml` | build, unit test, lint, artifact APK |
| `.github/workflows/emulator.yml` | instrumented test di dua AVD |
| `.github/scripts/run-instrumented-tests.sh` | skrip di dalam emulator runner |

## Cara kerja dengan orkestrator

Pemilik repo meminta pekerjaan implementasi dikerjakan oleh percakapan agen terpisah, bukan
oleh agen orkestrator. Pembagiannya: orkestrator menulis instruksi, meninjau hasil, me-merge PR
yang lulus gate, dan menerbitkan rilis; agen implementer mengerjakan kode, menjalankan CI, dan
melaporkan bukti. Agen implementer tidak merge PR dan tidak mengubah repository secret.

## Aturan kerja

- Build dan test resmi hanya di GitHub Actions. Sandbox pengembangan biasanya tidak punya
  JDK maupun Android SDK.
- Pantau dengan `gh run watch <id> --exit-status` atau `gh pr checks <n> --watch`; baca
  kegagalan dengan `gh run view <run-id> --log-failed`. Jangan menebak tanpa log.
- Jangan menurunkan mutu gate: jangan hapus atau lewati test, jangan matikan lint, jangan
  longgarkan assertion hanya agar hijau.
- Jangan pernah commit keystore, password, atau token. Keystore hanya lewat repository secret
  dan hanya muncul sebagai file sementara di runner.

## Fakta yang sudah diverifikasi

- Repo memakai objek git SHA-256. `git init` di runner masih SHA-1, jadi kedua workflow
  menjalankan `git config --global init.defaultObjectFormat sha256` sebelum checkout. Checkout
  PR memakai `github.event.pull_request.head.ref`, bukan commit merge sintetis, karena ref
  `refs/pull/<n>/merge` tidak selalu bisa di-fetch oleh token workflow.
- `GITHUB_TOKEN` di sandbox (token `ghu_`) tidak bisa membaca atau menulis Actions secret
  (403 Resource not accessible by integration). Gunakan `GITHUB_PERSONAL_ACCESS_TOKEN` untuk
  operasi secret, misalnya `GH_TOKEN="$GITHUB_PERSONAL_ACCESS_TOKEN" gh secret set ...`.
- `GITHUB_TOKEN` bisa push file di `.github/workflows/` dan bisa membuat GitHub Release.
- Google tidak menyediakan `system-images;android-34;android-tv;x86_64`. Image android-tv API 34
  hanya `x86` dan `arm64-v8a`; `x86_64` tersedia mulai API 36. Karena itu AVD TV memakai API 36
  dengan profil `tv_1080p`, sedangkan AVD HP memakai API 34 `google_apis`.
- `connectedAndroidTest` meng-uninstall aplikasi setelah test. Screenshot bukti diambil dengan
  `adb exec-out screencap` setelah APK dipasang ulang.
- Instrumented test memakai HLS lokal dari `androidTest/assets`, bukan stream internet, supaya
  tidak flaky. Pemutaran stream nyata belum pernah diverifikasi otomatis.
- Regenerasi katalog deterministik: `python3 tools/fetch_channels.py --output /tmp/x.json
  --generated-at <tanggal>` menghasilkan byte identik dengan aset bila data sumber sama.

## Penandatanganan rilis

- Repository secret: `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` (`lumentv`),
  `KEY_PASSWORD`. Nilainya sudah dipasang dan tidak boleh ditampilkan di log atau PR.
- `app/build.gradle.kts` membuat `signingConfigs.release` hanya bila `KEYSTORE_PATH` ada.
  `ci.yml` men-decode `KEYSTORE_BASE64` ke `$RUNNER_TEMP` lalu mengekspor variabel lain dari
  secret. Tanpa secret, build tetap jalan dan menghasilkan APK unsigned.
- Sertifikat rilis: RSA 4096, SHA-256
  `1A:D2:33:12:25:8D:88:7B:19:94:CB:FA:ED:CB:7E:C4:57:84:9B:A2:7C:C9:A2:8A:13:34:FB:67:78:B3:4C:96`,
  berlaku sampai 2526. Kunci ini harus dipakai untuk semua update.
- Rilis v1.0.0 ditandatangani di sandbox sebelum secret tersedia, dengan kunci yang sama.

## Alur rilis

1. Pastikan `ci.yml` dan `emulator.yml` hijau pada head PR.
2. Merge PR (squash) ke `main`.
3. Tunggu run `main`: CI menghasilkan artifact `lumentv-release-apk` yang sudah bertanda tangan.
4. Unduh artifact, verifikasi dengan `apksigner verify --print-certs`, lalu buat release dan
   unggah APK-nya.

## Batasan yang diketahui

- Banyak stream iptv-org mati, memblokir wilayah, atau minta referer/user agent khusus.
- Manifest mengizinkan cleartext traffic karena banyak stream memakai HTTP.
- Navigasi D-pad belum diuji dengan key event otomatis; yang terbukti hanya fokus awal.
