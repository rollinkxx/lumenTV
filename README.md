# LumenTV

LumenTV adalah aplikasi Android untuk menonton channel TV streaming gratis dari seluruh
dunia. Tanpa login, tanpa iklan, tanpa analytics. Antarmuka Bahasa Indonesia, berjalan di
HP Android dan Google TV / Android TV.

Data channel berasal dari API publik [iptv-org](https://github.com/iptv-org/iptv) dan
sepuluh playlist M3U publik di GitHub, lalu disimpan di dalam APK supaya daftar channel bisa
dibuka tanpa menunggu jaringan. Setiap stream diperiksa dengan probe nyata dan diberi status
per stream: `ok`, `geo` (kemungkinan hidup tetapi dibatasi jaringan Indonesia), atau `dead`.

## Tata letak v2.0.0

Versi 2.0.0 menata ulang seluruh antarmuka mengikuti satu sistem visual dengan dua tata
letak. Di TV, daftar channel berada di drawer sisi kanan selebar 330 dp yang bisa dibuka dan
ditutup; di HP daftar yang sama menjadi layar penuh. Pemutar selalu penuh layar dengan bar
atas dan bar bawah yang identik di kedua perangkat.

- Splash: logo di tengah, progress, label versi, dan status koneksi. Katalog dibaca dari
  aset selama splash (minimal 2 detik) sehingga beranda langsung siap.
- Hero beranda: tagline mendapat baris sendiri dan pill statistik di HP memakai bentuk
  ringkas "13562 · 9421 ok · 1040 geo", sehingga judul dan tagline tidak terpotong pada
  360 dp; TV tetap memakai bentuk panjang.
- Pemutar: video penuh layar, overlay kontrol muncul saat tap atau OK dan hilang setelah 4
  detik.
  - Bar atas 60 dp dengan gradien gelap: tombol kembali 40 dp, nama channel 16 sp satu baris
    dengan ellipsis, lalu tombol volume, kualitas, PiP, dan kunci layar 40 dp berjarak 8 dp.
  - Bar bawah 60 dp dengan gradien gelap: rasio aspek, channel sebelumnya, putar atau jeda
    48 dp bulat, channel berikutnya, layar penuh, dan daftar putar; ikon 44 dp berjarak 16 dp.
  - Badge tetap di kanan atas: pil rasio (#0070FF), audio (#4ADE80), kualitas (#38BDF8),
    logo 28 dp, dan nama channel 14 sp #D4E4FA.
  - Indikator gestur: panel kaca membulat, ikon 20 dp, bar vertikal 6x64 dp dengan latar
    putih 20 persen dan isi cyan #00E5FF, persen 11 sp di bawah; hilang setelah 2 detik.
  - Panel error: panel kaca dengan ikon 36 dp, pesan 15 sp, detail 11 sp #CBD5E1, tombol
    Muat Ulang dan Saluran Berikutnya 13 sp.
  - Kunci layar menyembunyikan semua kontrol dan menahan tombol Back sampai dibuka lewat
    tombol Buka kunci.
  - Daftar putar membuka drawer channel di dalam pemutar (330 dp di TV, layar penuh di HP)
    untuk pindah channel tanpa keluar dari pemutar.
- Drawer daftar channel: header dua baris berisi logo, judul, jam digital, lalu tombol
  kategori, cari, favorit, pengaturan, dan daya 34 dp. Judul dan subjudul header memakai
  teks pendek (misalnya "Daftar" dan "13,5 rb channel") sehingga tidak pernah terpotong
  dengan elipsis pada 330, 360, 411, maupun 960 dp. Rel ikon 52 dp (cari, muat ulang,
  kategori, favorit, pengaturan, info, keluar) menampilkan ikon 22 dp saja di TV; label
  rel hanya dirender bila rel dilebarkan (`showLabels`), dan setiap ikon tetap punya
  content description. Isi berupa pil
  kategori yang bisa digeser, toggle Acara live, grup favorit, chip server, banner edit
  favorit, lalu daftar channel dengan tarik untuk muat ulang, indikator memuat, dan teks
  error.
- Baris channel: logo 54x40 dp, nama 14 sp putih, badge server 8.5 sp #7DD3FC, subjudul
  11 sp #CBD5E1, badge sedang diputar 9.5 sp, ikon favorit 15 dp, chevron 14 dp, tombol hapus
  34 dp saat mode edit, dan garis sorot cyan pada baris aktif.
- Dialog: pilih kategori, tentang, pengaturan (termasuk periksa pembaruan), konfirmasi
  keluar, dan pembaruan tersedia. Tombol Back di beranda membuka konfirmasi keluar.
- Palet: latar #0B1626, panel #122131, primer #008BBB, primer gelap #007AA5 dan #006B99,
  aksen #38BDF8, cyan #00E5FF, hijau #4ADE80, biru #0070FF, teks sekunder #CBD5E1, teks
  terang #D4E4FA, biru muda #7DD3FC, merah lembut #FCA5A5, merah #EF4444. Radius 8, 10, 12,
  24, 28 dp dan 99 dp untuk pil.

## Fitur yang dipertahankan

- Filter Terverifikasi aktif secara bawaan dan menampilkan channel `ok` maupun `geo`.
  Toggle berisi Terverifikasi, Indonesia, dan Semua. Channel geo memakai badge merah lembut
  "Perlu jaringan Indonesia" (atau "Akses terbatas" untuk host non-Indonesia), channel ok
  memakai badge Terverifikasi biru, dan channel dengan bukti putar lokal memakai badge hijau
  "Jalan di perangkat ini".
- Verifikasi lokal perangkat: setelah sebuah channel benar-benar diputar minimal 5 detik
  tanpa error, aplikasi menyimpan `channelId`, `streamUrl`, dan `verifiedAt` di DataStore.
  Channel itu didahulukan di section Indonesia serta di daftar filter Terverifikasi dan bisa
  dilupakan lewat tombol "Lupakan" di baris aksi pemutar.
- Pencarian nama channel dan nama alternatif, favorit dan riwayat tonton lokal, daftar per
  kategori dan per negara, serta bagian Indonesia di beranda.
- Player Media3 ExoPlayer: pemilihan stream, pindah otomatis ke stream cadangan dengan
  indikator "Mencoba stream lain…", ingatan stream terakhir yang berhasil per channel,
  pesan gagal total beserta Muat Ulang, gestur kecerahan (kiri) dan volume (kanan) di HP,
  slider kecerahan dan volume yang bisa diatur D-pad di TV, rotasi sensor,
  picture-in-picture lewat tombol dan tombol Home, serta pergantian channel sebelumnya dan
  berikutnya dari daftar putar.
- APK release memakai R8 dan katalog gzip; tanpa login, iklan, atau analytics.

## Sumber data

| Sumber | URL | Isi |
| --- | --- | --- |
| iptv-org | `https://iptv-org.github.io/api/*.json` | channel, stream, kategori, negara, logo, feed |
| Free-TV | `https://raw.githubusercontent.com/Free-TV/IPTV/master/playlist.m3u8` | playlist M3U internasional |
| Guovin | `https://raw.githubusercontent.com/Guovin/iptv-api/gd/output/result.m3u` | playlist M3U (banyak channel Tiongkok) |
| iptv-org Indonesia | `https://iptv-org.github.io/iptv/countries/id.m3u` | playlist negara Indonesia dari iptv-org |
| Free-TV Indonesia | `https://raw.githubusercontent.com/Free-TV/IPTV/master/playlists/playlist_indonesia.m3u8` | playlist Indonesia dari Free-TV |
| indoiptv | `https://raw.githubusercontent.com/nonton2020dirumah-gif/indoiptv/main/playlist.m3u` | playlist FTA publik Indonesia, termasuk TVRI daerah |
| dhanytv | `https://raw.githubusercontent.com/dhasap/dhanytv/main/dhanytv.m3u` | playlist IPTV Indonesia dan internasional, 2.505 entry |
| tvdigital | `https://raw.githubusercontent.com/mgi24/tvdigital/main/idwork.m3u` | playlist TV digital Indonesia, 124 entry |
| iptvid | `https://raw.githubusercontent.com/zafratambores/iptvid/main/samsi` | rangkuman playlist IPTV Indonesia, 295 entry |
| iptv-indonesia | `https://raw.githubusercontent.com/yositapjani/iptv-indonesia/main/indonesia.m3u` | playlist Indonesia yang sudah dites tayang, 101 entry |
| indonesia-master | `https://raw.githubusercontent.com/jablukbuluk86-art/iptv_indonesia_master.m3u/main/iptv_indonesia_master.m3u` | playlist master Indonesia, 1.402 entry |

Semua URL di atas diperiksa mengembalikan HTTP 200 dengan isi playlist/JSON yang valid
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

Semua stream yang tersedia dicoba (maksimal `--max-streams`), bukan berhenti di stream
pertama yang ok, dengan header `userAgent` dan `referrer` bila tersedia. Setiap stream
diklasifikasikan:

- `geo`: HTTP 401/403/451, atau koneksi ditolak/timeout pada host Indonesia (`dens.tv`,
  `*.id`, `cnbcindonesia.com`, `detik.com`, `mncmedia.co.id`, `202.150.172.*`, dan sejenis).
- `dead`: HTTP 404/410, DNS tidak ada, playlist/manifest tidak valid, atau kegagalan lain.
- `ok`: playlist dan fragmen media pertama benar-benar bisa diunduh.

Hasil ditulis deterministik ke `build/health.json`:

```bash
python3 tools/check_streams.py                       # semua channel
python3 tools/check_streams.py --shard 1/4 --threads 64
python3 tools/check_streams.py --catalog /tmp/x.json --limit 20 --output /tmp/health.json
```

Bentuk laporan: `checkedAt`, `params`, `summary` (`total`, `ok`, `geo`, `dead`, `fail`,
`durationSec`, `failByStage`), dan per channel `id`, `status`, `streamIndex`, `url`,
`stage`, `httpStatus`, `latencyMs`, `error`, `checkedAt`, `streamsTried`, serta `streams`
berisi status setiap stream.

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

Langkah ini mengisi `health` per stream (`ok`/`geo`/`dead`/`unknown`), `latencyMs`, dan
`verifiedAt`, lalu mengurutkan stream ok, geo, unknown, dead. Semua stream tetap disimpan
(maksimal 3 di katalog final) agar fallback punya cadangan. Channel dengan minimal satu
stream ok dihitung terverifikasi; channel tanpa ok tetapi punya geo dihitung geo dan tetap
tampil di filter default dengan badge berbeda.

## Uji pemutaran dengan internet nyata

Probe health membuktikan stream bisa diunduh, tetapi bukan bukti aplikasi benar-benar
memutar. `RealStreamPlaybackTest` menutup celah itu: test instrumented mengambil hingga 4
channel `health=ok` dengan latensi probe terendah, membuka `PlayerActivity` untuk
masing-masing, dan menunggu state siap atau gagal memakai jaringan emulator yang nyata.
Test berhenti begitu satu channel siap dan meninggalkan penanda lokal, memakai batas total
45 detik dan `@Test(timeout = 60_000)`, jadi host yang menggantung tidak pernah menahan job
emulator. Hasil per channel ditulis ke `/sdcard/Download/lumentv/real-stream.json`
(bertahan setelah uninstall) dan diunggah sebagai artifact `emulator-phone`/`emulator-tv`.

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
| versionCode / versionName | 7 / 2.0.0 |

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

Hasil saat ini (health run 51676514836, 24 Desember 2026): 13.562 channel, 18.970 stream,
9.421 channel ok, 1.040 geo, 3.101 dead, dan 10.461 channel tampil di filter default.
Sebanyak 266 channel berlokasi Indonesia: 133 ok dan 44 geo. RCTI, Trans TV, MNCTV, CNN
Indonesia, dan GTV masuk geo; SCTV, Indosiar, Trans7, NET, RTV, Kompas TV, Nusantara TV,
dan Garuda TV masuk ok. DAAI TV tidak tersedia: semua URL publik yang ditemukan DNS gagal
atau 404, jadi tetap berstatus dead dan tidak ditandai terverifikasi.

| Sumber | Channel | ok | geo | dead |
| --- | --- | --- | --- | --- |
| iptv-org | 10.216 | 7.462 | 634 | 2.120 |
| dhanytv | 1.893 | 1.787 | 94 | 12 |
| free-tv | 1.432 | 843 | 155 | 434 |
| indonesia-master | 544 | 184 | 145 | 215 |
| guovin | 509 | 161 | 91 | 257 |
| iptvid | 201 | 74 | 38 | 89 |
| tvdigital | 97 | 30 | 7 | 60 |
| indoiptv | 22 | 22 | 0 | 0 |
| iptv-indonesia | 3 | 2 | 1 | 0 |
| iptv-org-id | 1 | 0 | 0 | 1 |

Channel bisa muncul di lebih dari satu sumber karena stream dari sumber berbeda
digabungkan ke channel yang sama.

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
  Terverifikasi (ok+geo) dan Indonesia, konsistensi status geo/dead per stream, channel
  target Indonesia, serta logika indeks, pencarian, favorit/riwayat, dan pemilihan stream
  cadangan. Untuk penanda lokal: recorder hanya menulis setelah 5 detik playback dan tidak
  menulis bila playback berhenti atau dibatalkan, encode/decode serta hapus penanda,
  kegagalan decode jatuh ke himpunan kosong, channel dengan penanda lokal tetap tampil di
  filter Terverifikasi dan diurutkan paling depan.
- Unit test Python (`tools/test_fetch_channels.py`): parsing M3U beserta header
  `EXTVLCOPT`, pemetaan `group-title` ke kategori/negara, dedupe dan pembatasan 3 stream saat
  penggabungan sumber, klasifikasi geo/dead, per-source summary, serta aturan penerapan
  health (semua stream tetap ada, ok di depan, geo tetap terlihat).
- Instrumented test (`app/src/androidTest`): alur beranda -> kategori -> daftar channel ->
  kembali, membuka player dari daftar channel, pemutaran HLS lokal sampai state siap,
  slider kecerahan dan volume hanya ada di TV, gestur vertikal di HP mengubah kecerahan dan
  volume lalu indikatornya hilang setelah 2 detik, rotasi HP tetap mengikuti sensor walau
  `accelerometer_rotation` dimatikan (activity tidak dibuat ulang), PiP lewat tombol di perangkat yang
  mendukung PiP dan lewat Home di HP (playback lanjut, overlay hilang, state utuh saat
  expand), fallback otomatis ke stream berikutnya dengan indikator "Mencoba stream lain",
  ingatan stream terakhir yang berhasil di DataStore, pesan gagal total beserta tombol coba
  lagi, badge "Jalan di perangkat ini" di beranda beserta penghapusannya lewat tombol player,
  chip kualitas aktif yang unik dan baris chip yang bisa digeser, tampilan splash, drawer
  kanan di TV tanpa label rel, header drawer yang tidak terpotong pada 330/360/411/960 dp
  (diukur dari `hasVisualOverflow` hasil `onTextLayout`, dengan kasus kontrol 200 karakter
  yang memang harus terdeteksi), tepat satu node judul, bar atas dan bar bawah pemutar,
  serta pemutaran channel terverifikasi
  dengan internet nyata yang sekaligus memeriksa penanda lokal. Test fungsional memakai media
  lokal `androidTest/assets`; hanya `RealStreamPlaybackTest` yang menyentuh jaringan.

## CI

- `.github/workflows/ci.yml`: unit test Python, JDK 21 temurin, cache Gradle,
  `assembleDebug`, `assembleRelease`, `testDebugUnitTest`, `lintDebug`. Bila repository
  secret `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, dan `KEY_PASSWORD` tersedia,
  keystore di-decode ke `$RUNNER_TEMP` lalu APK release ditandatangani di runner.
- Bukti screenshot: runner menyetel `hide_error_dialogs=1` dan `anr_show_background=0`
  sebelum test lalu mengembalikan nilai lamanya saat selesai. `ScreenshotSupport` menolak
  frame yang masih memuat dialog crash/ANR, menutup dialog dengan BACK/CLOSE_SYSTEM_DIALOGS,
  menunggu fokus kembali ke `com.rollinkxx.lumentv`, mengulang maksimal tiga kali dengan jeda
  2 detik, dan menggagalkan test bila frame tetap kotor. Screenshot PiP memakai
  `requireAppFocus = false` karena launcher memang bisa memegang fokus.
- `.github/workflows/emulator.yml`: dua AVD dengan `reactivecircus/android-emulator-runner@v2`,
  yaitu Android TV `x86_64` API 36 dan HP `google_apis` API 34 `x86_64`. Step test dibatasi
  `timeout-minutes: 30`; skrip runner juga membungkus Gradle dengan `timeout 1500` dan
  membersihkan logcat sebelum test, sehingga test yang menggantung gagal cepat dan logcat
  artifact menunjukkan test terakhir yang dimulai. Setiap test instrumented punya
  `@Test(timeout = ...)` sendiri. Dispatch manual menerima `test_repeat` dan `test_classes`,
  sehingga test yang pernah menggantung bisa dijalankan berulang pada emulator nyata.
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

Catatan dispatch: `workflow_dispatch` bisa dijalankan dari branch fitur dengan
`gh workflow run stream-health.yml --ref <branch> -f catalog=<path> -f max-streams=5`.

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
