//! PantauCCTV Desktop — versi PC dari aplikasi Android PantauCCTV.
//! Rust + egui (ringan, satu binary). Fitur setara: Beranda personal (pin),
//! Jelajah + cari/filter, nama custom, tambah CCTV sendiri, sembunyikan/pulihkan,
//! tanda online/offline, lokasi Google Maps. Video diputar lewat mpv/VLC
//! (fallback browser); foto pratinjau Beranda diambil via ffmpeg bila ada.

mod catalog;
mod catalog_data;
mod net;
mod store;

use std::collections::{HashMap, HashSet};
use std::path::PathBuf;
use std::sync::mpsc::{channel, Receiver, Sender};
use std::sync::{Arc, Mutex};
use std::time::{Duration, Instant};

use catalog::Cam;
use eframe::egui;
use store::Store;

const PAGE: usize = 200;
const MAX_FRAME_JOBS: usize = 6;

#[derive(PartialEq, Clone, Copy)]
enum Tab {
    Home,
    Explore,
    Add,
    Map,
    Settings,
}

enum Action {
    Play(Cam),
    PlayExternal(Cam),
    Maps(Cam),
    TogglePin(String),
    Rename(String),
    Hide(Cam),
    Restore(String),
}

/// Proyeksi Web Mercator (peta ubin OSM): lat/lng → piksel dunia pada zoom z
/// (z boleh pecahan — untuk animasi zoom yang mulus).
fn world_px(lat: f64, lng: f64, zoom: f64) -> (f64, f64) {
    let scale = 256.0 * 2f64.powf(zoom);
    let x = (lng + 180.0) / 360.0 * scale;
    let s = lat.to_radians().sin().clamp(-0.9999, 0.9999);
    let y = (0.5 - ((1.0 + s) / (1.0 - s)).ln() / (4.0 * std::f64::consts::PI)) * scale;
    (x, y)
}

