//! Jaringan & alat eksternal: probe status online/offline, ambil foto pratinjau
//! (ffmpeg untuk stream, unduh langsung untuk gambar), dan putar stream lewat
//! pemutar eksternal (mpv → VLC → browser).

use std::io::Read;
use std::path::{Path, PathBuf};
use std::process::{Command, Stdio};
use std::time::Duration;

use crate::catalog::{mtx_page, Cam};

pub fn http_client(timeout_secs: u64) -> reqwest::blocking::Client {
    reqwest::blocking::Client::builder()
        // Cookie disimpan antar-permintaan: gerbang cookieCheck/sesi (mis.
        // Penajam) memasang cookie lewat redirect; tanpa simpanan cookie
        // probe berputar di redirect dan kamera tampak offline.
        .cookie_store(true)
        .timeout(Duration::from_secs(timeout_secs))
        .user_agent("Mozilla/5.0 PantauCCTV-Desktop/1.0")
        .build()
        .unwrap_or_else(|_| reqwest::blocking::Client::new())
}

/// Ringkas pesan error reqwest untuk ditampilkan (dipotong seperlunya).
fn err_short(e: &reqwest::Error) -> String {
    if e.is_timeout() {
        return "timeout (server tidak menjawab)".into();
    }
    if e.is_connect() {
        return format!("gagal terhubung: {}", e.to_string().chars().take(110).collect::<String>());
    }
    e.to_string().chars().take(120).collect()
}

// ---------- Sesi publik CCTV Malang ----------
// Gerbang stream Pemkot Malang hanya melayani permintaan bergaya browser:
// cookie sesi publik dari halaman /sebaran-cctv (dipasang server untuk SEMUA
// pengunjung — bukan kredensial) + Referer halaman itu. catalog::fetch_malang
// menyimpan cookie-nya ke cache ini; probe/pemutar membacanya dari sini.
static MALANG_COOKIES: std::sync::Mutex<Option<(std::time::Instant, String)>> =
    std::sync::Mutex::new(None);

pub fn is_malang(url: &str) -> bool {
    url.contains("cctv.malangkota.go.id")
}

pub fn set_malang_cookies(header: String) {
    if let Ok(mut g) = MALANG_COOKIES.lock() {
        *g = Some((std::time::Instant::now(), header));
    }
}

pub fn malang_cookie_header() -> Option<String> {
    MALANG_COOKIES
        .lock()
        .ok()
        .and_then(|g| g.as_ref().map(|(_, h)| h.clone()))
}

/// Pastikan cache cookie Malang segar (<30 mnt); ambil baru lewat client
/// bila perlu. Dipakai probe (punya client); pemutar ffmpeg hanya membaca
/// cache agar UI tidak tertahan jaringan.
fn ensure_malang_cookies(client: &reqwest::blocking::Client) -> Option<String> {
    if let Ok(g) = MALANG_COOKIES.lock() {
        if let Some((t, h)) = g.as_ref() {
            if t.elapsed() < Duration::from_secs(1800) {
                return Some(h.clone());
            }
        }
    }
    let resp = client.get(crate::catalog::MALANG_PAGE).send().ok()?;
    let mut cookies: Vec<String> = Vec::new();
    for v in resp.headers().get_all(reqwest::header::SET_COOKIE).iter() {
        if let Ok(s) = v.to_str() {
            let pair = s.split(';').next().unwrap_or("").trim();
            if !pair.is_empty() {
                cookies.push(pair.to_string());
            }
        }
    }
    if cookies.is_empty() {
        return None;
    }
    let header = cookies.join("; ");
    set_malang_cookies(header.clone());
    Some(header)
}

/// Nilai argumen -headers ffmpeg/ffplay untuk stream Malang, dari cache.
fn malang_ffmpeg_headers() -> Option<String> {
    malang_cookie_header().map(|c| {
        format!(
            "Cookie: {c}\r\nReferer: {}\r\n",
            crate::catalog::MALANG_PAGE
        )
    })
}

// ---------- Sesi publik portal Kab. Banjar (pola yang sama seperti Malang) ----------
static BANJAR_COOKIES: std::sync::Mutex<Option<(std::time::Instant, String)>> =
    std::sync::Mutex::new(None);

pub fn is_banjar(url: &str) -> bool {
    url.contains("cctv.banjarkab.go.id")
}

pub fn set_banjar_cookies(header: String) {
    if let Ok(mut g) = BANJAR_COOKIES.lock() {
        *g = Some((std::time::Instant::now(), header));
    }
}

pub fn banjar_cookie_header() -> Option<String> {
    BANJAR_COOKIES
        .lock()
        .ok()
        .and_then(|g| g.as_ref().map(|(_, h)| h.clone()))
}

