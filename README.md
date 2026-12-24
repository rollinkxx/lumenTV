# LumenTV

LumenTV adalah aplikasi Android untuk menonton channel TV streaming gratis dari seluruh
dunia. Tanpa login, tanpa iklan, tanpa analytics. Antarmuka Bahasa Indonesia, berjalan di
HP Android dan Google TV / Android TV.

Data channel berasal dari API publik [iptv-org](https://github.com/iptv-org/iptv) dan dua
playlist M3U publik di GitHub, lalu disimpan di dalam APK supaya daftar channel bisa dibuka
tanpa menunggu jaringan. Setiap stream diperiksa dengan probe nyata sebelum ditandai
terverifikasi.

## Fitur v1.3

- Beranda dengan hero bergradien, statistik katalog, kolom pencarian, section Indonesia,
  chip kategori dan negara (chip Indonesia di urutan depan), serta daftar channel pilihan.
- Filter Terverifikasi aktif secara bawaan di beranda, daftar channel, dan hasil pencarian;
  toggle Semua menampilkan seluruh channel.
- Kartu channel dengan logo bulat, nama, negara, badge kualitas, dan badge Terverifikasi.
  Fokus D-pad di TV diperjelas dengan skala dan aksen warna.
- Daftar channel per kategori dan per negara, pencarian nama channel dan nama alternatif
  (kolom pencarian otomatis fokus, cocok untuk keyboard TV maupun HP).
- Favorit dan riwayat tonton disimpan lokal memakai SharedPreferences.
- Player Media3 ExoPlayer: kontrol overlay yang muncul saat layar disentuh atau OK ditekan
  dan hilang otomatis setelah 4 detik, pemilihan stream, pindah otomatis ke stream cadangan
  (maksimal 3 per channel), serta penanda channel yang streamnya pernah gagal total.
- Gestur player di HP: geser vertikal di separuh kiri mengubah kecerahan, separuh kanan
  mengubah volume. Indikator kecil berisi ikon, persentase, dan bar tipis muncul saat
  digeser dan hilang setelah 2 detik; tap tetap menampilkan atau menyembunyikan kontrol.
  Di TV tidak ada gestur sentuh, jadi slider kecerahan dan volume tetap ada di panel
  kontrol dan bisa diatur D-pad.
- Rotasi HP memakai `SCREEN_ORIENTATION_SENSOR`, sehingga layar tetap mengikuti sensor
  walau rotasi otomatis di pengaturan HP dimatikan. Player TV tetap
  `SCREEN_ORIENTATION_SENSOR_LANDSCAPE`.
- APK release diperkecil dengan R8 (`isMinifyEnabled` + `isShrinkResources`) dan katalog
  disimpan sebagai gzip (`assets/channels.json.gzip`), didekompres sekali ke cache internal
  saat pertama dibuka lalu dibaca offline. Ekstensi `.gzip` dipakai karena aapt2 otomatis
  mendekompres aset berakhiran `.gz` saat packaging, sehingga payload tidak akan tetap
  terkompres di APK.
- Minimize ala picture-in-picture di setiap perangkat yang melaporkan
  `FEATURE_PICTURE_IN_PICTURE`, termasuk Android TV / Google TV: tombol Perkecil berikon di
  kontrol player, masuk PiP otomatis saat menekan Home (API 31+ memakai auto-enter, versi
  lama memakai `onUserLeaveHint`), rasio 16:9 dengan source rect hint video. Saat PiP,
  playback lanjut dan overlay kontrol/slider disembunyikan. Expand mengembalikan full screen
  dengan channel dan posisi playback yang sama; menutup PiP menghentikan playback dan
  melepas player. Tombol hanya disembunyikan bila fitur itu tidak ada, tanpa crash.
- Satu codebase, dua layout: Compose for TV (`androidx.tv:tv-material`) dan Material3.

## Sumber data

| Sumber | URL | Isi |
| --- | --- | --- |
| iptv-org | `https://iptv-org.github.io/api/*.json` | channel, stream, kategori, negara, logo, feed |
| Free-TV | `https://raw.githubusercontent.com/Free-TV/IPTV/master/playlist.m3u8` | playlist M3U internasional |
| Guovin | `https://raw.githubusercontent.com/Guovin/iptv-api/gd/output/result.m3u` | playlist M3U (banyak channel Tiongkok) |
| iptv-org Indonesia | `https://iptv-org.github.io/iptv/countries/id.m3u` | playlist negara Indonesia dari iptv-org |
| Free-TV Indonesia | `https://raw.githubusercontent.com/Free-TV/IPTV/master/playlists/playlist_indonesia.m3u8` | playlist Indonesia dari Free-TV |
| indoiptv | `https://raw.githubusercontent.com/nonton2020dirumah-gif/indoiptv/main/playlist.m3u` | playlist FTA publik Indonesia, termasuk TVRI daerah |

Ketiga URL di atas diperiksa mengembalikan HTTP 200 dengan isi playlist/JSON yang valid
sebelum dipakai. Setiap stream di katalog menyimpan field `source`, dan setiap channel
menyimpan sumber asalnya di `source`.

Penggabungan memakai `tvg-id` yang dinormalisasi (akhiran kualitas seperti `@SD` dibuang)
sebagai kunci pertama. Kalau tidak cocok, nama channel yang sudah ada dipakai bila unik
(setelah membuang akhiran kualitas seperti `HD` atau `(1080p)`), lalu URL yang sama tidak
pernah ditambahkan dua kali. Kalau tetap tidak ada, dibuat channel baru dengan id berprefiks
sumber (`free-tv:...`, `iptv-org-id:...`, `indoiptv:...`), kategori dari `group-title` yang
dipetakan, dan negara dari `tvg-country`, petunjuk `@Indonesia`, sufiks `tvg-id`, atau nama
negara di `group-title`.

## Health check stream

`tools/check_streams.py` membuktikan sebuah channel benar-benar bisa diputar, bukan hanya
URL-nya mengembalikan 200:

1. GET playlist, timeout 9 detik, maksimal 256 KB, isi wajib dimulai `#EXTM3U`.
2. Kalau master playlist (`EXT-X-STREAM-INF`), varian pertama yang bisa diambil divalidasi.
3. Segmen pertama setelah `EXTINF` diambil dengan `Range: bytes=0-65535`; status harus 200
   atau 206 dan panjang minimal 1 KB. Latensi ke segmen pertama dicatat.
4. Untuk `.mpd`, XML MPD harus valid, punya `Representation`, lalu init atau segmen pertama
   dari `SegmentTemplate`/`BaseURL`/`SegmentList` diambil.
5. Untuk `.ts`, `Range` yang sama dipakai dan byte pertama harus `0x47`.
6. Retry satu kali hanya untuk error jaringan. Status 403 dan 404 tidak pernah di-retry.

Per channel dicoba maksimal 3 stream sesuai urutan katalog, dengan header `userAgent` dan
`referrer` bila tersedia. Hasil ditulis deterministik ke `build/health.json`:

```bash
python3 tools/check_streams.py                       # semua channel
python3 tools/check_streams.py --shard 1/4 --threads 64
python3 tools/check_streams.py --catalog /tmp/x.json --limit 20 --output /tmp/health.json
```

Bentuk laporan: `checkedAt`, `params`, `summary` (`total`, `ok`, `fail`, `durationSec`,
`failByStage`), dan per channel `id`, `status`, `streamIndex`, `url`, `stage`,
`httpStatus`, `latencyMs`, `error`, `checkedAt`, `streamsTried`.

Workflow `.github/workflows/stream-health.yml` menjalankan 4 shard paralel (timeout 180
menit), mengunggah artifact `health-shard-N` dan `health-merged`, menulis ringkasan
ok/fail ke job summary, dan tidak pernah commit hasilnya. Jadwal berjalan mingguan.

Setelah artifact diunduh, katalog diperbarui dengan:

```bash
python3 tools/fetch_channels.py --health build/health-merged.json
```

Untuk menambah sumber baru tanpa memotong stream, buat katalog kandidat lebih dulu, probe
lewat dispatch dengan `catalog` dan `max-streams` yang sesuai, lalu terapkan hasilnya:

```bash
python3 tools/fetch_channels.py --candidate-streams 6 --output /tmp/candidate.json
# dispatch stream-health.yml dengan catalog=/tmp/candidate.json (di branch kerja)
python3 tools/fetch_channels.py --health build/health-merged.json
```

Langkah ini mengurutkan stream terverifikasi di depan, mengisi `health` (`ok`/`fail`/
`unknown`), `latencyMs`, dan `verifiedAt`, lalu membuang stream gagal bila channel itu
punya stream lain yang ok. Channel dengan minimal satu stream ok dihitung terverifikasi.

## Uji pemutaran dengan internet nyata

Probe health membuktikan stream bisa diunduh, tetapi bukan bukti aplikasi benar-benar
memutar. `RealStreamPlaybackTest` menutup celah itu: test instrumented mengambil 8 channel
`health=ok` dengan latensi probe terendah, membuka `PlayerActivity` untuk masing-masing, dan
menunggu state siap atau gagal memakai jaringan emulator yang nyata. Hasil per channel
ditulis ke `/sdcard/Download/lumentv/real-stream.json` (bertahan setelah uninstall) dan
diunggah sebagai artifact `emulator-phone`/`emulator-tv`.

Test ini lulus bila minimal satu channel benar-benar diputar, sehingga kegagalan jaringan
emulator tidak lolos diam-diam. Daftar channel yang berhasil/gagal beserta URL dan waktu
tempuhnya dilaporkan di artifact dan PR.

Untuk PiP, test yang sama memeriksa masuknya PiP lewat tombol, playback yang tetap hidup,
overlay yang hilang, serta state yang utuh saat keluar PiP. Test auto-enter memakai keyevent
Home. Screenshot diambil dengan `screencap` ke `/sdcard/Download/lumentv/screenshots`
sehingga ikut terunggah.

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
| versionCode / versionName | 4 / 1.3.0 |

`minSdk 24` dipilih karena Compose, Media3, dan Compose for TV mendukung API 21+, sementara
Android TV yang masih dipakai sehari-hari umumnya API 24+. `compileSdk`/`targetSdk 35`
dipakai karena Media3 1.5 dan Compose 1.7 sudah stabil di API 35, dan persyaratan targetSdk
Play Store 2025 juga 35. Tidak ada API 36 yang dibutuhkan aplikasi ini.

## Build lokal

Prasyarat: JDK 21, Android SDK platform 35, dan build-tools. Build dan test resmi proyek ini
dijalankan di GitHub Actions; sandbox pengembangan tidak menyediakan JDK/Android SDK secara
bawaan, tetapi keduanya bisa dipasang untuk debugging lokal (lihat AGENTS.md).

```bash
./gradlew assembleDebug
./gradlew assembleRelease      # menghasilkan app-release-unsigned.apk tanpa keystore
./gradlew testDebugUnitTest
./gradlew lintDebug
python3 -m unittest discover -s tools -p "test_*.py" -v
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

Script `tools/fetch_channels.py` mengunduh semua sumber, lalu:

1. Membuang stream yang URL-nya bukan http/https dengan akhiran `.m3u8`, `.mpd`, atau `.ts`.
2. Membuang channel tanpa stream valid, channel NSFW, dan channel yang sudah tutup.
3. Menyimpan stream kandidat per channel (`--candidate-streams`, default sama dengan
   `--max-streams`), diurutkan kualitas tertinggi lalu URL. Katalog final dibatasi 3 stream
   setelah health diterapkan, sehingga stream ok dari sumber baru tidak terpotong.
4. Menggabungkan entry playlist tambahan memakai `tvg-id` lalu nama+URL, tanpa URL duplikat.
   Channel yang dihapus upstream tetap dibawa dari katalog lama lewat `--carry-over`.
5. Mengambil logo PNG/JPEG/WEBP terbesar yang masih dipakai, bahasa utama dari feed utama
   (fallback ke bahasa negara), serta nama kategori dalam Bahasa Indonesia.
6. Bila `--health` diberikan, menerapkan hasil probe seperti dijelaskan di atas.
7. Menulis katalog ke `app/src/main/assets/channels.json.gzip` (gzip deterministik, mtime 0)
   dengan urutan stabil (nama lalu id channel), plus ringkasan kategori dan negara di blok
   `stats`.

```bash
python3 tools/fetch_channels.py
python3 tools/fetch_channels.py --generated-at 2026-12-01
python3 tools/fetch_channels.py --snapshot-dir /tmp/iptv-snapshot   # cache sumber
python3 tools/fetch_channels.py --health build/health-merged.json  # terapkan probe
python3 tools/fetch_channels.py --carry-over /tmp/old.json.gzip       # pertahankan channel lama
python3 tools/fetch_channels.py --extra-source mysrc=https://example.com/list.m3u
```

Dengan `--snapshot-dir`, unduhan disimpan dan dipakai ulang, sehingga menjalankan ulang
script pada snapshot dan laporan health yang sama menghasilkan byte identik.

Hasil saat ini (health run 51660355983, 24 Desember 2026): 11.789 channel, 15.873 stream,
7.636 channel terverifikasi, 30 kategori, 184 negara. Sebanyak 151 channel berlokasi
Indonesia dan 68 di antaranya terverifikasi, termasuk TVRI, TVRI World, TVRI Sport, CNBC
Indonesia, tvOne, BTV, Magna Channel, MDTV, Moji, JTV, dan 21 feed TVRI daerah.

| Sumber | Channel | Terverifikasi |
| --- | --- | --- |
| iptv-org | 10.220 | 6.922 |
| free-tv | 1.055 | 546 |
| guovin | 492 | 147 |
| indoiptv | 21 | 21 |
| iptv-org-id | 1 | 0 |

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

## Test

- Unit test JVM (`app/src/test`): validasi aset katalog (jumlah channel, stream 1..3, format
  URL, URL unik per channel, sumber stream, konsistensi health, ringkasan kategori/negara,
  urutan stabil, id unik), parsing field health, urutan stream terverifikasi, filter
  Terverifikasi, serta logika indeks, pencarian, favorit/riwayat, dan pemilihan stream
  cadangan.
- Unit test Python (`tools/test_fetch_channels.py`): parsing M3U beserta header
  `EXTVLCOPT`, pemetaan `group-title` ke kategori/negara, dedupe dan pembatasan 3 stream saat
  penggabungan sumber, serta aturan penerapan health (stream ok di depan, stream gagal
  dibuang bila ada yang ok, channel tanpa hasil tetap `unknown`).
- Instrumented test (`app/src/androidTest`): alur beranda -> kategori -> daftar channel ->
  kembali, membuka player dari daftar channel, pemutaran HLS lokal sampai state siap,
  slider kecerahan dan volume hanya ada di TV, gestur vertikal di HP mengubah kecerahan dan
  volume lalu indikatornya hilang setelah 2 detik, rotasi HP tetap mengikuti sensor walau
  `accelerometer_rotation` dimatikan (activity tidak dibuat ulang), PiP lewat tombol di perangkat yang
  mendukung PiP dan lewat Home di HP (playback lanjut, overlay hilang, state utuh saat
  expand), serta pemutaran channel terverifikasi dengan internet nyata. Test fungsional memakai media lokal
  `androidTest/assets`; hanya `RealStreamPlaybackTest` yang menyentuh jaringan.

## CI

- `.github/workflows/ci.yml`: unit test Python, JDK 21 temurin, cache Gradle,
  `assembleDebug`, `assembleRelease`, `testDebugUnitTest`, `lintDebug`. Bila repository
  secret `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, dan `KEY_PASSWORD` tersedia,
  keystore di-decode ke `$RUNNER_TEMP` lalu APK release ditandatangani di runner.
- `.github/workflows/emulator.yml`: dua AVD dengan `reactivecircus/android-emulator-runner@v2`,
  yaitu Android TV `x86_64` API 36 dan HP `google_apis` API 34 `x86_64`.
- `.github/workflows/stream-health.yml`: probe 4 shard mingguan atau manual, artifact
  `health-merged`, tanpa commit otomatis. Dispatch manual menerima input `catalog` (JSON
  atau `.json.gzip`) dan `max-streams`, sehingga katalog kandidat bisa diprobe sebelum
  dijadikan aset.

Catatan checkout: repositori ini memakai objek git SHA-256, sedangkan `git init` di runner
masih membuat repositori SHA-1. Workflow menjalankan
`git config --global init.defaultObjectFormat sha256` sebelum checkout, dan PR melakukan
checkout branch head (bukan commit merge sintetis) supaya langkah checkout tidak gagal.

Catatan matriks emulator: Google tidak menyediakan image `system-images;android-34;android-tv;x86_64`.
Daftar image android-tv di `https://dl.google.com/android/repository/sys-img/android-tv/sys-img2-3.xml`
hanya memuat `x86` dan `arm64-v8a` untuk API 34, sedangkan `x86_64` baru tersedia mulai API 36.
Karena itu AVD TV memakai image API 36 `x86_64` (target `android-tv`, profil `tv_1080p`);
aplikasi tetap `targetSdk 35`. AVD HP tetap API 34 `google_apis` `x86_64`.

Catatan dispatch: `workflow_dispatch` hanya bisa dipakai setelah file workflow ada di branch
default. Selama pengembangan, jalankan `stream-health.yml` dari branch fitur dengan menambah
trigger `push` sementara, lalu hapus lagi sebelum merge.

## Batasan yang diketahui

- Playback hanya untuk HLS/DASH/TS seperti yang ada di katalog; sebagian stream memakai
  referer atau user-agent khusus (sudah disimpan dan dikirim bila ada), sebagian tetap mati
  karena penyedia memblokir, mematikan stream, atau memblokir alamat runner GitHub.
- Probe dijalankan dari runner GitHub (region Amerika Serikat), jadi hasil bisa berbeda
  dengan jaringan pengguna; channel bertanda `fail` bisa saja hidup di Indonesia.
- Channel `fail` tetap ada di katalog dan muncul saat toggle Semua dipilih, dengan stream
  yang sudah ditandai gagal.
- Banyak stream memakai HTTP biasa, sehingga manifest mengizinkan cleartext traffic. Ini
  konsekuensi memutar channel gratis, bukan pilihan untuk aplikasi produksi umum.
- Tidak ada EPG, login, iklan, analytics, background playback, atau pengaturan parental.
- Nama negara memakai nama iptv-org (Inggris) kecuali negara dengan katalog besar yang sudah
  dipetakan ke Bahasa Indonesia; nama kategori sudah dipetakan.
- Favorit dan riwayat hilang jika data aplikasi dibersihkan; belum ada sinkronisasi cloud.
- APK release ditandatangani dengan kunci LumenTV (SHA-256 `1A:D2:33:12:25:8D:88:7B:19:94:CB:FA:ED:CB:7E:C4:57:84:9B:A2:7C:C9:A2:8A:13:34:FB:67:78:B3:4C:96`); kunci ini harus dipakai untuk semua update agar bisa menimpa instalasi lama.
- Belum diuji sideload di perangkat fisik; verifikasi hanya di emulator.
