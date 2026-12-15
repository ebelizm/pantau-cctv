# PantauCCTV — Aplikasi Android CCTV Publik

Aplikasi Android untuk menonton CCTV publik per daerah, dengan organisasi personal:
kamu yang menentukan CCTV mana yang tampil di halaman pertama (Beranda), lengkap dengan nama custom.

## v1.36 — Audit koordinat peta otomatis + koreksi Cianjur

Menjawab "beberapa titik di peta tidak akurat": dibuat alat audit
otomatis (~/workspace/pantau-cctv-tools/audit_koordinat.py) yang memeriksa
1.266 kamera berkoordinat — deteksi koordinat 0,0, klaster titik-sama
(>=3 kamera di titik identik), dan pencilan. Akar masalah terbukti di
sumber: API resmi Dishub Cianjur memberi 1 titik yang sama (di ruas
Cipanas-Bogor) untuk 13 kamera berbeda. Koreksi otomatis via geocode nama
(OpenStreetMap) dengan penjaga ketat (tolak centroid kota, tolak hasil
yang tidak lebih dekat ke pusat daerah, token nama wajib berkaitan):
13 kamera Cianjur dikoreksi (Alun-Alun, Pasirhayam x2, Arwinda, Islam
Kreatif, Pramuka x2, Bojong x2, Nagrak, Siliwangi, Hidayatullah, SPBU
BLK); 19 usulan meragukan ditolak dan titiknya dibiarkan seperti sumber.
Laporan: pantau-cctv-tools/laporan_audit_koordinat.md.

## v1.35 — Perbaikan vonis Offline palsu untuk LL-HLS (Mataram)