fn ensure_banjar_cookies(client: &reqwest::blocking::Client) -> Option<String> {
    if let Ok(g) = BANJAR_COOKIES.lock() {
        if let Some((t, h)) = g.as_ref() {
            if t.elapsed() < Duration::from_secs(1800) {
                return Some(h.clone());
            }
        }
    }
    let resp = client.get(crate::catalog::BANJAR_PAGE).send().ok()?;
    let mut cookies: Vec<String> = Vec::new();
    for v in resp.headers().get_all(reqwest::header::SET_COOKIE).iter() {
        if let Ok(s) = v.to_str() {
            let pair = s.split(';').next().unwrap_or("").trim();
            if !pair.is_empty() {
                cookies.push(pair.to_string());
            }
        }
    }
    if cookies.is_empty() {
        return None;
    }
    let header = cookies.join("; ");
    set_banjar_cookies(header.clone());
    Some(header)
}

fn banjar_ffmpeg_headers() -> Option<String> {
    banjar_cookie_header().map(|c| {
        format!(
            "Cookie: {c}\r\nReferer: {}\r\n",
            crate::catalog::BANJAR_PAGE
        )
    })
}

/// Header tambahan bergaya browser untuk gerbang stream tertentu:
/// Malang & Kab. Banjar (cookie sesi publik + Referer), Salatiga (Referer).
fn extra_ffmpeg_headers(url: &str) -> Option<String> {
    if is_malang(url) {
        return malang_ffmpeg_headers();
    }
    if is_banjar(url) {
        return banjar_ffmpeg_headers();
    }
    if url.contains("restreamer.salatiga.go.id") {
        return Some("Referer: https://cctv.salatiga.go.id/\r\n".to_string());
    }
    if url.contains("cctv.karanganyarkab.go.id") {
        return Some("Referer: https://cctv.karanganyarkab.go.id/\r\n".to_string());
    }
    None
}

/// Request GET dengan header gerbang yang sama seperti pemutar (cookie
/// sesi Malang/Banjar + Referer Salatiga/Karanganyar), dinilai dari URL
/// target (segmen/varian tinggal di host yang sama dengan playlist-nya).
fn gated_get(client: &reqwest::blocking::Client, url: &str) -> reqwest::blocking::RequestBuilder {
    let mut req = client.get(url);
    if is_malang(url) {
        if let Some(ck) = ensure_malang_cookies(client) {
            req = req
                .header("Cookie", ck)
                .header("Referer", crate::catalog::MALANG_PAGE);
        }
    }
    if is_banjar(url) {
        if let Some(ck) = ensure_banjar_cookies(client) {
            req = req
                .header("Cookie", ck)
                .header("Referer", crate::catalog::BANJAR_PAGE);
        }
    }
    if url.contains("restreamer.salatiga.go.id") {
        req = req.header("Referer", "https://cctv.salatiga.go.id/");
    }
    if url.contains("cctv.karanganyarkab.go.id") {
        req = req.header("Referer", "https://cctv.karanganyarkab.go.id/");
    }
    req
}

/// Ambil isi teks (maks `cap` byte) dari URL stream; Err berisi alasannya.
fn fetch_text(client: &reqwest::blocking::Client, url: &str, cap: usize) -> Result<String, String> {
    let resp = gated_get(client, url).send().map_err(|e| err_short(&e))?;
    if !resp.status().is_success() {
        return Err(format!("HTTP {}", resp.status().as_u16()));
    }
    let mut body = resp.take(cap as u64);
    let mut buf = Vec::new();
    body.read_to_end(&mut buf).map_err(|e| e.to_string())?;
    Ok(String::from_utf8_lossy(&buf).into_owned())
}

/// Baris URI pertama dalam playlist (non-kosong, bukan tag #).
fn first_uri_line(playlist: &str) -> Option<String> {
    playlist
        .lines()
        .map(|l| l.trim())
        .find(|l| !l.is_empty() && !l.starts_with('#'))
        .map(|l| l.to_string())
}

/// URI segmen untuk diuji: segmen NON-GAP TERAKHIR (tepi live — yang
/// benar-benar diambil pemutar). Jebakan LL-HLS MediaMTX (Mataram):
/// playlist sering diawali segmen #EXT-X-GAP ("gap.mp4") yang tidak pernah
/// disajikan server (selalu 404), dan segmen terlama cepat terputar keluar
/// dari jendela pendeknya — menguji segmen pertama membuat kamera sehat
/// divonis Offline (perbaikan v1.25). Fallback: URI #EXT-X-MAP (init).
fn last_segment_uri(playlist: &str) -> Option<String> {
    let mut last: Option<String> = None;
    let mut gap_next = false;
    for line in playlist.lines() {
        let t = line.trim();
        if t.starts_with("#EXT-X-GAP") {
            gap_next = true;
            continue;
        }
        if t.starts_with('#') || t.is_empty() {
            continue;
        }
        if !gap_next && t != "gap.mp4" {
            last = Some(t.to_string());
        }
        gap_next = false;
    }
    if last.is_some() {
        return last;
    }
    for line in playlist.lines() {
        let t = line.trim();
        if t.starts_with("#EXT-X-MAP:") {
            if let Some(a) = t.find("URI=\"") {
                if let Some(b) = t[a + 5..].find('"') {
                    return Some(t[a + 5..a + 5 + b].to_string());
                }
            }
        }
    }
    None
}