/// Chip daerah yang rapi untuk Beranda/Jelajah/Peta: "Semua" di depan (bila
/// diminta), sisanya urut jumlah kamera terbanyak lalu abjad. Mengembalikan
/// pasangan (kunci daerah, label) — label memuat jumlahnya, mis. "Bandung (563)".
fn area_chips<'a, I: Iterator<Item = &'a Cam>>(
    cams: I,
    with_semua: bool,
) -> Vec<(String, String)> {
    let mut counts: HashMap<&'a str, usize> = HashMap::new();
    let mut total = 0usize;
    for c in cams {
        *counts.entry(c.area.as_str()).or_default() += 1;
        total += 1;
    }
    let mut es: Vec<(&'a str, usize)> = counts.into_iter().collect();
    es.sort_by(|a, b| b.1.cmp(&a.1).then_with(|| a.0.cmp(b.0)));
    let mut out: Vec<(String, String)> = Vec::new();
    if with_semua {
        out.push(("Semua".to_string(), format!("Semua ({total})")));
    }
    for (a, n) in es {
        out.push((a.to_string(), format!("{a} ({n})")));
    }
    out
}

/// Chip pulau dari sekumpulan kamera: "Semua" di depan ("Semua Pulau"),
/// lalu pulau berurutan Sumatra→Papua→Nasional (hanya yang punya kamera),
/// label memuat jumlah kameranya.
fn island_chips<'a, I: Iterator<Item = &'a Cam>>(cams: I) -> Vec<(String, String)> {
    let mut counts: HashMap<&'a str, usize> = HashMap::new();
    let mut total = 0usize;
    for c in cams {
        *counts.entry(catalog::region_of(&c.area)).or_default() += 1;
        total += 1;
    }
    let mut out: Vec<(String, String)> = vec![("Semua".to_string(), format!("Semua Pulau ({total})"))];
    for isl in catalog::ISLAND_ORDER {
        if let Some(n) = counts.get(isl) {
            out.push((isl.to_string(), format!("{isl} ({n})")));
        }
    }
    if let Some(n) = counts.get("Lainnya") {
        out.push(("Lainnya".to_string(), format!("Lainnya ({n})")));
    }
    out
}

/// Chip provinsi di pulau terpilih: "Semua Provinsi" di depan, sisanya urut
/// jumlah kamera terbanyak lalu abjad; label memuat jumlahnya.
fn province_chips<'a, I: Iterator<Item = &'a Cam>>(
    cams: I,
    island: &str,
) -> Vec<(String, String)> {
    let mut counts: HashMap<&'a str, usize> = HashMap::new();
    let mut total = 0usize;
    for c in cams {
        if island != "Semua" && catalog::region_of(&c.area) != island {
            continue;
        }
        *counts.entry(catalog::province_of(&c.area)).or_default() += 1;
        total += 1;
    }
    let mut es: Vec<(&'a str, usize)> = counts.into_iter().collect();
    es.sort_by(|a, b| b.1.cmp(&a.1).then_with(|| a.0.cmp(b.0)));
    let mut out: Vec<(String, String)> = vec![("Semua".to_string(), format!("Semua Provinsi ({total})"))];
    for (p, n) in es {
        out.push((p.to_string(), format!("{p} ({n})")));
    }
    out
}

/// Kamera lolos saringan pulau + provinsi terpilih?
fn in_selection(c: &Cam, island: &str, province: &str) -> bool {
    (island == "Semua" || catalog::region_of(&c.area) == island)
        && (province == "Semua" || catalog::province_of(&c.area) == province)
}

/// (Jumlah berkas, total byte) sebuah folder secara rekursif — untuk info
/// cache ubin peta di Pengaturan.
fn dir_stats(path: &std::path::Path) -> (usize, u64) {
    let mut files = 0usize;
    let mut bytes = 0u64;
    let mut stack = vec![path.to_path_buf()];
    while let Some(d) = stack.pop() {
        if let Ok(rd) = std::fs::read_dir(&d) {
            for e in rd.flatten() {
                let p = e.path();
                if p.is_dir() {
                    stack.push(p);
                } else {
                    files += 1;
                    bytes += e.metadata().map(|m| m.len()).unwrap_or(0);
                }
            }
        }
    }
    (files, bytes)
}

/// Kebalikan world_px: piksel dunia → lat/lng.
fn latlng_from_world(x: f64, y: f64, zoom: f64) -> (f64, f64) {
    let scale = 256.0 * 2f64.powf(zoom);
    let lng = x / scale * 360.0 - 180.0;
    let n = std::f64::consts::PI * (1.0 - 2.0 * y / scale);
    let lat = n.sinh().atan().to_degrees();
    (lat, lng)
}

struct ProbeState {
    status: Option<bool>,
    at: Option<Instant>,
    in_flight: bool,
    err: Option<String>,
}

struct PendingPlay {
    sp: net::SpawnedPlayer,
    name: String,
    cam: Cam,
    retried: bool,
}

/// Tontonan langsung di dalam aplikasi (v1.15): frame ffmpeg → tekstur egui.
struct LiveView {
    cam: Cam,
    name: String,
    player: net::LivePlayer,
    rx: std::sync::mpsc::Receiver<Vec<u8>>,
    tex: Option<egui::TextureHandle>,
    frames: u64,
    /// true bila utas ffmpeg berakhir sendiri (stream putus/gagal).
    ended: bool,
    /// Sudah pernah dicoba-ulang otomatis (bila ffmpeg mati sebelum frame pertama).
    retried: bool,
}

/// Satu video live kecil di dinding Beranda (mode tonton v1.16): ffmpeg
/// 480×270 @8fps → tekstur kartu. Klik kartu = perbesar (layar penuh).
struct WallPlayer {
    player: net::LivePlayer,
    rx: std::sync::mpsc::Receiver<Vec<u8>>,
    tex: Option<egui::TextureHandle>,
    frames: u64,
    /// Kapan stream berakhir sendiri (untuk jeda sebelum coba lagi).
    ended_at: Option<Instant>,
}

struct FrameState {
    tex: Option<egui::TextureHandle>,
    at: Option<Instant>,
    in_flight: bool,
}

enum TileState {
    Loading,
    Ready(egui::TextureHandle),
    Failed,
}

enum CatMsg {
    Bandung(Result<Vec<Cam>, String>),
    Bali(Result<Vec<Cam>, String>),
    Extra(Vec<Cam>),
}

fn main() {
    let args: Vec<String> = std::env::args().collect();
    if args.iter().any(|a| a == "--check") {
        check();
        return;
    }
    let options = eframe::NativeOptions {
        viewport: egui::ViewportBuilder::default()
            .with_inner_size([1180.0, 760.0])
            .with_min_inner_size([760.0, 520.0])
            .with_title("PantauCCTV"),
        ..Default::default()
    };
    let _ = eframe::run_native(
        "PantauCCTV",
        options,
        Box::new(|cc| {
            cc.egui_ctx.set_visuals(egui::Visuals::dark());
            Ok(Box::new(App::new()) as Box<dyn eframe::App>)
        }),
    );
}

/// Pemeriksaan cepat tanpa GUI: katalog dinamis + probe contoh + alat eksternal.
fn check() {
    println!("PantauCCTV Desktop — pemeriksaan (--check)");
    let client = net::http_client(25);
    match catalog::fetch_bandung(&client) {
        Ok(v) => println!("Bandung API : {} kamera", v.len()),
        Err(e) => println!("Bandung API : GAGAL ({e})"),
    }
    match catalog::fetch_bali(&client) {
        Ok(v) => println!("Bali API    : {} kamera", v.len()),
        Err(e) => println!("Bali API    : GAGAL ({e})"),
    }
    println!("Kota lain   : {} kamera (14 API dinamis: Bekasi/Jogja/Palembang/Samarinda/Malang/Banjarmasin/Bukittinggi/Gresik/Cirebon/Penajam/Banjar/Banggai/Lamandau/Lebak)", catalog::fetch_extra(&client).len());
    let p = net::Players::detect();
    println!(
        "Alat        : mpv={} vlc={} ffplay={} ffmpeg={}",
        p.mpv.is_some(),
        p.vlc.is_some(),
        p.ffplay.is_some(),
        p.ffmpeg
    );
    // Uji pemutar dalam aplikasi (ffmpeg → frame): terima beberapa frame
    // (maks 2 percobaan — koneksi ke server sumber kadang tersendat).
    let seed0 = catalog::seeds().remove(0);
    let mut live_n = 0usize;
    for _ in 0..2 {
        match net::spawn_live(&seed0.url) {
            Some((player, rx)) => {
                let t0 = std::time::Instant::now();
                while t0.elapsed() < std::time::Duration::from_secs(15) {
                    match rx.recv_timeout(std::time::Duration::from_millis(500)) {
                        Ok(f) => {
                            if f.len() != net::LIVE_W * net::LIVE_H * 3 {
                                println!("Live        : UKURAN FRAME SALAH ({})", f.len());
                                break;
                            }
                            live_n += 1;
                            if live_n >= 10 {
                                break;
                            }
                        }
                        // Timeout sesaat (frame pertama HLS bisa butuh beberapa
                        // detik: unduh segmen pertama dulu) — lanjut menunggu.
                        Err(std::sync::mpsc::RecvTimeoutError::Timeout) => continue,
                        Err(std::sync::mpsc::RecvTimeoutError::Disconnected) => break,
                    }
                }
                player.stop();
                if live_n > 0 {
                    break;
                }
            }
            None => {
                println!("Live        : ffmpeg tidak ada — pemutar dalam aplikasi nonaktif");
                break;
            }
        }
    }
    println!("Live        : {live_n} frame dalam aplikasi diterima");
    let probe_client = net::http_client(8);
    let contoh = [
        catalog::seeds().remove(0),
        catalog::mataram().remove(0),
        catalog::mataram().remove(2),
        catalog::badung().remove(0),
        catalog::denpasar().remove(0),
        catalog::portals().remove(0),
    ];
    for c in &contoh {
        println!(
            "Probe       : {} [{}] -> {}",
            c.name,
            c.area,
            if net::probe_online(&probe_client, c) { "ONLINE" } else { "offline" }
        );
    }
    println!(
        "Katalog statis (tanpa API dinamis): {} CCTV",
        catalog::merge(&[], &[], &[], &[]).len()
    );
}

struct App {
    store: Store,
    store_path: PathBuf,
    bandung: Vec<Cam>,
    bali: Vec<Cam>,
    extra: Vec<Cam>,
    live: Option<LiveView>,
    catalog: Vec<Cam>,
    tab: Tab,
    search: String,
    area: String,
    /// Pulau terpilih (hierarki pulau → daerah, bersama untuk semua tab).
    island: String,
    /// Provinsi terpilih (tingkat 2 hierarki).
    province: String,
    /// Baris kategori filter sedang terbuka (tombol Filter).
    filter_open: bool,
    home_search: String,
    home_area: String,
    shown: usize,
    confirm_clear: bool,
    rename: Option<(String, String)>,
    toast: Option<(String, Instant)>,
    status_line: String,
    players: net::Players,
    last_detect: Instant,
    pending_plays: Vec<PendingPlay>,
    play_error: Option<(String, String)>,
    test_running: bool,
    test_result: Option<Vec<(String, Result<String, String>)>>,
    test_rx: Option<Receiver<Vec<(String, Result<String, String>)>>>,
    probes: HashMap<String, ProbeState>,
    probes_loaded: bool,
    probe_dirty: bool,
    probe_saved_at: Instant,
    probe_tx: Sender<Cam>,
    probe_rx: Receiver<(String, Result<(), String>)>,
    frames: HashMap<String, FrameState>,
    frame_tx: Sender<Cam>,
    frame_rx: Receiver<(String, Option<(u32, u32, Vec<u8>)>)>,
    health_rx: Option<Receiver<bool>>,
    visible_home: HashSet<String>,
    wall: HashMap<String, WallPlayer>,
    cat_tx: Sender<CatMsg>,
    cat_rx: Receiver<CatMsg>,
    add_name: String,
    add_area: String,
    add_url: String,
    add_kind: usize,
    add_home: bool,
    map_area: String,
    map_center: (f64, f64),
    map_zoom: f64,
    map_zoom_target: f64,
    map_zoom_anchor: Option<egui::Pos2>,
    map_zoom_wheel_at: Option<Instant>,
    map_fitted: String,
    map_selected: Option<String>,
    map_press: Option<egui::Pos2>,
    tiles: HashMap<(u8, u32, u32), TileState>,
    tile_tx: Sender<(u8, u32, u32)>,
    tile_rx: Receiver<((u8, u32, u32), Option<(u32, u32, Vec<u8>)>)>,
}

/// Kunci host untuk circuit breaker probe: "host:port" dari URL.
fn host_key(url: &str) -> String {
    let rest = url.split("://").nth(1).unwrap_or(url);
    rest.split('/').next().unwrap_or(rest).to_string()
}

fn unix_now() -> i64 {
    std::time::SystemTime::now()
        .duration_since(std::time::UNIX_EPOCH)
        .map(|d| d.as_secs() as i64)
        .unwrap_or(0)
}

impl App {
    fn new() -> App {
        let store_path = store::data_path();
        let fresh = !store_path.exists();
        let mut st = Store::load(&store_path);
        if fresh {
            // Default pertama kali (sama seperti Android): 3 kamera Bandung terverifikasi.
            st.home.insert("https://pelindung.bandung.go.id:3443/video/DAHUA/DepanTo.m3u8".into());
            st.home.insert("https://pelindung.bandung.go.id:3443/video/DAHUA/Katamsok.m3u8".into());
            st.home.insert("https://pelindung.bandung.go.id:3443/video/DAHUA/BatasKo.m3u8".into());
        }

        // Pekerja probe status (10 thread, antrean bersama) + circuit
        // breaker per host (v1.24): 5 kegagalan JARINGAN beruntun ke host
        // yang sama -> host dijeda 60 dtk; probe berikutnya ke host itu
        // langsung divonis tanpa menunggu timeout beruntun.
        let (probe_tx, probe_rx_raw) = channel::<Cam>();
        let probe_rx_shared = Arc::new(Mutex::new(probe_rx_raw));
        let (probe_res_tx, probe_res_rx) = channel::<(String, Result<(), String>)>();
        let host_state: Arc<Mutex<HashMap<String, (u32, Instant)>>> =
            Arc::new(Mutex::new(HashMap::new()));
        for _ in 0..10 {
            let rx = probe_rx_shared.clone();
            let tx = probe_res_tx.clone();
            let hs = host_state.clone();
            std::thread::spawn(move || {
                let client = net::http_client(8);
                loop {
                    let job = {
                        let guard = rx.lock().unwrap();
                        guard.recv()
                    };
                    match job {
                        Ok(cam) => {
                            let host = host_key(&cam.url);
                            let down = hs
                                .lock()
                                .unwrap()
                                .get(&host)
                                .map(|(_, until)| *until > Instant::now())
                                .unwrap_or(false);
                            let r = if down {
                                Err("host tidak menjawab — jeda 60 dtk".to_string())
                            } else {
                                let r = net::probe(&client, &cam);
                                match &r {
                                    Ok(()) => {
                                        hs.lock().unwrap().remove(&host);
                                    }
                                    Err(e)
                                        if e.starts_with("timeout")
                                            || e.starts_with("gagal terhubung") =>
                                    {
                                        let mut m = hs.lock().unwrap();
                                        let ent = m
                                            .entry(host.clone())
                                            .or_insert((0, Instant::now()));
                                        ent.0 += 1;
                                        if ent.0 >= 5 {
                                            ent.1 = Instant::now()
                                                + Duration::from_secs(60);
                                            ent.0 = 0;
                                        }
                                    }
                                    _ => {}
                                }
                                r
                            };
                            if tx.send((cam.url.clone(), r)).is_err() {
                                break;
                            }
                        }
                        Err(_) => break,
                    }
                }
            });
        }

        // Pekerja foto pratinjau (3 thread — v1.8: v1.7 menaikkan ke 4 dan
        // hasilnya aplikasi terasa BERAT; kini diseimbangkan + hanya kartu
        // yang terlihat di layar yang diambil fotonya).
        let (frame_tx, frame_rx_raw) = channel::<Cam>();
        let frame_rx_shared = Arc::new(Mutex::new(frame_rx_raw));
        let (frame_res_tx, frame_res_rx) = channel::<(String, Option<(u32, u32, Vec<u8>)>)>();
        for _ in 0..3 {
            let rx = frame_rx_shared.clone();
            let tx = frame_res_tx.clone();
            std::thread::spawn(move || {
                let client = net::http_client(10);
                loop {
                    let job = {
                        let guard = rx.lock().unwrap();
                        guard.recv()
                    };
                    match job {
                        Ok(cam) => {
                            let img = if cam.kind == "img" {
                                net::fetch_image(&client, &cam.url)
                            } else {
                                net::grab_frame(&cam.url)
                            };
                            if tx.send((cam.url.clone(), img)).is_err() {
                                break;
                            }
                        }
                        Err(_) => break,
                    }
                }
            });
        }

        // Katalog dinamis (Bandung lalu Bali) di latar.
        let (cat_tx, cat_rx) = channel::<CatMsg>();
        {
            let tx0 = cat_tx.clone();
            std::thread::spawn(move || {
                let client = net::http_client(25);
                let _ = tx0.send(CatMsg::Bandung(catalog::fetch_bandung(&client)));
                let _ = tx0.send(CatMsg::Bali(catalog::fetch_bali(&client)));
                let _ = tx0.send(CatMsg::Extra(catalog::fetch_extra(&client)));
            });
        }

        // Cek kesehatan mpv di latar: bila binary-nya rusak (uji --version
        // gagal), aplikasi langsung memakai pemutar cadangan (v1.8).
        let players0 = net::Players::detect();
        let health_rx = players0.mpv.as_ref().map(|m| {
            let (tx, rx) = channel::<bool>();
            let mpv = m.clone();
            std::thread::spawn(move || {
                let _ = tx.send(net::mpv_health(&mpv));
            });
            rx
        });

        // Pekerja ubin peta (3 thread, antrean bersama) — unduh ubin
        // OpenStreetMap dengan cache disk di folder pantau-cctv-tiles.
        let (tile_tx, tile_rx_raw) = channel::<(u8, u32, u32)>();
        let tile_rx_shared = Arc::new(Mutex::new(tile_rx_raw));
        let (tile_res_tx, tile_res_rx) =
            channel::<((u8, u32, u32), Option<(u32, u32, Vec<u8>)>)>();
        let tiles_dir = store::tiles_dir();
        for _ in 0..3 {
            let rx = tile_rx_shared.clone();
            let tx = tile_res_tx.clone();
            let dir = tiles_dir.clone();
            std::thread::spawn(move || {
                let client = net::http_client(10);
                loop {
                    let job = {
                        let guard = rx.lock().unwrap();
                        guard.recv()
                    };
                    match job {
                        Ok((z, x, y)) => {
                            let r = net::fetch_tile(&client, &dir, z, x, y);
                            if tx.send(((z, x, y), r)).is_err() {
                                break;
                            }
                        }
                        Err(_) => break,
                    }
                }
            });
        }

        let catalog = catalog::merge(&st.customs, &[], &[], &[]);
        App {
            store: st,
            store_path,
            bandung: Vec::new(),
            bali: Vec::new(),
            extra: Vec::new(),
            live: None,
            catalog,
            tab: Tab::Home,
            search: String::new(),
            area: "Semua".into(),
            island: "Semua".into(),
            province: "Semua".into(),
            filter_open: false,
            home_search: String::new(),
            home_area: "Semua".into(),
            shown: PAGE,
            confirm_clear: false,
            rename: None,
            toast: None,
            status_line: "Memuat katalog Bandung & Bali…".into(),
            players: players0,
            last_detect: Instant::now(),
            pending_plays: Vec::new(),
            play_error: None,
            test_running: false,
            test_result: None,
            test_rx: None,
            probes: HashMap::new(),
            probes_loaded: false,
            probe_dirty: false,
            probe_saved_at: Instant::now(),
            probe_tx,
            probe_rx: probe_res_rx,
            frames: HashMap::new(),
            frame_tx,
            frame_rx: frame_res_rx,
            health_rx,
            visible_home: HashSet::new(),
            wall: HashMap::new(),
            cat_tx,
            cat_rx,
            add_name: String::new(),
            add_area: String::new(),
            add_url: String::new(),
            add_kind: 0,
            add_home: true,
            map_area: String::new(),
            map_center: (-6.914, 107.609),
            map_zoom: 12.0,
            map_zoom_target: 12.0,
            map_zoom_anchor: None,
            map_zoom_wheel_at: None,
            map_fitted: String::new(),
            map_selected: None,
            map_press: None,
            tiles: HashMap::new(),
            tile_tx,
            tile_rx: tile_res_rx,
        }
    }

    fn rebuild_catalog(&mut self) {
        self.catalog = catalog::merge(&self.store.customs, &self.bandung, &self.bali, &self.extra);
    }

    fn save_store(&self) {
        self.store.save(&self.store_path);
    }

    fn toast(&mut self, msg: String) {
        self.toast = Some((msg, Instant::now()));
    }

    fn visible(&self, c: &Cam) -> bool {
        !self.store.is_hidden(c)
    }

    fn ensure_probe(&mut self, cam: &Cam) {
        // Sekali di awal: muat cache status dari disk agar status terakhir
        // langsung tampil (penyegaran mengikuti TTL seperti biasa).
        if !self.probes_loaded {
            self.probes_loaded = true;
            let now = unix_now();
            for (u, (ok, ts)) in &self.store.probe_cache {
                let age = (now - ts).max(0) as u64;
                if age > 24 * 3600 {
                    continue;
                }
                self.probes.entry(u.clone()).or_insert(ProbeState {
                    status: Some(*ok),
                    at: Instant::now().checked_sub(Duration::from_secs(age)),
                    in_flight: false,
                    err: None,
                });
            }
        }
        let st = self.probes.entry(cam.url.clone()).or_insert(ProbeState {
            status: None,
            at: None,
            in_flight: false,
            err: None,
        });
        // Hasil gagal hanya dipercaya 60 detik (server sering lambat/sesaat
        // menolak); hasil online tetap 5 menit — sama seperti Android v1.33.
        let fresh = st.at.map_or(false, |t| {
            let ttl = if st.status == Some(true) { 300 } else { 60 };
            t.elapsed() < Duration::from_secs(ttl)
        });
        if fresh || st.in_flight {
            return;
        }
        st.in_flight = true;
        let _ = self.probe_tx.send(cam.clone());
    }

    /// Pantau pemutar yang baru diluncurkan. Bila mpv gagal membuka stream:
    /// (1) coba ulang sekali tanpa verifikasi TLS — sertifikat server CCTV
    /// pemerintah sering rantainya tidak lengkap sehingga mpv menolaknya;
    /// (2) bila tetap gagal, tampilkan pesan error ASLI dari pemutar di jendela
    /// khusus + tulis ke pantau-cctv-log.txt (di v1.1 kegagalan ini hanya
    /// jadi toast umum "pemutar gagal" tanpa penyebab yang bisa ditindaklanjuti).
    /// Juga deteksi ulang pemutar tiap 10 detik selama belum ada yang ditemukan.
    fn check_players(&mut self) {
        let mut failed: Vec<(String, Cam, String)> = Vec::new();
        let mut still: Vec<PendingPlay> = Vec::new();
        let mut notes: Vec<String> = Vec::new();
        let pending = std::mem::take(&mut self.pending_plays);
        for mut p in pending {
            match p.sp.child.try_wait() {
                Ok(Some(status)) => {
                    if !status.success() {
                        // Rantai cadangan: (1) mpv tanpa verifikasi TLS,
                        // (2) beralih ke ffplay, (3) baru tampilkan error.
                        if p.sp.kind == "mpv" && !p.retried && !self.players.mpv_broken {
                            if let Some(sp2) = net::play_mpv_relaxed(&self.players, &p.cam) {
                                notes.push(format!(
                                    "Sertifikat server {} bermasalah — mencoba ulang tanpa verifikasi TLS…",
                                    p.name
                                ));
                                still.push(PendingPlay {
                                    sp: sp2,
                                    name: p.name,
                                    cam: p.cam,
                                    retried: true,
                                });
                                continue;
                            }
                        }
                        if p.sp.kind != "ffplay" && self.players.ffplay.is_some() {
                            if let Some(sp3) = net::play_ffplay(&self.players, &p.cam) {
                                notes.push(format!(
                                    "Pemutar utama gagal membuka {} — beralih ke ffplay…",
                                    p.name
                                ));
                                still.push(PendingPlay {
                                    sp: sp3,
                                    name: p.name,
                                    cam: p.cam,
                                    retried: true,
                                });
                                continue;
                            }
                        }
                        let mut err = p
                            .sp
                            .errors
                            .lock()
                            .map(|b| b.trim().to_string())
                            .unwrap_or_default();
                        let code_txt = status
                            .code()
                            .map(|c| c.to_string())
                            .unwrap_or_else(|| "?".into());
                        err = format!(
                            "Pemutar '{}' keluar dengan kode {} (0x{:08X}).\n{}",
                            p.sp.kind,
                            code_txt,
                            status.code().unwrap_or(0),
                            err
                        );
                        // Berkas log mpv (--log-file) adalah catatan paling lengkap;
                        // pakai ekornya bila ada isinya.
                        let mut log_tail = String::new();
                        if let Some(lp) = &p.sp.log_path {
                            if let Ok(content) = std::fs::read_to_string(lp) {
                                let tail: String = {
                                    let chars: Vec<char> = content.chars().collect();
                                    let start = chars.len().saturating_sub(2500);
                                    chars[start..].iter().collect()
                                };
                                if !tail.trim().is_empty() {
                                    log_tail = tail.trim().to_string();
                                    err = log_tail.clone();
                                }
                            }
                        }
                        // Tanda tangan mpv rusak: keluar gagal TANPA output dan
                        // TANPA log sama sekali — binary-nya tidak pernah jalan.
                        // Tandai rusak agar klik berikutnya langsung ke cadangan.
                        if p.sp.kind == "mpv"
                            && !self.players.mpv_broken
                            && log_tail.is_empty()
                            && p.sp
                                .errors
                                .lock()
                                .map(|b| b.trim().is_empty())
                                .unwrap_or(false)
                        {
                            self.players.mpv_broken = true;
                            notes.push(
                                "mpv tampaknya rusak (keluar tanpa pesan) — selanjutnya langsung memakai pemutar cadangan".into(),
                            );
                        }
                        failed.push((p.name, p.cam, err));
                    }
                }
                Ok(None) => still.push(p),
                Err(_) => {}
            }
        }
        self.pending_plays = still;
        for n in notes {
            self.toast(n);
        }
        for (name, cam, err) in failed {
            self.write_log(&name, &cam, &err);
            self.play_error = Some((name, err));
        }
        if self.players.mpv.is_none()
            && self.players.vlc.is_none()
            && self.last_detect.elapsed() > Duration::from_secs(10)
        {
            self.last_detect = Instant::now();
            self.players = net::Players::detect();
        }
    }

    fn write_log(&self, name: &str, cam: &Cam, err: &str) {
        let secs = std::time::SystemTime::now()
            .duration_since(std::time::UNIX_EPOCH)
            .map(|d| d.as_secs())
            .unwrap_or(0);
        let path = self
            .store_path
            .parent()
            .map(|d| d.join("pantau-cctv-log.txt"))
            .unwrap_or_else(|| PathBuf::from("pantau-cctv-log.txt"));
        let entry = format!(
            "[{secs}] GAGAL PUTAR: {name}\nURL: {}\n--- pesan pemutar ---\n{}\n====================\n",
            cam.url,
            if err.is_empty() { "(kosong)" } else { err }
        );
        use std::io::Write;
        if let Ok(mut f) = std::fs::OpenOptions::new().create(true).append(true).open(path) {
            let _ = f.write_all(entry.as_bytes());
        }
    }

    fn poll_channels(&mut self, ctx: &egui::Context) {
        self.check_players();
        if let Some(rx) = &self.health_rx {
            if let Ok(healthy) = rx.try_recv() {
                if !healthy && !self.players.mpv_broken {
                    self.players.mpv_broken = true;
                    if self.players.ffplay.is_some() {
                        self.toast(
                            "mpv terdeteksi rusak — memakai ffplay sebagai pemutar".into(),
                        );
                    } else {
                        self.toast("mpv terdeteksi rusak — pasang ulang mpv agar bisa memutar".into());
                    }
                }
                self.health_rx = None;
            }
        }
        if let Some(rx) = &self.test_rx {
            if let Ok(res) = rx.try_recv() {
                self.test_result = Some(res);
                self.test_running = false;
                self.test_rx = None;
            }
        }
        while let Ok(msg) = self.cat_rx.try_recv() {
            match msg {
                CatMsg::Bandung(Ok(v)) => {
                    self.status_line = format!("Bandung: {} kamera", v.len());
                    self.bandung = v;
                    self.rebuild_catalog();
                }
                CatMsg::Bandung(Err(e)) => {
                    self.status_line = format!("Bandung: gagal dimuat ({e}) — memakai data statis");
                }
                CatMsg::Bali(Ok(v)) => {
                    self.status_line = format!("{} • Bali: {} kamera", self.status_line, v.len());
                    self.bali = v;
                    self.rebuild_catalog();
                }
                CatMsg::Bali(Err(e)) => {
                    self.status_line = format!("{} • Bali: gagal dimuat ({e})", self.status_line);
                }
                CatMsg::Extra(v) => {
                    if !v.is_empty() {
                        self.status_line = format!("{} • Kota lain: {} kamera", self.status_line, v.len());
                        self.extra = v;
                        self.rebuild_catalog();
                    }
                }
            }
        }
        while let Ok((url, r)) = self.probe_rx.try_recv() {
            self.store
                .probe_cache
                .insert(url.clone(), (r.is_ok(), unix_now()));
            self.probe_dirty = true;
            let st = self.probes.entry(url).or_insert(ProbeState {
                status: None,
                at: None,
                in_flight: false,
                err: None,
            });
            match r {
                Ok(()) => {
                    st.status = Some(true);
                    st.err = None;
                }
                Err(e) => {
                    st.status = Some(false);
                    st.err = Some(e);
                }
            }
            st.at = Some(Instant::now());
            st.in_flight = false;
        }
        if self.probe_dirty && self.probe_saved_at.elapsed() > Duration::from_secs(5) {
            self.probe_dirty = false;
            self.probe_saved_at = Instant::now();
            self.save_store();
        }
        while let Ok((url, img)) = self.frame_rx.try_recv() {
            let st = self.frames.entry(url.clone()).or_insert(FrameState {
                tex: None,
                at: None,
                in_flight: false,
            });
            st.in_flight = false;
            st.at = Some(Instant::now());
            if let Some((w, h, rgba)) = img {
                let ci = egui::ColorImage::from_rgba_unmultiplied([w as usize, h as usize], &rgba);
                st.tex = Some(ctx.load_texture(format!("frame-{url}"), ci, egui::TextureOptions::LINEAR));
            }
        }
        while let Ok((key, img)) = self.tile_rx.try_recv() {
            match img {
                Some((w, h, rgba)) => {
                    let ci = egui::ColorImage::from_rgba_unmultiplied([w as usize, h as usize], &rgba);
                    let tex = ctx.load_texture(
                        format!("tile-{}-{}-{}", key.0, key.1, key.2),
                        ci,
                        egui::TextureOptions::LINEAR,
                    );
                    self.tiles.insert(key, TileState::Ready(tex));
                }
                None => {
                    self.tiles.insert(key, TileState::Failed);
                }
            }
        }
    }

    fn schedule_frames(&mut self, cams: &[Cam]) {
        // Foto pratinjau dipakai pada mode "foto" untuk semua kartu, dan pada
        // mode "live" hanya untuk kartu yang tidak sedang memutar video
        // (tipe web/gambar + HLS di luar kuota dinding). Mode "mati": tidak ada.
        if !self.players.ffmpeg || self.store.home_mode == "mati" {
            return;
        }
        // Hanya kartu yang terlihat di layar (dari frame sebelumnya) yang
        // diambil fotonya — kartu di luar layar tidak membebani CPU/jaringan.
        // Frame pertama (belum ada data visibilitas): ambil 6 pertama saja.
        let use_visible = !self.visible_home.is_empty();
        let mut running = self.frames.values().filter(|f| f.in_flight).count();
        for c in cams {
            if running >= MAX_FRAME_JOBS {
                break;
            }
            if use_visible && !self.visible_home.contains(&c.url) {
                continue;
            }
            if !(c.is_stream() || c.kind == "img") {
                continue;
            }
            if self.store.home_mode == "live" && self.wall.contains_key(&c.url) {
                continue; // sedang memutar video — foto tidak perlu
            }
            let st = self.frames.entry(c.url.clone()).or_insert(FrameState {
                tex: None,
                at: None,
                in_flight: false,
            });
            let stale = st
                .at
                .map(|t| t.elapsed() > Duration::from_secs(30))
                .unwrap_or(true);
            if stale && !st.in_flight {
                st.in_flight = true;
                running += 1;
                let _ = self.frame_tx.send(c.clone());
            }
        }
    }

    fn status_dot(&self, url: &str) -> (egui::RichText, &'static str) {
        match self.probes.get(url).and_then(|p| p.status) {
            Some(true) => (
                egui::RichText::new("● Online").color(egui::Color32::from_rgb(55, 224, 123)),
                "online",
            ),
            Some(false) => {
                let reason = self
                    .probes
                    .get(url)
                    .and_then(|p| p.err.clone())
                    .map(|e| {
                        let short: String = e.chars().take(52).collect();
                        format!(" — {short}")
                    })
                    .unwrap_or_default();
                (
                    egui::RichText::new(format!("● Offline{reason}"))
                        .color(egui::Color32::from_rgb(255, 90, 90)),
                    "offline",
                )
            }
            None => (
                egui::RichText::new("● Memeriksa…").color(egui::Color32::GRAY),
                "checking",
            ),
        }
    }

    /// Putar lewat pemutar luar (mpv/VLC/ffplay/browser) — jalur lama.
    fn play_external(&mut self, c: Cam) {
        let (msg, spawned) = net::play(&self.players, &c);
        self.toast(msg);
        if let Some(sp) = spawned {
            self.pending_plays.push(PendingPlay {
                sp,
                name: self.store.display_name(&c),
                cam: c,
                retried: false,
            });
        }
    }

    /// Hentikan semua video dinding Beranda (bebaskan CPU/jaringan).
    fn stop_wall(&mut self) {
        for (_, wp) in self.wall.drain() {
            wp.player.stop();
        }
    }

    /// Kelola dinding Beranda (mode tonton): jalankan ffmpeg kecil untuk
    /// CCTV HLS ter-pin yang terlihat di layar (maks wall_max bersamaan),
    /// hentikan sisanya. Stream yang berakhir sendiri diberi jeda 60 detik
    /// sebelum dicoba lagi agar tidak berputar-putar membebani.
    fn manage_wall(&mut self, pinned: &[Cam]) {
        if self.store.home_mode != "live" || !self.players.ffmpeg {
            self.stop_wall();
            return;
        }
        let use_visible = !self.visible_home.is_empty();
        let mut desired: Vec<&Cam> = Vec::new();
        for c in pinned {
            if desired.len() >= self.store.wall_max {
                break;
            }
            if c.kind != "hls" {
                continue;
            }
            if use_visible && !self.visible_home.contains(&c.url) {
                continue;
            }
            desired.push(c);
        }
        // Hentikan yang tidak lagi diinginkan.
        let want: HashSet<&str> = desired.iter().map(|c| c.url.as_str()).collect();
        let cur: Vec<String> = self.wall.keys().cloned().collect();
        for url in cur {
            if !want.contains(url.as_str()) {
                if let Some(wp) = self.wall.remove(&url) {
                    wp.player.stop();
                }
            }
        }
        // Jalankan yang belum ada (yang berakhir <60 dtk lalu: tunggu dulu).
        for c in desired {
            match self.wall.get(&c.url) {
                Some(wp) => {
                    if let Some(t) = wp.ended_at {
                        if t.elapsed() > Duration::from_secs(60) {
                            if let Some(wp) = self.wall.remove(&c.url) {
                                wp.player.stop();
                            }
                        } else {
                            continue;
                        }
                    } else {
                        continue;
                    }
                }
                None => {}
            }
            if let Some((player, rx)) =
                net::spawn_live_sized(&c.url, net::WALL_W, net::WALL_H, 8)
            {
                self.wall.insert(
                    c.url.clone(),
                    WallPlayer {
                        player,
                        rx,
                        tex: None,
                        frames: 0,
                        ended_at: None,
                    },
                );
            }
        }
    }

    /// Muat ulang katalog dinamis dari server sumber (tombol di Pengaturan).
    fn refetch_catalog(&mut self) {
        self.status_line = "Memuat ulang katalog…".into();
        let tx = self.cat_tx.clone();
        std::thread::spawn(move || {
            let client = net::http_client(25);
            let _ = tx.send(CatMsg::Bandung(catalog::fetch_bandung(&client)));
            let _ = tx.send(CatMsg::Bali(catalog::fetch_bali(&client)));
            let _ = tx.send(CatMsg::Extra(catalog::fetch_extra(&client)));
        });
        self.toast("Memuat ulang katalog dari server sumber…".into());
    }

    /// Putar DI DALAM aplikasi (v1.15): stream HLS didekode ffmpeg dan
    /// ditampilkan sebagai tekstur — tanpa jendela pemutar luar. Tipe lain
    /// (web/YouTube/Mataram web) tetap lewat pemutar luar/browser.
    fn start_live(&mut self, c: Cam) {
        self.stop_live();
        self.stop_wall();
        match net::spawn_live(&c.url) {
            Some((player, rx)) => {
                let name = self.store.display_name(&c);
                self.live = Some(LiveView {
                    cam: c,
                    name,
                    player,
                    rx,
                    tex: None,
                    frames: 0,
                    ended: false,
                    retried: false,
                });
                self.toast("Memutar di dalam aplikasi…".into());
            }
            None => {
                self.toast("ffmpeg tidak ditemukan — memakai pemutar luar".into());
                self.play_external(c);
            }
        }
    }

    fn stop_live(&mut self) {
        if let Some(lv) = self.live.take() {
            lv.player.stop();
        }
    }

    fn apply_action(&mut self, a: Action) {
        match a {
            Action::Play(c) => {
                if c.kind == "hls" && self.players.ffmpeg && !self.store.prefer_external {
                    self.start_live(c);
                } else {
                    self.play_external(c);
                }
            }
            Action::PlayExternal(c) => {
                self.play_external(c);
            }
            Action::Maps(c) => {
                let url = catalog::map_url(&self.store.display_name(&c), &c.area, c.lat, c.lng);
                let _ = open::that(url);
            }
            Action::TogglePin(url) => {
                if self.store.home.contains(&url) {
                    self.store.home.remove(&url);
                    self.toast("Dilepas dari Beranda".into());
                } else {
                    self.store.home.insert(url);
                    self.toast("Ditambahkan ke Beranda".into());
                }
                self.save_store();
            }
            Action::Rename(url) => {
                let buf = self
                    .catalog
                    .iter()
                    .find(|c| c.url == url)
                    .map(|c| self.store.display_name(c))
                    .unwrap_or_default();
                self.rename = Some((url, buf));
            }
            Action::Hide(c) => {
                if c.custom {
                    self.store.customs.retain(|x| x.url != c.url);
                    self.store.home.remove(&c.url);
                    self.store.names.remove(&c.url);
                    self.rebuild_catalog();
                    self.toast("CCTV dihapus".into());
                } else {
                    self.store.hidden.insert(c.url.clone());
                    self.store.home.remove(&c.url);
                    self.toast("Dihapus dari daftar — pulihkan di tab Tambah".into());
                }
                self.save_store();
            }
            Action::Restore(url) => {
                self.store.hidden.remove(&url);
                self.save_store();
                self.toast("CCTV dipulihkan ke daftar".into());
            }
        }
    }
}

impl eframe::App for App {
    fn on_exit(&mut self, _gl: Option<&eframe::glow::Context>) {
        // Jangan tinggalkan proses ffmpeg menggantung saat aplikasi ditutup.
        self.stop_live();
        self.stop_wall();
    }

    fn update(&mut self, ctx: &egui::Context, _frame: &mut eframe::Frame) {
        self.poll_channels(ctx);
        // Frame terbaru dari pemutar dalam aplikasi (buang yang tertinggal).
        if let Some(lv) = &mut self.live {
            let mut latest: Option<Vec<u8>> = None;
            loop {
                match lv.rx.try_recv() {
                    Ok(f) => latest = Some(f),
                    Err(std::sync::mpsc::TryRecvError::Empty) => break,
                    Err(std::sync::mpsc::TryRecvError::Disconnected) => {
                        lv.ended = true;
                        break;
                    }
                }
            }
            if let Some(f) = latest {
                lv.frames += 1;
                let ci = egui::ColorImage::from_rgb([net::LIVE_W, net::LIVE_H], &f);
                match &mut lv.tex {
                    Some(t) => t.set(ci, egui::TextureOptions::LINEAR),
                    None => {
                        lv.tex = Some(ctx.load_texture("live", ci, egui::TextureOptions::LINEAR));
                    }
                }
            }
            if !lv.ended {
                ctx.request_repaint_after(std::time::Duration::from_millis(50));
            }
        }
        // ffmpeg mati sebelum frame pertama (koneksi sumber tersendat) →
        // coba ulang sekali secara otomatis.
        let retry_cam = match &self.live {
            Some(lv) if lv.ended && lv.frames == 0 && !lv.retried => Some(lv.cam.clone()),
            _ => None,
        };
        if let Some(c) = retry_cam {
            self.start_live(c);
            if let Some(lv) = &mut self.live {
                lv.retried = true;
            }
        }
        // Dinding Beranda hanya hidup di tab Beranda tanpa layar penuh.
        if self.tab != Tab::Home || self.live.is_some() {
            if !self.wall.is_empty() {
                self.stop_wall();
            }
        }
        // Frame terbaru tiap video dinding → teksturnya (buang yang tertinggal).
        if !self.wall.is_empty() {
            let mut any_live = false;
            for (url, wp) in self.wall.iter_mut() {
                if wp.ended_at.is_some() {
                    continue;
                }
                any_live = true;
                let mut latest: Option<Vec<u8>> = None;
                loop {
                    match wp.rx.try_recv() {
                        Ok(f) => latest = Some(f),
                        Err(std::sync::mpsc::TryRecvError::Empty) => break,
                        Err(std::sync::mpsc::TryRecvError::Disconnected) => {
                            wp.ended_at = Some(Instant::now());
                            break;
                        }
                    }
                }
                if let Some(f) = latest {
                    wp.frames += 1;
                    let ci = egui::ColorImage::from_rgb([net::WALL_W, net::WALL_H], &f);
                    match &mut wp.tex {
                        Some(t) => t.set(ci, egui::TextureOptions::LINEAR),
                        None => {
                            wp.tex = Some(ctx.load_texture(
                                format!("wall-{url}"),
                                ci,
                                egui::TextureOptions::LINEAR,
                            ));
                        }
                    }
                }
            }
            if any_live {
                ctx.request_repaint_after(std::time::Duration::from_millis(100));
            }
        }
        let mut actions: Vec<Action> = Vec::new();

        egui::TopBottomPanel::top("header").show(ctx, |ui| {
            ui.add_space(6.0);
            ui.horizontal(|ui| {
                ui.heading("📹 PantauCCTV");
                ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                    ui.small(format!(
                        "{} CCTV • Pemutar: {} • ffmpeg: {}",
                        self.catalog.iter().filter(|c| self.visible(c)).count(),
                        self.players.describe(),
                        if self.players.ffmpeg { "✓" } else { "tidak ada" }
                    ));
                });
            });
            ui.horizontal(|ui| {
                if ui.selectable_label(self.tab == Tab::Home && self.live.is_none(), "🏠 Beranda").clicked() {
                    self.stop_live();
                    self.tab = Tab::Home;
                }
                if ui.selectable_label(self.tab == Tab::Explore && self.live.is_none(), "🔎 Jelajah").clicked() {
                    self.stop_live();
                    self.tab = Tab::Explore;
                }
                if ui.selectable_label(self.tab == Tab::Map && self.live.is_none(), "🗺 Peta").clicked() {
                    self.stop_live();
                    self.tab = Tab::Map;
                }
                if ui.selectable_label(self.tab == Tab::Add && self.live.is_none(), "➕ Tambah").clicked() {
                    self.stop_live();
                    self.tab = Tab::Add;
                }
                if ui.selectable_label(self.tab == Tab::Settings && self.live.is_none(), "⚙ Pengaturan").clicked() {
                    self.stop_live();
                    self.tab = Tab::Settings;
                }
                ui.separator();
                if ui
                    .button(if self.test_running { "🔌 Menguji…" } else { "🔌 Tes Koneksi" })
                    .on_hover_text("Uji koneksi aplikasi ke server CCTV")
                    .clicked()
                    && !self.test_running
                {
                    self.test_running = true;
                    self.test_result = None;
                    let (tx, rx) = channel::<Vec<(String, Result<String, String>)>>();
                    self.test_rx = Some(rx);
                    let players = self.players.clone();
                    std::thread::spawn(move || {
                        let _ = tx.send(net::connection_test(&players));
                    });
                }
                ui.small(&self.status_line);
                if let Some((msg, at)) = &self.toast {
                    if at.elapsed() < Duration::from_secs(5) {
                        ui.separator();
                        ui.small(egui::RichText::new(msg).color(egui::Color32::from_rgb(55, 224, 123)));
                    }
                }
            });
            ui.add_space(4.0);
        });

        egui::CentralPanel::default().show(ctx, |ui| {
            if self.live.is_some() {
                self.ui_live(ui, &mut actions);
            } else {
                match self.tab {
                    Tab::Home => self.ui_home(ui, &mut actions),
                    Tab::Explore => self.ui_explore(ui, &mut actions),
                    Tab::Add => self.ui_add(ui, &mut actions),
                    Tab::Map => self.ui_map(ui, &mut actions),
                    Tab::Settings => self.ui_settings(ui, &mut actions),
                }
            }
        });

        // Jendela ganti nama
        if let Some((url, buf)) = self.rename.clone() {
            let mut buf2 = buf;
            let mut open_win = true;
            let (mut save, mut reset, mut cancel) = (false, false, false);
            egui::Window::new("Ganti nama CCTV")
                .open(&mut open_win)
                .collapsible(false)
                .resizable(false)
                .anchor(egui::Align2::CENTER_CENTER, [0.0, 0.0])
                .show(ctx, |ui| {
                    ui.text_edit_singleline(&mut buf2);
                    ui.add_space(6.0);
                    ui.horizontal(|ui| {
                        if ui.button("Simpan").clicked() {
                            save = true;
                        }
                        if ui.button("Reset ke nama asli").clicked() {
                            reset = true;
                        }
                        if ui.button("Batal").clicked() {
                            cancel = true;
                        }
                    });
                });
            if save {
                if buf2.trim().is_empty() {
                    self.store.names.remove(&url);
                } else {
                    self.store.names.insert(url.clone(), buf2.trim().to_string());
                }
                self.save_store();
                self.rename = None;
            } else if reset {
                self.store.names.remove(&url);
                self.save_store();
                self.rename = None;
            } else if cancel || !open_win {
                self.rename = None;
            } else {
                self.rename = Some((url, buf2));
            }
        }

        // Jendela hasil Tes Koneksi
        if let Some(results) = self.test_result.clone() {
            let mut close = false;
            egui::Window::new("Hasil Tes Koneksi")
                .collapsible(false)
                .resizable(true)
                .default_width(560.0)
                .anchor(egui::Align2::CENTER_CENTER, [0.0, 0.0])
                .show(ctx, |ui| {
                    ui.small("Dijajaki dari aplikasi ini, lewat jaringan PC kamu saat ini:");
                    ui.add_space(4.0);
                    for (label, r) in &results {
                        match r {
                            Ok(msg) => {
                                ui.label(format!("✅ {label}: {msg}"));
                            }
                            Err(e) => {
                                ui.label(
                                    egui::RichText::new(format!("❌ {label}: {e}"))
                                        .color(egui::Color32::from_rgb(255, 90, 90)),
                                );
                            }
                        }
                    }
                    ui.add_space(6.0);
                    if ui.button("Tutup").clicked() {
                        close = true;
                    }
                });
            if close {
                self.test_result = None;
            }
        }

        // Jendela pesan error asli dari pemutar (bila ada kegagalan putar)
        if let Some((name, err)) = self.play_error.clone() {
            let mut close = false;
            egui::Window::new("Pemutar gagal")
                .collapsible(false)
                .resizable(true)
                .default_width(560.0)
                .anchor(egui::Align2::CENTER_CENTER, [0.0, 0.0])
                .show(ctx, |ui| {
                    ui.label(format!("Pemutar tidak bisa membuka: {name}"));
                    ui.small("Pesan error dari pemutar — catat/foto pesan ini bila melapor:");
                    ui.add_space(4.0);
                    egui::ScrollArea::vertical().max_height(220.0).show(ui, |ui| {
                        let text = if err.trim().is_empty() {
                            "(tidak ada pesan error — pemutar keluar begitu saja)".to_string()
                        } else {
                            err.clone()
                        };
                        ui.label(egui::RichText::new(text).monospace().size(11.0));
                    });
                    ui.add_space(6.0);
                    if ui.button("Tutup").clicked() {
                        close = true;
                    }
                });
            if close {
                self.play_error = None;
            }
        }

        for a in actions {
            self.apply_action(a);
        }
        ctx.request_repaint_after(Duration::from_millis(800));
    }
}

