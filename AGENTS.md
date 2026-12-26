# AGENTS.md

Catatan kerja untuk agen yang mengerjakan repo ini. Isinya hal yang sudah diverifikasi, bukan
rencana. Perbarui bila menemukan fakta baru.

## Apa isi repo ini

Aplikasi Android LumenTV: pemutar channel TV streaming gratis dari seluruh dunia. Katalog
diambil dari API publik iptv-org plus dua playlist M3U publik di GitHub, lalu dibundel
sebagai aset. Setiap stream diperiksa probe nyata (playlist + segmen pertama) sebelum
ditandai terverifikasi. Satu codebase, dua layout (Compose for TV dan Material3), player
Media3.

Peta direktori:

| Path | Isi |
| --- | --- |
| `app/src/main/assets/channels.json.gzip` | katalog hasil generate (gzip deterministik), 2.3.0: 189 channel / 393 stream / 145 ok / 44 geo |
| `tools/data/aura_channels.json` + `.sha256` | daftar channel Aura TV yang disimpan dan hash-nya, 323 entri |
| `tools/fetch_aura_channels.py` | unduh + validasi daftar Aura, tulis `tools/data/*` |
| `tools/aura_catalog.py` | petakan nama Aura ke katalog, tulis `build/aura-mapping.json` + kandidat probe |
| `tools/test_aura_catalog.py` | unit test importer, pemetaan, kategori Aura, dan penolakan nama di luar daftar |
| `tools/check_streams.py` | probe setiap stream sampai ada media yang bisa diunduh, output `build/health.json` |
| `tools/test_fetch_channels.py` | unit test Python untuk parsing M3U, dedupe, dan penerapan health |
| `.github/workflows/stream-health.yml` | probe 4 shard mingguan/manual, artifact health |
| `app/src/main/java/com/rollinkxx/lumentv/data` | pembacaan katalog, indeks kategori/negara, favorit dan riwayat |
| `app/src/main/java/com/rollinkxx/lumentv/ui` | layar Compose: home, list, search, player, browse (drawer/panel), splash, dialogs, komponen |
| `app/src/test` | unit test JVM, termasuk validasi aset katalog asli dan penanda verifikasi lokal |
| `app/src/androidTest` | instrumented test HLS lokal + `RealStreamPlaybackTest` dengan internet nyata |
| `tools/fetch_channels.py` | regenerate katalog, deterministik |
| `tools/render_brand_assets.py` | generate ikon adaptive, PNG legacy, banner TV |
| `.github/workflows/ci.yml` | unit test Python, build, unit test, lint, artifact APK |
| `.github/workflows/emulator.yml` | instrumented test di dua AVD |
| `.github/scripts/run-instrumented-tests.sh` | skrip di dalam emulator runner |

## Cara kerja dengan orkestrator

Pemilik repo meminta pekerjaan implementasi dikerjakan oleh percakapan agen terpisah, bukan
oleh agen orkestrator. Pembagiannya: orkestrator menulis instruksi, meninjau hasil, me-merge PR
yang lulus gate, dan menerbitkan rilis; agen implementer mengerjakan kode, menjalankan CI, dan
melaporkan bukti. Agen implementer tidak merge PR dan tidak mengubah repository secret.

Aturan tetap dari pemilik repo:

- Orkestrator memantau sampai gate lulus, lalu merge PR dan menerbitkan rilis APK tanpa meminta
  konfirmasi lagi.
- Percakapan agen yang sudah selesai dan tidak diperlukan lagi dihapus oleh orkestrator.
- Verifikasi channel wajib memakai internet nyata di runner GitHub, bukan mock atau data contoh.

## Aturan kerja

- Pekerjaan panjang dipecah ke beberapa percakapan agen terpisah, semuanya memakai workspace
  yang sama, satu tugas per percakapan. Contoh pembagian: satu percakapan untuk data dan tool
  Python, satu untuk UI, satu untuk test dan CI. Tujuannya agar dua agen tidak menyunting file
  yang sama pada waktu yang sama. Orkestrator menulis instruksi terpisah untuk tiap percakapan
  dan menyebutkan batas file yang boleh disentuh.
- Setiap putaran kerja wajib memakai skill yang relevan dan menyebutkannya di laporan. Untuk
  agen implementer: `tdd-workflow`, `python-testing`, `verification-loop`, `code-review`,
  `github-actions`, `systematic-debugging`. Untuk orkestrator: `code-review`, `qa-changes`,
  `verification-loop`, `github-actions`, `systematic-debugging`.
- Pemetaan skill untuk agen implementer: `tdd-workflow` saat menulis kode dan test baru,
  `python-testing` untuk test Python di `tools/`, `verification-loop` sebelum melaporkan
  hasil, `code-review` untuk meninjau diff sendiri, `github-actions` saat menjalankan dan
  membaca workflow probe, dan `systematic-debugging` untuk kegagalan yang tidak langsung jelas.
- Build dan test resmi hanya di GitHub Actions. Sandbox pengembangan biasanya tidak punya
  JDK maupun Android SDK.
- Pantau dengan `gh run watch <id> --exit-status` atau `gh pr checks <n> --watch`; baca
  kegagalan dengan `gh run view <run-id> --log-failed`. Jangan menebak tanpa log.
- Jangan menurunkan mutu gate: jangan hapus atau lewati test, jangan matikan lint, jangan
  longgarkan assertion hanya agar hijau.