fn resolve_url(base: &str, rel: &str) -> String {
    reqwest::Url::parse(base)
        .and_then(|b| b.join(rel))
        .map(|u| u.to_string())
        .unwrap_or_else(|_| rel.to_string())
}

/// Probe status dengan ALASAN kegagalan — di versi sebelumnya hasil probe hanya
/// bool, jadi "offline" tidak bisa dibedakan antara DNS putus, timeout, atau
/// server menolak. Ok(()) = online.
///
/// Sejak v1.23 probe meniru langkah pemutar sampai segmen: playlist
/// master -> varian -> segmen terakhir (tepi live, v1.25). Sebelumnya probe
/// berhenti di playlist master, jadi kamera yang segmennya mati tampil
/// Online tapi tidak terbuka.
pub fn probe(client: &reqwest::blocking::Client, cam: &Cam) -> Result<(), String> {
    if !cam.is_stream() {
        let resp = gated_get(client, &cam.url).send().map_err(|e| err_short(&e))?;
        if !resp.status().is_success() {
            return Err(format!("HTTP {}", resp.status().as_u16()));
        }
        return Ok(());
    }
    // Baca awal stream dulu untuk tanda tangan non-HLS (FLV Solo / MJPEG
    // Banggai) — stream MJPEG tidak berujung, jadi berhenti begitu tanda
    // tangannya terbaca; playlist teks dibaca sampai 32 KB.
    let resp = gated_get(client, &cam.url).send().map_err(|e| err_short(&e))?;
    if !resp.status().is_success() {
        return Err(format!("HTTP {}", resp.status().as_u16()));
    }
    let mut reader = resp.take(32768);
    let mut buf: Vec<u8> = Vec::new();
    let mut chunk = [0u8; 8192];
    loop {
        let n = reader.read(&mut chunk).map_err(|e| e.to_string())?;
        if n == 0 {
            break;
        }
        buf.extend_from_slice(&chunk[..n]);
        if buf.starts_with(b"FLV") || buf.starts_with(&[0xFF, 0xD8]) {
            return Ok(());
        }
        if buf.len() >= 32768 {
            break;
        }
    }
    let text = String::from_utf8_lossy(&buf).into_owned();
    if !text.contains("#EXTM3U") {
        return Err("menjawab, tapi bukan playlist HLS".into());
    }
    let mut media = text;
    let mut media_url = cam.url.clone();
    if media.contains("#EXT-X-STREAM-INF") {
        let variant = first_uri_line(&media).ok_or("master playlist tanpa varian")?;
        let vurl = resolve_url(&media_url, &variant);
        media = fetch_text(client, &vurl, 32768)?;
        if !media.contains("#EXTM3U") {
            return Err("varian bukan playlist HLS".into());
        }
        media_url = vurl;
    }
    let seg = last_segment_uri(&media).ok_or("tidak ada segmen yang bisa diuji")?;
    let surl = resolve_url(&media_url, &seg);
    let sresp = gated_get(client, &surl).send().map_err(|e| err_short(&e))?;
    if !sresp.status().is_success() {
        return Err(format!("segmen pertama HTTP {}", sresp.status().as_u16()));
    }
    Ok(())
}

/// Online = sumber menjawab HTTP 200; khusus stream HLS isi awalnya harus
/// playlist yang valid (#EXTM3U) — sama seperti pemeriksa status di Android.
pub fn probe_online(client: &reqwest::blocking::Client, cam: &Cam) -> bool {
    probe(client, cam).is_ok()
}

/// Ambil baris-baris paling relevan dari keluaran mpv (yang menyebut kegagalan),
/// atau 3 baris terakhir bila tidak ada yang cocok.
fn pick_error_lines(text: &str) -> String {
    let keys = [
        "Failed", "failed", "Error", "error", "TLS", "tls", "certificate",
        "timed out", "refused", "unreachable", "404", "403", "Cannot", "cannot",
    ];
    let mut hits: Vec<&str> = text
        .lines()
        .filter(|l| keys.iter().any(|k| l.contains(k)))
        .collect();
    if hits.is_empty() {
        let mut all: Vec<&str> = text.lines().filter(|l| !l.trim().is_empty()).collect();
        hits = all.split_off(all.len().saturating_sub(3));
    } else {
        hits = hits.split_off(hits.len().saturating_sub(3));
    }
    let joined = hits.join(" | ");
    if joined.is_empty() {
        "(mpv keluar tanpa pesan apa pun)".into()
    } else {
        joined.chars().take(400).collect()
    }
}

