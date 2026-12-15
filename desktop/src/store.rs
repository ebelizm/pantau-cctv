//! Penyimpanan lokal (JSON di samping file executable):
//! nama custom, pilihan Beranda, CCTV tambahan pengguna, CCTV yang disembunyikan.
//! Model yang sama dengan versi Android.

use std::collections::{HashMap, HashSet};
use std::path::PathBuf;

use serde::{Deserialize, Serialize};

use crate::catalog::Cam;

fn default_true() -> bool {
    true
}

fn default_home_mode() -> String {
    "live".to_string()
}

fn default_wall_max() -> usize {
    6
}

fn default_wall_cols() -> usize {
    3
}

#[derive(Default, Serialize, Deserialize)]
pub struct Store {
    pub names: HashMap<String, String>,
    pub home: HashSet<String>,
    pub customs: Vec<Cam>,
    pub hidden: HashSet<String>,
    /// Pratinjau foto Beranda hidup/mati (v1.8 — pengguna bisa mematikan
    /// agar aplikasi ringan; default hidup).
    #[serde(default = "default_true")]
    pub previews_on: bool,
    /// Mode Beranda (v1.16): "live" = CCTV HLS memutar langsung di kartu
    /// (mode tonton), "foto" = pratinjau foto berkala (perilaku lama),
    /// "mati" = tanpa pratinjau (paling ringan). Default "live".
    #[serde(default = "default_home_mode")]
    pub home_mode: String,
    /// Maks video live bersamaan di dinding Beranda (mode "live").
    #[serde(default = "default_wall_max")]
    pub wall_max: usize,
    /// Jumlah kolom grid Beranda (2–4).
    #[serde(default = "default_wall_cols")]
    pub wall_cols: usize,
    /// true = klik CCTV selalu memakai pemutar luar (mpv/VLC/ffplay);
    /// false (default) = putar di dalam aplikasi bila bisa.
    #[serde(default)]
    pub prefer_external: bool,
    /// Cache status probe terakhir per URL (v1.24): (online, unix detik) —
    /// Jelajah/Peta langsung berwarna saat aplikasi dibuka, tidak menunggu
    /// probe dari nol setiap kali.
    #[serde(default)]
    pub probe_cache: HashMap<String, (bool, i64)>,
}

impl Store {
    pub fn display_name(&self, c: &Cam) -> String {
        self.names
            .get(&c.url)
            .filter(|n| !n.trim().is_empty())
            .cloned()
            .unwrap_or_else(|| c.name.clone())
    }
    pub fn is_hidden(&self, c: &Cam) -> bool {
        self.hidden.contains(&c.url)
    }
    pub fn save(&self, path: &PathBuf) {
        if let Ok(txt) = serde_json::to_string_pretty(self) {
            let _ = std::fs::write(path, txt);
        }
    }
    pub fn load(path: &PathBuf) -> Store {
        let mut st = std::fs::read_to_string(path)
            .ok()
            .and_then(|t| serde_json::from_str(&t).ok())
            .unwrap_or_else(|| Store {
                previews_on: true,
                home_mode: default_home_mode(),
                wall_max: default_wall_max(),
                wall_cols: default_wall_cols(),
                prefer_external: false,
                ..Store::default()
            });
        // Normalisasi nilai di luar rentang (mis. berkas data lama/rusak).
        if st.home_mode != "live" && st.home_mode != "foto" && st.home_mode != "mati" {
            st.home_mode = default_home_mode();
        }
        if st.wall_max == 0 || st.wall_max > 24 {
            st.wall_max = default_wall_max();
        }
        if !(2..=4).contains(&st.wall_cols) {
            st.wall_cols = default_wall_cols();
        }
        st
    }
}

/// Berkas data: pantau-cctv-data.json di folder yang sama dengan executable
/// (portabel — sama seperti pola data lokal Cryptolio).
pub fn data_path() -> PathBuf {
    if let Ok(exe) = std::env::current_exe() {
        if let Some(dir) = exe.parent() {
            return dir.join("pantau-cctv-data.json");
        }
    }
    PathBuf::from("pantau-cctv-data.json")
}

/// Folder cache ubin peta (tab Peta) di samping executable.
pub fn tiles_dir() -> PathBuf {
    if let Ok(exe) = std::env::current_exe() {
        if let Some(dir) = exe.parent() {
            return dir.join("pantau-cctv-tiles");
        }
    }
    PathBuf::from("pantau-cctv-tiles")
}