impl App {
    fn pinned(&self) -> Vec<Cam> {
        self.catalog
            .iter()
            .filter(|c| self.store.home.contains(&c.url) && self.visible(c))
            .cloned()
            .collect()
    }

    // ================= TONTON DALAM APLIKASI =================
    fn ui_live(&mut self, ui: &mut egui::Ui, actions: &mut Vec<Action>) {
        let mut want_stop = false;
        let mut want_external: Option<Cam> = None;
        if let Some(lv) = &self.live {
            ui.horizontal(|ui| {
                if ui.button("◀ Kembali").clicked() {
                    want_stop = true;
                }
                ui.heading(&lv.name);
                ui.small(format!("{} • {}", lv.cam.area, lv.cam.source));
            });
            ui.separator();
            if let Some(tex) = &lv.tex {
                let avail_w = ui.available_width();
                let avail_h = (ui.available_height() - 40.0).max(120.0);
                let scale = (avail_w / net::LIVE_W as f32).min(avail_h / net::LIVE_H as f32);
                let size = egui::vec2(net::LIVE_W as f32 * scale, net::LIVE_H as f32 * scale);
                ui.vertical_centered(|ui| {
                    ui.image((tex.id(), size));
                });
            } else {
                ui.add_space(80.0);
                ui.vertical_centered(|ui| {
                    ui.label("⏳ Menghubungkan ke stream…");
                });
                ui.add_space(80.0);
            }
            ui.horizontal(|ui| {
                ui.label(if lv.ended {
                    "⏹ Stream berakhir / terputus"
                } else if lv.frames == 0 {
                    "⏳ Menghubungkan ke stream…"
                } else {
                    "🔴 Langsung — di dalam aplikasi (tanpa suara)"
                });
                ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                    if ui.button("⏹ Berhenti").clicked() {
                        want_stop = true;
                    }
                    if ui.button("⤢ Putar di pemutar luar").clicked() {
                        want_external = Some(lv.cam.clone());
                    }
                });
            });
            // Khusus Malang: gerbang stream Pemkot sedang menolak jaringan
            // publik (IP_FORBIDDEN — situs resminya sendiri pun tidak bisa
            // memutar untuk umum sejak akhir Nov 2026). Jelaskan apa adanya.
            if lv.cam.url.contains("cctv.malangkota.go.id") && (lv.ended || lv.frames == 0) {
                ui.label("ℹ Server CCTV Pemkot Malang sedang membatasi akses dari jaringan publik — situs resminya pun sedang tidak bisa memutar video untuk umum. Ini dari pihak Pemkot Malang, bukan aplikasinya. Silakan coba lagi nanti.");
            }
        }
        if let Some(c) = want_external {
            actions.push(Action::PlayExternal(c));
        }
        if want_stop {
            self.stop_live();
        }
    }

    // ================= PENGATURAN =================
    fn ui_settings(&mut self, ui: &mut egui::Ui, _actions: &mut Vec<Action>) {
        egui::ScrollArea::vertical().show(ui, |ui| {
            ui.heading("⚙ Pengaturan");
            ui.add_space(6.0);

            ui.strong("Beranda — mode tonton");
            ui.small("Video langsung: CCTV HLS memutar langsung di kartu Beranda, klik kartu untuk memperbesar. Foto: pratinjau berupa foto yang diperbarui berkala. Mati: tanpa pratinjau (paling ringan).");
            ui.horizontal(|ui| {
                for (key, label) in
                    [("live", "🎬 Video langsung"), ("foto", "🖼 Foto"), ("mati", "⏸ Mati")]
                {
                    if ui.selectable_label(self.store.home_mode == key, label).clicked()
                        && self.store.home_mode != key
                    {
                        self.store.home_mode = key.to_string();
                        self.save_store();
                        self.toast(format!("Mode Beranda: {label}"));
                    }
                }
            });
            ui.add_space(4.0);
            ui.horizontal(|ui| {
                ui.label("Maks video live bersamaan:");
                for n in [2usize, 4, 6, 9, 12] {
                    if ui.selectable_label(self.store.wall_max == n, n.to_string()).clicked()
                        && self.store.wall_max != n
                    {
                        self.store.wall_max = n;
                        self.save_store();
                    }
                }
            });
            ui.horizontal(|ui| {
                ui.label("Kolom Beranda:");
                for n in [2usize, 3, 4] {
                    if ui.selectable_label(self.store.wall_cols == n, n.to_string()).clicked()
                        && self.store.wall_cols != n
                    {
                        self.store.wall_cols = n;
                        self.save_store();
                    }
                }
            });
            ui.add_space(10.0);
            ui.separator();

            ui.strong("Pemutar");
            ui.small("Ke mana CCTV dibuka saat diklik (Beranda, Jelajah, Peta):");
            ui.horizontal(|ui| {
                if ui
                    .selectable_label(!self.store.prefer_external, "Di dalam aplikasi")
                    .clicked()
                    && self.store.prefer_external
                {
                    self.store.prefer_external = false;
                    self.save_store();
                }
                if ui
                    .selectable_label(self.store.prefer_external, "Pemutar luar (mpv/VLC/ffplay)")
                    .clicked()
                    && !self.store.prefer_external
                {
                    self.store.prefer_external = true;
                    self.save_store();
                }
            });
            ui.small(format!(
                "Terdeteksi: {} • ffmpeg: {}",
                self.players.describe(),
                if self.players.ffmpeg {
                    "ada ✓"
                } else {
                    "tidak ada — putar dalam aplikasi & pratinjau nonaktif"
                }
            ));
            ui.add_space(10.0);
            ui.separator();

            ui.strong("Katalog & cache");
            ui.horizontal(|ui| {
                if ui.button("↻ Muat ulang katalog").clicked() {
                    self.refetch_catalog();
                }
                let tdir = store::tiles_dir();
                let (n_tiles, b_tiles) = dir_stats(&tdir);
                if ui
                    .add_enabled(
                        n_tiles > 0,
                        egui::Button::new(format!(
                            "🗑 Hapus cache ubin peta ({n_tiles} berkas, {:.1} MB)",
                            b_tiles as f64 / 1_048_576.0
                        )),
                    )
                    .clicked()
                {
                    let _ = std::fs::remove_dir_all(&tdir);
                    self.tiles.clear();
                    self.toast("Cache ubin peta dihapus".into());
                }
            });
            ui.add_space(10.0);
            ui.separator();

            ui.strong("Data kamu");
            let n_hidden = self.store.hidden.len();
            let n_names = self.store.names.len();
            let n_home = self.store.home.len();
            ui.horizontal(|ui| {
                if ui
                    .add_enabled(
                        n_hidden > 0,
                        egui::Button::new(format!("↩ Pulihkan semua CCTV terhapus ({n_hidden})")),
                    )
                    .clicked()
                {
                    self.store.hidden.clear();
                    self.save_store();
                    self.toast("Semua CCTV terhapus dipulihkan ke daftar".into());
                }
                if ui
                    .add_enabled(
                        n_names > 0,
                        egui::Button::new(format!("✎ Reset semua nama custom ({n_names})")),
                    )
                    .clicked()
                {
                    self.store.names.clear();
                    self.save_store();
                    self.toast("Semua nama custom direset ke nama asli".into());
                }
            });
            ui.add_space(4.0);
            ui.horizontal(|ui| {
                if self.confirm_clear {
                    if ui.button("Yakin kosongkan Beranda?").clicked() {
                        self.store.home.clear();
                        self.save_store();
                        self.confirm_clear = false;
                        self.toast("Beranda dikosongkan".into());
                    }
                    if ui.button("Batal").clicked() {
                        self.confirm_clear = false;
                    }
                } else if ui
                    .add_enabled(
                        n_home > 0,
                        egui::Button::new(format!("🗑 Kosongkan Beranda ({n_home})")),
                    )
                    .clicked()
                {
                    self.confirm_clear = true;
                }
            });
            ui.add_space(10.0);
            ui.separator();

            ui.strong("Tentang");
            ui.small(format!(
                "PantauCCTV Desktop v{} • {} CCTV di katalog • {} di Beranda • {} CCTV tambahan kamu",
                env!("CARGO_PKG_VERSION"),
                self.catalog.iter().filter(|c| self.visible(c)).count(),
                n_home,
                self.store.customs.len()
            ));
            ui.small(format!("Berkas data: {}", self.store_path.display()));
        });
    }


    /// Baris tombol Filter: baris kategori (pulau → provinsi → kota)
    /// tampil/sembunyi mengikuti tombol ini — hemat ruang layar
    /// (permintaan pengguna 9 Des 2026). Pilihan aktif diringkas kecil di
    /// samping tombol. Mengembalikan true bila tombol ✕ (atur ulang) diklik;
    /// pemanggil mengatur ulang field daerahnya sendiri.
    fn filter_toggle(&mut self, ui: &mut egui::Ui, area_sel: &str) -> bool {
        let mut reset = false;
        ui.horizontal(|ui| {
            let label = if self.filter_open { "Filter -" } else { "Filter +" };
            if ui.selectable_label(self.filter_open, label).clicked() {
                self.filter_open = !self.filter_open;
            }
            let mut parts: Vec<&str> = Vec::new();
            if self.island != "Semua" {
                parts.push(&self.island);
            }
            if self.province != "Semua" {
                parts.push(&self.province);
            }
            if area_sel != "Semua" && !area_sel.is_empty() {
                parts.push(area_sel);
            }
            if !parts.is_empty() {
                ui.small(parts.join(" > "));
                if ui.small_button("Reset").clicked() {
                    self.island = "Semua".into();
                    self.province = "Semua".into();
                    reset = true;
                }
            }
        });
        reset
    }

    // ================= PETA =================
    fn ui_map(&mut self, ui: &mut egui::Ui, actions: &mut Vec<Action>) {
        // Chip pulau → provinsi → daerah — hanya daerah berkoordinat.
        if self.filter_toggle(ui, &self.map_area.clone()) {
            self.map_area = String::new();
        }
        let ichips = island_chips(
            self.catalog.iter().filter(|c| self.visible(c) && c.lat != 0.0),
        );
        if self.filter_open {
        ui.horizontal_wrapped(|ui| {
            for (key, label) in &ichips {
                if ui.selectable_label(&self.island == key, label).clicked() {
                    self.island = key.clone();
                    self.province = "Semua".into();
                }
            }
        });
        }
        let pchips = province_chips(
            self.catalog.iter().filter(|c| self.visible(c) && c.lat != 0.0),
            &self.island,
        );
        if self.province != "Semua" && !pchips.iter().any(|(k, _)| *k == self.province) {
            self.province = "Semua".into();
        }
        if self.filter_open {
        ui.horizontal_wrapped(|ui| {
            for (key, label) in &pchips {
                if ui.selectable_label(&self.province == key, label).clicked() {
                    self.province = key.clone();
                }
            }
        });
        }
        let chips = area_chips(
            self.catalog.iter().filter(|c| {
                self.visible(c) && c.lat != 0.0 && in_selection(c, &self.island, &self.province)
            }),
            false,
        );
        if self.map_area.is_empty() || !chips.iter().any(|(k, _)| *k == self.map_area) {
            self.map_area = if chips.iter().any(|(k, _)| k == "Bandung") {
                "Bandung".into()
            } else {
                chips.first().map(|(k, _)| k.clone()).unwrap_or_default()
            };
        }
        if self.filter_open {
        ui.horizontal_wrapped(|ui| {
            for (key, label) in &chips {
                if ui.selectable_label(self.map_area == *key, label).clicked() {
                    self.map_area = key.clone();
                }
            }
        });
        }
        // Titik dihitung SETELAH chip: klik chip mengubah map_area di tengah
        // frame yang sama — bila pts dihitung sebelum chip, fit peta tertinggal
        // satu daerah (bug v1.10 awal: peta menampilkan daerah sebelumnya).
        let pts: Vec<Cam> = self
            .catalog
            .iter()
            .filter(|c| {
                self.visible(c) && c.lat != 0.0 && c.lng != 0.0 && c.area == self.map_area
            })
            .cloned()
            .collect();
        for c in &pts {
            self.ensure_probe(c);
        }
        ui.small(format!(
            "{} CCTV di peta • merah = offline • klik titik untuk memilih, klik 2× untuk langsung menonton",
            pts.len()
        ));
        ui.add_space(4.0);

        let sel_cam = self
            .map_selected
            .as_ref()
            .and_then(|u| pts.iter().find(|c| &c.url == u))
            .cloned();

        let avail = ui.available_rect_before_wrap();
        let bar_h = 46.0;
        let map_rect = egui::Rect::from_min_max(
            avail.min,
            egui::pos2(avail.max.x, (avail.max.y - bar_h).max(avail.min.y)),
        );
        let bar_rect = egui::Rect::from_min_max(
            egui::pos2(avail.min.x, avail.max.y - bar_h + 8.0),
            avail.max,
        );
        if map_rect.height() > 80.0 {
            if let Some(c) = self.paint_map(ui, map_rect, &pts) {
                actions.push(Action::Play(c));
            }
        }
        ui.allocate_ui_at_rect(bar_rect, |ui| {
            ui.horizontal(|ui| {
                if let Some(c) = &sel_cam {
                    if ui.button("▶ Tonton").clicked() {
                        actions.push(Action::Play(c.clone()));
                    }
                    if ui.button("🗺 Maps").clicked() {
                        actions.push(Action::Maps(c.clone()));
                    }
                    let on_pin = self.store.home.contains(&c.url);
                    if ui
                        .button(if on_pin { "★ Di Beranda" } else { "＋ Beranda" })
                        .clicked()
                    {
                        actions.push(Action::TogglePin(c.url.clone()));
                    }
                    ui.vertical(|ui| {
                        ui.strong(self.store.display_name(c));
                        ui.small(format!("{} • {}", c.area, c.source));
                    });
                } else {
                    ui.small("Belum ada CCTV dipilih — klik salah satu titik di peta.");
                }
            });
        });
    }

    fn paint_map(&mut self, ui: &mut egui::Ui, rect: egui::Rect, pts: &[Cam]) -> Option<Cam> {
        let resp = ui.allocate_rect(rect, egui::Sense::click_and_drag());
        let painter = ui.painter_at(rect);
        painter.rect_filled(rect, 0.0, egui::Color32::from_rgb(16, 22, 19));
        if pts.is_empty() {
            painter.text(
                rect.center(),
                egui::Align2::CENTER_CENTER,
                "Tidak ada CCTV berkoordinat di daerah ini",
                egui::FontId::proportional(14.0),
                egui::Color32::GRAY,
            );
            return None;
        }
        // Pas-kan peta ke daerah setiap kali daerah berubah.
        if self.map_fitted != self.map_area {
            let (mut la0, mut la1, mut ln0, mut ln1) =
                (f64::MAX, f64::MIN, f64::MAX, f64::MIN);
            for c in pts {
                la0 = la0.min(c.lat);
                la1 = la1.max(c.lat);
                ln0 = ln0.min(c.lng);
                ln1 = ln1.max(c.lng);
            }
            self.map_center = ((la0 + la1) / 2.0, (ln0 + ln1) / 2.0);
            let mut z = 3u8;
            for cand in (3..=17u8).rev() {
                let (x0, y0) = world_px(la1, ln0, cand as f64);
                let (x1, y1) = world_px(la0, ln1, cand as f64);
                if (x1 - x0) <= rect.width() as f64 - 60.0
                    && (y1 - y0) <= rect.height() as f64 - 60.0
                {
                    z = cand;
                    break;
                }
            }
            // Ganti daerah = langsung pas, tanpa animasi.
            self.map_zoom = z as f64;
            self.map_zoom_target = z as f64;
            self.map_zoom_anchor = None;
            self.map_fitted = self.map_area.clone();
        }

        let mut zoom = self.map_zoom;
        let (mut cx, mut cy) = world_px(self.map_center.0, self.map_center.1, zoom);
        if resp.dragged() {
            let d = resp.drag_delta();
            cx -= d.x as f64;
            cy -= d.y as f64;
        }
        // Roda mouse hanya mengubah zoom TARGET (boleh pecahan); zoom tampil
        // mengejarnya dengan animasi peredam di bawah → gerakan mulus, tidak
        // meloncat satu level seperti sebelumnya (keluhan pengguna di v1.11).
        if resp.hovered() {
            let scroll = ui.input(|i| i.smooth_scroll_delta.y);
            if scroll != 0.0 {
                self.map_zoom_target =
                    (self.map_zoom_target + scroll as f64 * 0.0125).clamp(3.0, 18.0);
                self.map_zoom_anchor = resp.hover_pos();
                self.map_zoom_wheel_at = Some(Instant::now());
            }
        }
        // Gerakan roda sudah berhenti & zoom hampir sampai → rapikan target ke
        // level bulat terdekat agar ubin tampil tajam (tidak berhenti buram).
        if let Some(t) = self.map_zoom_wheel_at {
            if t.elapsed() > Duration::from_millis(180)
                && self.map_zoom_target.fract() != 0.0
                && (self.map_zoom_target - zoom).abs() < 0.05
            {
                self.map_zoom_target = self.map_zoom_target.round().clamp(3.0, 18.0);
            }
        }
        // Animasi zoom: kejar target dengan peredam eksponensial, berjangkar
        // pada titik geografis di bawah kursor (atau tengah peta untuk tombol).
        if (self.map_zoom_target - zoom).abs() > 0.0005 {
            let old = zoom;
            let dt = ui.input(|i| i.stable_dt).min(0.05) as f64;
            let k = 1.0 - (-dt * 12.0).exp();
            zoom += (self.map_zoom_target - zoom) * k;
            if (self.map_zoom_target - zoom).abs() <= 0.002 {
                zoom = self.map_zoom_target;
            }
            let anchor = self.map_zoom_anchor.unwrap_or_else(|| rect.center());
            let wx = cx + (anchor.x - rect.center().x) as f64;
            let wy = cy + (anchor.y - rect.center().y) as f64;
            let (la, ln) = latlng_from_world(wx, wy, old);
            let (nx, ny) = world_px(la, ln, zoom);
            cx = nx - (anchor.x - rect.center().x) as f64;
            cy = ny - (anchor.y - rect.center().y) as f64;
            ui.ctx().request_repaint();
        } else {
            zoom = self.map_zoom_target;
            self.map_zoom_anchor = None;
        }
        let (la, ln) = latlng_from_world(cx, cy, zoom);
        self.map_center = (la.clamp(-85.0, 85.0), ln.clamp(-180.0, 180.0));
        self.map_zoom = zoom;
        let (cx, cy) = world_px(self.map_center.0, self.map_center.1, zoom);
        let origin = egui::vec2(
            rect.min.x - (cx - rect.width() as f64 / 2.0) as f32,
            rect.min.y - (cy - rect.height() as f64 / 2.0) as f32,
        );

        // Ubin peta yang menutupi layar. Ubin diambil dari level bulat
        // terdekat lalu diskalakan ke zoom pecahan (ts) — kunci animasi mulus;
        // saat berhenti di level bulat, ts = 256 dan ubin tampil tajam.
        let tile_z = zoom.round().clamp(3.0, 18.0) as u8;
        let ts = 256.0 * 2f64.powf(zoom - tile_z as f64);
        let tx0 = ((cx - rect.width() as f64 / 2.0) / ts).floor() as i64;
        let ty0 = ((cy - rect.height() as f64 / 2.0) / ts).floor() as i64;
        let tx1 = ((cx + rect.width() as f64 / 2.0) / ts).floor() as i64;
        let ty1 = ((cy + rect.height() as f64 / 2.0) / ts).floor() as i64;
        let n = 1i64 << tile_z;
        let mut loading = self
            .tiles
            .values()
            .filter(|t| matches!(t, TileState::Loading))
            .count();
        for ty in ty0..=ty1 {
            for tx in tx0..=tx1 {
                if tx < 0 || ty < 0 || tx >= n || ty >= n {
                    continue;
                }
                let key = (tile_z, tx as u32, ty as u32);
                let pos = egui::pos2(
                    origin.x + (tx as f64 * ts) as f32,
                    origin.y + (ty as f64 * ts) as f32,
                );
                let trect =
                    egui::Rect::from_min_size(pos, egui::vec2(ts as f32, ts as f32));
                match self.tiles.get(&key) {
                    Some(TileState::Ready(tex)) => {
                        painter.image(
                            tex.id(),
                            trect,
                            egui::Rect::from_min_max(egui::pos2(0.0, 0.0), egui::pos2(1.0, 1.0)),
                            egui::Color32::WHITE,
                        );
                    }
                    Some(_) => {
                        painter.rect_filled(trect, 0.0, egui::Color32::from_rgb(24, 32, 28));
                    }
                    None => {
                        painter.rect_filled(trect, 0.0, egui::Color32::from_rgb(24, 32, 28));
                        // Selama animasi zoom berjalan, JANGAN minta ubin baru
                        // (antrean pekerja kebanjiran ubin level antara yang
                        // langsung usang); minta hanya setelah zoom menetap.
                        if loading < 24 && (self.map_zoom_target - zoom).abs() <= 0.02 {
                            self.tiles.insert(key, TileState::Loading);
                            let _ = self.tile_tx.send(key);
                            loading += 1;
                        }
                    }
                }
            }
        }
        if loading > 0 {
            ui.ctx().request_repaint_after(Duration::from_millis(250));
        }

        // Deteksi klik MANUAL: resp.clicked() bawaan egui batal oleh gerakan
        // mouse sekecil apa pun saat menekan (klik berubah jadi drag), sehingga
        // di PC titik terasa tidak bisa diklik (dilaporkan pengguna di v1.10).
        // Di sini klik = tekan & lepas dalam radius 9px, toleransi titik 16px.
        if ui.input(|i| i.pointer.primary_pressed()) {
            self.map_press = ui.input(|i| i.pointer.press_origin());
        }
        let mut click_pos: Option<egui::Pos2> = None;
        if ui.input(|i| i.pointer.primary_released()) {
            if let (Some(p0), Some(p1)) =
                (self.map_press, ui.input(|i| i.pointer.interact_pos()))
            {
                if rect.contains(p0) && rect.contains(p1) && p0.distance(p1) <= 9.0 {
                    click_pos = Some(p1);
                }
            }
            self.map_press = None;
        }
        let dbl_pos = if ui.input(|i| i.pointer.button_double_clicked(egui::PointerButton::Primary)) {
            ui.input(|i| i.pointer.interact_pos())
                .filter(|p| rect.contains(*p))
        } else {
            None
        };

        // Titik-titik CCTV, berwarna sesuai status probe: hijau online,
        // merah offline, abu-abu belum dicek.
        let hover_pos = resp.hover_pos();
        let mut hovered: Option<(String, egui::Pos2)> = None;
        let mut clicked_url: Option<String> = None;
        let mut play_cam: Option<Cam> = None;
        for c in pts {
            let (wx, wy) = world_px(c.lat, c.lng, zoom);
            let p = egui::pos2(origin.x + wx as f32, origin.y + wy as f32);
            if !rect.expand(20.0).contains(p) {
                continue;
            }
            let sel = self.map_selected.as_deref() == Some(c.url.as_str());
            if let Some(h) = hover_pos {
                if h.distance(p) <= 14.0 {
                    hovered = Some((self.store.display_name(c), p));
                }
            }
            if let Some(cp) = click_pos {
                if cp.distance(p) <= 16.0 {
                    clicked_url = Some(c.url.clone());
                }
            }
            if let Some(dp) = dbl_pos {
                if dp.distance(p) <= 16.0 {
                    clicked_url = Some(c.url.clone());
                    play_cam = Some(c.clone());
                }
            }
            let (fill, ring) = match self.probes.get(&c.url).and_then(|s| s.status) {
                Some(true) => (
                    egui::Color32::from_rgb(55, 224, 123),
                    egui::Color32::from_rgb(8, 46, 24),
                ),
                Some(false) => (
                    egui::Color32::from_rgb(229, 72, 77),
                    egui::Color32::from_rgb(77, 11, 14),
                ),
                None => (
                    egui::Color32::from_rgb(138, 143, 140),
                    egui::Color32::from_rgb(58, 63, 60),
                ),
            };
            let r = if sel { 9.0 } else { 7.0 };
            painter.circle_filled(p, r, fill);
            painter.circle_stroke(
                p,
                r,
                egui::Stroke::new(
                    if sel { 2.5 } else { 2.0 },
                    if sel { egui::Color32::WHITE } else { ring },
                ),
            );
        }
        if let Some(u) = clicked_url {
            self.map_selected = Some(u);
        }
        if let Some((nm, p)) = hovered {
            ui.output_mut(|o| o.cursor_icon = egui::CursorIcon::PointingHand);
            let galley = painter.layout_no_wrap(
                nm,
                egui::FontId::proportional(12.0),
                egui::Color32::WHITE,
            );
            let trect = egui::Rect::from_center_size(
                egui::pos2(p.x, p.y - 24.0),
                galley.size() + egui::vec2(12.0, 6.0),
            );
            painter.rect_filled(trect, 6.0, egui::Color32::from_black_alpha(200));
            painter.galley(trect.min + egui::vec2(6.0, 3.0), galley, egui::Color32::WHITE);
        }

        // Atribusi wajib OpenStreetMap.
        painter.text(
            egui::pos2(rect.max.x - 6.0, rect.max.y - 6.0),
            egui::Align2::RIGHT_BOTTOM,
            "© OpenStreetMap contributors",
            egui::FontId::proportional(10.0),
            egui::Color32::from_white_alpha(170),
        );

        // Tombol zoom: ikut dianimasikan (target digeser satu level, berjangkar
        // di tengah peta).
        for (i, (label, dz)) in [("+", 1.0f64), ("−", -1.0f64)].iter().enumerate() {
            let brect = egui::Rect::from_min_size(
                egui::pos2(rect.max.x - 46.0, rect.min.y + 10.0 + i as f32 * 40.0),
                egui::vec2(34.0, 34.0),
            );
            if ui
                .put(brect, egui::Button::new(egui::RichText::new(*label).size(18.0)))
                .clicked()
            {
                self.map_zoom_target =
                    (self.map_zoom_target.round() + dz).clamp(3.0, 18.0);
                self.map_zoom_anchor = None;
                self.map_zoom_wheel_at = Some(Instant::now());
            }
        }
        play_cam
    }

    fn ui_home(&mut self, ui: &mut egui::Ui, actions: &mut Vec<Action>) {
        let pinned_all = self.pinned();
        ui.horizontal(|ui| {
            ui.text_edit_singleline(&mut self.home_search);
            ui.label("Filter Beranda…");
            if !pinned_all.is_empty() {
                ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                    if self.confirm_clear {
                        if ui.button("Yakin kosongkan?").clicked() {
                            self.store.home.clear();
                            self.save_store();
                            self.confirm_clear = false;
                            self.toast("Beranda dikosongkan".into());
                        }
                        if ui.button("Batal").clicked() {
                            self.confirm_clear = false;
                        }
                    } else if ui.button("🗑 Kosongkan").clicked() {
                        self.confirm_clear = true;
                    }
                });
            }
        });
        // Chip pulau lalu chip daerah dari CCTV ter-pin (urut jumlah terbanyak
        // + label jumlah). Dibungkus (wrap) — tanpa scrollbar horizontal.
        if self.filter_toggle(ui, &self.home_area.clone()) {
            self.home_area = "Semua".into();
        }
        let ichips = island_chips(pinned_all.iter());
        if self.filter_open {
        ui.horizontal_wrapped(|ui| {
            for (key, label) in &ichips {
                if ui.selectable_label(&self.island == key, label).clicked() {
                    self.island = key.clone();
                    self.province = "Semua".into();
                    self.home_area = "Semua".into();
                }
            }
        });
        }
        let pchips = province_chips(pinned_all.iter(), &self.island);
        if self.province != "Semua" && !pchips.iter().any(|(k, _)| *k == self.province) {
            self.province = "Semua".into();
        }
        if self.filter_open {
        ui.horizontal_wrapped(|ui| {
            for (key, label) in &pchips {
                if ui.selectable_label(&self.province == key, label).clicked() {
                    self.province = key.clone();
                    self.home_area = "Semua".into();
                }
            }
        });
        }
        let chips = area_chips(
            pinned_all
                .iter()
                .filter(|c| in_selection(c, &self.island, &self.province)),
            true,
        );
        if self.filter_open {
        ui.horizontal_wrapped(|ui| {
            for (key, label) in &chips {
                if ui.selectable_label(&self.home_area == key, label).clicked() {
                    self.home_area = key.clone();
                }
            }
        });
        }
        ui.separator();

        let q = self.home_search.trim().to_lowercase();
        let pinned: Vec<Cam> = pinned_all
            .into_iter()
            .filter(|c| {
                in_selection(c, &self.island, &self.province)
                    && (self.home_area == "Semua" || c.area == self.home_area)
                    && (q.is_empty()
                        || format!("{} {} {}", self.store.display_name(c), c.area, c.source)
                            .to_lowercase()
                            .contains(&q))
            })
            .collect();

        if pinned.is_empty() {
            ui.label("Belum ada CCTV di Beranda. Buka tab Jelajah, lalu klik \"＋ Beranda\" pada CCTV yang kamu mau.");
            return;
        }
        for c in &pinned {
            self.ensure_probe(c);
        }

        // Visibilitas dicatat ulang tiap frame oleh home_card; penjadwalan
        // foto berjalan SETELAH grid digambar, memakai data frame ini.
        self.visible_home.clear();
        let cols = self.store.wall_cols.max(1);
        egui::ScrollArea::vertical().show(ui, |ui| {
            egui::Grid::new("home_grid")
                .num_columns(cols)
                .spacing([14.0, 14.0])
                .show(ui, |ui| {
                    for (i, c) in pinned.iter().enumerate() {
                        self.home_card(ui, c, actions);
                        if i % cols == cols - 1 {
                            ui.end_row();
                        }
                    }
                });
        });
        self.manage_wall(&pinned);
        self.schedule_frames(&pinned);
    }

    fn home_card(&mut self, ui: &mut egui::Ui, c: &Cam, actions: &mut Vec<Action>) {
        // Menu konteks HANYA pada foto/label nama — JANGAN pada seluruh kartu:
        // context_menu pada response grup menaruh lapisan penangkap klik di atas
        // seluruh kartu sehingga tombol di dalamnya mati (bug v1.0–v1.5:
        // Tonton/Maps/Lepas di Beranda tidak bisa ditekan).
        let card_menu = |resp: &egui::Response, actions: &mut Vec<Action>| {
            resp.context_menu(|ui| {
                if ui.button("▶ Tonton").clicked() {
                    actions.push(Action::Play(c.clone()));
                    ui.close_menu();
                }
                if ui.button("📍 Lokasi di Google Maps").clicked() {
                    actions.push(Action::Maps(c.clone()));
                    ui.close_menu();
                }
                if ui.button("✎ Ganti nama (custom)").clicked() {
                    actions.push(Action::Rename(c.url.clone()));
                    ui.close_menu();
                }
                if ui.button("🗑 Hapus dari daftar").clicked() {
                    actions.push(Action::Hide(c.clone()));
                    ui.close_menu();
                }
            });
        };
        let group_resp = ui.group(|ui| {
            ui.set_width(272.0);
            ui.vertical(|ui| {
                // Area pratinjau — KLIK = perbesar (putar layar penuh); tidak
                // ada tombol Tonton di Beranda (permintaan pengguna v1.16).
                // Mode "live": CCTV HLS memutar video langsung di kartu ini.
                let size = egui::vec2(264.0, 148.0);
                let wall_tex = if self.store.home_mode == "live" {
                    self.wall.get(&c.url).and_then(|w| w.tex.clone())
                } else {
                    None
                };
                let photo_tex = if self.store.home_mode != "mati" {
                    self.frames.get(&c.url).and_then(|f| f.tex.clone())
                } else {
                    None
                };
                if let Some(tex) = wall_tex.or(photo_tex) {
                    let resp = ui.add(
                        egui::Image::new((tex.id(), size)).sense(egui::Sense::click()),
                    );
                    if resp.clicked() {
                        actions.push(Action::Play(c.clone()));
                    }
                    card_menu(&resp, actions);
                } else {
                    let (rect, resp) =
                        ui.allocate_exact_size(size, egui::Sense::click());
                    ui.painter().rect_filled(rect, 4.0, egui::Color32::from_rgb(10, 15, 20));
                    let label = if c.kind == "web" {
                        "🌐 Portal Web — klik untuk membuka"
                    } else if self.store.home_mode == "mati" {
                        "Pratinjau mati — klik untuk menonton"
                    } else if self.store.home_mode == "live" && c.kind == "hls" {
                        if self.players.ffmpeg {
                            "⏳ Menghubungkan video…"
                        } else {
                            "ffmpeg tidak ada — klik untuk memutar"
                        }
                    } else if self.players.ffmpeg {
                        "Memuat foto…"
                    } else {
                        "Klik untuk memutar"
                    };
                    ui.painter().text(
                        rect.center(),
                        egui::Align2::CENTER_CENTER,
                        label,
                        egui::FontId::proportional(13.0),
                        egui::Color32::GRAY,
                    );
                    if resp.clicked() {
                        actions.push(Action::Play(c.clone()));
                    }
                    card_menu(&resp, actions);
                }
                let name_resp = ui.label(egui::RichText::new(self.store.display_name(c)).strong());
                card_menu(&name_resp, actions);
                ui.small(format!("{} • {}", c.area, catalog::type_label(&c.kind)));
                let (dot, _) = self.status_dot(&c.url);
                ui.label(dot);
                ui.horizontal(|ui| {
                    if ui.button("📍 Maps").clicked() {
                        actions.push(Action::Maps(c.clone()));
                    }
                    if ui.button("★ Lepas").clicked() {
                        actions.push(Action::TogglePin(c.url.clone()));
                    }
                });
            });
        });
        // Catat kartu yang benar-benar terlihat di layar (untuk penjadwalan
        // foto v1.8: yang di luar layar tidak diambil fotonya).
        if group_resp.response.rect.intersects(ui.clip_rect()) {
            self.visible_home.insert(c.url.clone());
        }
    }

    fn ui_explore(&mut self, ui: &mut egui::Ui, actions: &mut Vec<Action>) {
        ui.horizontal(|ui| {
            ui.text_edit_singleline(&mut self.search);
            ui.label("Cari nama CCTV / daerah…");
        });
        // Chip pulau lalu chip daerah (hierarki pulau → daerah): urut jumlah
        // kamera terbanyak, label memuat jumlahnya. Dibungkus (wrap) —
        // scrollbar horizontal pada daftar daerah yang panjang mengganggu
        // (keluhan pengguna v1.13).
        if self.filter_toggle(ui, &self.area.clone()) {
            self.area = "Semua".into();
            self.shown = PAGE;
        }
        let ichips = island_chips(self.catalog.iter().filter(|c| self.visible(c)));
        if self.filter_open {
        ui.horizontal_wrapped(|ui| {
            for (key, label) in &ichips {
                if ui.selectable_label(&self.island == key, label).clicked() {
                    self.island = key.clone();
                    self.province = "Semua".into();
                    self.area = "Semua".into();
                    self.shown = PAGE;
                }
            }
        });
        }
        let pchips = province_chips(self.catalog.iter().filter(|c| self.visible(c)), &self.island);
        if self.province != "Semua" && !pchips.iter().any(|(k, _)| *k == self.province) {
            self.province = "Semua".into();
        }
        if self.filter_open {
        ui.horizontal_wrapped(|ui| {
            for (key, label) in &pchips {
                if ui.selectable_label(&self.province == key, label).clicked() {
                    self.province = key.clone();
                    self.area = "Semua".into();
                    self.shown = PAGE;
                }
            }
        });
        }
        let chips = area_chips(
            self.catalog
                .iter()
                .filter(|c| self.visible(c) && in_selection(c, &self.island, &self.province)),
            true,
        );
        if self.filter_open {
        ui.horizontal_wrapped(|ui| {
            for (key, label) in &chips {
                if ui.selectable_label(&self.area == key, label).clicked() {
                    self.area = key.clone();
                    self.shown = PAGE;
                }
            }
        });
        }
        ui.separator();

        let q = self.search.trim().to_lowercase();
        let filtered: Vec<Cam> = self
            .catalog
            .iter()
            .filter(|c| self.visible(c))
            .filter(|c| in_selection(c, &self.island, &self.province))
            .filter(|c| self.area == "Semua" || c.area == self.area)
            .filter(|c| {
                q.is_empty()
                    || format!(
                        "{} {} {} {}",
                        self.store.display_name(c),
                        c.name,
                        c.area,
                        c.source
                    )
                    .to_lowercase()
                    .contains(&q)
            })
            .cloned()
            .collect();
        ui.small(format!("Menampilkan {} dari {} CCTV", filtered.len().min(self.shown), filtered.len()));
        if filtered.is_empty() {
            ui.label("Tidak ada CCTV yang cocok.");
            return;
        }
        let take = filtered.len().min(self.shown);
        for c in &filtered[..take] {
            self.ensure_probe(c);
        }
        egui::ScrollArea::vertical().show(ui, |ui| {
            for c in &filtered[..take] {
                ui.horizontal(|ui| {
                    let (dot, _) = self.status_dot(&c.url);
                    ui.vertical(|ui| {
                        ui.label(egui::RichText::new(self.store.display_name(c)).strong());
                        ui.small(format!(
                            "{} • {} • {}",
                            c.area,
                            catalog::type_label(&c.kind),
                            c.source
                        ));
                        ui.label(dot);
                    });
                    ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                        if ui.button("🗑").on_hover_text("Hapus dari daftar").clicked() {
                            actions.push(Action::Hide(c.clone()));
                        }
                        if ui.button("✎").on_hover_text("Ganti nama (custom)").clicked() {
                            actions.push(Action::Rename(c.url.clone()));
                        }
                        if ui.button("📍").on_hover_text("Lokasi di Google Maps").clicked() {
                            actions.push(Action::Maps(c.clone()));
                        }
                        let on = self.store.home.contains(&c.url);
                        if ui.button(if on { "★ Di Beranda" } else { "＋ Beranda" }).clicked() {
                            actions.push(Action::TogglePin(c.url.clone()));
                        }
                        if ui.button("▶ Tonton").clicked() {
                            actions.push(Action::Play(c.clone()));
                        }
                    });
                });
                ui.separator();
            }
            if filtered.len() > take {
                if ui
                    .button(format!("Muat lebih banyak ({} kamera lagi)", filtered.len() - take))
                    .clicked()
                {
                    self.shown += PAGE;
                }
            }
        });
    }

    fn ui_add(&mut self, ui: &mut egui::Ui, actions: &mut Vec<Action>) {
        egui::ScrollArea::vertical().show(ui, |ui| {
            ui.heading("Tambah CCTV Sendiri");
            ui.add_space(6.0);
            egui::Grid::new("add_form").num_columns(2).spacing([10.0, 8.0]).show(ui, |ui| {
                ui.label("Nama CCTV");
                ui.text_edit_singleline(&mut self.add_name);
                ui.end_row();
                ui.label("Daerah / Kota");
                ui.text_edit_singleline(&mut self.add_area);
                ui.end_row();
                ui.label("URL stream / halaman");
                ui.text_edit_singleline(&mut self.add_url);
                ui.end_row();
                ui.label("Jenis sumber");
                egui::ComboBox::from_id_salt("add_kind")
                    .selected_text(["Video langsung (.m3u8 / .mp4)", "Halaman web / portal", "Gambar / MJPEG"][self.add_kind])
                    .show_ui(ui, |ui| {
                        ui.selectable_value(&mut self.add_kind, 0, "Video langsung (.m3u8 / .mp4)");
                        ui.selectable_value(&mut self.add_kind, 1, "Halaman web / portal");
                        ui.selectable_value(&mut self.add_kind, 2, "Gambar / MJPEG");
                    });
                ui.end_row();
            });
            ui.checkbox(&mut self.add_home, "Langsung tampilkan di Beranda");
            ui.add_space(6.0);
            if ui.button("Simpan CCTV").clicked() {
                let name = self.add_name.trim().to_string();
                let url = self.add_url.trim().to_string();
                if name.is_empty() || url.is_empty() {
                    self.toast("Nama dan URL wajib diisi".into());
                } else if !url.starts_with("http://") && !url.starts_with("https://") {
                    self.toast("URL harus diawali http:// atau https://".into());
                } else {
                    let area = if self.add_area.trim().is_empty() {
                        "Custom".to_string()
                    } else {
                        self.add_area.trim().to_string()
                    };
                    let mut kind = ["hls", "web", "img"][self.add_kind].to_string();
                    if url.contains(".m3u8") || url.ends_with(".mp4") {
                        kind = "hls".into();
                    }
                    if url.contains("relay-cctv.mataramkota.go.id") {
                        kind = "hlsweb".into();
                    }
                    let cam = Cam::new(&name, &area, "Ditambahkan sendiri", url.clone(), &kind, true);
                    self.store.customs.push(cam);
                    if self.add_home {
                        self.store.home.insert(url);
                    }
                    self.save_store();
                    self.rebuild_catalog();
                    self.add_name.clear();
                    self.add_area.clear();
                    self.add_url.clear();
                    self.toast("CCTV tersimpan".into());
                    self.tab = Tab::Home;
                }
            }

            // Tutorial menambah CCTV (v1.17)
            ui.add_space(18.0);
            ui.heading("📖 Tutorial Tambah CCTV");
            ui.add_space(4.0);
            ui.strong("A. CCTV Publik (kamera umum dari internet)");
            ui.label("1. Buka situs CCTV resmi daerah/lembaganya di browser (mis. situs ATCS / Dishub kota).\n2. Salin alamat stream salah satu kameranya — umumnya berakhiran .m3u8 (alamat tautan video/playlist di situs itu).\n3. Isi formulir di atas: Nama & Daerah bebas, tempel alamat tadi di kolom URL.\n4. Pilih jenis \"Video langsung (.m3u8 / .mp4)\", centang \"Langsung tampilkan di Beranda\", lalu Simpan CCTV.\n5. Klik CCTV-nya di Beranda/Jelajah untuk menonton. Bila yang kamu punya alamat halamannya (bukan stream), pilih jenis \"Halaman web / portal\".");
            ui.add_space(6.0);
            ui.strong("B. CCTV Pribadi (kamera rumah/kantor sendiri)");
            ui.label("1. Cara termudah: PC dan kamera berada di jaringan/Wi-Fi yang sama. Ambil alamat stream dari kamera/NVR/aplikasi kameramu — umumnya MJPEG (mis. http://192.168.1.10:8080/video) atau HLS (berakhiran .m3u8).\n2. Contoh praktis: pasang aplikasi \"IP Webcam\" di HP Android lama, jalankan server-nya — alamatnya seperti http://192.168.1.5:8080/video, itu sudah jadi CCTV pribadi.\n3. Isi formulir di atas: Nama mis. \"Depan Rumah\", Daerah mis. \"Rumah\", tempel alamat stream-nya.\n4. Pilih jenis sesuai alamat: untuk .m3u8 pilih \"Video langsung\"; untuk MJPEG pilih \"Gambar / MJPEG\"; untuk halaman aplikasi kamera pilih \"Halaman web / portal\".\n5. Centang \"Langsung tampilkan di Beranda\", lalu Simpan CCTV.\nCatatan: alamat rtsp:// belum bisa diputar langsung — pakai keluaran MJPEG/HLS dari kamera/NVR. Untuk menonton dari luar rumah, kamera harus bisa dijangkau dari internet (IP publik/DDNS/VPN) — berhati-hatilah membuka akses kamera ke internet.");
            ui.add_space(6.0);

            // CCTV terhapus (katalog) — bisa dipulihkan
            let hidden: Vec<Cam> = self
                .catalog
                .iter()
                .filter(|c| self.store.is_hidden(c) && !c.custom)
                .cloned()
                .collect();
            if !hidden.is_empty() {
                ui.add_space(18.0);
                ui.heading(format!("Terhapus ({})", hidden.len()));
                for c in &hidden {
                    ui.horizontal(|ui| {
                        ui.vertical(|ui| {
                            ui.label(egui::RichText::new(self.store.display_name(c)).strong());
                            ui.small(format!("{} • {}", c.area, c.source));
                        });
                        ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                            if ui.button("↩ Pulihkan").clicked() {
                                actions.push(Action::Restore(c.url.clone()));
                            }
                        });
                    });
                    ui.separator();
                }
            }

            // CCTV tambahan pengguna
            if !self.store.customs.is_empty() {
                ui.add_space(18.0);
                ui.heading(format!("CCTV Tambahan Kamu ({})", self.store.customs.len()));
                let customs = self.store.customs.clone();
                for c in &customs {
                    ui.horizontal(|ui| {
                        ui.vertical(|ui| {
                            ui.label(egui::RichText::new(self.store.display_name(c)).strong());
                            ui.small(format!("{} • {}", c.area, catalog::type_label(&c.kind)));
                        });
                        ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                            if ui.button("🗑 Hapus").clicked() {
                                actions.push(Action::Hide(c.clone()));
                            }
                        });
                    });
                    ui.separator();
                }
            }
        });
    }
}