/// Jalankan perintah singkat & tangkap hasil + kode keluarnya (dengan batas waktu).
fn run_capture(exe: &PathBuf, args: &[&str], timeout_secs: u64) -> Result<(bool, Option<i32>, String), String> {
    let mut child = Command::new(exe)
        .args(args)
        .stdin(Stdio::null())
        .stdout(Stdio::piped())
        .stderr(Stdio::piped())
        .spawn()
        .map_err(|e| format!("tidak bisa dijalankan: {e}"))?;
    let buf = std::sync::Arc::new(std::sync::Mutex::new(String::new()));
    if let Some(out) = child.stdout.take() {
        pump(out, buf.clone());
    }
    if let Some(err) = child.stderr.take() {
        pump(err, buf.clone());
    }
    let start = std::time::Instant::now();
    loop {
        match child.try_wait() {
            Ok(Some(status)) => {
                std::thread::sleep(Duration::from_millis(300));
                let text = buf.lock().map(|b| b.clone()).unwrap_or_default();
                return Ok((status.success(), status.code(), text));
            }
            Ok(None) => {
                if start.elapsed() > Duration::from_secs(timeout_secs) {
                    let _ = child.kill();
                    return Err(format!("menggantung >{timeout_secs} dtk"));
                }
                std::thread::sleep(Duration::from_millis(150));
            }
            Err(e) => return Err(e.to_string()),
        }
    }
}

/// Uji pemutar secara langsung. Langkah 1: kesehatan binary-nya sendiri
/// (`mpv --version`) — kasus nyata di PC pengguna (Des 2026): semua tes jaringan
/// lulus tapi mpv keluar tanpa pesan apa pun bahkan untuk tes tanpa jendela,
/// yang berarti binary mpv-nya tidak pernah benar-benar jalan (instalasi rusak).
/// Langkah 2 (bila versi sehat): putar 1 frame stream contoh tanpa jendela.
pub fn player_test(players: &Players) -> (String, Result<String, String>) {
    let label = "Uji pemutar (mpv)".to_string();
    let Some(mpv) = &players.mpv else {
        if players.ffplay.is_some() {
            return (label, Err("mpv tidak ada — aplikasi akan memakai ffplay".into()));
        }
        return (label, Err("mpv tidak ditemukan di PC ini".into()));
    };
    match run_capture(mpv, &["--version"], 6) {
        Ok((true, _, text)) => {
            let ver = text.lines().next().unwrap_or("mpv").trim().to_string();
            let url = crate::catalog::seeds().remove(0).url;
            match run_capture(
                mpv,
                &[
                    "--frames=1",
                    "--vo=null",
                    "--ao=null",
                    "--user-agent=Mozilla/5.0 (Windows NT 10.0; Win64; x64) PantauCCTV-Desktop",
                    &url,
                ],
                25,
            ) {
                Ok((true, _, _)) => (label, Ok(format!("{ver} • BERHASIL memutar stream contoh"))),
                Ok((false, code, text)) => (
                    label,
                    Err(format!(
                        "{ver} sehat, tapi gagal memutar stream (kode keluar {}): {}",
                        code.map(|c| c.to_string()).unwrap_or_else(|| "?".into()),
                        pick_error_lines(&text)
                    )),
                ),
                Err(e) => (label, Err(format!("{ver} sehat, uji putar bermasalah: {e}"))),
            }
        }
        Ok((false, code, text)) => (
            label,
            Err(format!(
                "mpv TERPASANG TAPI RUSAK — uji --version gagal (kode keluar {}). {} Pasang ulang mpv: winget uninstall shinchiro.mpv lalu winget install -e --id shinchiro.mpv",
                code.map(|c| c.to_string()).unwrap_or_else(|| "?".into()),
                pick_error_lines(&text)
            )),
        ),
        Err(e) => (
            label,
            Err(format!(
                "mpv TERPASANG TAPI TIDAK BISA JALAN ({e}) — instalasi mpv rusak; pasang ulang mpv"
            )),
        ),
    }
}

/// Tes koneksi mandiri: uji endpoint perwakilan tiap sumber lewat tumpukan
/// HTTP aplikasi sendiri, laporkan hasil persisnya (untuk membedakan masalah
/// jaringan PC pengguna vs masalah pemutar).
pub fn connection_test(players: &Players) -> Vec<(String, Result<String, String>)> {
    let client = http_client(12);
    let mut out: Vec<(String, Result<String, String>)> = Vec::new();
    match fetch_count(&client, crate::catalog::BANDUNG_API) {
        Ok(n) => out.push(("API katalog Bandung".into(), Ok(format!("terhubung • {n} kamera")))),
        Err(e) => out.push(("API katalog Bandung".into(), Err(e))),
    }
    match fetch_count(&client, crate::catalog::BALI_API) {
        Ok(n) => out.push(("API katalog Bali".into(), Ok(format!("terhubung • {n} kamera")))),
        Err(e) => out.push(("API katalog Bali".into(), Err(e))),
    }
    let contoh = [
        ("Stream Bandung (Alun-Alun)", crate::catalog::seeds().remove(0)),
        ("Stream Mataram (Tugu Pesawat)", crate::catalog::mataram().remove(0)),
        ("Stream Badung (Seminyak)", crate::catalog::badung().remove(0)),
        ("Stream Denpasar (ATCS)", crate::catalog::denpasar().remove(0)),
    ];
    for (label, cam) in contoh {
        let r = probe(&client, &cam).map(|_| "terhubung • playlist valid".to_string());
        out.push((label.into(), r));
    }
    out.push(player_test(players));
    out
}