- Jangan pernah commit keystore, password, atau token. Keystore hanya lewat repository secret
  dan hanya muncul sebagai file sementara di runner.

## Fakta yang sudah diverifikasi

- v2.3.0 memakai versionCode 10 dan versionName 2.3.0. Katalog dibatasi daftar channel Aura TV
  (`https://raw.githubusercontent.com/luthpunk/aura-tv-assets/main/epg_channels.json`): 323
  entri, grup SPORTS 127 / MOVIES 66 / MALAYSIA 50 / KIDS 42 / INDONESIA 38, sha256 berkas
  `tools/data/aura_channels.json` `a051eb1e68ac0caf498cbdd860308de0d300cbd94e2d6f4374f2cf68a6908ea6`.
  89 entri tidak punya `tvg_id`, jadi kolom itu boleh kosong; nama dan grup wajib berisi.
  Endpoint stream Aura TV (`api.waktujeda.my.id/api/v1/channels`) menjawab 401 "Invalid device
  id"; URL-nya tidak dipakai dan tidak ada upaya melewatinya.
- Pemetaan 2.3.0 memakai `normalize_channel_name` dari `tools/fetch_channels.py`. Hasil:
  189 cocok, 134 tidak ada (SPORTS 61/127, MOVIES 41/66, MALAYSIA 25/50, KIDS 32/42,
  INDONESIA 30/38). Angka ini dikunci di `tools/test_aura_catalog.py` dan ditulis ke
  `build/aura-mapping.json` (keys `totals`, `byGroup`, `unmatched`, `matches`).
- `select_candidate` memilih satu channel per nama Aura dengan urutan: negara grup
  (INDONESIA→ID, MALAYSIA→MY), health ok > geo > unknown, stream terbanyak, kode negara, id.
  Contoh nyata: GTV grup INDONESIA memilih `id:gtv` (ID, geo), bukan GTV Mongolia yang ok;
  TV 1 grup MALAYSIA memilih `id:tv1` (MY).
- Kategori utama katalog 2.3.0: `aura-indonesia`, `aura-sports`, `aura-movies`, `aura-kids`,
  `aura-malaysia`; kategori topik lama tetap ada sebagai kategori sekunder. `CatalogGroups`
  (`data/CatalogGroups.kt`) memaksa urutan itu di `ChannelCatalog.categories` (dipakai strip
  beranda, dialog kategori, dan daftar) dan menjadi label subjudul baris channel. Nama grup di
  JSON stats tetap dari `compute_stats` (urut jumlah), jadi urutan layar tidak bergantung pada
  urutan stats.
- Probe penuh 2.3.0 (run 51913792629, 26 Desember 2026) memakai kandidat 189 channel /
  393 stream dengan `max-streams=3`, `attempts=3`, 4 shard: 145 ok, 44 geo, 0 dead,
  shard terlama 174,6 detik. `--drop-dead` tidak membuang channel. Katalog final
  189 channel / 393 stream / 391 URL unik / 2 URL dipakai dua channel, aset
  `channels.json.gzip` 24.714 byte.
- Kandidat probe tidak di-commit: `tools/aura-probe-catalog.json.gz` dipakai hanya saat
  dispatch lalu dihapus; berkas kandidat bisa dibuat ulang dengan `tools/aura_catalog.py`.
- `CatalogAssetTest` 2.3.0 tidak lagi memakai batas 5.000 channel; batasnya 100..189 channel,
  nama unik lintas negara, satu kategori Aura utama per channel, dan `stats.categories` wajib
  memuat kelima grup. `AuraCatalogTest` (androidTest) mengunci hal yang sama dari aset dan
  menambah screenshot `29-aura-category-order` serta `31-aura-channel-list`.

- v2.0.0 memakai versionCode 7 dan versionName 2.0.0. APK release unsigned lokal
  4.145.968 byte, satu `classes.dex` 4.177.424 byte (terkompresi 1.981 byte di zip karena
  R8), dan aset `channels.json.gzip` 1.191.071 byte; total isi zip 6.204.202 byte, masih di
  bawah batas 8 MB.
- v2.2.0 memakai versionCode 9 dan versionName 2.2.0. Aset `channels.json.gzip` 1.030.189
  byte: 10.345 channel, 15.114 stream, 14.749 URL unik, 9.302 ok, 1.043 geo, 0 dead,
  0 unknown, 180 negara, 30 kategori. Angka 2.1.0 sebelumnya: 13.562 channel, 18.970
  stream, 18.275 URL unik, 9.421 ok, 1.040 geo, 3.101 dead.
- Probe penuh 2.2.0 (run 51819457388, 25 Desember 2026) memakai kandidat hasil dedupe
  `tools/probe-catalog.json.gz` (13.354 channel, 19.683 stream, 19.144 URL unik) dengan
  `max-streams=4` dan `attempts=3` di 4 shard: 9.302 ok, 1.043 geo, 3.009 dead. Durasi
  shard 655,1 / 645,3 / 2.217,9 / 671,5 detik; shard 3 lama karena antrean host lambat,
  bukan kegagalan, dan job tetap sukses. File kandidat dihapus dari PR setelah probe;
  workflow hanya menyimpan artifact `health-merged`.
