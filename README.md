# LumenTV

LumenTV adalah aplikasi Android untuk menonton channel TV streaming gratis dari seluruh
dunia. Tanpa login, tanpa iklan, tanpa analytics. Antarmuka Bahasa Indonesia, berjalan di
HP Android dan Google TV / Android TV.

Data channel berasal dari API publik [iptv-org](https://github.com/iptv-org/iptv) dan
sepuluh playlist M3U publik di GitHub, lalu disimpan di dalam APK supaya daftar channel bisa
dibuka tanpa menunggu jaringan. Setiap stream diperiksa dengan probe nyata (tiga percobaan
per stream) dan diberi status per stream: `ok`, `geo` (kemungkinan hidup tetapi dibatasi
jaringan Indonesia), atau `dead`.

## Katalog Aura TV v2.3.0

Versi 2.3.0 memakai daftar channel aplikasi referensi Aura TV (`com.luthpunk.aurastream`)
sebagai batas katalog. Daftar itu publik di
`https://raw.githubusercontent.com/luthpunk/aura-tv-assets/main/epg_channels.json` dan berisi
323 channel dalam lima grup: SPORTS 127, MOVIES 66, MALAYSIA 50, KIDS 42, INDONESIA 38.
URL stream aplikasi itu tidak dipakai: endpoint `https://api.waktujeda.my.id/api/v1/channels`
menjawab 401 "Invalid device id", jadi stream tetap memakai hasil probe LumenTV sendiri.

- `tools/fetch_aura_channels.py` mengunduh daftar itu, memvalidasi bentuknya, lalu menyimpan
  `tools/data/aura_channels.json` (30.768 byte) bersama `tools/data/aura_channels.sha256`.
  Field `tvg_id` boleh kosong karena 89 dari 323 entri memang tidak punya EPG id; nama dan
  grup wajib berisi teks dan grup wajib salah satu dari lima nilai di atas. Bentuk yang
  berubah membuat skrip gagal dengan pesan jelas. `--check` membandingkan berkas lokal
  dengan unduhan terbaru dan keluar dengan status 1 bila berubah.
- `tools/aura_catalog.py` mencocokkan nama Aura ke katalog memakai `normalize_channel_name`
  yang sama dengan pipeline 2.2.0, jadi `Cartoonito HD` menemukan `Cartoonito`. Hasil ukur:
  189 cocok dan 134 tidak ada di katalog. Rincian per grup: SPORTS 61/127, MOVIES 41/66,
  MALAYSIA 25/50, KIDS 32/42, INDONESIA 30/38. Angka ini ditulis ke `build/aura-mapping.json`
  (berisi `matches`, `byGroup`, dan `unmatched` per grup) dan dikunci di unit test.
- Nama yang tidak ada di katalog tidak dikarang. Kalau satu nama punya beberapa kandidat,
  pemilihan deterministik memakai urutan: negara yang sesuai grup (INDONESIA→ID,
  MALAYSIA→MY), status health ok > geo > unknown, jumlah stream terbanyak, lalu kode negara
  dan id. Contoh: grup INDONESIA memilih `GTV` Indonesia yang geo, bukan GTV Mongolia yang ok.
- Kandidat probe hanya berisi channel hasil pemetaan; channel katalog di luar daftar Aura
  ditolak oleh `build_candidate_catalog`. Kategorinya `aura-indonesia`, `aura-sports`,
  `aura-movies`, `aura-kids`, dan `aura-malaysia` sebagai kategori utama, sedangkan kategori
  topik lama tetap tersimpan sebagai kategori sekunder.
- Urutan kategori di layar mengikuti grup Aura (`CatalogGroups` di
  `app/src/main/java/com/rollinkxx/lumentv/data/CatalogGroups.kt`), dan subjudul baris
  channel memakai label grup (`Indonesia`, `Sports`, `Movies`, `Kids`, `Malaysia`).
- Setelah probe penuh, katalog final berisi 189 channel dan 393 stream (391 URL unik,
  2 URL dipakai dua channel): 145 ok, 44 geo, 0 dead. Tidak ada nama channel ganda, dan
  setiap channel punya minimal satu stream ok atau geo.

Perubahan angka dari 2.2.0:

| Angka | v2.2.0 | v2.3.0 |
| --- | --- | --- |
| Channel | 10.345 | 189 |
| Stream | 15.114 | 393 |
| URL unik | 14.749 | 391 |
| ok / geo / dead | 9.302 / 1.043 / 0 | 145 / 44 / 0 |
| Kategori utama | 30 kategori topik | 5 grup Aura, kategori lama jadi sekunder |
| Nama channel ganda | 0 | 0 |

## Kurasi channel v2.2.0

Versi 2.2.0 tidak lagi menampilkan satu channel dua kali dan tidak menyimpan channel yang
semua stream-nya mati.

- Nama channel dinormalisasi: huruf kecil, isi dalam tanda kurung dibuang, token kualitas
  (`HD`, `FHD`, `UHD`, `SD`, `4K`, `HEVC`, `H265`) dibuang, lalu semua karakter selain
  huruf dan angka dibuang. Kunci grup adalah nama ternormalisasi ditambah kode negara, jadi
  `TVRI Bali` dari dhanytv dan dari indoiptv menjadi satu baris.
- Penggabungan menyatukan semua stream, membuang URL yang kembar, menggabungkan kategori
  tanpa duplikat, mengambil logo pertama yang tidak kosong, dan mempertahankan bahasa.
  Kesehatan hasil gabungan: `ok` bila ada stream ok, kalau tidak `geo` bila ada stream geo,
  kalau tidak `dead`.
- Id channel berasal dari nama dan negara (`id:tvri-bali`), bukan dari sumber, sehingga id
  tidak berubah saat sumber berganti. Id lama dari 2.1.0 disimpan di `legacyIds` supaya
  favorit dan riwayat yang sudah tersimpan tetap menemukan channel hasil gabungan.
- Kurasi membuang channel yang tidak punya satu pun stream `ok` atau `geo`. Channel `geo`
  tetap disimpan dan baris channel menampilkan label "Perlu jaringan Indonesia".
- Cakupan tetap seluruh dunia; tidak ada pemangkasan per negara.

## Tata letak v2.1.0

Versi 2.1.0 mengikuti ukuran dan susunan aplikasi referensi ionTV, dibangun ulang dengan
Compose memakai palet dan geometri di bawah ini. Di TV daftar channel menjadi drawer
mengambang di kiri yang menutup sebagian beranda; di HP daftar yang sama memakai layar
penuh. Pemutar tetap penuh layar dengan bar atas dan bar bawah seperti versi sebelumnya.

- Splash: logo di tengah, progress, label versi, dan status koneksi. Katalog dibaca dari
  aset selama splash (minimal 2 detik) sehingga beranda langsung siap.
- Drawer TV: mengambang di kiri, margin 16 dp di semua sisi, lebar 47 persen layar, sudut
  24 dp, latar #0F1E2E di atas latar aplikasi #0B1626. Konten beranda tetap terlihat di
  sisi kanan drawer.
- Header drawer: tinggi 96 dp, latar #0E1B2A, sudut atas mengikuti panel. Logo 36 dp di
  kiri, pil negara 56 dp di kanan (teks 18 sp dan chevron bawah, latar cyan #0FA3D9, sudut
  28 dp) yang membuka dialog Pilih Negara, lalu tombol daya bulat 56 dp #E23B3B dengan
  glyph power putih.
- Baris pil varian: di bawah header, tinggi 56 dp, sudut 12 dp, bisa digeser horizontal.
  Pil aktif terisi cyan #0FA3D9 dengan teks putih; pil lain berlatar #16283C dengan garis
  tepi 1 dp #1E3A5F. Isinya feed dari channel yang sedang disorot: feed pertama memakai
  nama channel, feed berikutnya memakai label kualitas (misalnya "ANTV 720P") atau nomor
  feed ("ANTV V3"). Memilih pil memutar channel lewat feed tersebut.
- Rel ikon di kiri isi drawer: lebar 48 dp, tombol kotak membulat 38 dp dengan sudut 12 dp,
  garis tepi 1 dp #1E3A5F, ikon putih 20 dp, jarak 10 dp. Urutan: cari, muat ulang,
  kategori, favorit, pengaturan, info.
- Baris channel: tinggi 88 dp, latar #122131, sudut 12 dp, jarak 8 dp, padding 12 dp.
  Logo 64 dp persegi bersudut 12 dp dengan latar putih, nama 20 sp bold putih, pil
  "N server" (#0E7490, teks putih 12 sp, sudut 10 dp, padding 8 dp) di kanan nama,
  subjudul miring 14 sp #94A3B8, dan chevron 16 dp #64748B. Baris terpilih memakai latar
  #1D4ED8 dengan garis tepi 2 dp #3B82F6. Katalog tidak memuat EPG, jadi subjudul berisi
  negara dan kategori channel, bukan judul acara.
- HP: header yang sama (logo, pil negara, tombol daya) di atas daftar channel layar penuh
  tanpa rel ikon. Isi daftar diawali pil pencarian, pil statistik ringkas, dan pil aksi
  Semua/Favorit/Riwayat/Kategori/Cari, lalu baris channel; strip Indonesia/kategori/negara
  tidak dipakai di HP karena keduanya dibuka dari dialog Pilih Kategori dan Pilih Negara.
  Tombol "Muat ulang playlist" selebar layar menjadi footer tetap di bawah daftar.
- Dialog Pilih Kategori: panel #0F1E2E bersudut 24 dp, judul 24 sp bold, baris 72 dp
  dengan nama kategori 20 sp dan pil jumlah (#0E7490, teks putih 14 sp), baris terpilih
  berlatar #1D4ED8 dengan garis tepi 2 dp #3B82F6, footer berisi logo di kiri dan tombol
  Batal di kanan. Dialog Pilih Negara memakai panel dan baris yang sama.
- Pemutar tidak berubah dari 2.0.0: video penuh layar, overlay kontrol hilang setelah 4
  detik, bar atas 60 dp dan bar bawah 60 dp, badge rasio/audio/kualitas, indikator gestur,
  panel error, kunci layar, dan drawer daftar putar di dalam pemutar.
- Palet: latar #0B1626, panel #0F1E2E, header #0E1B2A, baris #122131, garis #1E3A5F, cyan
  #0FA3D9, biru pilih #1D4ED8, garis pilih #3B82F6, teal pil #0E7490, merah daya #E23B3B,
  teks #FFFFFF, teks sekunder #94A3B8. Radius 8, 10, 12, 24, 28 dp dan 99 dp untuk pil.

## Fitur yang dipertahankan

- Filter Terverifikasi aktif secara bawaan dan menampilkan channel `ok` maupun `geo`.
  Toggle berisi Terverifikasi, Indonesia, dan Semua. Channel geo memakai badge merah lembut
  "Perlu jaringan Indonesia" (atau "Akses terbatas" untuk host non-Indonesia) di kartu dan
  di baris channel, channel ok memakai badge Terverifikasi biru, dan channel dengan bukti
  putar lokal memakai badge hijau "Jalan di perangkat ini".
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
| Aura TV | `https://raw.githubusercontent.com/luthpunk/aura-tv-assets/main/epg_channels.json` | 323 nama channel dan EPG id dalam lima grup; hanya nama/grup yang dipakai, bukan URL stream |

Daftar Aura TV adalah batas katalog sejak 2.3.0, bukan sumber stream: endpoint stream
aplikasi itu (`api.waktujeda.my.id`) menolak tanpa device id, jadi stream tetap dari probe
LumenTV. Semua URL di atas diperiksa mengembalikan HTTP 200 dengan isi playlist/JSON yang
valid sebelum dipakai. Setiap stream di katalog menyimpan field `source`, dan setiap channel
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
6. Setiap stream dicoba sampai tiga kali (`--attempts 3`). Status HTTP yang pasti, yaitu
   401/403/451 (geo) dan 404/410 (hilang), tidak pernah diulang. Latensi ke fragmen pertama
   dan waktu verifikasi per stream dicatat di laporan (`latencyMs`, `verifiedAt`, `attempts`).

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
berisi status, `attempts`, `latencyMs`, dan `verifiedAt` setiap stream.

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
python3 tools/fetch_channels.py --candidate-streams 4 --max-streams 4 \
    --carry-over app/src/main/assets/channels.json.gzip --output /tmp/candidate.json.gz
# dispatch stream-health.yml dengan catalog=/tmp/candidate.json.gz, max-streams=4, attempts=3
python3 tools/fetch_channels.py --from-catalog /tmp/candidate.json.gz \
    --candidate-streams 4 --max-streams 3 \
    --health build/health-merged.json --drop-dead
```

Langkah kedua memakai `--from-catalog` supaya katalog final dibangun dari kandidat yang
benar-benar diprobe: id dan urutan stream tidak berubah, hasil probe dicocokkan per URL
stream, channel tanpa stream ok atau geo dibuang, lalu katalog ditulis ulang. Regenerasi
dengan input dan laporan health yang sama terbukti menghasilkan byte identik.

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
| versionCode / versionName | 9 / 2.2.0 |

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

### Alur 2.3.0 (katalog mengikuti daftar Aura TV)

```bash
python3 tools/fetch_aura_channels.py            # unduh + validasi, tulis tools/data/*
python3 tools/aura_catalog.py                   # tulis build/aura-mapping.json + kandidat
cp build/aura-candidate.json.gz tools/aura-probe-catalog.json.gz
# dispatch stream-health.yml dengan catalog=tools/aura-probe-catalog.json.gz, 4 shard
python3 tools/fetch_channels.py --from-catalog tools/aura-probe-catalog.json.gz \
    --health build/health-merged.json --drop-dead --generated-at 2026-12-26
rm tools/aura-probe-catalog.json.gz             # kandidat tidak ikut di PR
```

Langkah kedua memakai `--from-catalog` supaya id, urutan stream, dan kategori utama tidak
berubah; hasil probe diterapkan per URL stream, channel tanpa ok/geo dibuang, lalu aset
ditulis ulang. Probe penuh 2.3.0 (run 51913792629, 26 Desember 2026) memeriksa 189 channel
dalam 4 shard, shard terlama 174,6 detik: 145 ok, 44 geo, 0 dead, jadi `--drop-dead` tidak
membuang satu channel pun.

### Alur 2.2.0 ke belakang

Script `tools/fetch_channels.py` mengunduh semua sumber, lalu:

1. Membuang stream yang URL-nya bukan http/https dengan akhiran `.m3u8`, `.mpd`, atau `.ts`.
2. Membuang channel tanpa stream valid, channel NSFW, dan channel yang sudah tutup.
3. Menyimpan stream kandidat per channel (`--candidate-streams`, default sama dengan
   `--max-streams`), diurutkan kualitas tertinggi lalu URL. Katalog final dibatasi 3 stream
   setelah health diterapkan, sehingga stream ok dari sumber baru tidak terpotong.
4. Menggabungkan entry playlist tambahan memakai `tvg-id` lalu nama+URL, tanpa URL duplikat.
   Channel yang dihapus upstream tetap dibawa dari katalog lama lewat `--carry-over`.
5. Menggabungkan channel duplikat: nama ternormalisasi + kode negara, stream disatukan,
   URL kembar dibuang, id baru `id:<slug-nama>` dengan `legacyIds` berisi id sumber lama.
6. Mengambil logo PNG/JPEG/WEBP terbesar yang masih dipakai, bahasa utama dari feed utama
   (fallback ke bahasa negara), serta nama kategori dalam Bahasa Indonesia.
7. Bila `--health` diberikan, menerapkan hasil probe per URL stream (fallback ke indeks),
   lalu mengurutkan stream ok, geo, unknown, dead.
8. Bila `--drop-dead` diberikan, membuang channel tanpa stream ok atau geo setelah health
   diterapkan. Tanpa flag ini katalog tetap memuat channel dead.
9. Menulis katalog ke `app/src/main/assets/channels.json.gzip` (gzip deterministik, mtime 0)
   dengan urutan stabil (nama lalu id channel), plus ringkasan kategori dan negara di blok
   `stats` termasuk `uniqueUrls` dan `duplicateUrls`.

```bash
python3 tools/fetch_channels.py
python3 tools/fetch_channels.py --generated-at 2026-12-01
python3 tools/fetch_channels.py --snapshot-dir /tmp/iptv-snapshot   # cache sumber
python3 tools/fetch_channels.py --health build/health-merged.json  # terapkan probe
python3 tools/fetch_channels.py --health build/health-merged.json --drop-dead  # kurasi
python3 tools/fetch_channels.py --carry-over /tmp/old.json.gzip       # pertahankan channel lama
python3 tools/fetch_channels.py --extra-source mysrc=https://example.com/list.m3u
```

Dengan `--snapshot-dir`, unduhan disimpan dan dipakai ulang, sehingga menjalankan ulang
script pada snapshot dan laporan health yang sama menghasilkan byte identik.

Hasil jalur penuh 2.2.0 (probe penuh run 51819457388, 25 Desember 2026, tiga percobaan per
stream) — angka ini bukan angka 2.3.0 yang dibatasi daftar Aura:
katalog kandidat hasil dedupe berisi 13.354 channel dan 19.683 stream dengan 19.144 URL unik;
probe memberi 9.302 ok, 1.043 geo, dan 3.009 dead. Setelah channel dead dibuang, katalog
final berisi 10.345 channel dan 15.114 stream dengan 14.749 URL unik. Semua channel final
punya minimal satu stream ok atau geo, dan tidak ada nama channel yang muncul dua kali dalam
satu negara.

Perubahan sebelum (v2.1.0) dan sesudah kurasi:

| Angka | v2.1.0 | v2.2.0 |
| --- | --- | --- |
| Channel | 13.562 | 10.345 |
| Stream | 18.970 | 15.114 |
| URL unik | 18.275 | 14.749 |
| URL dipakai lebih dari satu channel | 654 | 349 |
| Grup nama ganda dalam satu negara | 222 | 0 |
| Baris berlebih yang digabung | 714 baris pada aset 2.1.0 | 229 baris saat dedupe kandidat |
| ok / geo / dead | 9.421 / 1.040 / 3.101 | 9.302 / 1.043 / 0 |
| Channel tampil di filter default | 10.461 | 10.345 |

Angka "229 baris" berasal dari kandidat yang di-generate ulang dari snapshot sumber 25
Desember 2026; menjalankan dedupe yang sama pada aset 2.1.0 menghasilkan 219 grup, 224 baris,
dan 185 URL kembar, karena isi sumber sudah berubah sedikit.

Sebanyak 170 channel berlokasi Indonesia: 125 ok dan 45 geo. RCTI, Trans TV, TRANS7, MNCTV,
GTV, dan CNN Indonesia masuk geo; SCTV, Indosiar, NET, RTV, Kompas TV, Nusantara TV, dan
Garuda TV masuk ok. DAAI TV kini ok lewat `pull.daaiplus.com`; pada run sebelumnya channel ini
dead karena semua URL publik yang ditemukan DNS gagal atau 404.

| Sumber | Channel | ok | geo | dead |
| --- | --- | --- | --- | --- |
| iptv-org | 8.118 | 7.461 | 657 | 0 |
| dhanytv | 1.862 | 1.766 | 96 | 0 |
| free-tv | 869 | 736 | 133 | 0 |
| indonesia-master | 331 | 183 | 148 | 0 |
| guovin | 255 | 165 | 90 | 0 |
| iptvid | 109 | 71 | 38 | 0 |
| tvdigital | 36 | 29 | 7 | 0 |
| indoiptv | 16 | 16 | 0 | 0 |
| iptv-indonesia | 3 | 1 | 2 | 0 |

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
  target Indonesia, satu kategori Aura utama per channel, urutan lima grup Aura di
  `catalog.categories`, label grup di baris channel, serta logika indeks, pencarian,
  favorit/riwayat, dan pemilihan stream cadangan. Untuk penanda lokal: recorder hanya menulis setelah 5 detik playback dan tidak
  menulis bila playback berhenti atau dibatalkan, encode/decode serta hapus penanda,
  kegagalan decode jatuh ke himpunan kosong, channel dengan penanda lokal tetap tampil di
  filter Terverifikasi dan diurutkan paling depan.
- Unit test Python (`tools/test_fetch_channels.py`, `tools/test_check_streams.py`,
  `tools/test_aura_catalog.py`): validasi bentuk `epg_channels.json` (field wajib, `tvg_id`
  boleh kosong, grup tak dikenal ditolak, daftar kosong ditolak), serialisasi kanonik dan
  berkas sha256, angka 323/189/134 beserta rincian per grup pada data yang benar-benar
  disimpan, pemilihan kandidat (negara grup menang, health lalu jumlah stream),
  pelaporan nama yang tidak cocok per grup, kategori Aura sebagai kategori utama, penggabungan
  nama kembar, penolakan channel di luar daftar Aura, dan penulisan laporan + kandidat.
  Ditambah: parsing
  M3U beserta header `EXTVLCOPT`, pemetaan `group-title` ke kategori/negara, dedupe dan
  pembatasan 3 stream saat penggabungan sumber, klasifikasi geo/dead, per-source summary,
  normalisasi nama dan pengelompokan nama+negara, penggabungan stream/URL/kategori/logo/
  bahasa, prioritas kesehatan ok > geo > dead, kestabilan id, pembuangan channel dead-only,
  channel geo yang dipertahankan, tiga percobaan per stream, serta aturan penerapan health
  (semua stream tetap ada, pencocokan per URL, ok di depan, geo tetap terlihat).
- Instrumented test (`app/src/androidTest`): alur beranda -> kategori -> daftar channel ->
  kembali, membuka player dari daftar channel, pemutaran HLS lokal sampai state siap,
  slider kecerahan dan volume hanya ada di TV, gestur vertikal di HP mengubah kecerahan dan
  volume lalu indikatornya hilang setelah 2 detik, rotasi HP tetap mengikuti sensor walau
  `accelerometer_rotation` dimatikan (activity tidak dibuat ulang), PiP lewat tombol di perangkat yang
  mendukung PiP dan lewat Home di HP (playback lanjut, overlay hilang, state utuh saat
  expand), fallback otomatis ke stream berikutnya dengan indikator "Mencoba stream lain",
  ingatan stream terakhir yang berhasil di DataStore, pesan gagal total beserta tombol coba
  lagi, badge "Jalan di perangkat ini" di beranda beserta penghapusannya lewat tombol player,
  chip kualitas aktif yang unik dan baris chip yang bisa digeser, tampilan splash, drawer TV
  mengambang di kiri (16 dp dari tepi, lebar 47 persen, tepat satu baris terpilih), baris pil
  varian channel TV, daftar HP layar penuh dengan tombol "Muat ulang playlist", dialog Pilih
  Kategori, header drawer 96 dp dengan pil negara 56 dp dan tombol daya 56 dp yang tidak
  terpotong pada 360/411/960 dp (diukur dari `hasVisualOverflow` hasil `onTextLayout`, dengan
  kasus kontrol 200 karakter yang memang harus terdeteksi), rel ikon 38 dp tanpa label,
  warna baris terpilih #1D4ED8 dan garis tepi #3B82F6 yang dibaca langsung dari piksel
  (`ChannelRowStyleTest`), filter Indonesia yang hanya menyisakan baris Indonesia dengan RCTI
  tetap ada di daftar, badge perangkat di baris channel beserta aksi Lupakan, bar atas dan
  bar bawah pemutar, serta pemutaran channel terverifikasi dengan internet nyata yang
  sekaligus memeriksa penanda lokal. Kategori dibuka lewat strip di TV dan lewat dialog
  Pilih Kategori di HP; `BROWSE_HEADER`, `CHANNEL_TILE`, `CATEGORY_PILL`, dan
  `RELOAD_PLAYLIST` adalah tag stabil untuk header, baris channel, pil jumlah, dan tombol
  muat ulang. `AuraCatalogTest` menambah bukti 2.3.0: aset hanya memuat channel bergrup Aura,
  tidak ada nama ganda, dialog Pilih Kategori mengurutkan Indonesia/Sports/Movies/Kids/
  Malaysia lebih dulu (screenshot `29-aura-category-order`), daftar channel menampilkan label
  grup dan pil jumlah server yang cocok dengan jumlah stream katalog (screenshot
  `31-aura-channel-list`), dan `ChannelCurationTest` menyimpan bukti baris dengan pil server
  serta baris geo (`30-curated-rows-server-and-geo`). Test fungsional memakai media lokal
  `androidTest/assets`; hanya `RealStreamPlaybackTest` yang menyentuh jaringan.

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
  atau `.json.gzip`), `max-streams`, dan `attempts` (default 3), sehingga katalog kandidat
  bisa diprobe sebelum dijadikan aset.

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
  dengan jaringan pengguna; channel bertanda `geo` bisa saja hidup normal di Indonesia.
- Sejak 2.2.0 channel tanpa satu pun stream ok atau geo dibuang dari katalog, jadi channel
  yang sedang mati tidak lagi muncul di toggle Semua. Channel geo tetap ada.
- Sejak 2.3.0 katalog dibatasi daftar channel Aura TV, jadi 134 nama Aura yang tidak punya
  padanan di katalog lama tidak muncul dan channel di luar daftar itu tidak lagi ditampilkan.
  Daftar Aura juga tidak berisi EPG, sehingga subjudul baris tetap berisi negara dan grup.
- Banyak stream memakai HTTP biasa, sehingga manifest mengizinkan cleartext traffic. Ini
  konsekuensi memutar channel gratis, bukan pilihan untuk aplikasi produksi umum.
- Tidak ada EPG, login, iklan, analytics, background playback, atau pengaturan parental.
- Nama negara memakai nama iptv-org (Inggris) kecuali negara dengan katalog besar yang sudah
  dipetakan ke Bahasa Indonesia; nama kategori sudah dipetakan.
- Favorit dan riwayat hilang jika data aplikasi dibersihkan; belum ada sinkronisasi cloud.
- APK release ditandatangani dengan kunci LumenTV (SHA-256 `1A:D2:33:12:25:8D:88:7B:19:94:CB:FA:ED:CB:7E:C4:57:84:9B:A2:7C:C9:A2:8A:13:34:FB:67:78:B3:4C:96`); kunci ini harus dipakai untuk semua update agar bisa menimpa instalasi lama.
- Belum diuji sideload di perangkat fisik; verifikasi hanya di emulator.