fn fetch_count(client: &reqwest::blocking::Client, url: &str) -> Result<usize, String> {
    let v: serde_json::Value = client
        .get(url)
        .send()
        .map_err(|e| err_short(&e))?
        .error_for_status()
        .map_err(|e| err_short(&e))?
        .json()
        .map_err(|e| err_short(&e))?;
    if let Some(a) = v.as_array() {
        return Ok(a.len());
    }
    if let Some(d) = v.get("data").and_then(|x| x.as_object()) {
        return Ok(d.len());
    }
    Ok(0)
}

/// Cari executable di PATH (pengganti `which` agar tanpa dependensi tambahan).
pub fn which(name: &str) -> Option<PathBuf> {
    let path = std::env::var_os("PATH")?;
    for dir in std::env::split_paths(&path) {
        let cand = dir.join(name);
        if cand.is_file() {
            return Some(cand);
        }
        #[cfg(windows)]
        {
            let cand = dir.join(format!("{name}.exe"));
            if cand.is_file() {
                return Some(cand);
            }
        }
    }
    None
}

/// Lokasi pemasangan umum di Windows yang sering TIDAK masuk PATH
/// (mis. mpv dari winget terpasang di "C:\Program Files\MPV Player" tanpa
/// ditambahkan ke PATH — aplikasi tidak menemukannya dan mengira mpv tidak ada).
fn install_candidates(name: &str) -> Vec<PathBuf> {
    let exe = format!("{name}.exe");
    let mut v: Vec<PathBuf> = Vec::new();
    if let Some(up) = std::env::var_os("USERPROFILE") {
        let base = PathBuf::from(up);
        v.push(base.join("scoop").join("shims").join(&exe));
        v.push(base.join("scoop").join("apps").join(name).join("current").join(&exe));
    }
    if let Some(la) = std::env::var_os("LOCALAPPDATA") {
        v.push(PathBuf::from(la).join("Programs").join(name).join(&exe));
    }
    if let Some(pf) = std::env::var_os("ProgramFiles") {
        let base = PathBuf::from(pf);
        match name {
            "mpv" => {
                v.push(base.join("MPV Player").join(&exe));
                v.push(base.join("mpv").join(&exe));
            }
            "vlc" => {
                v.push(base.join("VideoLAN").join("VLC").join(&exe));
            }
            _ => {}
        }
    }
    if let Some(pf) = std::env::var_os("ProgramFiles(x86)") {
        if name == "vlc" {
            v.push(PathBuf::from(pf).join("VideoLAN").join("VLC").join(&exe));
        }
    }
    if name == "mpv" {
        v.push(PathBuf::from("C:\\mpv").join(&exe));
    }
    v
}

fn find_player(name: &str) -> Option<PathBuf> {
    if let Some(p) = which(name) {
        return Some(p);
    }
    install_candidates(name).into_iter().find(|p| p.is_file())
}

#[derive(Clone, Default)]
pub struct Players {
    pub mpv: Option<PathBuf>,
    pub vlc: Option<PathBuf>,
    pub ffplay: Option<PathBuf>,
    pub ffmpeg: bool,
    /// true bila binary mpv terpasang tapi terbukti tidak bisa jalan
    /// (uji --version gagal / keluar tanpa pesan) — aplikasi melewati mpv
    /// dan langsung memakai pemutar cadangan (kasus nyata di PC pengguna,
    /// Des 2026: mpv keluar tanpa pesan apa pun di semua CCTV).
    pub mpv_broken: bool,
}

impl Players {
    pub fn detect() -> Players {
        Players {
            mpv: find_player("mpv"),
            vlc: find_player("vlc"),
            ffplay: find_player("ffplay"),
            ffmpeg: find_player("ffmpeg").is_some(),
            mpv_broken: false,
        }
    }
    pub fn describe(&self) -> String {
        if self.mpv.is_some() && self.mpv_broken {
            if self.ffplay.is_some() {
                "ffplay (mpv rusak)".into()
            } else if self.vlc.is_some() {
                "VLC (mpv rusak)".into()
            } else {
                "browser (mpv rusak)".into()
            }
        } else if self.mpv.is_some() {
            "mpv".into()
        } else if self.vlc.is_some() {
            "VLC".into()
        } else if self.ffplay.is_some() {
            "ffplay".into()
        } else {
            "browser".into()
        }
    }
}

/// Cek kesehatan binary mpv: `mpv --version` harus sukses dan beroutput.
/// Dipakai saat start agar mpv yang rusak langsung dilewati, bukan gagal
/// dulu di setiap klik putar.
pub fn mpv_health(mpv: &PathBuf) -> bool {
    matches!(run_capture(mpv, &["--version"], 6), Ok((true, _, text)) if !text.trim().is_empty())
}

/// Proses pemutar yang diluncurkan + penampung keluaran-nya,
/// agar kegagalan bisa ditampilkan apa adanya ke pengguna.
pub struct SpawnedPlayer {
    pub child: std::process::Child,
    pub errors: std::sync::Arc<std::sync::Mutex<String>>,
    pub log_path: Option<PathBuf>,
    /// "mpv" | "vlc" | "ffplay"
    pub kind: &'static str,
}