- Dedupe 2.2.0: nama dinormalisasi (isi kurung, token HD/FHD/UHD/SD/4K/HEVC/H265, lalu
  non-alfanumerik dibuang), kunci nama+negara, id `id:<slug-nama>` dengan `legacyIds`
  berisi id sumber lama supaya favorit/riwayat 2.1.0 tetap resolve, health gabungan
  ok > geo > dead, URL kembar dibuang di dalam channel. Pada kandidat: 222 grup, 229 baris
  berlebih, 193 URL kembar. Menjalankan dedupe yang sama pada aset 2.1.0 memberi 219 grup,
  224 baris, 185 URL; selisih karena snapshot sumber berubah.
- Langkah kedua pipeline memakai `--from-catalog <kandidat>` + `--health` + `--drop-dead`.
  Jangan memakai `--carry-over` pada kandidat: id kandidat sudah `id:` sedangkan hasil fetch
  masih id sumber, sehingga carry-over menambahkan seluruh kandidat lagi dan menggandakan
  katalog. Regenerasi dengan snapshot dan laporan health yang sama menghasilkan byte
  identik (diverifikasi dengan `cmp` pada kandidat dan pada katalog final).
- `apply_health` mencocokkan hasil probe per URL stream, dengan fallback ke indeks hanya bila
  URL sama atau laporan tidak membawa URL. Pergeseran indeks tidak lagi menempelkan status
  ke stream yang salah. `verifiedAt` per stream diambil dari laporan bila ada.
- Indonesia 2.2.0: 170 channel (125 ok, 45 geo). RCTI, Trans TV, TRANS7, MNCTV, GTV, dan
  CNN Indonesia geo; SCTV, Indosiar, NET, RTV, Kompas TV, Nusantara TV, Garuda TV ok.
  DAAI TV kini ok lewat `pull.daaiplus.com` (run sebelumnya dead karena DNS/404).
- `CatalogAssetTest` tidak lagi mengunci DAAI TV sebagai dead, karena probe 25 Desember 2026
  menemukan stream ok; channel target Indonesia lain tetap dikunci harus terlihat.
- `check_streams.py` mencoba setiap stream sampai tiga kali (`--attempts`, default 3). Status
  HTTP pasti 401/403/451 dan 404/410 tidak pernah diulang. Laporan per stream memuat
  `attempts`, `latencyMs`, dan `verifiedAt`.
- v2.1.0 memakai versionCode 8 dan versionName 2.1.0. APK release unsigned lokal
  4.167.116 byte, masih di bawah batas 8 MB; angka APK bertanda tangan ada di artifact CI
  `lumentv-release-apk`.
- Tata letak 2.1.0 (menggantikan drawer kanan 330 dp di 2.0.0): `ui/browse/BrowsePanel.kt`
  tetap satu-satunya permukaan daftar channel. Di TV panel menjadi drawer mengambang di
  KIRI lewat `Modifier.floatingDrawer()` (`ui/browse/BrowseMetrics.kt`): padding 16 dp,
  lebar 0,47 x (layar - 32 dp), tinggi penuh, sudut 24 dp, latar #0F1E2E. Beranda (hero +
  grid) tetap selebar layar di belakangnya sehingga terlihat di sisi kanan drawer. Di HP
  panel mengisi layar penuh tanpa rel, tanpa sudut, dan tanpa efek mengambang.
  `HomeScreen` TV membuka drawer secara bawaan; fokus awal TV diarahkan ke pil negara
  header (`initialFocusRequester`), bukan ke kolom cari hero yang tertutup drawer.
  `ChannelListScreen` TV menaruh panel yang sama di kiri dan blok info 420 dp (logo, judul,
  statistik, hint, hapus riwayat) di kanan.
