# PantauCCTV Desktop

Versi PC dari aplikasi Android **PantauCCTV** — katalog CCTV publik Indonesia
dengan Beranda personal. Ditulis dengan **Rust + egui**: satu binary native
(±13 MB), tanpa runtime tambahan, ringan.

## v1.26 — Koreksi koordinat Cianjur (audit otomatis)

Paritas Android v1.36: 13 koordinat kamera Cianjur dikoreksi dari hasil
audit koordinat otomatis (alat + laporan di ~/workspace/pantau-cctv-tools/).
Jumlah katalog tidak berubah (2.387 statis) — hanya koordinat yang diganti.

## v1.25 — Perbaikan vonis Offline palsu untuk LL-HLS (Mataram)

Paritas Android v1.35: probe kini menguji segmen non-GAP TERAKHIR (tepi
live), bukan segmen pertama — playlist MediaMTX LL-HLS sering diawali
segmen #EXT-X-GAP ("gap.mp4") yang selalu 404 dari servernya, membuat
kamera sehat divonis Offline. Fallback ke init (#EXT-X-MAP) bila semua
segmen gap. Terverifikasi --check: Mataram ONLINE (Bundaran Tugu Pesawat
& Simpang 4 Sweta), Bandung ONLINE, Karo ONLINE.

## v1.24 — Status instan: cache disk + circuit breaker

Paritas Android v1.34: status probe disimpan persisten di
pantau-cctv-data.json (probe_cache, maks 24 jam) dan langsung ditampilkan
saat aplikasi dibuka; pekerja probe 6 -> 10 thread dengan circuit breaker
per host (5 kegagalan jaringan beruntun -> jeda host 60 dtk, kamera se-host
divonis seketika). Terverifikasi: probe_cache tertulis di data JSON dan
pada peluncuran ulang kartu Beranda langsung berstatus Online dari cache.

## v1.23 — Probe v2: uji sampai segmen pertama

Paritas Android v1.33: pemeriksa status kini meniru langkah pemutar sampai
SEGMEN pertama (master -> varian -> segmen) — kamera yang segmennya mati
tidak lagi tampil Online. Client HTTP menyimpan cookie (cookie_store) agar
gerbang cookieCheck/sesi (mis. Penajam) tidak berputar di redirect. Hasil
probe gagal hanya dipercaya 60 detik (online tetap 5 menit). Verifikasi:
--check lolos rantai penuh untuk Mataram (ONLINE); kegagalan Bandung dari
VM cocok dengan uji curl/ffprobe mentah (host video :3443 tidak menjawab
dari IP pusat data VM).

## v1.22 — Filter jadi tombol (show/hide)

Setara Android v1.32: baris chip pulau/provinsi/kota di Beranda/Jelajah/
Peta disembunyikan di balik satu tombol "Filter +" (tampil/sembunyi saat
dipilih), ringkasan pilihan aktif + tombol Reset di sampingnya. Label
memakai karakter ASCII ("Filter +"/"Filter -") karena glif panah segitiga
tidak tersedia di font bawaan egui (tampil sebagai kotak).

## v1.21 — Hierarki pulau → provinsi → kota + kota-kota baru gelombang 2

Setara Android v1.31: struktur 3 tingkat (chip pulau → provinsi → kota di
Beranda/Jelajah/Peta, persis daftar wilayah dari pengguna), +862 kamera
statis, +21 portal, 2 API dinamis baru (Lamandau, Lebak — total 14 API).
Karanganyar memakai pola Referer portal (ffmpeg/mpv/probe mengirim
Referer https://cctv.karanganyarkab.go.id/). Kepulauan Maluku terbukti
tidak punya CCTV publik resmi pemda (17 daerah diperiksa) — grupnya
tidak menampilkan chip karena kosong. Terverifikasi GUI: drill-down
Sumatera → Sumatera Barat → Bukittinggi/Padang Panjang/Pesisir Selatan,
total katalog 3.467 CCTV setelah dedupe URL.

## Fitur (setara versi Android)

- **Beranda personal**: hanya CCTV yang kamu pin yang tampil, lengkap dengan
  foto pratinjau (diambil via ffmpeg, diperbarui berkala), status online/offline,
  filter cari + chip daerah, dan tombol Kosongkan.
- **Jelajah**: seluruh katalog + cari + filter daerah (chip), pagination,
  tanda 🟢 Online / 🔴 Offline per CCTV (diperiksa otomatis).
- **Nama custom** per CCTV (klik kanan kartu / tombol ✎ di Jelajah).
- **Tambah CCTV sendiri** (stream .m3u8/.mp4, halaman web, gambar/MJPEG).
- **Hapus dari daftar** untuk CCTV katalog (disembunyikan, bisa dipulihkan di
  tab Tambah) dan hapus permanen untuk CCTV tambahan sendiri.
- **Lokasi di Google Maps** per CCTV (koordinat resmi bila tersedia).
- **Putar video** lewat pemutar eksternal:
  1. **mpv** bila terpasang (disarankan — memainkan semua stream termasuk
     LL-HLS Mataram dan HEVC Bali yang berat di Android),
  2. **VLC** bila ada,
  3. fallback **browser** (portal web & player web Mataram; stream mentah
     umumnya tidak terputar di browser).

## Katalog (±750 CCTV)

- **Bandung**: dinamis dari API resmi Pelindung Diskominfo (±436 kamera).
- **Bali**: dinamis dari API Bali Satu Data (±81–91 kamera provinsi) +
  164 ATCS Denpasar + 5 pantai Badung terverifikasi live.
- **Mataram, Lombok**: 28 kamera relay resmi Dishub Kota Mataram.
- **19 portal web resmi** daerah lain (Jakarta, Bekasi, Bogor, Medan,
  Semarang, Yogyakarta, Malang, Palembang, Samarinda, Mojokerto, tol BPJT,
  RTTMC, Korlantas, dll.) — dibuka di browser.

Catatan kejujuran yang sama seperti di Android: kamera yang offline di server
pemerintahnya akan bertanda 🔴 Offline; ATCS Denpasar sempat dalam
pemeliharaan resmi saat dataset diabadikan.

## Menjalankan

### Windows / macOS / Linux dari source

Butuh Rust (https://rustup.rs):

```bash
cargo run --release
```

Binary hasil build ada di `target/release/pantau-cctv-desktop`
(Windows: `pantau-cctv-desktop.exe`) — bisa disalin ke folder mana pun.

### Linux (binary jadi)

Jalankan langsung `./pantau-cctv-desktop`. Untuk foto pratinjau & pemutaran
terbaik, pasang `ffmpeg` dan `mpv` dari manajer paket distro kamu.

## Data pengguna

Pengaturan (pin Beranda, nama custom, CCTV tambahan, daftar terhapus)
disimpan di `pantau-cctv-data.json` **di folder yang sama dengan binary** —
portabel, cukup salin foldernya untuk memindahkan semuanya.

## Pemeriksaan cepat (tanpa GUI)

```bash
pantau-cctv-desktop --check
```

Menampilkan jumlah kamera dari API Bandung & Bali, ketersediaan mpv/VLC/ffmpeg,
dan hasil probe contoh beberapa CCTV.

## Riwayat

- **v1.20 (8 Des 2026)** — Ekspansi pulau (setara Android v1.30): hierarki
  chip pulau → daerah di Beranda/Jelajah/Peta (catalog::region_of);
  +774 kamera statis (Pekanbaru, Batam, Asahan, Bandar Lampung, Kudus,
  Solo [FLV via ffmpeg], Tangerang, Serang, Magelang, Banjar, Salatiga,
  Banyumas, Bima, Jepara, Tasikmalaya, Kediri, Barito Utara, Pontianak,
  Gowa, Jembrana, Ende) dan +7 API dinamis (Banjarmasin, Bukittinggi,
  Gresik, Cirebon, Penajam, Kab. Banjar [cookie sesi + Referer untuk
  ffmpeg/ffplay/mpv/probe], Banggai [MJPEG ZoneMinder + token JWT publik])
  serta +36 portal resmi. Papua: tidak ada CCTV publik resmi pemda
  (kamera Badilag = kamera dalam kantor pengadilan, tidak dimasukkan).
  Probe menerima magic FLV & JPEG (MJPEG) selain #EXTM3U.
- **v1.19 (6 Des 2026)** — Malang ditiru persis seperti browser
  (menindaklanjuti v1.18): pengguna bisa menonton Malang lewat browser,
  jadi gerbang Pemkot melayani IP warga dan hanya menolak IP pusat
  data/VPN; selisihnya adalah cookie sesi publik + Referer resmi yang
  dikirim browser tapi tidak oleh ffmpeg polos. Kini fetch_malang
  menyimpan cookie sesi ke cache net, dan probe, pemutar dalam aplikasi
  (ffmpeg -headers), dinding Beranda, ffplay, dan mpv
  (--http-header-fields) semuanya mengirim Cookie + Referer untuk URL
  Malang — meniru permintaan situs resminya.
- **v1.18 (6 Des 2026)** — Perbaikan CCTV Malang (permintaan pengguna):
  daftar & pola URL Malang terverifikasi tidak berubah (250 kamera aktif
  dari API resmi) — yang rusak adalah gerbang stream Pemkot Malang yang
  sejak akhir Nov 2026 menolak jaringan publik (IP_FORBIDDEN, gateway
  "[Staging]"; situs resminya sendiri pun tidak bisa memutar untuk umum).
  Malang kini diambil DINAMIS saat runtime (cookie sesi publik dari
  halaman sebaran → POST API resmi; snapshot statis jadi cadangan), dan
  pemutar dalam aplikasi menampilkan penjelasan khusus Malang saat stream
  ditolak — begitu Pemkot membuka lagi gerbangnya, kamera langsung jalan
  tanpa pembaruan aplikasi.
- **v1.17 (6 Des 2026)** — ＋ Beranda dari Peta + tutorial (permintaan
  pengguna): bar bawah tab Peta kini punya tombol "＋ Beranda" / "★ Di
  Beranda" untuk CCTV terpilih (selain ▶ Tonton & 🗺 Maps). Tab Tambah
  dilengkapi "📖 Tutorial Tambah CCTV": langkah menambah CCTV publik
  (salin alamat stream .m3u8 dari situs resmi) & CCTV pribadi (kamera
  rumah lewat MJPEG/HLS dari kamera/NVR/aplikasi IP Webcam; catatan
  rtsp:// belum didukung & kehati-hatian akses internet). (Perbaikan bug
  cold start di rilis ini khusus Android v1.27.)
- **v1.16 (6 Des 2026)** — Beranda mode tonton + tab Pengaturan (permintaan
  pengguna): kartu Beranda kini memutar VIDEO LANGSUNG di kartunya untuk
  CCTV HLS (ffmpeg 480×270 @8fps per kartu — net::spawn_live_sized; hanya
  kartu yang terlihat di layar, dibatasi jumlah bersamaan), tanpa tombol
  Tonton — klik kartu = perbesar ke layar penuh dalam aplikasi. CCTV
  non-HLS (Mataram/portal/gambar) tetap pratinjau foto. Tab baru
  ⚙ Pengaturan menampung semua konfigurasi: mode Beranda (Video langsung /
  Foto / Mati), maks video live bersamaan (2/4/6/9/12), kolom Beranda
  (2/3/4), pemutar default (dalam aplikasi / pemutar luar), muat ulang
  katalog, hapus cache ubin peta, pulihkan semua CCTV terhapus, reset
  semua nama custom, kosongkan Beranda, info versi & berkas data.
  Saklar pratinjau foto di Beranda dipindah ke Pengaturan (mode Foto/Mati).
- **v1.15 (5 Des 2026)** — menonton DI DALAM aplikasi (permintaan pengguna):
  klik ▶ Tonton pada CCTV HLS kini memutar langsung di jendela aplikasi —
  ffmpeg mendekode stream ke frame 960×540 @12fps yang ditampilkan sebagai
  tekstur (net::spawn_live), tanpa jendela ffplay/mpv terpisah dan tanpa
  bergantung mpv. Tampilan putar: ◀ Kembali, ⏹ Berhenti, dan ⤢ Putar di
  pemutar luar (jalur lama tetap tersedia di sana). Tanpa suara. Tipe web
  (portal/YouTube Samarinda) & hlsweb (Mataram) tetap dibuka lewat
  browser/pemutar luar seperti sebelumnya. Bila ffmpeg tidak ada, otomatis
  kembali ke pemutar luar.
- **v1.14 (4 Des 2026)** — dua permintaan pengguna: (1) scrollbar horizontal
  pada daftar chip daerah Jelajah/Beranda yang mengganggu dihapus — chip
  kini dibungkus (wrap) ke baris berikutnya; (2) 7 portal kota diganti
  kamera per-titik dari sumber resmi pemkot (portalnya dihapus): dinamis
  Bekasi 24, Yogyakarta 152 + koordinat, Palembang 30 + koordinat,
  Samarinda ±9 (embed YouTube, ID berganti harian — diambil dinamis);
  statis Bogor 129, Semarang 76 + koordinat, Malang 250 + koordinat
  (gateway Malang memblokir IP pusat data; belum terverifikasi dari
  jaringan pengguna). Jakarta/Medan/Mojokerto tetap portal (tak terjangkau
  / API berkredensial situs / situs down). Katalog ±1.496 kamera.
- **v1.13 (4 Des 2026)** — list daerah Jelajah lebih rapi (permintaan
  pengguna; diterapkan juga di Beranda & Peta): chip daerah kini terurut —
  "Semua" di depan, sisanya menurut jumlah kamera terbanyak lalu abjad —
  dan labelnya memuat jumlah kamera, mis. "Bandung (563)", "Semua (833)".
  Sebelumnya urutan mengikuti urutan gabung katalog (acak).
- **v1.12 (4 Des 2026)** — zoom peta mulus (laporan pengguna: zoom in/out
  tidak smooth): zoom kini pecahan dengan animasi peredam eksponensial menuju
  target — roda mouse/tombol +/− hanya mengubah target, tampilan mengejar
  dengan ubin diskalakan dari level bulat terdekat, berjangkar pada titik di
  bawah kursor. Setelah gerakan berhenti, target dirapikan ke level bulat
  terdekat agar ubin kembali tajam.
- **v1.11 (4 Des 2026)** — perbaiki klik titik di tab Peta (laporan pengguna:
  titik tidak bisa dibuka): deteksi klik diganti manual (tekan–lepas ≤9px,
  toleransi titik 16px) karena `clicked()` egui batal oleh gerakan mouse
  kecil; klik 2× pada titik kini langsung memutar CCTV-nya. Titik peta kini
  juga berwarna status probe seperti Android: hijau online, merah offline,
  abu-abu belum dicek (probe dijalankan untuk titik daerah terpilih).
- **v1.10 (4 Des 2026)** — tab baru **🗺 Peta** (permintaan pengguna): peta
  daerah terpilih (chip daerah) dengan titik setiap CCTV berkoordinat; klik
  titik untuk memilih, lalu ▶ Tonton / Maps di bar bawah. Peta digambar native
  egui dari ubin OpenStreetMap (cache disk di folder `pantau-cctv-tiles` di
  samping executable), bisa digeser (drag) & di-zoom (roda mouse / tombol +/−).
  Hanya kamera berkoordinat yang tampil; kamera tanpa koordinat (Denpasar
  statis, Badung, portal) tetap di Jelajah/Beranda.
- **v1.9 (4 Des 2026)** — sumber Bandung Raya ditambah (permintaan pengguna):
  ATCS Dishub Kota Bandung 29 kamera (stream langsung dari ajax resmi
  atcs-dishub.bandung.go.id; 22/29 playlist terverifikasi dari VM), Dishub &
  Diskominfo Kab. Bandung 12 kamera (12/12 live, dashboard resmi
  dishub.bandungkab.go.id/cctv), ATCS Dishub Bandung Barat 58 kamera
  (45/58 terverifikasi; endpoint /get-cctv resmi), + portal web Cimahi
  Smart City. Mataram: TIDAK ada tambahan — situs resmi Dishub Kota Mataram
  saat ini tetap 28 kamera, persis yang sudah ada di aplikasi.
- **v1.8 (4 Des 2026)** — dua keluhan pengguna: (1) pratinjau Beranda terasa
  BERAT (efek samping v1.7: 4 ffmpeg paralel) → pekerja kembali 3, foto hanya
  diambil untuk kartu yang terlihat di layar, dan ada saklar "🖼 Pratinjau:
  Hidup/Mati" di Beranda (tersimpan; mati = mode ringan total). (2) "pemutar
  utama selalu gagal di semua CCTV" → akar masalahnya mpv di PC pengguna
  memang rusak (bukti Tes Koneksi v1.4: mpv keluar tanpa pesan di semua tes
  sementara jaringan lulus semua). Kini aplikasi mengecek kesehatan mpv saat
  start (`mpv --version` di thread latar): bila rusak, header menampilkan
  "ffplay (mpv rusak)" dan setiap klik putar langsung memakai ffplay tanpa
  gagal dulu; kegagalan mpv tanpa output & tanpa log di tengah sesi juga
  menandai mpv rusak. Obat permanennya tetap: pasang ulang mpv.
- **v1.7 (4 Des 2026)** — pratinjau Beranda dipercepat (pengguna: "sangat
  lambat"). Hasil ukur: 1 foto memang ~3 dtk (ffmpeg mengunduh segmen HLS
  live dulu), jadi yang diperbaiki adalah antrean & ukuran kerja: pekerja
  foto 2 → 4 thread, pekerjaan paralel 3 → 6, frame diperkecil ke 320px di
  ffmpeg (dari resolusi penuh), probesize/analyzeduration dibatasi,
  rw_timeout 8 → 6 dtk, siklus segar 45 → 30 dtk.
- **v1.6 (3 Des 2026)** — perbaiki tombol kartu Beranda (▶ Tonton, 📍 Maps,
  ★ Lepas) yang tidak bisa ditekan sejak v1.0: menu konteks klik-kanan yang
  ditempel pada seluruh kartu menaruh lapisan penangkap klik di atas tombol-
  tombolnya. Menu konteks kini hanya pada foto & label nama kartu. Terverifikasi
  dengan klik terprogram (xdotool): Lepas menghilangkan kartu, Tonton membuka
  pemutar.
- **v1.5 (3 Des 2026)** — bukti dari PC pengguna: SEMUA tes jaringan lulus
  (API + 4 stream, playlist valid) tapi uji mpv keluar tanpa pesan apa pun —
  mpv-nya tidak pernah benar-benar jalan (instalasi rusak). Perbaikan:
  (1) Tes Koneksi kini memeriksa kesehatan binary mpv (`mpv --version`) dan
  menyatakan "mpv rusak, pasang ulang" secara eksplisit bila gagal, lengkap
  dengan kode keluar; (2) pemutar cadangan **ffplay** (dari paket ffmpeg)
  dideteksi & dipakai — rantai putar: mpv → mpv tanpa verifikasi TLS →
  ffplay → jendela error berkode keluar.
- **v1.4 (3 Des 2026)** — pesan error mpv tetap kosong di v1.3 karena mpv
  menulis pesan ke **stdout** (yang dibuang aplikasi), bukan stderr. Kini
  stdout+stderr ditangkap dan mpv diberi `--log-file` yang ekornya ditampilkan
  saat gagal. Tes Koneksi kini juga menguji mpv secara langsung (putar 1 frame
  tanpa jendela) dan menampilkan vonis mpv. mpv juga diberi User-Agent browser
  dan proxy dari environment bila ada. Konteks: status CCTV di PC pengguna
  terbaca Online (jaringan & aplikasi sehat) — yang gagal murni pemutarannya.
- **v1.3 (3 Des 2026)** — diagnosis tuntas untuk "semua CCTV gagal": (1) opsi
  `--no-terminal` pada mpv DICABUT — opsi itulah yang membungkam pesan error
  mpv sehingga jendela error v1.2 tampil kosong; (2) pemeriksa status kini
  menyimpan & menampilkan alasan gagal (timeout / gagal terhubung / HTTP xxx)
  di samping label Offline; (3) tombol "🔌 Tes Koneksi" di header menguji API
  Bandung, API Bali, dan stream perwakilan Bandung/Mataram/Badung/Denpasar
  lewat jaringan PC pengguna dan menampilkan hasil persisnya.
- **v1.2 (3 Des 2026)** — perbaiki "pemutar gagal" tanpa keterangan: bila mpv
  gagal membuka stream, aplikasi kini (1) mencoba ulang sekali tanpa verifikasi
  TLS (sertifikat server CCTV pemerintah sering bermasalah rantainya), dan
  (2) bila tetap gagal, menampilkan pesan error ASLI dari pemutar di jendela
  khusus serta menuliskannya ke `pantau-cctv-log.txt` di samping binary.
- **v1.1 (3 Des 2026)** — perbaiki "mpv sudah dipasang tapi CCTV tidak jalan":
  deteksi pemutar kini juga memeriksa lokasi pemasangan umum Windows
  (`C:\Program Files\MPV Player`, `C:\mpv`, folder Scoop, VideoLAN VLC) karena
  winget tidak selalu menambahkan mpv ke PATH; aplikasi mendeteksi ulang
  pemutar tiap 10 detik selama belum ditemukan; dan bila mpv/VLC langsung
  gagal membuka stream, aplikasi kini memberi tahu (sebelumnya diam saja).
- **v1.0 (3 Des 2026)** — rilis pertama: port penuh fitur inti Android v1.18
  (Beranda/Jelajah/Tambah, status online/offline, Maps, nama custom,
  sembunyi/pulihkan) ke Rust + egui; pemutaran via mpv/VLC/browser;
  pratinjau foto via ffmpeg.