fn pump<R: Read + Send + 'static>(src: R, buf: std::sync::Arc<std::sync::Mutex<String>>) {
    std::thread::spawn(move || {
        use std::io::BufRead;
        let reader = std::io::BufReader::new(src);
        for line in reader.lines() {
            match line {
                Ok(l) => {
                    if let Ok(mut b) = buf.lock() {
                        b.push_str(&l);
                        b.push('\n');
                        if b.len() > 6000 {
                            let cut = b.len() - 6000;
                            b.drain(..cut);
                        }
                    }
                }
                Err(_) => break,
            }
        }
    });
}

fn watch_output(
    mut child: std::process::Child,
    log_path: Option<PathBuf>,
    kind: &'static str,
) -> SpawnedPlayer {
    let errors = std::sync::Arc::new(std::sync::Mutex::new(String::new()));
    // mpv menulis pesan & error-nya ke STDOUT (bukan stderr!) — di v1.2/v1.3
    // stdout dibuang ke null sehingga jendela error selalu kosong. Tangkap dua-duanya.
    if let Some(out) = child.stdout.take() {
        pump(out, errors.clone());
    }
    if let Some(err) = child.stderr.take() {
        pump(err, errors.clone());
    }
    SpawnedPlayer { child, errors, log_path, kind }
}

fn spawn_mpv(mpv: &PathBuf, cam: &Cam, relaxed_tls: bool) -> std::io::Result<SpawnedPlayer> {
    static SEQ: std::sync::atomic::AtomicU64 = std::sync::atomic::AtomicU64::new(0);
    let seq = SEQ.fetch_add(1, std::sync::atomic::Ordering::Relaxed);
    let log_path = std::env::temp_dir().join(format!(
        "pantau-mpv-{}-{}.log",
        std::process::id(),
        seq
    ));
    let title = format!("--title=PantauCCTV — {}", cam.name);
    let mut cmd = Command::new(mpv);
    // JANGAN pakai --no-terminal: opsi itu membungkam SEMUA keluaran mpv,
    // termasuk pesan error-nya — di v1.2 jendela error tampil kosong gara-gara ini.
    if relaxed_tls {
        cmd.arg("--tls-verify=no");
    }
    cmd.arg(format!("--log-file={}", log_path.display()))
        .arg("--user-agent=Mozilla/5.0 (Windows NT 10.0; Win64; x64) PantauCCTV-Desktop");
    // Stream bersesi: sertakan cookie sesi publik + Referer resmi (gerbang
    // menolak permintaan di luar pola browser). Salatiga cukup Referer.
    if is_malang(&cam.url) {
        if let Some(ck) = malang_cookie_header() {
            cmd.arg(format!("--http-header-fields=Cookie: {ck}"));
            cmd.arg(format!(
                "--http-header-fields=Referer: {}",
                crate::catalog::MALANG_PAGE
            ));
        }
    }
    if is_banjar(&cam.url) {
        if let Some(ck) = banjar_cookie_header() {
            cmd.arg(format!("--http-header-fields=Cookie: {ck}"));
            cmd.arg(format!(
                "--http-header-fields=Referer: {}",
                crate::catalog::BANJAR_PAGE
            ));
        }
    }
    if cam.url.contains("restreamer.salatiga.go.id") {
        cmd.arg("--http-header-fields=Referer: https://cctv.salatiga.go.id/");
    }
    if cam.url.contains("cctv.karanganyarkab.go.id") {
        cmd.arg("--http-header-fields=Referer: https://cctv.karanganyarkab.go.id/");
    }
    // Bila PC memakai proxy (variabel lingkungan), teruskan ke mpv —
    // mpv tidak membaca konfigurasi proxy sistem sendiri.
    if let Ok(px) = std::env::var("https_proxy").or_else(|_| std::env::var("http_proxy")) {
        if !px.is_empty() {
            cmd.arg(format!("--http-proxy={px}"));
        }
    }
    cmd.arg(&title)
        .arg(&cam.url)
        .stdin(Stdio::null())
        .stdout(Stdio::piped())
        .stderr(Stdio::piped());
    cmd.spawn().map(|c| watch_output(c, Some(log_path), "mpv"))
}

/// Putar via ffplay (bagian dari paket ffmpeg) — cadangan bila mpv bermasalah.
pub fn play_ffplay(players: &Players, cam: &Cam) -> Option<SpawnedPlayer> {
    let ffplay = players.ffplay.as_ref()?;
    let title = format!("PantauCCTV — {}", cam.name);
    let mut cmd = Command::new(ffplay);
    cmd.args(["-window_title", &title, "-loglevel", "warning"]);
    if let Some(h) = extra_ffmpeg_headers(&cam.url) {
        cmd.arg("-headers").arg(h);
    }
    cmd.arg(&cam.url)
        .stdin(Stdio::null())
        .stdout(Stdio::piped())
        .stderr(Stdio::piped())
        .spawn()
        .ok()
        .map(|c| watch_output(c, None, "ffplay"))
}