- Header drawer 2.1.0: tinggi 96 dp, latar #0E1B2A, logo 36 dp, pil negara 56 dp sudut
  28 dp (#0FA3D9, teks 18 sp + chevron) yang membuka dialog Pilih Negara, tombol daya bulat
  56 dp #E23B3B, dan tombol kembali 38 dp bila route punya back. Judul dan subjudul tidak
  lagi di header: `PanelCaption` di bawah baris pil varian menandai `BROWSE_TITLE` dan
  `BROWSE_SUBTITLE` supaya `LayoutEvidenceTest` tetap mengunci teks persis.
- Baris pil varian feed ada di bawah header: tinggi pil 56 dp, sudut 12 dp, aktif #0FA3D9,
  lain #16283C bergaris 1 dp #1E3A5F, tag `VARIANT_ROW`, `VARIANT_PILL`,
  `VARIANT_PILL_ACTIVE`. `channelVariants()` (`ui/browse/ChannelVariants.kt`) menurunkan
  varian dari stream channel: feed pertama memakai nama channel, feed berikut label
  kualitas uppercase atau "V<n>" karena katalog tidak punya nama varian seperti "V+".
  Memilih pil memanggil `PlayerActivity.intent(context, channel, streamIndex)` dan
  `PlayerViewModel(preferredStreamIndex)` menaikkan stream itu ke depan, menang atas
  ingatan stream terakhir.
- Baris channel 2.1.0: tinggi 88 dp, latar #122131, sudut 12 dp, jarak 8 dp, padding
  12 dp, logo 64 dp berlatar putih sudut 12 dp, nama 20 sp bold, pil "N server" #0E7490
  (12 sp), subjudul miring 14 sp #94A3B8, chevron 16 dp #64748B. Subjudul berisi negara
  dan kategori karena katalog tidak punya EPG. Baris terpilih memakai latar #1D4ED8,
  garis tepi 2 dp #3B82F6, dan `semantics { selected = true }`. Baris terpilih bawaan =
  channel yang sedang diputar bila ada, jika tidak channel pertama yang punya lebih dari
  satu stream (supaya baris pil varian tidak kosong), jika tidak channel pertama.
  `HOME_DRAWER_LIST` memasang tag pada LazyColumn drawer TV agar test bisa
  `performScrollToNode` ke baris terpilih yang bisa berada di bawah lipatan layar 540 dp.
- Palet 2.1.0 di `ui/theme/Theme.kt`: latar #0B1626, panel #0F1E2E, header #0E1B2A, baris
  #122131, garis #1E3A5F, primary/cyan #0FA3D9, biru pilih #1D4ED8, garis pilih #3B82F6,
  teal #0E7490, merah daya #E23B3B, teks sekunder #94A3B8, chevron #64748B.
  `LumenShapes.Drawer` 24 dp dan `LumenShapes.VariantPill` 12 dp.
- Tag uji yang dipakai bersama tetap satu per layar: pil `FILTER_*` hanya ada di panel
  (TV beranda: panel drawer; HP: panel penuh; layar daftar: panel), sehingga
  `onNodeWithTag(FILTER_INDONESIA)` tidak pernah menemukan dua node. `CHANNEL_GRID` dan
  `CHANNEL_TILE` dipasang pada LazyColumn dan ChannelRow di panel, baik TV maupun HP.
  `HOME_GRID` adalah LazyColumn kiri di TV dan LazyColumn panel di HP; `HOME_INDONESIA`
  adalah LazyRow kartu channel di dalamnya. Di beranda TV baris drawer memakai tag
  `HOME_CHANNEL` yang sama dengan kartu hero; yang membedakan baris terpilih adalah
  properti semantik `selected`.
- Tag baru 2.0.0: `HOME_DRAWER`, `DRAWER_CLOSE`, `SPLASH`, `PLAYER_TOP_BAR`,
  `PLAYER_BOTTOM_BAR`, `PLAYER_BADGE`, `PLAYER_LOCK`, `PLAYER_UNLOCK`, `PLAYER_PLAYLIST`,
  `PLAYER_NEXT_CHANNEL`, `CHANNEL_ROW`. Tag baru 2.1.0: `HOME_DRAWER_LIST`, `COUNTRY_PILL`,
  `POWER_BUTTON`, `VARIANT_ROW`, `VARIANT_PILL`, `VARIANT_PILL_ACTIVE`, `RELOAD_PLAYLIST`,
  `HOME_ACTIONS`, `HOME_ACTION_CATEGORIES`, `CATEGORY_DIALOG`, `CATEGORY_DIALOG_TITLE`,
  `CATEGORY_DIALOG_ROW`, `COUNTRY_DIALOG`, `COUNTRY_DIALOG_TITLE`, `COUNTRY_DIALOG_ROW`,
  `DIALOG_CANCEL`, `BROWSE_HEADER`, `CATEGORY_PILL`. Tag stabil 2.1.0: header drawer
  `BROWSE_HEADER`, baris channel selalu `CHANNEL_TILE` (default `rowTag` di `BrowsePanel`,
  termasuk drawer TV), pil jumlah di dialog kategori `CATEGORY_PILL`, tombol bawah
  `RELOAD_PLAYLIST`. Tag usang `BROWSE_RAIL_LABEL` dan `CHANNEL_ROW` dihapus karena tidak
  ada node yang memakainya.
- Splash aktif di `LumenRoot` (bukan di MainActivity): katalog dibaca selama splash dengan
  durasi minimal 2.000 ms, status koneksi dari `ConnectivityManager`, versi dari
  PackageManager (`AppInfo`). MainActivity hanya memanggil `LumenTheme { LumenRoot(isTv) }`.
- Pemutar 2.0.0: root Compose wajib transparan (tanpa `background(Color.Black)`) karena
  `PlayerView` berada di belakang `ComposeView`; latar hitam datang dari shutter PlayerView
  dan window activity. Bar atas 60 dp (kembali, judul 16 sp satu baris, volume, kualitas,
  PiP, kunci; tombol 40 dp jarak 8 dp), bar bawah 60 dp (rasio, sebelumnya, putar/jeda 48 dp,
  berikutnya, layar penuh, daftar putar; ikon 44 dp), badge tetap kanan atas dengan pil
  rasio/audio/kualitas + logo 28 dp + nama channel, indikator gestur kaca 6x64 dp cyan, dan
  panel error kaca dengan Muat Ulang/Saluran Berikutnya. Fokus awal TV di tombol kembali
  supaya keyevent 23 bisa menampilkan kontrol lagi setelah auto-hide.
- Tombol daftar putar pemutar membuka `BrowsePanel` berisi `PlayerUiState.playlist`
  (channel Terverifikasi/geo + penanda lokal, dihitung sekali per channel dari katalog yang
  sudah di-cache). Channel sebelumnya/berikutnya dan pemilihan dari drawer memakai
  `openChannel()` pada PlayerViewModel yang sama, jadi activity tidak dibuat ulang.
- Dialog berada di `ui/dialogs/AppDialogs.kt` dan dirender sekali di `LumenNavHost`:
  kategori, tentang, pengaturan (termasuk periksa pembaruan lewat
  `https://api.github.com/repos/rollinkxx/lumenTV/releases/latest`), konfirmasi keluar, dan
  pembaruan tersedia. Tombol Back di route `home` membuka konfirmasi keluar; route lain
  memakai popBackStack biasa.
- `BrowseHeaderLayoutTest` (2.1.0) merender `BrowseHeader` pada 360, 411, dan 960 dp serta
  memastikan tinggi header 96 dp, pil negara 56 dp, tombol daya 56x56 dp, tombol daya tidak
  keluar layar, pil tidak menabrak tombol daya, dan `hasVisualOverflow` false untuk teks pil
  negara. Deteksi overflow tetap diambil dari callback `onTextLayout` milik `Text` yang
  benar-benar menggambar (parameter `onCountryLayout`), bukan dari snapshot semantik
  `GetTextLayoutResult` yang pernah memberi positif palsu. Kasus kontrol 200 karakter
  (`aDeliberatelyLongCountryLabelIsReportedAsOverflowing`) membuktikan deteksi masih
  menandai teks yang terpotong. Rel diuji berisi 6 tombol 38x38 dp tanpa label dengan
  content description: cari, muat ulang, kategori, favorit, pengaturan, info.
- `ChannelRowStyleTest` membuktikan warna baris terpilih dari piksel hasil
  `captureToImage`: share warna #1D4ED8 di atas 40 persen, garis #3B82F6 ditemukan, baris
  tanpa `selected` tidak memuat #1D4ED8 dan tetap #122131. Test ini juga mengunci tinggi
  baris 88 dp dan teks pil "3 server".
- Hero beranda TV 2.1.0 tetap menaruh tagline di baris sendiri dengan pill statistik
  `home_hero_stats` penuh, plus pil aksi yang memudar di tepi kanan (`HOME_ACTIONS_FADE`,
  overlay wajib `matchParentSize`). Di HP hero bukan lagi blok tetap: pil cari, pill
  statistik ringkas `home_hero_stats_compact`, dan pil Semua/Favorit/Riwayat/Kategori/Cari
  menjadi item pertama daftar (tag `HOME_HERO`, `HOME_ACTIONS`,
  `HOME_ACTION_CATEGORIES`) lewat `leadingContentFirst = true`, lalu chip filter, lalu baris
  channel, dan tombol "Muat ulang playlist" (`RELOAD_PLAYLIST`) sebagai footer tetap. Strip
  Indonesia/kategori/negara hanya ada di TV; di HP kategori dan negara dibuka dari dialog,
  jadi `AppFlowTest` dan `LayoutEvidenceTest` membuka kategori lewat
  `HOME_ACTION_CATEGORIES` lalu `CATEGORY_DIALOG_ROW` pada AVD HP. `indonesiaFilterShowsPriorityChannels`
  menekan `FILTER_INDONESIA` lalu memastikan semua baris terlihat memuat "Indonesia" dan
  RCTI bisa dicapai dengan `performScrollToNode` pada daftar yang aktif
  (`HOME_DRAWER_LIST` di TV, `HOME_GRID` di HP). `DeviceBadgeTest` tidak lagi mencari strip
  Indonesia: penanda perangkat mengurutkan channel ke baris pertama, jadi badge
  `DEVICE_BADGE` di `ChannelRow` langsung terlihat dan hilang setelah aksi Lupakan.
- Dialog 2.1.0: Pilih Kategori dan Pilih Negara memakai `PickerDialog` (Dialog tanpa
  platform default width, panel #0F1E2E sudut 24 dp, judul 24 sp bold, baris 72 dp dengan
  pil jumlah #0E7490, baris terpilih #1D4ED8 + garis 2 dp #3B82F6, footer logo + Batal).
  Tag: `CATEGORY_DIALOG`, `CATEGORY_DIALOG_TITLE`, `CATEGORY_DIALOG_ROW`, `COUNTRY_DIALOG`,
  `COUNTRY_DIALOG_ROW`, `DIALOG_CANCEL`. Dialog tentang, pengaturan, keluar, dan pembaruan
  tetap `AlertDialog`.
- `run-instrumented-tests.sh` (AVD HP saja) memeriksa fokus jendela dengan membuka Settings
  sebelum test. Bila `mCurrentFocus` tidak berpindah (logcat: "Unknown focus tokens, dropping
  reportFocusChanged" setelah ANR launcher saat boot), emulator di-reboot sekali lalu probe
  diulang; hasilnya dicatat di `artifacts/focus-phone.log`. Pada run 51771387816 probe
  melaporkan `focus=stuck`, reboot berhasil, dan semua screenshot lolos.

- Lint menolak `java.time` (`DateTimeFormatter`, `LocalTime`) karena minSdk 24; jam digital
  2.0.0 memakai `SimpleDateFormat` + `Date`. Jam itu dihapus di 2.1.0 karena header drawer
  tidak lagi memuat jam.

- Sandbox pengembangan tidak punya JDK/Android SDK, tetapi bisa dipasang untuk debugging:
  `sudo apt-get install -y openjdk-21-jdk-headless unzip curl`, lalu command line tools
  Android ke `/opt/android-sdk`, `sdkmanager --install "platforms;android-35" "build-tools;35.0.0" "platform-tools"`,
  dan `sdk.dir=/opt/android-sdk` di `local.properties`. `assembleDebug`,
  `testDebugUnitTest`, `lintDebug`, dan `assembleDebugAndroidTest` sudah terbukti lulus
  lokal setelah pemasangan itu. Gate akhir tetap run GitHub Actions.
- Health run terakhir 24 Desember 2026 (run id 51660355983) memeriksa 11.789 channel:
  7.636 ok, 4.153 fail, shard terlama 738,2 detik dengan 64 thread. Kegagalan terbanyak:
  playlist 1558, transport 1367, variant 880, segmen 283, manifest 46. Run ini memakai
  katalog kandidat `tools/probe-catalog.json.gz` (lalu dihapus dari PR) dan mengembalikan
  68 channel Indonesia ok dari 151, termasuk 21 feed TVRI daerah.
- Run sebelumnya 51624635615 memeriksa 11.724 channel dengan 7.543 ok (shard 277,0 detik).
  Angka berubah antar-run karena jaringan, jadi katalog harus memakai laporan run yang
  dipilih dan channel yang hilang dari API dibawa lewat `--carry-over` supaya katalog tidak
  menyusut.
- Health run 51676514836 (24 Desember 2026) memakai katalog kandidat 13.562 channel /
  20.369 stream dan memeriksa semua stream per channel: 9.421 ok, 1.040 geo, 3.101 dead,
  durasi shard terpanjang 745,5 detik. Katalog final 13.562 channel / 18.970 stream setelah
  dibatasi 3 stream. Indonesia 266 channel: 133 ok, 44 geo, 89 dead. RCTI, Trans TV, MNCTV,
  CNN Indonesia, dan GTV geo; SCTV, Indosiar, Trans7, NET, RTV, Kompas TV, Nusantara TV,
  Garuda TV ok. DAAI TV dead karena semua URL publik DNS gagal atau 404, jadi tidak tersedia.
- Klasifikasi per stream: HTTP 401/403/451 = geo; HTTP 404/410, DNS gagal, playlist/manifest
  invalid, dan kegagalan lain = dead; transport/timeout pada host Indonesia (`.id`, dens.tv,
  cnbcindonesia.com, detik.com, mncmedia.co.id, 202.150.172.*) = geo. Laporan health memuat
  `streams` per channel dan summary `ok`/`geo`/`dead`; katalog menyimpan `health` per stream,
  mengurutkan ok/geo/unknown/dead, dan tidak membuang stream gagal.
- Sumber Indonesia tambahan yang sudah dicek HTTP 200: dhanytv (2.505 entry), tvdigital
  (124), iptvid (295), iptv-indonesia (101), indonesia-master (1.402). Per-source summary
  ada di `stats.sourceSummary`; channel bisa dihitung di beberapa sumber.
- Filter default bernama Terverifikasi tetapi menampilkan ok+geo. Chip ketiga Indonesia
  memfilter negara ID pada himpunan yang sama. Badge geo memakai teks "Perlu jaringan
  Indonesia" untuk negara ID dan "Akses terbatas" untuk host non-ID.
- Player menyimpan URL stream terakhir yang mencapai STATE_READY per channel di DataStore
  (`lumentv_playback`), mencoba URL itu lebih dulu, menampilkan indikator "Mencoba stream
  lain…" saat fallback, dan menampilkan pesan gagal total + tombol Coba lagi.
- Logo channel memakai Coil `AsyncImage`; saat URL kosong atau gagal, avatar inisial
  berwarna tetap terlihat (bukan lingkaran hitam).
- Versi v1.3.1 memakai versionCode 5 agar cache katalog lama tidak dipakai. APK release
  unsigned lokal 4.050.836 byte dengan satu `classes.dex` 4.026.272 byte dan aset katalog
  1.191.071 byte.

- Probe dan pemutaran nyata bergantung pada jaringan runner GitHub (AS). Satu channel bisa
  `ok` di probe lalu gagal diputar, atau sebaliknya.
- `workflow_dispatch` lewat `gh workflow run` gagal 404 bila file workflow belum ada di
  branch default. Saat mengembangkan workflow baru, tambahkan trigger `push` sementara ke
  branch kerja, jalankan, lalu hapus trigger itu sebelum merge.
- Stream terverifikasi per sumber pada run 51660355983: iptv-org 6.922 dari 10.220
  channel, free-tv 546 dari 1.055, guovin 147 dari 492, indoiptv 21 dari 21,
  iptv-org-id 0 dari 1.
- Regenerasi katalog deterministik bila `--snapshot-dir`, `--carry-over`, dan laporan
  health yang sama dipakai: dua kali `fetch_channels.py` menghasilkan byte identik
  (`cmp` lulus).
- aapt2/AGP otomatis mendekompres aset yang namanya berakhiran `.gz` saat
  `mergeReleaseAssets` (terbukti: `channels.json.gz` menjadi `channels.json`, sedangkan
  `probe.txt.gzip` tetap utuh). Karena itu payload disimpan sebagai
  `app/src/main/assets/channels.json.gzip`; `ChannelRepository` mendekompresnya sekali ke
  `cacheDir/channels-v<versionCode>.json` lalu membaca cache itu pada buka berikutnya.
- Rilis v1.3.0 memakai R8 (`isMinifyEnabled`, `isShrinkResources`). APK bertanda tangan
  3.690.685 byte (unsigned 3.678.397 byte) versus baseline v1.2.0 11.778.569 byte; satu
  `classes.dex` 3.794.320 byte (1.898.994 terkompresi) versus tiga dex total 26.754.480
  byte; aset katalog 997.267 byte. `CatalogFile$$serializer` masih ada di dex hasil R8.
  Dependensi langsung yang dibuang: `androidx.compose.ui.tooling.preview` (tidak dipakai
  di kode utama).
- Player di HP memakai `SCREEN_ORIENTATION_SENSOR`, jadi rotasi mengikuti sensor walau
  rotasi otomatis sistem dimatikan; TV memakai `SCREEN_ORIENTATION_SENSOR_LANDSCAPE`.
  Manifest tetap menyimpan `configChanges`, jadi rotasi tidak membuat ulang activity.
  Kecerahan window dikembalikan ke `BRIGHTNESS_OVERRIDE_NONE` di `onDestroy`.
- Kontrol player memakai overlay yang hilang otomatis setelah 4 detik. Di HP tidak ada
  slider/ikon permanen: gestur vertikal separuh kiri mengubah kecerahan, separuh kanan
  volume, dengan indikator ikon/persentase/bar yang hilang setelah 2 detik. Di TV slider
  tetap di panel translusen 78 dp dengan margin 32 dp dan menangani D-pad. Tap menampilkan
  atau menyembunyikan kontrol di kedua layout. Test PiP memakai tombol bila fitur tersedia;
  test Home auto-enter hanya dijalankan di HP karena tombol Home TV milik launcher.
- PiP: `PlayerActivity` memakai `supportsPictureInPicture`, rasio 16:9, source rect hint
  dari `PlayerViewModel.videoSourceRectHint()`, `setAutoEnterEnabled(true)` di API 31+, dan
  `onUserLeaveHint` untuk API 24-30. Tombol Perkecil muncul di perangkat mana pun yang
  punya `FEATURE_PICTURE_IN_PICTURE`, termasuk Android TV/Google TV; hanya fitur yang tidak
  ada yang menyembunyikannya. Video (`PlayerView`) berada di `FrameLayout`
  activity, di luar Compose, sehingga overlay kontrol bisa disembunyikan dengan
  `View.INVISIBLE` walau recomposition Compose berhenti saat PiP. Root Compose overlay
  harus transparan: `background(Color.Black)` di root pernah menutupi `PlayerView` dan
  membuat video hitam. Latar hitam hanya dari shutter `PlayerView` dan window activity. Overlay disembunyikan
  sebelum masuk PiP; lifecycle start/stop pindah ke activity, stop ditunda 600 ms dan
  dibatalkan bila PiP aktif, lalu `onDestroy` melepas player.
- Verifikasi lokal perangkat (v1.3.2, versionCode 6): `PlaybackMemory` menyimpan penanda di
  DataStore `lumentv_playback` pada key `device_verified_channels` sebagai JSON array
  `{channelId, streamUrl, verifiedAt}`. `DeviceVerificationRecorder` hanya memanggil tulis
  setelah 5.000 ms sejak STATE_READY dan hanya bila state masih `isReady` tanpa failure;
  recorder dibatalkan saat stop, error, ganti stream, retry, atau pindah stream. Playback
  langsung tanpa channel id tidak pernah membuat penanda.
- UI penanda lokal: `DeviceBadge` ber-tag `device_badge` (teks "Jalan di perangkat ini",
  warna Lime) tampil sebagai status utama; badge verified/geo tetap dirender di bawahnya.
  `ChannelFilters.apply` menerima `deviceVerified` sehingga channel berpenanda tetap muncul
  di filter Terverifikasi/Indonesia walau probe bilang dead. Urutan lokal-di-depan dipakai
  di section Indonesia, daftar channel (kecuali filter Semua), dan daftar pilihan; home
  memakai `HomeUiState.deviceVerified`, list memakai `ChannelListUiState.deviceVerified`,
  search memakai `SearchUiState.deviceVerified`.
- Penghapusan penanda memakai tombol "Lupakan status perangkat" (`player_forget_verification`,
  singkat "Lupakan" di HP) di baris kedua top bar player, tag
  `forget_device_verification`, jadi terjangkau D-pad tanpa long-press.
- Top bar player v1.3.2: baris tombol Kembali/Favorit/Perkecil di atas, judul channel di
  bawahnya dengan `maxLines = 2` dan ellipsis serta lebar 62% (TV) / 94% (HP), scrim gradien
  `0xE6000000` di belakangnya. Chip kualitas aktif terisi Gold dan satu-satunya elemen
  berteks "Sedang diputar"; tag `player_stream_chip_active` dan `player_stream_chip`, baris
  `player_stream_row` bisa digeser.
- Baris pil Semua/Favorit/Riwayat di hero memakai fade 28 dp di tepi kanan (tag
  `home_actions_fade`) yang hanya tampil saat `ScrollState.canScrollForward` lewat
  `derivedStateOf`, plus spacer 28 dp supaya pil terakhir tidak tertutup fade. Overlay fade
  wajib memakai `matchParentSize`; versi pertama memakai `fillMaxHeight` langsung sehingga
  Box meminta tinggi layar penuh, hero memanjang, dan grid channel terdorong keluar layar
  (test AppFlowTest menggantung di `performScrollToNode`). `AppFlowTest`
  `homeHeroLeavesRoomForTheChannelGrid` sekarang mengunci tinggi hero < 60% dan grid > 20%
  tinggi root.
- Batas waktu test instrumented: `RealStreamPlaybackTest` memakai `@Test(timeout = 60_000)`,
  batas total 45 detik, maksimal 4 channel, dan berhenti setelah satu channel siap serta
  berpenanda; test lain memakai `@Test(timeout)` 90-180 detik. `.github/workflows/emulator.yml`
  memberi step test `timeout-minutes: 30`, skrip runner membungkus
  `connectedDebugAndroidTest` dengan `timeout 1500`, dan logcat dibersihkan sebelum test agar
  artifact menunjukkan test terakhir yang dimulai saat terjadi hang.
- Bukti screenshot bersih: `run-instrumented-tests.sh` menyimpan nilai
  `hide_error_dialogs`/`anr_show_background`, menyetel 1/0 sebelum test, dan memulihkannya lewat
  `trap ... EXIT` (dicatat di `artifacts/display-settings-<device>.log`). `ScreenshotSupport`
  memeriksa `dumpsys window`: dialog "Application Not Responding"/"has stopped" ditutup dengan
  BACK, `CLOSE_SYSTEM_DIALOGS`, lalu ENTER, fokus harus `com.rollinkxx.lumentv` (kecuali
  screenshot PiP 08/09/10 yang memakai `requireAppFocus = false`), maksimal tiga percobaan
  dengan jeda 2 detik; bila tetap kotor, frame disimpan sebagai `<name>-dirty` dan test gagal.
  Log `LumenEvidence` mencatat percobaan dan fokus tiap screenshot. Screenshot launch setelah
  test juga menunggu fokus aplikasi sebelum `screencap`.
- `VideoVisibility` di androidTest mengambil screenshot lalu menyampel 5x5 piksel di
  tengah layar dan gagal bila semuanya hitam pekat, sehingga overlay opaque yang menutupi
  video tertangkap otomatis. Sampel diulang sampai 4 detik karena frame pertama setelah
  rotasi bisa masih hitam; overlay permanen tetap gagal.
- `UiDevice.setOrientationLeft()` membekukan sensor, sehingga activity `SENSOR` justru
  tetap pada orientasi sensor terakhir (run 51665121552 mencatat "Didn't detect rotation").
  Test rotasi karena itu memakai penanda log `LumenRotate`, dan
  `.github/scripts/run-instrumented-tests.sh` mengirim vektor akselerometer nyata lewat
  `adb emu sensor set acceleration 9.81:0:0` (reset ke `0:9.81:0`). Test memastikan
  `accelerometer_rotation=0`, activity tetap `SCREEN_ORIENTATION_SENSOR`, benar-benar
  landscape, dan tidak dibuat ulang.
- Cold start debug di emulator HP (v1.3.0, `am start -W`) berkisar 1.632-2.376 ms pada
  lima run; baseline v1.2.0 tercatat 2950 ms. Buka pertama mengekstrak 997.267 byte gzip
  menjadi cache 6.628.879 byte dalam 50-1.205 ms, lalu baca+parse 2,9-4,5 detik di IO.
  Angka debug dan emulator bervariasi; tidak mewakili APK release ber-R8 di perangkat.
- Screenshot dan laporan test ditulis lewat MediaStore ke `/sdcard/Download/lumentv` lalu
  di-pull ke artifact, sehingga bertahan setelah `connectedAndroidTest` meng-uninstall app.
  `UiAutomation.executeShellCommand` untuk menulis ke `/sdcard/Download` terbukti tidak
  menghasilkan file di runner (direktori tidak ada saat pull). Screenshot mencakup potret,
  landscape (`04-player-landscape`), PiP tombol (`08`), expand (`09`), dan PiP via Home
  (`10`). Skrip runner juga mencatat `pm list features` tiap AVD ke artifact.
- `RealStreamPlaybackTest` memutar 8 channel `health=ok` dengan latensi terendah memakai
  jaringan emulator dan menulis `/sdcard/Download/lumentv/real-stream.json`; lulus bila
  minimal satu channel benar-benar siap. Ini satu-satunya test yang menyentuh internet.
- URL sumber tambahan yang sudah dicek HTTP 200 dan isinya playlist: Free-TV
  `raw.githubusercontent.com/Free-TV/IPTV/master/playlist.m3u8`, Guovin
  `raw.githubusercontent.com/Guovin/iptv-api/gd/output/result.m3u`, iptv-org Indonesia
  `iptv-org.github.io/iptv/countries/id.m3u`, Free-TV Indonesia
  `raw.githubusercontent.com/Free-TV/IPTV/master/playlists/playlist_indonesia.m3u8`, dan
  indoiptv `raw.githubusercontent.com/nonton2020dirumah-gif/indoiptv/main/playlist.m3u`.
  Playlist Free-TV Indonesia duplikat dengan bagian Indonesia playlist penuh, jadi tidak
  menambah URL unik; `stream-health.yml` menerima input `catalog` dan `max-streams`.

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
- `connectedAndroidTest` meng-uninstall aplikasi setelah test. Skrip runner mem-pull
  `/sdcard/Download/lumentv` (screenshot + real-stream.json) sebelum reinstall, lalu mengambil
  screenshot launch dengan `adb exec-out screencap` setelah APK dipasang ulang.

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
- Hasil probe bergantung pada jaringan runner GitHub. Channel `fail` bisa hidup di
  jaringan pengguna dan sebaliknya.
- Sejak 2.2.0 channel tanpa stream ok atau geo dibuang setelah probe (`--drop-dead`), jadi
  toggle Semua tidak lagi memuat channel mati. Channel geo tetap ada dengan label
  "Perlu jaringan Indonesia".
- Manifest mengizinkan cleartext traffic karena banyak stream memakai HTTP.
- Navigasi D-pad belum diuji dengan key event otomatis di TV; yang terbukti hanya fokus
  awal dan slider yang menangani tombol arah saat fokus (unit-level, bukan emulator TV).