Pengguna menunjukkan Beranda: kamera Mataram memutar LIVE tapi berstatus
Offline. Terbukti dari servernya: playlist MediaMTX LL-HLS sering diawali
segmen #EXT-X-GAP ("gap.mp4") yang tidak pernah disajikan server (selalu
404), dan probe v2 menguji segmen PERTAMA. Probe kini menguji segmen
non-GAP TERAKHIR (tepi live, yang diambil pemutar), fallback ke init
(#EXT-X-MAP) bila semua segmen gap. Satu probe dipakai Beranda/Jelajah/
Peta — ketiganya terperbaiki. Desktop v1.25 --check: Mataram ONLINE lagi.

## v1.34 — Status instan: cache disk + circuit breaker

Menjawab keluhan "menunggu status di Jelajah/Peta lama": penyebabnya cache
status hanya di memori (setiap buka aplikasi mulai dari nol), probe v2 yang
berat (3 permintaan/kamera) hanya 8 serentak, dan host mati membakar
timeout beruntun untuk ratusan kamera se-host.

- **Cache status persisten** (SharedPreferences "pantau_status", maks 24
  jam): status terakhir langsung ditampilkan saat kartu/titik peta muncul;
  penyegaran berjalan di latar (online >5 mnt, offline >60 dtk).
- **Circuit breaker per host**: probeOnline kini membedakan gagal jaringan
  (-1) vs server menjawab (0). 5 gagal jaringan beruntun ke host yang sama
  -> host dijeda 60 dtk, kamera se-host langsung divonis tanpa timeout.
- **Pool probe 8 -> 20 thread.**

## v1.33 — Probe v2: status mengikuti kemampuan putar

Diagnosis keluhan "Online tapi tidak terbuka" & "Offline padahal terbuka":
probe lama hanya memeriksa playlist master (200 + #EXTM3U) sehingga kamera
bersegmen mati tampil Online; dan probe tidak mengikuti redirect lintas
protokol (http->https) serta tidak menyimpan cookie, sehingga kamera
ber-redirect/cookieCheck (mis. Penajam: 302 -> ?cookieCheck=1) tampil
Offline padahal terbuka. Perbaikan:

- Probe meniru pemutar: redirect diikuti manual maks 7 lompatan termasuk
  lintas protokol; CookieManager bersama menyimpan cookie; untuk HLS probe
  turun master -> varian -> menguji SEGMEN pertama (playlist kosong /
  segmen mati = Offline). Timeout diperpanjang (sambung 6 dtk, baca 8 dtk).
- Hasil gagal hanya dipercaya 60 detik (hasil online tetap 5 menit).
- Fallback codec: bila VideoView gagal total (tersering stream HEVC yang
  tidak didukung MediaPlayer), PlayerActivity otomatis beralih sekali ke
  pemutar web (hls.js) sebelum menampilkan error.

## v1.32 — Filter jadi tombol (show/hide)
- Permintaan pengguna (9 Des 2026): tiga baris chip kategori terlalu
  memakan layar. Kini di Beranda/Jelajah/Peta hanya ada satu tombol
  "Filter +" — baris pulau/provinsi/kota tampil saat tombol dipilih dan
  sembunyi lagi saat dipilih ulang ("Filter -"). Pilihan aktif diringkas
  kecil di samping tombol (mis. "Sumatera > Sumatera Barat") dengan
  tombol Reset untuk mengatur ulang. Default: tersembunyi.

## v1.31 — Hierarki pulau → provinsi → kota + kota-kota baru gelombang 2
- Struktur wilayah kini PERSIS daftar pengguna (8 Des 2026): 3 tingkat —
  chip PULAU → chip PROVINSI → chip kota di Beranda/Jelajah/Peta
  (Catalog.provinceOf; ejaan "Sumatera"; Bali digabung "Bali & Nusa
  Tenggara"; Kepulauan Maluku ditambahkan sebagai grup). Provinsi/kota
  tanpa kamera tidak menampilkan chip kosong.
- Riset lanjutan: 5 tim memeriksa ±245 kabupaten/kota yang belum diteliti
  + seluruh Kepulauan Maluku. Hasil: +862 kamera statis, +21 portal,
  2 API dinamis baru (Lamandau 17 — API Diskominfo; Lebak 15 — API publik
  Diskominfo, menggantikan snapshot statisnya yang URL-nya rusak).
  Katalog total ±3.700 (GUI Desktop terverifikasi 3.467 setelah dedupe).
- STATIS baru: Demak 141, Cianjur 70, Kab. Kediri 62, Indramayu 55,
  Balangan 51 (HEVC), Bangkalan 47, Paser 38, Karanganyar 31 (hlsweb —
  whitelist Referer portal, pola Salatiga; WebPlayer di origin portal +
  Referer pada probe), Kebumen 30 (web/WebRTC), Kab. Bogor 30,
  Kab. Purworejo 29, Rembang 29 (web/YouTube), Magetan 28, Kuningan 28,
  Aceh Tengah 28 (web/WebRTC), Temanggung 27, Sumedang 24, Ciamis 20,
  Kab. Magelang 20 (web/YouTube), Padang Panjang 15, Tanah Bumbu 14,
  Pesisir Selatan 9, Kab. Tasikmalaya 8, Sigi 6 (pemantau sungai,
  offline di sumber), Bengkalis 5 (web/YouTube), Kepulauan Meranti 2
  (offline di sumber).
- PORTAL baru (21): Karo, Belitung, Pringsewu, Ogan Komering Ulu,
  Kab. Serang, Garut, Pangandaran, Kab. Sukabumi, Wonosobo, Kendal,
  Grobogan, Blora, Wonogiri, Boyolali, Klaten, Brebes, Pemalang,
  Kab. Pasuruan, Mempawah, Kayong Utara, Kutai Timur. Langsa & Muara
  Enim DIBUANG dari daftar portal: portalnya login-gated.
- MALUKU: 17 daerah diperiksa — TIDAK ADA CCTV publik resmi pemda sama
  sekali (Ambon hanya command center internal; sisanya nihil). Yang
  beredar di agregator = kamera indoor Pengadilan Agama (Badilag) —
  dikecualikan seperti Papua. Maka chip Maluku tidak tampil (kosong).
- Provinsi yang kini terisi berkat gelombang 2: Kepulauan Bangka
  Belitung (portal Belitung), Kalimantan Tengah bertambah Lamandau,
  Sulawesi Tengah bertambah Sigi.

## v1.30 — Ekspansi pulau: hierarki pulau → daerah + ±1.150 kamera baru
- Permintaan pengguna: lokasi untuk tiap pulau (Sumatra, Jawa, Kalimantan,
  Sulawesi, Bali, Nusa Tenggara, Irian Jaya) yang terbagi per daerah/kota.
  Riset 6 tim paralel atas sumber RESMI pemda (8 Des 2026, dataset di
  ~/workspace/research-cctv-2026-12/). Hasil: +774 kamera statis, +290
  dinamis, +36 portal. Katalog total ±2.600.
- UI: chip PULAU di atas chip daerah di Beranda/Jelajah/Peta (Semua Pulau,
  Sumatra, Jawa, Kalimantan, Sulawesi, Bali, Nusa Tenggara, Nasional) —
  memilih pulau menyaring daftar daerah & kamera (Catalog.regionOf).
- DINAMIS baru: Banjarmasin 26 (API Dishub), Bukittinggi 47, Gresik 94,
  Cirebon 23, Penajam Paser Utara 11 (API Diskominfo), Kab. Banjar 67
  (hlsweb + sesi portal — PortalSession, pola Malang), Banggai 73 (MJPEG
  ZoneMinder; token JWT publik dari endpoint anonim portal, cache 90 mnt).
- STATIS baru: Pekanbaru 70, Batam 28, Asahan 23, Bandar Lampung 117
  (embed web Polresta), Kudus 112, Solo 99 (HTTP-FLV — flv.js ditanam di
  APK, WebPlayer memilih flv.js untuk URL .flv), Tangerang 24+1, Serang 50,
  Magelang 45, Banjar 37, Salatiga 36 (hlsweb; restreamer menuntut Referer
  portal — pemutar dimuat di origin portal), Banyumas 32, Bima 26, Jepara
  23, Tasikmalaya 20, Kediri 17, Barito Utara 4, Pontianak 4 (YouTube),
  Gowa 2, Jembrana 2, Ende 2.
- PORTAL baru (36): Banda Aceh, Padang, Pematangsiantar, Solok, Jambi,
  Lubuklinggau, Banyuasin, Bengkulu, Depok, Kab. Cirebon, Kab. Tangerang,
  Pekalongan, Cilacap, Pati, Tuban, Pasuruan, Bojonegoro, Madiun,
  Banyuwangi, Bondowoso, Situbondo, Tulungagung, Nganjuk, Jombang,
  Sukoharjo, Balikpapan, Bontang, Banjarbaru, Kotabaru, Tabalong, Hulu
  Sungai Selatan, Singkawang, Pangkalan Bun, Makassar (live YouTube),
  Kendari (live YouTube), Buleleng (Mata Singa).
- PAPUA: TIDAK ditemukan CCTV publik resmi pemda sama sekali (semua
  portal cctv.*.go.id mati/nihil). Satu-satunya sumber publik resmi adalah
  kamera kantor Pengadilan Agama (Badilag MA) — kamera DALAM kantor, bukan
  CCTV jalan/publik, jadi SENGAJA tidak dimasukkan (konsisten dengan
  perlakuan yang sama di riset Bali/NT).
- Probe: menerima magic FLV (Solo) selain #EXTM3U; header sesi/Referer
  untuk Banjar & Salatiga.

## v1.29 — CCTV Malang ditiru persis seperti browser (menindaklanjuti v1.28)
- Pengguna melaporkan bisa menonton Malang lewat browser di situs resmi —
  jadi gerbang Pemkot TIDAK memblokir semua IP: IP warga (ISP Indonesia)
  dilayani, yang ditolak adalah IP pusat data/VPN (termasuk IP uji kami).
  Selisihnya: browser mengirim cookie sesi publik + Referer halaman resmi,
  pemutar bawaan (VideoView) tidak mengirim keduanya → ditolak 403.
- Malang kini tipe "hlsweb": diputar lewat pemutar web (hls.js) yang
  meniru browser persis — kelas baru MalangSession mengambil cookie sesi
  publik dari /sebaran-cctv (dipasang server untuk semua pengunjung),
  menanamnya ke CookieManager, dan halaman pemutar dimuat pada URL halaman
  resmi itu sendiri (WebPlayer.pageUrlFor; PlayerClient menyajikan pemutar
  kita untuk path /sebaran-cctv di host Malang) sehingga Referer & cookie
  semua permintaan stream identik dengan situs aslinya.
- Probe status Malang kini juga mengirim cookie sesi + Referer, jadi
  titik online/offline-nya akurat (tidak lagi selalu merah).
- Catatan jujur: dari jaringan uji kami (IP pusat data) gerbang tetap
  menolak, jadi putaran final hanya bisa dibuktikan di perangkat pengguna.

## v1.28 — Perbaikan CCTV Malang (permintaan pengguna)
- Temuan: daftar kamera & pola URL Malang TIDAK berubah (terverifikasi dari
  API resmi: 250 kamera, semua aktif) — yang rusak adalah gerbang stream
  Pemkot Malang: sejak akhir Nov 2026 ia menolak jaringan publik
  (IP_FORBIDDEN, gateway "[Staging]"); situs resminya sendiri pun tidak
  bisa memutar untuk umum (banyak laporan warga Malang). Tidak ada jalur
  resmi alternatif; cookie/Referer/UA tidak memengaruhi penolakan IP ini.
- Malang kini DINAMIS seperti Bekasi/Jogja/dll: daftar diambil saat runtime
  dari API resmi (GET /sebaran-cctv mengambil cookie sesi publik yang
  dipasang server untuk semua pengunjung → POST /api/v2/get-cameras),
  cache 6 jam. Snapshot statis tetap menjadi cadangan bila pengambilan
  gagal. Begitu Pemkot membuka lagi gerbangnya, kamera langsung jalan
  tanpa perlu pembaruan aplikasi.
- PlayerActivity: pesan error khusus Malang menjelaskan pembatasan ini apa
  adanya (bukan lagi "kamera mungkin offline").

## v1.27 — ＋ Beranda dari Peta, tutorial tambah CCTV, perbaikan bug cold start
- Peta: popup titik CCTV kini punya tombol kedua "＋ Tambahkan ke Beranda"
  (berubah jadi "★ Di Beranda — ketuk untuk melepas" bila sudah ter-pin);
  MapBridge.pin + JS setPin memperbarui label popup tanpa memuat ulang peta.
- Tab Tambah: bagian "📖 Tutorial Tambah CCTV" — langkah menambah CCTV
  publik (salin alamat stream .m3u8 dari situs resmi) & CCTV pribadi
  (kamera rumah: MJPEG/HLS dari kamera/NVR/aplikasi IP Webcam, catatan
  rtsp:// belum didukung & kehati-hatian akses internet).
- Perbaikan bug "CCTV tidak bisa dibuka saat aplikasi pertama kali dibuka
  (harus buka aplikasi 2 kali)":
  - Akar utama: pemutar pratinjau Beranda hanya di-pause saat aktivitas
    berpindah, tetap memegang codec & koneksi stream sehingga pemutar
    layar penuh gagal menyiapkan diri. Kini onPause MELEPAS TOTAL semua
    pemutar pratinjau (stopPlayback/destroy); Beranda dibangun ulang di
    onResume.
  - VideoView kartu Beranda kini mencoba ulang otomatis saat persiapan
    gagal (maks 3x, jeda 2 dtk) — sebelumnya error ditelan dan kartu mati
    hitam sampai aplikasi dibuka lagi.
  - PlayerActivity: pengawas persiapan HLS baru — bila onPrepared TIDAK
    terpanggil dalam 15 detik (persiapan menggantung tanpa error), putar
    ulang otomatis; kuota coba ulang jalur error dinaikkan 2 → 3 dan
    berbagi kuota dengan pengawas.

## v1.26 — Navigasi bawah gaya pil (permintaan pengguna, dari gambar referensi)
- Navigasi bawah dirapikan seperti referensi: bar pil melayang (membulat,
  margin dari tepi layar) dengan ikon garis modern yang digambar sendiri
  (NavIconView — rumah, kompas, peta lipat, tambah, slider pengaturan;
  tanpa emoji).
- Judul menu hide/show: hanya tab aktif yang menampilkan judul di samping
  ikonnya, di dalam pil berwarna pastel khas tiap tab (Beranda mint,
  Jelajah biru lembut, Peta kuning lembut, Tambah ungu lembut, Atur merah
  muda; ikon+teks gelap). Tab tidak aktif hanya ikon abu-abu.
- Judul tab yang baru aktif muncul dengan animasi melebar ±200 ms.
- Urutan bar: Beranda, Jelajah, Peta, Tambah, Atur.

## v1.25 — Beranda mode tonton + tab Pengaturan (permintaan pengguna)
- Beranda ditegaskan sebagai mode tonton: CCTV memutar langsung di
  kartunya, ketuk kartu = memperbesar (layar penuh) — memang sudah begitu
  untuk HLS/web, kini dilengkapi pengaturannya.
- Tab baru ⚙ Atur (Pengaturan) — semua konfigurasi aplikasi di satu tempat:
  - Pratinjau Beranda: "Video langsung" / "Hemat data" (mode hemat: kartu
    tidak memutar apa pun, hemat data & baterai; ketuk kartu tetap memutar
    layar penuh).
  - Kolom Beranda: 2 / 3.
  - Pratinjau web bersamaan khusus Mataram: 2 / 4 / 6 / 10 (sebelumnya
    tetap 6).
  - Katalog: segarkan sekarang (paksa ambil ulang) + hapus cache katalog.
  - Data: kosongkan Beranda, pulihkan semua CCTV terhapus, reset semua
    nama custom, hapus semua CCTV tambahan — masing-masing dengan hitungan
    & konfirmasi.
  - Tentang: versi + jumlah CCTV katalog.
- Navigasi bawah kini 5 tombol (Beranda, Jelajah, Peta, Tambah, Atur).

## v1.24 — Kota lain jadi kamera per-titik (permintaan pengguna)
- 7 portal kota diganti kamera asli per-titik dari sumber resmi pemkot
  (riset & verifikasi 4 Des 2026), portalnya dihapus dari daftar:
  - **Dinamis** (diambil saat aplikasi jalan, cache 6 jam — pola Bandung):
    Bekasi 24 (API bekasikota.go.id/api/cctv), Yogyakarta 152 + koordinat
    (API cctv.jogjakota.go.id/home/getdata, header ajax standar situsnya),
    Palembang 30 + koordinat (API cctv.palembang.go.id/api/cctv, stream
    /api/cctv/<id>/playback/index.m3u8; 15/30 playlist live saat diuji,
    sisanya mati di server asal), Samarinda ±9 (API
    samarindakota.go.id/api/cctv/streams — embed YouTube yang ID-nya
    berganti tiap hari, wajib User-Agent browser; tipe web).
  - **Statis** (snapshot resmi 4 Des 2026): Bogor 129 (BSW Diskominfo,
    Restreamer HLS; ±15/20 sampel live), Semarang 76 + koordinat (Pantau
    Semar), Malang 250 + koordinat (Diskominfo; gateway stream memblokir
    IP pusat data — 403 IP_FORBIDDEN dari VM uji, putar dari jaringan
    pengguna belum terverifikasi).
- Tetap portal (sumber resmi tak bisa dipakai): Jakarta (portal tak
  terjangkau dari jaringan pengujian), Medan (API butuh kredensial
  tertanam milik situs — tidak dipakai), Mojokerto (portal resmi sedang
  down, Cloudflare 522).
- Katalog total kini ±1.496 kamera. Parser dinamis generik:
  Catalog.parseDyn + MainActivity.fetchDyn + Store.dynCache (cache 6 jam).

## v1.23 — List daerah Jelajah lebih rapi (permintaan pengguna)
- Chip daerah di Jelajah (dan sekalian Beranda & Peta, agar konsisten) kini
  terurut: "Semua" di depan, sisanya menurut jumlah kamera terbanyak lalu
  abjad — sebelumnya urutan acak mengikuti urutan gabung katalog. Label chip
  kini memuat jumlah kameranya, mis. "Bandung (563)", "Semua (833)".
  `Ui.chipRow` menerima pasangan {kunci, label}; pengurutan di
  `MainActivity.areaChips`.

## v1.22 — Perapihan tampilan 4 tab (permintaan pengguna)
- Konsistensi visual Beranda/Jelajah/Peta/Tambah tanpa mengubah fungsi:
  padding halaman seragam (sisi 14dp, atas 10dp, bawah 16dp), judul bagian
  seragam 16sp, radius tombol seragam 10dp, garis pemisah tipis di bawah
  header & di atas navigasi, tombol navigasi min. 42dp.
- Komponen bersama baru di `Ui.java`: `pagePad`, `sectionTitle`, `input`
  (kolom cari & formulir satu gaya, teks 14sp), `chipRow` (baris chip daerah
  yang tadinya ditulis 3× di tiap tab), `divider`, `gapTop` (jarak 2dp antar
  baris nama/meta/status di kartu Beranda, baris Jelajah & baris Terhapus).

## v1.21 — Warna status di Peta (permintaan pengguna)
- Titik CCTV di tab Peta kini berwarna sesuai status probe: **hijau = online,
  merah = offline, abu-abu = belum dicek**. Status memakai cache probe yang
  sama dengan Jelajah/Beranda (segar 5 menit); membuka tab Peta memicu probe
  untuk titik daerah terpilih dan warna titik diperbarui langsung begitu hasil
  probe tiba (JavaScript `setStatus`).

## v1.20 — Menu Peta (permintaan pengguna)
- Tab baru **🗺 Peta**: peta daerah terpilih (chip daerah di atas) dengan titik
  setiap CCTV berkoordinat; ketuk titik → popup nama + tombol ▶ Tonton membuka
  pemutar seperti biasa.
- Peta memakai Leaflet 1.9.4 yang DITANAM di APK (assets/leaflet.js + leaflet.css,
  disajikan via shouldInterceptRequest) + tile OpenStreetMap (perlu internet).
- Hanya kamera berkoordinat yang tampil di peta (Bandung Pelindung/ATCS, Kab.
  Bandung, Bandung Barat, Mataram, Bali API). Kamera tanpa koordinat di katalog
  (Denpasar statis, Badung, portal web) tetap ada di Jelajah/Beranda seperti biasa.

## v1.19 — Sumber Bandung Raya ditambah (permintaan pengguna)
- **ATCS Dishub Kota Bandung: +29 kamera** — stream HLS langsung dari endpoint ajax
  resmi atcs-dishub.bandung.go.id (lokasi + cctv-list + cctv-info); 22/29 playlist
  terverifikasi membalas dari VM saat diambil (4 Des 2026), sisanya ditandai probe di aplikasi.
- **Kab. Bandung: +12 kamera** — data resmi dashboard dishub.bandungkab.go.id/cctv
  (Dishub 7 + Diskominfo x Baraya 5, wilayah Soreang & sekitarnya); 12/12 live terverifikasi.
- **Bandung Barat: +58 kamera** — ATCS Dishub KBB, endpoint /get-cctv resmi
  atcs.bandungbaratkab.go.id, stream HLS via urbanaccess.net; 45/58 terverifikasi dari VM.
- **Portal web Cimahi** (Smart City) ditambahkan ke daftar portal.
- **Mataram: tidak ada tambahan** — situs resmi Dishub Kota Mataram saat ini tetap
  28 kamera, persis yang sudah ada di aplikasi (dicek ulang 4 Des 2026).

## v1.18 — Perbaiki bug "harus membuka 2 kali agar CCTV terbuka"
- **Pola laporan pengguna**: percobaan membuka pertama gagal, percobaan kedua jalan.
  Akar masalahnya: semua jalur putar menyerah pada kegagalan pertama —
  1. Video (HLS): error MediaPlayer pertama langsung memunculkan pesan error, tanpa
     coba lagi; dan `start()` tidak dipanggil di onPrepared. Kini: error → coba
     ulang otomatis maks 2x (jeda 1,5 dtk, setVideoURI ulang), `mp.start()` eksplisit
     di onPrepared; pesan error hanya bila semua percobaan gagal.
  2. Pemutar web (Mataram): pengawas v1.13 tidak pernah memuat ulang halaman yang
     muatannya macet sebelum selesai (agar tidak mengulang kelaparan muat v1.12) —
     muatan pertama yang macet tidak pernah pulih sendiri. Kini halaman yang tidak
     selesai dalam 40 detik dianggap macet dan dimuat ulang (maks 2x); aset pemutar
     sudah lokal jadi halaman sehat selesai dalam hitungan detik.
  3. Portal web: error muatan pertama pada frame utama → muat ulang sekali otomatis
     sebelum pesan error ditampilkan.

## v1.17 — Zoom bisa digeser (cubit + seret) & tanda online/offline
- **Zoom tidak bisa digeser (laporan pengguna)**: dua penyebab ditangani sekaligus —
  (1) listener lama melepas ACTION_DOWN sehingga aliran gestur diambil alih sebelum
  seretan sempat diproses; kini listener memegang gestur sejak awal saat zoom aktif;
  (2) zoom bawaan WebView ikut aktif untuk pemutar video dan berebut gestur (halaman
  video memang tidak bisa digeser oleh zoom bawaan) — kini zoom bawaan HANYA untuk
  portal web. Ditambah **cubit (pinch) untuk zoom** di video & pemutar web, berbagi
  skala yang sama dengan tombol +/−.
- **Tanda online/offline**: setiap CCTV kini diperiksa di latar (maks 8 serentak,
  timeout 4–5 dtk, cache 5 menit) — stream HLS harus menjawab 200 dengan playlist
  valid (#EXTM3U), portal/gambar cukup 200. Label "🟢 Online" / "🔴 Offline" /
  "⚪ Memeriksa…" tampil di baris Jelajah dan kartu Beranda, diperbarui langsung
  begitu hasil probe tiba. Hanya CCTV yang sedang ditampilkan yang diperiksa.

## v1.16 — Rapikan tombol pemutar & zoom tidak lagi menutupi tombol
- **Kabar baik terkonfirmasi dari screenshot pengguna**: CCTV Mataram (Bundaran Tugu
  Pesawat) BERHASIL memutar di aplikasi ("▶ Sedang memutar", zoom 3,4× aktif) —
  perbaikan v1.13 (hls.js tertanam) terbukti bekerja di HP pengguna. Saga pemutar
  Mataram SELESAI.
- **Masalah v1.15**: video yang di-zoom meluber keluar slot layout-nya dan menutupi
  baris tombol zoom (tombol terhalang, sulit ditekan).
- **Perbaikan tata letak pemutar**:
  1. Area video kini di dalam wadah "panggung" (FrameLayout, clipChildren) — luberan
     zoom terpotong di batas area video.
  2. Semua kontrol dipindah ke BAWAH video: baris aksi (🌐 Browser + 📍 Maps sebaris)
     lalu baris zoom (− / ⟲ skala / +). Karena digambar setelah video, tombol selalu
     di atas dan selalu bisa ditekan, bagaimanapun zoom-nya.

## v1.15 — Zoom in / zoom out di setiap CCTV (permintaan pengguna)
- Pemutar layar penuh kini punya baris kontrol zoom untuk SEMUA tipe CCTV:
  tombol "－ Zoom", "⟲ 1×" (reset; labelnya menampilkan skala saat ini), "＋ Zoom".
- Video (HLS) & pemutar web (Mataram/gambar): diperbesar bertahap ×1,5 sampai ±4,5×
  dengan transform tampilan; saat diperbesar, seret satu jari untuk menggeser area
  yang dilihat (geser dibatasi tepi tampilan); reset mengembalikan 1× & posisi tengah.
- Portal web: memakai zoom bawaan WebView (tombol +/− memanggil zoomIn/zoomOut,
  reset memuat ulang halaman).

## v1.14 — Opsi menambah & menghapus source CCTV (permintaan pengguna)
- **Hapus kini tersedia untuk SEMUA CCTV** dari menu tekan-lama ("🗑 Hapus dari
  daftar"), bukan hanya CCTV custom. CCTV katalog disembunyikan dari daftar
  (tersimpan di `hidden_urls`, otomatis lepas dari Beranda, hilang dari Jelajah &
  chip daerah) karena datanya berasal dari server pemerintah — tidak bisa dihapus
  dari sumbernya. CCTV custom tetap dihapus permanen seperti sebelumnya.
- **Pulihkan**: tab Tambah kini punya bagian "Terhapus (N)" berisi CCTV katalog yang
  disembunyikan, masing-masing dengan tombol "↩ Pulihkan".
- Menambah source tetap lewat formulir tab Tambah (nama, daerah, URL, jenis sumber).

## Perbaikan v1.13 — Layar putih: halaman pemutar tidak pernah selesai dimuat
- **Bukti dari screenshot pengguna (v1.12)**: area WebView PUTIH polos (halaman saya
  latarnya hitam — berarti halaman tidak pernah ter-render), bridge tidak pernah
  memanggil, trafik hanya ±7 KB/s, pengawas sudah reload 2x. Diagnosis: halaman
  pemutar tidak pernah SELESAI dimuat — hls.min.js (512 KB) harus diunduh dari relay
  di koneksi lambat, sementara v1.12 justru mematikan cache (LOAD_NO_CACHE +
  clearCache tiap start) dan pengawas memuat ulang tiap 15 detik → kelaparan muat
  permanen. Header server terverifikasi sehat: playlist media `no-cache`, master
  `max-age=30`, hls.min.js `max-age=3600` — teori playlist basi di cache gugur.
- **Perbaikan**:
  1. **hls.min.js DITANAM di APK** (`assets/hls.min.js`, berkas resmi dari relay,
     512 KB) dan disajikan oleh `PlayerClient` lewat intercept — pemutar langsung
     jalan, nol unduhan library. APK naik jadi ±560 KB.
  2. clearCache cold-start & LOAD_NO_CACHE **dicabut** (kontraproduktif).
  3. Pengawas layar penuh hanya memuat ulang bila halaman SUDAH selesai dimuat tapi
     video belum jalan (cek 20 dtk, maks 2x); halaman yang masih dimuat tidak
     diganggu, hanya diberi status "koneksi lambat". Pengawas kartu diperlonggar
     jadi 35 dtk.

## Perbaikan v1.12 — Mataram selalu mati setelah aplikasi di-close & dibuka lagi
- **Pola laporan pengguna**: CCTV Mataram bisa jalan dalam sesi aplikasi, tapi setelah
  aplikasi ditutup dan dibuka kembali selalu tidak terbuka. Tersangka utama: playlist
  LL-HLS basi yang tersimpan di cache disk WebView (playlist live berubah tiap detik;
  salinan cache = segmen mati) + pemuatan pertama saat cold start yang gagal tanpa
  percobaan ulang.
- **Perbaikan bertumpuk**:
  1. Cache WebView dibersihkan sekali setiap cold start (di `MainActivity.onCreate`).
  2. Semua WebView pemutar `hlsweb` (kartu Beranda & layar penuh) memakai
     `LOAD_NO_CACHE` — playlist selalu diambil segar dari relay.
  3. **Pengawas muat-ulang**: kartu pratinjau dan layar penuh kini memuat ulang
     WebView-nya otomatis bila video belum berjalan (kartu: cek 20 detik, layar
     penuh: 15 detik, masing-masing maks 2x), dengan status tampil di layar penuh.

## v1.11 — UI minimalis (permintaan pengguna)
- **Semua teks deskripsi dihapus**: subtitle header, paragraf penjelasan di Beranda,
  petunjuk format & catatan kelola di tab Tambah, baris status katalog di Jelajah,
  pesan dialog dipersingkat, teks error dipersingkat. Yang tersisa hanya label
  fungsional (judul, nama kamera, hitungan, status singkat, placeholder pendek).
- **Semua tombol minimalis**: gaya terpusat di `Ui.button` — padding 10×5dp, teks
  12,5sp, radius 8dp, tinggi minimum bawaan dimatikan. Berlaku untuk navigasi, chip,
  pin Beranda, Kosongkan, tombol pemutar, dsb.

## Fitur v1.10 — Link lokasi Google Maps per CCTV
- Setiap CCTV kini punya aksi **"📍 Lokasi di Google Maps"**: di menu tekan-lama (Beranda &
  Jelajah) dan sebagai tombol di layar pemutar. Membuka aplikasi Google Maps lewat URL
  universal Maps (`google.com/maps/search/?api=1&query=…`).
- **Koordinat presisi** tersedia untuk: Bandung (API Pelindung menyediakan lat/lng per
  kamera — kini disimpan saat parsing, termasuk 6 kamera contoh), Bali provinsi (API Bali
  Satu Data menyediakan lat/lng — kini disimpan), Mataram (koordinat per simpang dari data
  resmi cctv.mataramkota.go.id, diambil 2 Des 2026; kamera multi-channel berbagi titik
  simpangnya).
- Kamera tanpa koordinat (Denpasar statis, portal web, CCTV custom) tetap bisa dibuka di
  Maps lewat **pencarian nama + daerah** sebagai cadangan.

## v1.9 — Diagnostik pemutar + jalan pintas browser (menindaklanjuti v1.8)
- Screenshot pengguna v1.8: layar penuh satu kamera pun tetap gelap & loading terus —
  jadi bukan cuma soal berebut koneksi. Agar putaran berikutnya berbasis data, bukan
  tebakan, pemutar `hlsweb` kini **melaporkan statusnya ke aplikasi** lewat bridge:
  baris status kecil di bawah judul menampilkan laporan dari dalam halaman pemutar
  (dukungan MSE, hls.js termuat/tidak, playlist termuat, detail error fatal, status
  "▶ Sedang memutar") — tetap terbaca walau area video gelap.
- **Fallback hls.js CDN**: bila `hls.min.js` dari relay gagal dimuat, halaman otomatis
  mencoba hls.js dari jsDelivr lalu memulai ulang.
- **Tombol "🌐 Buka di Browser"** di pemutar hlsweb: membuka halaman player resmi
  kamera tsb di browser HP (yang terbukti bisa memutar) — jalan pasti untuk menonton
  sambil diagnosis berjalan.

## Perbaikan v1.8 — Beranda 28 kartu Mataram macet di "Memuat video…"
- **Bukti dari screenshot pengguna (v1.7)**: semua 28 kartu Mataram di Beranda berhenti di
  "Memuat video…" dengan lalu lintas data ±0 — halaman pemutar termuat tapi playlist tidak
  pernah selesai diunduh. Dua penyebab yang ditangani:
  1. **Origin halaman**: halaman yang dimuat via `loadDataWithBaseURL` bisa ber-origin buram
     sehingga permintaan playlist dari hls.js tertahan. Sekarang halaman pemutar disajikan
     lewat `shouldInterceptRequest` dari URL semu `<relay>/<slug>/pantau-player.html` —
     origin halaman benar-benar origin relay, persis seperti situs resmi.
  2. **Batas koneksi per host**: relay hanya HTTP/1.1 (terverifikasi) dan WebView membatasi
     ±6 koneksi serentak per host, sementara 28 pemutar LL-HLS berebut koneksi yang sama
     (di situs resmi pun yang terbuka hanya sebagian). Pratinjau web yang memutar bersamaan
     kini dibatasi **6 kartu pertama**; pratinjau memakai `lowLatencyMode:false` (polling
     playlist, koneksi singkat). Kartu selebihnya tampil dijeda ("Ketuk kartu untuk
     menonton") tanpa memakai jaringan — layar penuh selalu memutar karena sendirian.
- Layar penuh tidak berubah selain cara penyajian halaman (origin relay).

## Perbaikan v1.7 — CCTV Mataram di Beranda tetap tidak terbuka (v1.6 belum cukup)
- **Masalah lanjutan**: di v1.6 pemutar memuat halaman player bawaan MediaMTX di WebView.
  Di perangkat pengguna halaman itu tetap gelap — halaman tsb memang tidak menampilkan
  pesan apa pun bila hls.js tidak berjalan di WebView (mis. WebView lama / MSE tidak
  tersedia), sementara situs resmi di Chrome HP yang sama membuka dengan normal.
- **Perbaikan**: pemutar `hlsweb` sekarang memakai halaman pemutar minimal buatan sendiri
  (`WebPlayer.java`) untuk layar penuh & pratinjau Beranda: library `hls.min.js` tetap
  diambil dari relay resmi (terverifikasi 200, 524 KB, per path kamera), video muted
  autoplay playsinline, ada pesan status/error yang terlihat di layar (offline 404,
  gangguan stream, atau "MSE tidak didukung — perbarui Android System WebView/Chrome"),
  dan auto-retry tiap 3 detik. Status "playing" dilaporkan ke aplikasi via
  JavascriptInterface untuk menyembunyikan spinner.

## Perbaikan v1.6 — CCTV Mataram tidak terbuka
- **Akar masalah**: daftar slug Mataram di aplikasi ternyata sudah benar (28 slug sama persis
  dengan data situs resmi saat ini). Yang salah adalah cara memutar: relay MediaMTX Dishub
  Mataram menyajikan **LL-HLS dengan segmen fMP4** (`EXT-X-MAP`, segmen `.mp4`,
  `EXT-X-VERSION:10`) yang tidak bisa diputar `VideoView`/MediaPlayer bawaan Android di
  banyak HP — playlist-nya sehat (teruji 24/28 membalas 200 pada 1 Des ±13:30 WITA) tapi
  layar tetap hitam/error. Situs resmi memutarnya lewat halaman player MediaMTX (hls.js).
- **Perbaikan**: kamera Mataram kini bertipe `hlsweb` — pemutar & pratinjau Beranda memuat
  halaman player web resmi relay-nya (`relay-cctv.mataramkota.go.id/<slug>/`, hls.js bawaan
  MediaMTX, tanpa CDN pihak ketiga), sama seperti situs resminya. URL tersimpan tetap
  `index.m3u8`, jadi pin Beranda & nama custom pengguna tidak berubah/hilang.
- 4 kamera memang offline dari sumbernya saat diuji (playlist 404): Simpang 3 Sweta,
  Simpang 4 Airlangga, Simpang 4 Rembiga, Bundaran Tugu Metro — situs resmi juga menandai
  Dasan Cermen & Epicentrum offline total (tidak punya stream). Ini di luar kendali aplikasi.

## Perbaikan v1.5
- **Bug tombol "＋ Beranda" (laporan lanjutan: tombol paling atas tetap tidak bisa ditekan di v1.4)**:
  akar masalahnya adalah `ListView` itu sendiri — mekanisme klik barisnya menelan/menyaingi ketukan
  pada kontrol di dalam baris. Daftar Jelajah kini dibangun ulang TANPA ListView: baris-baris biasa
  di dalam `ScrollView`, dirender bertahap 60 baris per halaman dengan tombol "Muat lebih banyak",
  dan tombol pin kembali memakai `Button` normal yang merespons sentuhan seperti tombol pada umumnya
  (gaya tombol diperbarui di tempat saat diketuk, tanpa menggambar ulang daftar).

## Perbaikan v1.4
- **Bug kategori Jelajah**: filter daerah sekarang diterapkan eksplisit saat tab dibangun
  (sebelumnya bergantung pada TextWatcher kolom cari yang tidak terpicu bila teks tidak berubah,
  sehingga chip kategori tampak tidak berfungsi).
- **Bug tombol "＋ Beranda" tidak bisa diklik**: saklar pin di baris ListView diganti dari `Button`
  (focusable — menelan/memblokir ketukan di dalam ListView) menjadi `TextView` non-focusable yang
  clickable, pola standar untuk kontrol di dalam baris daftar.
- **Baru — Filter Beranda**: kolom cari + chip daerah (hanya daerah dari CCTV yang di-pin) untuk
  menyaring grid Beranda; judul menampilkan "x dari y" saat filter aktif.
- **Baru — Kosongkan Beranda**: tombol "🗑 Kosongkan" dengan dialog konfirmasi melepas semua CCTV
  dari Beranda sekaligus (CCTV & nama custom tidak dihapus, tetap ada di Jelajah).

## Fitur
- **Beranda personal** — hanya CCTV pilihanmu yang tampil, dalam grid kartu LIVE. Ketuk untuk menonton.
- **Pratinjau langsung di kartu (v1.2)** — kartu Beranda menampilkan gambar langsung dari CCTV-nya:
  stream HLS diputar muted langsung di kartu, CCTV gambar/MJPEG ditampilkan sebagai gambar, portal web
  tampil placeholder 🌐. Ketuk kartu untuk layar penuh; pratinjau berhenti otomatis saat pindah tab /
  aplikasi dijeda agar hemat kuota & baterai.
- **Jelajah per daerah** — cari CCTV, filter chip daerah (Bandung, Jakarta, Semarang, dll).
- **Atur tampil/tidak** — tombol "＋ Beranda / ★ Di Beranda" di tiap CCTV, atau tekan lama → menu.
- **Nama custom** — tekan lama CCTV → "Ganti nama". Nama asli tetap tercatat; bisa Reset kapan saja.
- **Tambah CCTV sendiri** — tempel URL stream apa pun: video `.m3u8`/`.mp4`, halaman web/portal, atau gambar/MJPEG
  (mis. CCTV kantor, komplek, RT, toko).
- **Tersimpan otomatis** — nama custom, pilihan Beranda, dan CCTV tambahan tersimpan di HP (SharedPreferences).
- **Pemutar bawaan** — VideoView untuk stream HLS, WebView untuk portal web & MJPEG. Layar tetap menyala saat menonton.

## Bali (v1.3)
- **Bali Satu Data — dinamis**: API resmi Pemprov Bali (`balisatudata.baliprov.go.id/api/v1/report-cctv`,
  terverifikasi membalas 200 + data valid) diambil langsung oleh aplikasi: **91 kamera provinsi**,
  HLS `transcode.baliprov.go.id/cctv/<ch_id>/index.m3u8`, chip daerah dikelompokkan per kabupaten
  dari koordinat (Badung, Gianyar, Karangasem, Klungkung, Bangli, Buleleng, Tabanan, Jembrana, Denpasar).
  Catatan jujur: saat pengujian 1 Des 2026, 0/91 playlist HLS provinsi membalas dari jaringan pengujian
  (kamera provinsi memang terbit berkala — agregator mencatat 43 live pada 3 Nov 2026; sebagian besar
  stream provinsi berformat HEVC).
- **Denpasar — 164 kamera statis**: dataset ATCS Dishub Kota Denpasar (nama + URL HLS resmi
  `atcs.denpasarkota.go.id/stream/<kode>/index.m3u8`). Saat diabadikan, domain ATCS Denpasar sedang
  **pemeliharaan resmi** — stream aktif lagi begitu situsnya kembali.
- **Badung pantai — 5 kamera TERVERIFIKASI LIVE** (Seminyak, Double Six, Pantai Jerman, Pantai Kuta,
  Kantor Lurah Seminyak): stream Bali Satu Data/Kominfo Badung versi konversi H.264 via bali-digital.com.
- Portal tambahan: ATCS Denpasar, Bali Satu Data, CCTV Kemenhub (Gilimanuk & pelabuhan, via mudik.pu.go.id).

## Sumber CCTV bawaan
- **Bandung (dinamis, terverifikasi)** — katalog resmi Pelindung Diskominfo Kota Bandung
  (`pelindung.bandung.go.id:8443/api/cek`) diambil langsung oleh aplikasi: **436 kamera** dengan stream HLS
  yang terverifikasi bisa diputar (diuji: HTTP 200, playlist valid). Cache 6 jam agar tetap jalan saat server sibuk.
  6 kamera contoh Bandung juga tertanam agar Beranda langsung terisi sebelum unduhan katalog selesai.
- **Mataram, Lombok (langsung, v1.1)** — 28 kamera relay resmi Dishub Kota Mataram
  (`relay-cctv.mataramkota.go.id`, MediaMTX HLS `/<slug>/index.m3u8`; daftar slug dari data resmi
  cctv.mataramkota.go.id). Terverifikasi 1 Des 2026: 18 stream membalas playlist valid saat diuji,
  10 kamera sedang offline dari sumbernya dan tetap dicantumkan. Untuk Lombok Barat/Tengah/Timur/Utara
  belum ditemukan CCTV publik resmi yang terbuka — jangkauan Lombok di luar Mataram dibantu portal
  Korlantas Polri & agregator ATCS Indonesia (entri web), dan pengguna bisa menambah stream sendiri.
- **Portal resmi per daerah (dibuka di dalam aplikasi)** — Jakarta (jakcctv), ATCS Bandung, Bekasi, Bogor,
  Medan, Semarang (Pantau Semar), Yogyakarta, Malang, Palembang, Samarinda, Mojokerto, Mataram,
  Jalan Tol (BPJT Kementerian PU), Jalan Nasional (RTTMC Kemenhub), Korlantas Polri, ATCS Indonesia.

Catatan: ketersediaan tiap kamera mengikuti sumbernya (Dishub/Diskominfo setempat) — kamera bisa offline
dari pengelola sewaktu-waktu; aplikasi menampilkan pesan ramah + tombol Coba Lagi bila stream gagal.

## Build
APK dibuat manual tanpa Gradle (aapt2 → javac → d8 → zipalign → apksigner), memakai Android SDK di
`~/workspace/android-sdk`:

```bash
./build.sh   # hasil: ~/workspace/pantau-cctv.apk
```

- Package: `id.pantau.cctv` • Min SDK 24 (Android 7+) • Target SDK 34
- Kode: Java murni (tanpa library eksternal) di `app/src/main/java/id/pantau/cctv/`
  — `MainActivity` (Beranda/Jelajah/Tambah), `PlayerActivity` (pemutar), `Catalog` (sumber data),
  `Store` (penyimpanan nama custom + pilihan Beranda), `Cam`, `Ui`.

## Ide pengembangan berikutnya
- Multi-view: tonton 2–4 CCTV sekaligus di Beranda.
- Sumber dinamis tambahan (API Jakarta/BPJT) bila endpoint publiknya stabil.
- Urutan Beranda bisa di-drag untuk disusun ulang.