/// Putar ulang di mpv tanpa verifikasi TLS — jalan keluar bila sertifikat
/// server CCTV-nya bermasalah (rantai tidak lengkap/kedaluwarsa), penyebab
/// umum mpv menolak stream yang di aplikasi lain tetap jalan.
pub fn play_mpv_relaxed(players: &Players, cam: &Cam) -> Option<SpawnedPlayer> {
    let mpv = players.mpv.as_ref()?;
    spawn_mpv(mpv, cam, true).ok()
}

/// Putar CCTV. Mengembalikan pesan umpan balik + proses pemutar (bila ada)
/// agar aplikasi bisa memberi tahu bila pemutar langsung gagal/keluar.
pub fn play(players: &Players, cam: &Cam) -> (String, Option<SpawnedPlayer>) {
    if cam.kind == "web" {
        return (
            match open::that(&cam.url) {
                Ok(_) => format!("Membuka portal {} di browser…", cam.name),
                Err(e) => format!("Gagal membuka browser: {e}"),
            },
            None,
        );
    }
    if !players.mpv_broken {
        if let Some(mpv) = &players.mpv {
            match spawn_mpv(mpv, cam, false) {
                Ok(sp) => return (format!("Memutar {} di mpv…", cam.name), Some(sp)),
                Err(_) => return (format!("Gagal menjalankan mpv untuk {}", cam.name), None),
            }
        }
    }
    if let Some(vlc) = &players.vlc {
        match Command::new(vlc)
            .args([&cam.url])
            .stdin(Stdio::null())
            .stdout(Stdio::piped())
            .stderr(Stdio::piped())
            .spawn()
        {
            Ok(child) => return (format!("Memutar {} di VLC…", cam.name), Some(watch_output(child, None, "vlc"))),
            Err(_) => return (format!("Gagal menjalankan VLC untuk {}", cam.name), None),
        }
    }
    if players.ffplay.is_some() {
        if let Some(sp) = play_ffplay(players, cam) {
            return (format!("Memutar {} di ffplay…", cam.name), Some(sp));
        }
    }
    // Tanpa mpv/VLC/ffplay: Mataram dibuka lewat halaman player resmi (bisa diputar
    // browser); stream HLS mentah tidak bisa diputar browser biasa.
    if cam.kind == "hlsweb" {
        return (
            match open::that(mtx_page(&cam.url)) {
                Ok(_) => "mpv/VLC tidak ditemukan — membuka player web Mataram di browser…".into(),
                Err(e) => format!("Gagal membuka browser: {e}"),
            },
            None,
        );
    }
    (
        match open::that(&cam.url) {
            Ok(_) => "mpv/VLC tidak ditemukan — membuka URL stream di browser (mungkin tidak terputar; pasang mpv untuk hasil terbaik)".into(),
            Err(e) => format!("Gagal membuka browser: {e}"),
        },
        None,
    )
}

/// Ambil satu foto (frame) dari stream lewat ffmpeg → RGBA.
/// Dipakai untuk pratinjau kartu Beranda. None bila gagal/offline.
/// Tuning kecepatan (v1.7): analisis awal dibatasi (probesize/analyzeduration)
/// dan frame langsung diperkecil ke lebar 320px — kartu cuma 264px, jadi
/// dekode/transfer/tekstur jauh lebih ringan. Lantai latency tetap ~3 dtk
/// karena ffmpeg harus mengunduh segmen HLS live dulu.
pub fn grab_frame(url: &str) -> Option<(u32, u32, Vec<u8>)> {
    let mut cmd = Command::new("ffmpeg");
    cmd.args([
        "-hide_banner",
        "-loglevel", "error",
        "-rw_timeout", "6000000",
        "-probesize", "1000000",
        "-analyzeduration", "1000000",
    ]);
    if let Some(h) = extra_ffmpeg_headers(url) {
        cmd.arg("-headers").arg(h);
    }
    let out = cmd
        .args([
            "-i", url,
            "-frames:v", "1",
            "-vf", "scale=320:-2",
            "-q:v", "7",
            "-f", "image2pipe",
            "-vcodec", "mjpeg",
            "-",
        ])
        .stdin(Stdio::null())
        .stderr(Stdio::null())
        .output()
        .ok()?;
    if out.stdout.is_empty() {
        return None;
    }
    decode_image(&out.stdout)
}

/// Pemutar langsung DI DALAM aplikasi (v1.15): ffmpeg membaca stream HLS dan
/// mengirim frame RGB mentah 960×540 lewat pipa; UI menampilkannya sebagai
/// tekstur egui — tanpa jendela pemutar luar. Tanpa suara (CCTV umumnya bisu).
pub const LIVE_W: usize = 960;
pub const LIVE_H: usize = 540;

pub struct LivePlayer {
    child: std::sync::Arc<std::sync::Mutex<Option<std::process::Child>>>,
}

impl LivePlayer {
    /// Hentikan ffmpeg (membunuh prosesnya membuat utas pembaca selesai).
    pub fn stop(&self) {
        if let Ok(mut g) = self.child.lock() {
            if let Some(mut ch) = g.take() {
                let _ = ch.kill();
                let _ = ch.wait();
            }
        }
    }
}

/// Ukuran frame dinding Beranda (mode tonton v1.16): lebih kecil & lambat
/// dari layar penuh agar banyak CCTV bisa memutar bersamaan dengan ringan.
pub const WALL_W: usize = 480;
pub const WALL_H: usize = 270;

/// Jalankan ffmpeg untuk satu stream HLS. Saluran menerima frame RGB
/// (LIVE_W×LIVE_H×3); frame dibuang bila UI tertinggal (sync_channel kecil +
/// try_send) agar tontonan tetap real-time, bukan menumpuk jadi delay.
/// None bila ffmpeg tidak ada / gagal jalan.
pub fn spawn_live(url: &str) -> Option<(LivePlayer, std::sync::mpsc::Receiver<Vec<u8>>)> {
    spawn_live_sized(url, LIVE_W, LIVE_H, 12)
}

/// Seperti spawn_live tetapi ukuran frame & fps bisa diatur (dinding Beranda).
pub fn spawn_live_sized(
    url: &str,
    w: usize,
    h: usize,
    fps: u32,
) -> Option<(LivePlayer, std::sync::mpsc::Receiver<Vec<u8>>)> {
    let vf = format!(
        "scale={w}:{h}:force_original_aspect_ratio=decrease,pad={w}:{h}:(ow-iw)/2:(oh-ih)/2"
    );
    let mut cmd = Command::new("ffmpeg");
    cmd.args([
        "-hide_banner",
        "-loglevel", "error",
        "-nostdin",
        "-rw_timeout", "15000000",
        "-reconnect", "1",
        "-reconnect_streamed", "1",
        "-reconnect_delay_max", "5",
        "-re",
    ]);
    // Stream bersesi/bergaya browser (Malang, Kab. Banjar, Salatiga):
    // gerbangnya menuntut header khusus — tanpa ini ffmpeg ditolak 403.
    if let Some(h) = extra_ffmpeg_headers(url) {
        cmd.arg("-headers").arg(h);
    }
    cmd.args([
        "-i", url,
        "-an",
        "-vf", &vf,
        "-r", &fps.to_string(),
        "-f", "rawvideo",
        "-pix_fmt", "rgb24",
        "pipe:1",
    ])
    .stdin(Stdio::null())
    .stdout(Stdio::piped())
    .stderr(Stdio::null());
    #[cfg(windows)]
    {
        use std::os::windows::process::CommandExt;
        cmd.creation_flags(0x0800_0000); // CREATE_NO_WINDOW — tanpa jendela konsol
    }
    let mut child = cmd.spawn().ok()?;
    let mut stdout = child.stdout.take()?;
    let holder = std::sync::Arc::new(std::sync::Mutex::new(Some(child)));
    let (tx, rx) = std::sync::mpsc::sync_channel::<Vec<u8>>(2);
    std::thread::spawn(move || {
        use std::io::Read;
        let frame_len = w * h * 3;
        let mut buf = vec![0u8; frame_len];
        loop {
            match stdout.read_exact(&mut buf) {
                Ok(()) => {
                    let _ = tx.try_send(buf.clone());
                }
                Err(_) => break,
            }
        }
    });
    Some((LivePlayer { child: holder }, rx))
}

/// Unduh & dekode gambar (untuk CCTV tipe gambar/MJPEG dan foto langsung).
pub fn fetch_image(client: &reqwest::blocking::Client, url: &str) -> Option<(u32, u32, Vec<u8>)> {
    let bytes = client.get(url).send().ok()?.bytes().ok()?;
    decode_image(&bytes)
}

/// Satu ubin peta OpenStreetMap untuk tab Peta, dengan cache disk di
/// `cache_dir/z/x/y.png` supaya peta tidak mengunduh ubin yang sama berulang kali.
pub fn fetch_tile(
    client: &reqwest::blocking::Client,
    cache_dir: &Path,
    z: u8,
    x: u32,
    y: u32,
) -> Option<(u32, u32, Vec<u8>)> {
    let path = cache_dir
        .join(z.to_string())
        .join(x.to_string())
        .join(format!("{y}.png"));
    if let Ok(bytes) = std::fs::read(&path) {
        if let Some(img) = decode_image(&bytes) {
            return Some(img);
        }
    }
    let url = format!("https://tile.openstreetmap.org/{z}/{x}/{y}.png");
    let bytes = client.get(url).send().ok()?.bytes().ok()?;
    if let Some(parent) = path.parent() {
        let _ = std::fs::create_dir_all(parent);
    }
    let _ = std::fs::write(&path, &bytes);
    decode_image(&bytes)
}

fn decode_image(bytes: &[u8]) -> Option<(u32, u32, Vec<u8>)> {
    let img = image::load_from_memory(bytes).ok()?;
    let rgba = img.to_rgba8();
    let (w, h) = rgba.dimensions();
    Some((w, h, rgba.into_raw()))
}
