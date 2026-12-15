//! Katalog CCTV — model data + sumber statis + API dinamis (Bandung & Bali).
//! Dataset & logika diselaraskan dengan versi Android PantauCCTV.

use serde::{Deserialize, Serialize};

use crate::catalog_data;

pub const BANDUNG_API: &str = "https://pelindung.bandung.go.id:8443/api/cek";
pub const BALI_API: &str = "https://balisatudata.baliprov.go.id/api/v1/report-cctv";
// API dinamis kota lain (riset 4 Des 2026 — API publik resmi pemkot, tanpa
// login/kredensial; Jogja memakai header ajax standar situsnya, Samarinda
// wajib User-Agent browser).
pub const BEKASI_API: &str = "https://bekasikota.go.id/api/cctv";
pub const JOGJA_API: &str = "https://cctv.jogjakota.go.id/home/getdata";
pub const PALEMBANG_API: &str = "https://cctv.palembang.go.id/api/cctv";
pub const SAMARINDA_API: &str = "https://samarindakota.go.id/api/cctv/streams";
pub const MALANG_API: &str = "https://cctv.malangkota.go.id/api/v2/get-cameras";
pub const MALANG_PAGE: &str = "https://cctv.malangkota.go.id/sebaran-cctv";

#[derive(Clone, Debug, Serialize, Deserialize)]
pub struct Cam {
    pub name: String,
    pub area: String,
    pub source: String,
    pub url: String,
    /// "hls" | "hlsweb" | "web" | "img"
    pub kind: String,
    pub custom: bool,
    pub lat: f64,
    pub lng: f64,
}

impl Cam {
    pub fn new(name: &str, area: &str, source: &str, url: String, kind: &str, custom: bool) -> Self {
        Cam {
            name: name.to_string(),
            area: area.to_string(),
            source: source.to_string(),
            url,
            kind: kind.to_string(),
            custom,
            lat: 0.0,
            lng: 0.0,
        }
    }
    pub fn at(mut self, lat: f64, lng: f64) -> Self {
        self.lat = lat;
        self.lng = lng;
        self
    }
    pub fn is_stream(&self) -> bool {
        self.kind == "hls" || self.kind == "hlsweb"
    }
}

pub fn type_label(kind: &str) -> &'static str {
    match kind {
        "hls" => "Video langsung",
        "hlsweb" => "Video langsung (web)",
        "img" => "Gambar / MJPEG",
        _ => "Portal web",
    }
}

/// URL halaman player web MediaMTX dari URL HLS-nya (buang "index.m3u8").
pub fn mtx_page(hls_url: &str) -> String {
    hls_url
        .strip_suffix("index.m3u8")
        .map(|s| s.to_string())
        .unwrap_or_else(|| hls_url.to_string())
}

/// URL Google Maps: pin koordinat bila ada, selain itu pencarian nama+daerah.
pub fn map_url(name: &str, area: &str, lat: f64, lng: f64) -> String {
    if lat != 0.0 && lng != 0.0 {
        format!("https://www.google.com/maps/search/?api=1&query={lat},{lng}")
    } else {
        let q = format!("{name}, {area}").replace(' ', "+");
        format!("https://www.google.com/maps/search/?api=1&query={q}")
    }
}

fn bali_area(lat: f64, lng: f64) -> String {
    if lat == 0.0 || lng == 0.0 {
        return "Bali".into();
    }
    if lng < 114.92 {
        return "Jembrana, Bali".into();
    }
    if lat > -8.30 && lng < 115.30 {
        return "Buleleng, Bali".into();
    }
    if lng >= 115.42 {
        return "Karangasem, Bali".into();
    }
    if lng >= 115.36 && lat <= -8.44 {
        return "Klungkung, Bali".into();
    }
    if lat > -8.36 && lng >= 115.27 {
        return "Bangli, Bali".into();
    }
    if lng >= 115.28 {
        return "Gianyar, Bali".into();
    }
    if (115.17..115.28).contains(&lng) && lat <= -8.55 {
        return "Denpasar, Bali".into();
    }
    if lng < 115.14 {
        return "Tabanan, Bali".into();
    }
    if lng >= 115.25 {
        return "Gianyar, Bali".into();
    }
    "Badung, Bali".into()
}

pub fn seeds() -> Vec<Cam> {
    catalog_data::SEEDS
        .iter()
        .map(|(n, u, la, ln)| {
            Cam::new(n, "Bandung", "Pelindung Diskominfo Bandung", u.to_string(), "hls", false)
                .at(*la, *ln)
        })
        .collect()
}

pub fn mataram() -> Vec<Cam> {
    catalog_data::MATARAM
        .iter()
        .map(|(n, slug, la, ln)| {
            Cam::new(
                n,
                "Mataram, Lombok",
                "Dishub Kota Mataram",
                format!("https://relay-cctv.mataramkota.go.id/{slug}/index.m3u8"),
                "hlsweb",
                false,
            )
            .at(*la, *ln)
        })
        .collect()
}

pub fn denpasar() -> Vec<Cam> {
    catalog_data::DENPASAR
        .iter()
        .map(|(n, u)| {
            Cam::new(n, "Denpasar, Bali", "ATCS Dishub Kota Denpasar", u.to_string(), "hls", false)
        })
        .collect()
}

pub fn badung() -> Vec<Cam> {
    catalog_data::BADUNG
        .iter()
        .map(|(n, slug)| {
            Cam::new(
                n,
                "Badung, Bali",
                "Bali Satu Data Badung (via Bali Digital)",
                format!("https://bali-digital.com/cctv/{slug}/index.m3u8"),
                "hls",
                false,
            )
        })
        .collect()
}

pub fn atcs_bdg() -> Vec<Cam> {
    catalog_data::ATCS_BDG
        .iter()
        .map(|(n, u, la, ln)| {
            Cam::new(n, "Bandung", "ATCS Dishub Kota Bandung", u.to_string(), "hls", false)
                .at(*la, *ln)
        })
        .collect()
}

pub fn kab_bdg() -> Vec<Cam> {
    catalog_data::KAB_BDG
        .iter()
        .map(|(n, s, u, la, ln)| Cam::new(n, "Kab. Bandung", s, u.to_string(), "hls", false).at(*la, *ln))
        .collect()
}

pub fn kbb() -> Vec<Cam> {
    catalog_data::KBB
        .iter()
        .map(|(n, u, la, ln)| {
            Cam::new(n, "Bandung Barat", "ATCS Dishub Bandung Barat", u.to_string(), "hls", false)
                .at(*la, *ln)
        })
        .collect()
}

pub fn bogor() -> Vec<Cam> {
    catalog_data::BOGOR
        .iter()
        .map(|(n, u)| Cam::new(n, "Bogor", "Diskominfo Kota Bogor (BSW)", u.to_string(), "hls", false))
        .collect()
}

pub fn semarang() -> Vec<Cam> {
    catalog_data::SEMARANG
        .iter()
        .map(|(n, u, la, ln)| {
            Cam::new(n, "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", u.to_string(), "hls", false)
                .at(*la, *ln)
        })
        .collect()
}

pub fn malang() -> Vec<Cam> {
    catalog_data::MALANG
        .iter()
        .map(|(n, u, la, ln)| {
            Cam::new(n, "Malang", "Diskominfo Kota Malang", u.to_string(), "hls", false).at(*la, *ln)
        })
        .collect()
}

pub fn asahan() -> Vec<Cam> {
    catalog_data::ASAHAN
        .iter()
        .map(|(n, u, la, ln)| {
            Cam::new(n, "Asahan", "Diskominfo Kabupaten Asahan", u.to_string(), "hls", false)
                .at(*la, *ln)
        })
        .collect()
}

pub fn pekanbaru() -> Vec<Cam> {
    catalog_data::PEKANBARU
        .iter()
        .map(|(n, u, la, ln)| {
            Cam::new(n, "Pekanbaru", "Diskominfo Kota Pekanbaru (GeoPortal)", u.to_string(), "hls", false)
                .at(*la, *ln)
        })
        .collect()
}

pub fn batam() -> Vec<Cam> {
    catalog_data::BATAM
        .iter()
        .map(|(n, u)| Cam::new(n, "Batam", "Diskominfo Kota Batam (Matanya Batam)", u.to_string(), "hls", false))
        .collect()
}

pub fn bandar_lampung() -> Vec<Cam> {
    catalog_data::BANDAR_LAMPUNG
        .iter()
        .map(|(n, u, la, ln)| {
            Cam::new(n, "Bandar Lampung", "Polresta Bandar Lampung (Ruang Kendali Kota)", u.to_string(), "web", false)
                .at(*la, *ln)
        })
        .collect()
}

pub fn tasikmalaya() -> Vec<Cam> {
    catalog_data::TASIKMALAYA
        .iter()
        .map(|(n, u, la, ln)| {
            Cam::new(n, "Tasikmalaya", "Dishub Kota Tasikmalaya — ATCS Kota Tasikmalaya", u.to_string(), "hls", false)
                .at(*la, *ln)
        })
        .collect()
}

pub fn banjar_kota() -> Vec<Cam> {
    catalog_data::BANJAR_KOTA
        .iter()
        .map(|(n, u, la, ln)| {
            Cam::new(n, "Banjar", "Dishub Kota Banjar — ATCS Kota Banjar (Ant Media Server)", u.to_string(), "hls", false)
                .at(*la, *ln)
        })
        .collect()
}

pub fn serang() -> Vec<Cam> {
    catalog_data::SERANG
        .iter()
        .map(|(n, u, la, ln)| {
            Cam::new(n, "Serang", "Pemprov Banten (CCTV Banten)", u.to_string(), "hls", false)
                .at(*la, *ln)
        })
        .collect()
}

pub fn tangerang() -> Vec<Cam> {
    catalog_data::TANGERANG
        .iter()
        .map(|(n, u, la, ln)| {
            Cam::new(n, "Tangerang", "DPUPR Kota Tangerang — server streaming CCTV (cctv.dpuprkotang.info)", u.to_string(), "hls", false)
                .at(*la, *ln)
        })
        .collect()
}

pub fn tangerang_selatan() -> Vec<Cam> {
    catalog_data::TANGERANG_SELATAN
        .iter()
        .map(|(n, u, la, ln)| {
            Cam::new(n, "Tangerang Selatan", "DPUPR Kota Tangerang", u.to_string(), "hls", false)
                .at(*la, *ln)
        })
        .collect()
}

pub fn salatiga() -> Vec<Cam> {
    catalog_data::SALATIGA
        .iter()
        .map(|(n, u, la, ln)| {
            Cam::new(n, "Salatiga", "Diskominfo/Dishub Kota Salatiga — cctv.salatiga.go.id", u.to_string(), "hls", false)
                .at(*la, *ln)
        })
        .collect()
}

pub fn magelang() -> Vec<Cam> {
    catalog_data::MAGELANG
        .iter()
        .map(|(n, u)| Cam::new(n, "Magelang", "Dishub Kota Magelang — cctv.magelangkota.go.id", u.to_string(), "hls", false))
        .collect()
}

pub fn banyumas() -> Vec<Cam> {
    catalog_data::BANYUMAS
        .iter()
        .map(|(n, u, la, ln)| {
            Cam::new(n, "Banyumas", "Dishub Kab. Banyumas — atcs.banyumaskab.go.id", u.to_string(), "hls", false)
                .at(*la, *ln)
        })
        .collect()
}

pub fn kab_kudus() -> Vec<Cam> {
    catalog_data::KAB_KUDUS
        .iter()
        .map(|(n, u)| Cam::new(n, "Kab. Kudus", "Pemkab Kudus — stream.kuduskab.go.id (Restreamer resmi)", u.to_string(), "hls", false))
        .collect()
}

pub fn kab_jepara() -> Vec<Cam> {
    catalog_data::KAB_JEPARA
        .iter()
        .map(|(n, u)| Cam::new(n, "Kab. Jepara", "Diskominfo Kab. Jepara — samudra.jepara.go.id/cctv", u.to_string(), "hls", false))
        .collect()
}

pub fn kediri() -> Vec<Cam> {
    catalog_data::KEDIRI
        .iter()
        .map(|(n, u)| Cam::new(n, "Kediri", "Dishub Kota Kediri — Live Streaming ATCS (dishub.kedirikota.go.id)", u.to_string(), "hls", false))
        .collect()
}

pub fn solo() -> Vec<Cam> {
    catalog_data::SOLO
        .iter()
        .map(|(n, u)| Cam::new(n, "Solo", "Dishub Kota Surakarta — Pantaulin Surakarta (ccroom-dishub.surakarta.go.id)", u.to_string(), "hls", false))
        .collect()
}

pub fn pontianak() -> Vec<Cam> {
    catalog_data::PONTIANAK
        .iter()
        .map(|(n, u)| Cam::new(n, "Pontianak", "Dishub Kota Pontianak (YouTube resmi)", u.to_string(), "web", false))
        .collect()
}

pub fn barito_utara() -> Vec<Cam> {
    catalog_data::BARITO_UTARA
        .iter()
        .map(|(n, u)| Cam::new(n, "Barito Utara", "Diskominfosandi Kabupaten Barito Utara (portal cctv.baritoutarakab.go.id, sistem restreamer/BSW)", u.to_string(), "hls", false))
        .collect()
}

pub fn gowa() -> Vec<Cam> {
    catalog_data::GOWA
        .iter()
        .map(|(n, u, la, ln)| {
            Cam::new(n, "Gowa", "Diskominfo Kabupaten Gowa — CCTV DISKOMINFO GOWA (paccini.gowakab.go.id)", u.to_string(), "hls", false)
                .at(*la, *ln)
        })
        .collect()
}

pub fn jembrana() -> Vec<Cam> {
    catalog_data::JEMBRANA
        .iter()
        .map(|(n, u, la, ln)| {
            Cam::new(n, "Jembrana", "Pemkab Jembrana — api-cctv.jembranakab.go.id", u.to_string(), "hls", false)
                .at(*la, *ln)
        })
        .collect()
}

pub fn bima() -> Vec<Cam> {
    catalog_data::BIMA
        .iter()
        .map(|(n, u)| Cam::new(n, "Bima", "Pemerintah Kota Bima - Dinas Kominfotik (cctv.bimakota.go.id)", u.to_string(), "hls", false))
        .collect()
}

pub fn ende() -> Vec<Cam> {
    catalog_data::ENDE
        .iter()
        .map(|(n, u, la, ln)| {
            Cam::new(n, "Ende", "Diskominfo Kab. Ende — Live CCTV Endekab (cctv.endekab.go.id)", u.to_string(), "hls", false)
                .at(*la, *ln)
        })
        .collect()
}
pub fn aceh_tengah() -> Vec<Cam> {
    catalog_data::ACEH_TENGAH
        .iter()
        .map(|(n, u, la, ln)| {
            Cam::new(n, "Aceh Tengah", "PEMATANG (Pemantauan Aceh Tengah) — Diskominfo Kab. Aceh Tengah, https://pematang.acehtengahkab.go.id", u.to_string(), "web", false)
                .at(*la, *ln)
        })
        .collect()
}

pub fn padang_panjang() -> Vec<Cam> {
    catalog_data::PADANG_PANJANG
        .iter()
        .map(|(n, u)| Cam::new(n, "Padang Panjang", "https://cctv.padangpanjang.go.id/ (Pemkot Padang Panjang; juga ditautkan portal resmi Pemprov Sumbar s.id/mudiksumbar)", u.to_string(), "hls", false))
        .collect()
}

pub fn pesisir_selatan() -> Vec<Cam> {
    catalog_data::PESISIR_SELATAN
        .iter()
        .map(|(n, u, la, ln)| {
            Cam::new(n, "Pesisir Selatan", "https://cctv.pesisirselatankab.go.id/ — CCTV Command Center Diskominfo Kab. Pesisir Selatan (ditautkan portal resmi Pemprov Sumbar s.id/mudiksumbar)", u.to_string(), "hls", false)
                .at(*la, *ln)
        })
        .collect()
}

pub fn bengkalis() -> Vec<Cam> {
    catalog_data::BENGKALIS
        .iter()
        .map(|(n, u)| Cam::new(n, "Bengkalis", "https://cctv.bengkaliskab.go.id/ — halaman 'CCTv Bengkalis' resmi Pemkab Bengkalis", u.to_string(), "web", false))
        .collect()
}

pub fn kepulauan_meranti() -> Vec<Cam> {
    catalog_data::KEPULAUAN_MERANTI
        .iter()
        .map(|(n, u)| Cam::new(n, "Kepulauan Meranti", "https://cctv.merantikab.go.id/ — 'CCTV Publik Meranti' resmi Diskominfo Kepulauan Meranti", u.to_string(), "hls", false))
        .collect()
}

pub fn lebak() -> Vec<Cam> {
    catalog_data::LEBAK
        .iter()
        .map(|(n, u, la, ln)| {
            Cam::new(n, "Lebak", "Pemerintah Kabupaten Lebak — CCTV Lebak (cctv.lebakkab.go.id, server HLS resmi Pemkab Lebak, kawasan Alun-Alun Rangkasbitung)", u.to_string(), "hls", false)
                .at(*la, *ln)
        })
        .collect()
}

pub fn cianjur() -> Vec<Cam> {
    catalog_data::CIANJUR
        .iter()
        .map(|(n, u, la, ln)| {
            Cam::new(n, "Cianjur", "Dinas Perhubungan Kabupaten Cianjur — ATCS Cianjur (atcs.cianjurkab.go.id)", u.to_string(), "hls", false)
                .at(*la, *ln)
        })
        .collect()
}

pub fn kuningan() -> Vec<Cam> {
    catalog_data::KUNINGAN
        .iter()
        .map(|(n, u, la, ln)| {
            Cam::new(n, "Kuningan", "PANON Kuningan (Diskominfo + Dishub + Polres) — cctv.kuningankab.go.id", u.to_string(), "hls", false)
                .at(*la, *ln)
        })
        .collect()
}

pub fn indramayu() -> Vec<Cam> {
    catalog_data::INDRAMAYU
        .iter()
        .map(|(n, u, la, ln)| {
            Cam::new(n, "Indramayu", "Diskominfo Kab. Indramayu / Indramayu Command Center — cctv.indramayukab.go.id", u.to_string(), "hls", false)
                .at(*la, *ln)
        })
        .collect()
}

pub fn sumedang() -> Vec<Cam> {
    catalog_data::SUMEDANG
        .iter()
        .map(|(n, u, la, ln)| {
            Cam::new(n, "Sumedang", "ATCS Dishub Kabupaten Sumedang - https://atcs.sumedangkab.go.id (API publik /api/v1/public/cameras)", u.to_string(), "hls", false)
                .at(*la, *ln)
        })
        .collect()
}

pub fn ciamis() -> Vec<Cam> {
    catalog_data::CIAMIS
        .iter()
        .map(|(n, u)| Cam::new(n, "Ciamis", "ATCS Dishub Kab. Ciamis — atcs.ciamiskab.go.id", u.to_string(), "hls", false))
        .collect()
}

pub fn kab_tasikmalaya() -> Vec<Cam> {
    catalog_data::KAB_TASIKMALAYA
        .iter()
        .map(|(n, u, la, ln)| {
            Cam::new(n, "Kab. Tasikmalaya", "CCTV Publik Kab. Tasikmalaya — cctv.tasikmalayakab.go.id (Pemkab Tasikmalaya)", u.to_string(), "hls", false)
                .at(*la, *ln)
        })
        .collect()
}

pub fn kab_bogor() -> Vec<Cam> {
    catalog_data::KAB_BOGOR
        .iter()
        .map(|(n, u, la, ln)| {
            Cam::new(n, "Kab. Bogor", "Dinas Perhubungan Kabupaten Bogor — ITS/ATCS Kabupaten Bogor (itscctv-dishub.bogorkab.go.id)", u.to_string(), "hls", false)
                .at(*la, *ln)
        })
        .collect()
}

pub fn kebumen() -> Vec<Cam> {
    catalog_data::KEBUMEN
        .iter()
        .map(|(n, u, la, ln)| {
            Cam::new(n, "Kebumen", "Diskominfo Kab. Kebumen - CCTV Kabupaten Kebumen (cctv.kebumenkab.go.id), server stream MediaMTX stream.kebumenkab.go.id", u.to_string(), "web", false)
                .at(*la, *ln)
        })
        .collect()
}

pub fn temanggung() -> Vec<Cam> {
    catalog_data::TEMANGGUNG
        .iter()
        .map(|(n, u, la, ln)| {
            Cam::new(n, "Temanggung", "Dinkominfo Kab. Temanggung - CityWatch TMG / CCTV Publik Kab. Temanggung (cctv.temanggungkab.go.id)", u.to_string(), "hls", false)
                .at(*la, *ln)
        })
        .collect()
}

pub fn demak() -> Vec<Cam> {
    catalog_data::DEMAK
        .iter()
        .map(|(n, u, la, ln)| {
            Cam::new(n, "Demak", "MIPP Pemkab Demak (mipp.demakkab.go.id/show/214 'CCTV Lalu Lintas') -> pantau.demak.online / demak.livecctv.id (LIVE CCTV Kab. Demak)", u.to_string(), "hls", false)
                .at(*la, *ln)
        })
        .collect()
}

pub fn rembang() -> Vec<Cam> {
    catalog_data::REMBANG
        .iter()
        .map(|(n, u, la, ln)| {
            Cam::new(n, "Rembang", "Dinkominfo Kab. Rembang - cctv.rembangkab.go.id + API publik smartcity.rembangkab.go.id/api/v1/cctv", u.to_string(), "web", false)
                .at(*la, *ln)
        })
        .collect()
}

pub fn karanganyar() -> Vec<Cam> {
    catalog_data::KARANGANYAR
        .iter()
        .map(|(n, u, la, ln)| {
            Cam::new(n, "Karanganyar", "Diskominfo Kab. Karanganyar - CCTV Kabupaten Karanganyar (cctv.karanganyarkab.go.id)", u.to_string(), "hls", false)
                .at(*la, *ln)
        })
        .collect()
}

pub fn kab_magelang() -> Vec<Cam> {
    catalog_data::KAB_MAGELANG
        .iter()
        .map(|(n, u, la, ln)| {
            Cam::new(n, "Kab. Magelang", "Dishub Kab. Magelang - CCTV Online ATCS (cctv.dishub.magelangkab.go.id)", u.to_string(), "web", false)
                .at(*la, *ln)
        })
        .collect()
}

pub fn kab_purworejo() -> Vec<Cam> {
    catalog_data::KAB_PURWOREJO
        .iter()
        .map(|(n, u, la, ln)| {
            Cam::new(n, "Kab. Purworejo", "Dinkominfostasandi Kab. Purworejo - LEKJO (Lensa Kabupaten Purworejo, lekjo.purworejokab.go.id), server HLS lemasjo.purworejokab.go.id:8181", u.to_string(), "hls", false)
                .at(*la, *ln)
        })
        .collect()
}

pub fn kab_kediri() -> Vec<Cam> {
    catalog_data::KAB_KEDIRI
        .iter()
        .map(|(n, u, la, ln)| {
            Cam::new(n, "Kab. Kediri", "Dishub Kab. Kediri — portal resmi 'Lintas' cctvdishub.kedirikab.go.id", u.to_string(), "hls", false)
                .at(*la, *ln)
        })
        .collect()
}

pub fn magetan() -> Vec<Cam> {
    catalog_data::MAGETAN
        .iter()
        .map(|(n, u, la, ln)| {
            Cam::new(n, "Magetan", "Sarangan Vision — platform CCTV Kab. Magetan (cctv.saranganvision.com), didukung Diskominfo, Dishub, Polres, PUPR & Pariwisata Kab. Magetan", u.to_string(), "hls", false)
                .at(*la, *ln)
        })
        .collect()
}

pub fn bangkalan() -> Vec<Cam> {
    catalog_data::BANGKALAN
        .iter()
        .map(|(n, u, la, ln)| {
            Cam::new(n, "Bangkalan", "CCTV Monitoring Pemkab Bangkalan — portal resmi cctv.bangkalankab.go.id, stream Restreamer di restreamer.bangkalankab.go.id & restreamer2.bangkalankab.go.id", u.to_string(), "hls", false)
                .at(*la, *ln)
        })
        .collect()
}

pub fn balangan() -> Vec<Cam> {
    catalog_data::BALANGAN
        .iter()
        .map(|(n, u, la, ln)| {
            Cam::new(n, "Balangan", "Diskominfosan Kabupaten Balangan — cctv.balangankab.go.id (BAJALANAN)", u.to_string(), "hls", false)
                .at(*la, *ln)
        })
        .collect()
}

pub fn tanah_bumbu() -> Vec<Cam> {
    catalog_data::TANAH_BUMBU
        .iter()
        .map(|(n, u, la, ln)| {
            Cam::new(n, "Tanah Bumbu", "Diskominfosp Kabupaten Tanah Bumbu — atcs.tanahbumbukab.go.id (ATCS-Tanbu, juga modul ATCS di aplikasi BerAKSI Smart Service)", u.to_string(), "hls", false)
                .at(*la, *ln)
        })
        .collect()
}

pub fn paser() -> Vec<Cam> {
    catalog_data::PASER
        .iter()
        .map(|(n, u, la, ln)| {
            Cam::new(n, "Paser", "Diskominfostaper Kabupaten Paser — cctv-publik.paserkab.go.id (peta resmi) + server Restreamer resmi cctv.paserkab.go.id", u.to_string(), "hls", false)
                .at(*la, *ln)
        })
        .collect()
}

pub fn sigi() -> Vec<Cam> {
    catalog_data::SIGI
        .iter()
        .map(|(n, u)| Cam::new(n, "Sigi", "CCTV Pemantau Sungai Kabupaten Sigi — Pemkab Sigi bersama Mercy Corps Indonesia (portal resmi cctvsungai.sigikab.go.id), server streaming MediaMTX live.sigikab.go.id", u.to_string(), "hls", false))
        .collect()
}

pub fn portals() -> Vec<Cam> {
    catalog_data::PORTALS
        .iter()
        .map(|(n, a, s, u)| Cam::new(n, a, s, u.to_string(), "web", false))
        .collect()
}

/// Gabung semua sumber, dedupe berdasarkan URL.
pub fn merge(customs: &[Cam], bandung: &[Cam], bali: &[Cam], extra: &[Cam]) -> Vec<Cam> {
    let mut out: Vec<Cam> = Vec::new();
    let mut seen = std::collections::HashSet::new();
    // Malang: snapshot statis hanya cadangan bila daftar dinamisnya belum
    // terambil (pengambilan dinamis selalu didahulukan).
    let malang_fallback = if extra.iter().any(|c| c.area == "Malang") {
        Vec::new()
    } else {
        malang()
    };
    for c in customs
        .iter()
        .chain(bandung.iter())
        .chain(bali.iter())
        .chain(extra.iter())
        .chain(badung().iter())
        .chain(denpasar().iter())
        .chain(mataram().iter())
        .chain(atcs_bdg().iter())
        .chain(kab_bdg().iter())
        .chain(kbb().iter())
        .chain(bogor().iter())
        .chain(semarang().iter())
        .chain(malang_fallback.iter())
        .chain(asahan().iter())
        .chain(pekanbaru().iter())
        .chain(batam().iter())
        .chain(bandar_lampung().iter())
        .chain(tasikmalaya().iter())
        .chain(banjar_kota().iter())
        .chain(serang().iter())
        .chain(tangerang().iter())
        .chain(tangerang_selatan().iter())
        .chain(salatiga().iter())
        .chain(magelang().iter())
        .chain(banyumas().iter())
        .chain(kab_kudus().iter())
        .chain(kab_jepara().iter())
        .chain(kediri().iter())
        .chain(solo().iter())
        .chain(pontianak().iter())
        .chain(barito_utara().iter())
        .chain(gowa().iter())
        .chain(jembrana().iter())
        .chain(bima().iter())
        .chain(ende().iter())
        .chain(aceh_tengah().iter())
        .chain(padang_panjang().iter())
        .chain(pesisir_selatan().iter())
        .chain(bengkalis().iter())
        .chain(kepulauan_meranti().iter())
        .chain(cianjur().iter())
        .chain(kuningan().iter())
        .chain(indramayu().iter())
        .chain(sumedang().iter())
        .chain(ciamis().iter())
        .chain(kab_tasikmalaya().iter())
        .chain(kab_bogor().iter())
        .chain(kebumen().iter())
        .chain(temanggung().iter())
        .chain(demak().iter())
        .chain(rembang().iter())
        .chain(karanganyar().iter())
        .chain(kab_magelang().iter())
        .chain(kab_purworejo().iter())
        .chain(kab_kediri().iter())
        .chain(magetan().iter())
        .chain(bangkalan().iter())
        .chain(balangan().iter())
        .chain(tanah_bumbu().iter())
        .chain(paser().iter())
        .chain(sigi().iter())
        .chain(seeds().iter())
        .chain(portals().iter())
    {
        if seen.insert(c.url.clone()) {
            out.push(c.clone());
        }
    }
    out
}

// ---------- API dinamis ----------

pub fn parse_bandung(json: &serde_json::Value) -> Vec<Cam> {
    let mut out = Vec::new();
    if let Some(arr) = json.as_array() {
        for o in arr {
            let url = o.get("stream_cctv").and_then(|v| v.as_str()).unwrap_or("");
            let raw_name = o.get("cctv_name").and_then(|v| v.as_str()).unwrap_or("");
            if url.is_empty() || raw_name.is_empty() {
                continue;
            }
            let name = raw_name
                .strip_prefix("CCTV ")
                .or_else(|| raw_name.strip_prefix("cctv "))
                .unwrap_or(raw_name)
                .to_string();
            let dinas = o.get("dinas").and_then(|v| v.as_str()).unwrap_or("Diskominfo Bandung");
            // API Pelindung kadang memberi koordinat ber-spasi di depan
            // (" 107.61…") — wajib trim, parse f64 Rust tidak menoleransi spasi.
            let lat = o.get("lat").and_then(|v| v.as_str()).and_then(|s| s.trim().parse::<f64>().ok()).unwrap_or(0.0);
            let lng = o.get("lng").and_then(|v| v.as_str()).and_then(|s| s.trim().parse::<f64>().ok()).unwrap_or(0.0);
            out.push(
                Cam::new(&name, "Bandung", &format!("Pelindung {dinas}"), url.to_string(), "hls", false)
                    .at(lat, lng),
            );
        }
    }
    out
}

pub fn parse_bali(json: &serde_json::Value) -> Vec<Cam> {
    let mut out = Vec::new();
    if let Some(data) = json.get("data").and_then(|v| v.as_object()) {
        for o in data.values() {
            let ch_id = o.get("ch_id").and_then(|v| v.as_str()).unwrap_or("");
            let name = o.get("ch_name").and_then(|v| v.as_str()).unwrap_or("");
            if ch_id.is_empty() || name.is_empty() {
                continue;
            }
            let lat = o.get("lat").and_then(|v| v.as_f64()).unwrap_or(0.0);
            let lng = o.get("lng").and_then(|v| v.as_f64()).unwrap_or(0.0);
            out.push(
                Cam::new(
                    name,
                    &bali_area(lat, lng),
                    "Bali Satu Data Prov. Bali",
                    format!("https://transcode.baliprov.go.id/cctv/{ch_id}/index.m3u8"),
                    "hls",
                    false,
                )
                .at(lat, lng),
            );
        }
    }
    out
}

pub fn fetch_bandung(client: &reqwest::blocking::Client) -> Result<Vec<Cam>, String> {
    let v: serde_json::Value = client
        .get(BANDUNG_API)
        .send()
        .map_err(|e| e.to_string())?
        .error_for_status()
        .map_err(|e| e.to_string())?
        .json()
        .map_err(|e| e.to_string())?;
    Ok(parse_bandung(&v))
}

pub fn fetch_bali(client: &reqwest::blocking::Client) -> Result<Vec<Cam>, String> {
    let v: serde_json::Value = client
        .get(BALI_API)
        .send()
        .map_err(|e| e.to_string())?
        .error_for_status()
        .map_err(|e| e.to_string())?
        .json()
        .map_err(|e| e.to_string())?;
    Ok(parse_bali(&v))
}

// ---------- API dinamis kota lain (Bekasi, Yogyakarta, Palembang, Samarinda) ----------

fn fetch_json(
    client: &reqwest::blocking::Client,
    url: &str,
    headers: &[(&str, &str)],
) -> Result<serde_json::Value, String> {
    let mut req = client.get(url);
    for (k, v) in headers {
        req = req.header(*k, *v);
    }
    req.send()
        .map_err(|e| e.to_string())?
        .error_for_status()
        .map_err(|e| e.to_string())?
        .json()
        .map_err(|e| e.to_string())
}

/// Bekasi: {data:[{title, stream:"/api/cctv/stream/<nama>.m3u8"}]} — proxy same-origin.
pub fn parse_bekasi(json: &serde_json::Value) -> Vec<Cam> {
    let mut out = Vec::new();
    if let Some(data) = json.get("data").and_then(|v| v.as_array()) {
        for o in data {
            let name = o.get("title").and_then(|v| v.as_str()).unwrap_or("");
            let stream = o.get("stream").and_then(|v| v.as_str()).unwrap_or("");
            if name.is_empty() || stream.is_empty() {
                continue;
            }
            let url = if let Some(rest) = stream.strip_prefix('/') {
                format!("https://bekasikota.go.id/{rest}")
            } else {
                stream.to_string()
            };
            out.push(Cam::new(name, "Bekasi", "Pemkot Bekasi", url, "hls", false));
        }
    }
    out
}

/// Yogyakarta: [{cctv_title, cctv_link, cctv_latitude, cctv_longitude}] — Wowza HLS + koordinat.
pub fn parse_jogja(json: &serde_json::Value) -> Vec<Cam> {
    let mut out = Vec::new();
    if let Some(data) = json.as_array() {
        for o in data {
            let name = o.get("cctv_title").and_then(|v| v.as_str()).unwrap_or("");
            let url = o.get("cctv_link").and_then(|v| v.as_str()).unwrap_or("");
            if name.is_empty() || url.is_empty() {
                continue;
            }
            let lat = o.get("cctv_latitude").and_then(|v| v.as_str()).and_then(|s| s.trim().parse::<f64>().ok()).unwrap_or(0.0);
            let lng = o.get("cctv_longitude").and_then(|v| v.as_str()).and_then(|s| s.trim().parse::<f64>().ok()).unwrap_or(0.0);
            out.push(
                Cam::new(name, "Yogyakarta", "Diskominfosan Kota Yogyakarta", url.to_string(), "hls", false)
                    .at(lat, lng),
            );
        }
    }
    out
}

/// Palembang: {data:[{_id, cctv_title, location:{coordinates:[lng,lat]}}]} —
/// stream dari pola resmi situs: /api/cctv/<_id>/playback/index.m3u8.
pub fn parse_palembang(json: &serde_json::Value) -> Vec<Cam> {
    let mut out = Vec::new();
    if let Some(data) = json.get("data").and_then(|v| v.as_array()) {
        for o in data {
            let id = o.get("_id").and_then(|v| v.as_str()).unwrap_or("");
            let raw_name = o.get("cctv_title").and_then(|v| v.as_str()).unwrap_or("");
            if id.is_empty() || raw_name.is_empty() {
                continue;
            }
            let name = raw_name
                .strip_prefix("CCTV ")
                .or_else(|| raw_name.strip_prefix("cctv "))
                .unwrap_or(raw_name)
                .to_string();
            let (mut lat, mut lng) = (0.0, 0.0);
            if let Some(co) = o.get("location").and_then(|l| l.get("coordinates")).and_then(|c| c.as_array()) {
                if co.len() >= 2 {
                    lng = co[0].as_f64().unwrap_or(0.0);
                    lat = co[1].as_f64().unwrap_or(0.0);
                }
            }
            out.push(
                Cam::new(
                    &name,
                    "Palembang",
                    "Diskominfo Kota Palembang",
                    format!("https://cctv.palembang.go.id/api/cctv/{id}/playback/index.m3u8"),
                    "hls",
                    false,
                )
                .at(lat, lng),
            );
        }
    }
    out
}

/// Samarinda: {data:[{youtubeId, title, live}]} — hanya yang live hari ini
/// (ID berganti tiap hari, makanya dinamis). Embed YouTube (tipe web),
/// persis cara portal resminya memutar. Tanpa koordinat.
pub fn parse_samarinda(json: &serde_json::Value) -> Vec<Cam> {
    let mut out = Vec::new();
    if let Some(data) = json.get("data").and_then(|v| v.as_array()) {
        for o in data {
            if o.get("live").and_then(|v| v.as_bool()) != Some(true) {
                continue;
            }
            let id = o.get("youtubeId").and_then(|v| v.as_str()).unwrap_or("");
            if id.is_empty() {
                continue;
            }
            let mut name = o.get("title").and_then(|v| v.as_str()).unwrap_or("").to_string();
            if let Some(idx) = name.find(" - ") {
                name = name[idx + 3..].to_string();
            }
            // Buang tanggal di ujung judul ("04/12/2026").
            if name.len() > 11 {
                let tail = &name[name.len() - 10..];
                let b = tail.as_bytes();
                if b[2] == b'/' && b[5] == b'/' {
                    name = name[..name.len() - 10].trim_end().to_string();
                }
            }
            if name.is_empty() {
                name = id.to_string();
            }
            out.push(Cam::new(
                &format!("CCTV {name}"),
                "Samarinda",
                "Diskominfo Kota Samarinda",
                format!("https://www.youtube.com/embed/{id}"),
                "web",
                false,
            ));
        }
    }
    out
}

pub fn fetch_bekasi(client: &reqwest::blocking::Client) -> Result<Vec<Cam>, String> {
    Ok(parse_bekasi(&fetch_json(client, BEKASI_API, &[])?))
}

pub fn fetch_jogja(client: &reqwest::blocking::Client) -> Result<Vec<Cam>, String> {
    // Header ajax standar yang dipakai halaman publik Jogja sendiri.
    Ok(parse_jogja(&fetch_json(client, JOGJA_API, &[("X-Requested-With", "XMLHttpRequest")])?))
}

pub fn fetch_palembang(client: &reqwest::blocking::Client) -> Result<Vec<Cam>, String> {
    Ok(parse_palembang(&fetch_json(client, PALEMBANG_API, &[])?))
}

pub fn fetch_samarinda(client: &reqwest::blocking::Client) -> Result<Vec<Cam>, String> {
    // API Samarinda menolak permintaan tanpa User-Agent browser.
    Ok(parse_samarinda(&fetch_json(
        client,
        SAMARINDA_API,
        &[("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Safari/537.36")],
    )?))
}

/// Malang: {msg_detail:{list_data:[{name, stream_id, latitude, longitude, status}]}} —
/// stream dibangun dari pola resmi situs: /cctv-stream/streams/<stream_id>.m3u8.
/// Dinamis sejak v1.18 (sebelumnya snapshot statis; snapshot tetap cadangan
/// di merge() bila pengambilan ini gagal).
pub fn parse_malang(json: &serde_json::Value) -> Vec<Cam> {
    let mut out = Vec::new();
    if let Some(data) = json
        .get("msg_detail")
        .and_then(|d| d.get("list_data"))
        .and_then(|v| v.as_array())
    {
        for o in data {
            if let Some(st) = o.get("status").and_then(|v| v.as_str()) {
                if st != "1" {
                    continue;
                }
            }
            let name = o.get("name").and_then(|v| v.as_str()).unwrap_or("").trim();
            let sid = o.get("stream_id").and_then(|v| v.as_str()).unwrap_or("");
            if name.is_empty() || sid.is_empty() {
                continue;
            }
            let lat = o.get("latitude").and_then(|v| v.as_str()).and_then(|s| s.trim().parse::<f64>().ok()).unwrap_or(0.0);
            let lng = o.get("longitude").and_then(|v| v.as_str()).and_then(|s| s.trim().parse::<f64>().ok()).unwrap_or(0.0);
            out.push(
                Cam::new(
                    name,
                    "Malang",
                    "Diskominfo Kota Malang",
                    format!("https://cctv.malangkota.go.id/cctv-stream/streams/{sid}.m3u8"),
                    "hls",
                    false,
                )
                .at(lat, lng),
            );
        }
    }
    out
}

pub fn fetch_malang(client: &reqwest::blocking::Client) -> Result<Vec<Cam>, String> {
    // API Malang menolak permintaan tanpa cookie sesi. Cookie itu dipasang
    // server untuk SEMUA pengunjung halaman sebaran (bukan kredensial):
    // ambil dulu lewat GET halaman, lalu POST daftar kamera.
    const UA: &str = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Safari/537.36";
    let page = client
        .get(MALANG_PAGE)
        .header("User-Agent", UA)
        .send()
        .map_err(|e| e.to_string())?;
    let mut cookies: Vec<String> = Vec::new();
    for v in page.headers().get_all(reqwest::header::SET_COOKIE).iter() {
        if let Ok(s) = v.to_str() {
            let pair = s.split(';').next().unwrap_or("").trim();
            if !pair.is_empty() {
                cookies.push(pair.to_string());
            }
        }
    }
    if cookies.is_empty() {
        return Err("cookie sesi Malang tidak didapat".to_string());
    }
    // Simpan juga ke cache net agar probe & pemutar (ffmpeg/ffplay/mpv)
    // bisa mengirim cookie sesi + Referer yang dituntut gerbang stream.
    crate::net::set_malang_cookies(cookies.join("; "));
    let v: serde_json::Value = client
        .post(MALANG_API)
        .header("User-Agent", UA)
        .header("Cookie", cookies.join("; "))
        .form(&[("m_kecamatan_id", "99")])
        .send()
        .map_err(|e| e.to_string())?
        .error_for_status()
        .map_err(|e| e.to_string())?
        .json()
        .map_err(|e| e.to_string())?;
    Ok(parse_malang(&v))
}

/// Gabungan 5 kota dinamis; kota yang gagal diambil dilewati diam-diam.
// ---------- API dinamis ekspansi pulau (riset 8 Des 2026) ----------

pub const BANJARMASIN_API: &str = "https://atcs.banjarmasinkota.go.id/api/public/cameras";
pub const BUKITTINGGI_API: &str = "https://hls.bukittinggikota.go.id/api/get-list-camera";
pub const GRESIK_API: &str = "https://cctvkanjeng.gresikkab.go.id/api/v1/public/cctv?page=1&page_size=100";
pub const CIREBON_API: &str = "https://cctv.cirebonkota.go.id/api/status";
pub const LAMANDAU_API: &str = "https://cctv.lamandaukab.go.id/api/cctv/map";
pub const LEBAK_API: &str = "https://cctv.lebakkab.go.id/api/public/cameras";
pub const PENAJAM_API: &str = "https://diskominfo.penajamkab.go.id/api/mappoints";
pub const BANJAR_API: &str = "https://cctv.banjarkab.go.id/api_cctv.php";
pub const BANJAR_PAGE: &str = "https://cctv.banjarkab.go.id/";
pub const BANGGAI_API: &str = "https://pantau-cctv.banggaikab.go.id/api/get-camera-list?offset=0&limit=1000&is_public_access=1";
pub const BANGGAI_TOKEN_API: &str = "https://pantau-cctv.banggaikab.go.id/api/token";

fn s_of(o: &serde_json::Value, k: &str) -> String {
    o.get(k).and_then(|v| v.as_str()).unwrap_or("").trim().to_string()
}
fn f_of(o: &serde_json::Value, k: &str) -> f64 {
    match o.get(k) {
        Some(serde_json::Value::Number(n)) => n.as_f64().unwrap_or(0.0),
        Some(serde_json::Value::String(s)) => s.trim().parse::<f64>().unwrap_or(0.0),
        _ => 0.0,
    }
}

/// Banjarmasin: [{name, lat, lng, stream}] — API publik Dishub (ATCS).
pub fn parse_banjarmasin(json: &serde_json::Value) -> Vec<Cam> {
    let mut out = Vec::new();
    if let Some(data) = json.as_array() {
        for o in data {
            let (name, url) = (s_of(o, "name"), s_of(o, "stream"));
            if name.is_empty() || url.is_empty() {
                continue;
            }
            out.push(
                Cam::new(&name, "Banjarmasin", "Dishub Kota Banjarmasin (ATCS)", url, "hls", false)
                    .at(f_of(o, "lat"), f_of(o, "lng")),
            );
        }
    }
    out
}

/// Bukittinggi: [{nama_lokasi, latitude, longitude, listCamera:[{nama_kamera, stream_url}]}].
pub fn parse_bukittinggi(json: &serde_json::Value) -> Vec<Cam> {
    let mut out = Vec::new();
    if let Some(data) = json.as_array() {
        for loc in data {
            let lname = s_of(loc, "nama_lokasi");
            let (lat, lng) = (f_of(loc, "latitude"), f_of(loc, "longitude"));
            if let Some(cams) = loc.get("listCamera").and_then(|v| v.as_array()) {
                for o in cams {
                    let url = s_of(o, "stream_url");
                    if url.is_empty() {
                        continue;
                    }
                    let name = format!("{} {}", lname, s_of(o, "nama_kamera")).trim().to_string();
                    out.push(
                        Cam::new(&name, "Bukittinggi", "Diskominfo Kota Bukittinggi", url, "hls", false)
                            .at(lat, lng),
                    );
                }
            }
        }
    }
    out
}

/// Gresik: {items:[{name, hls_url, latitude, longitude}]} — hls_url bisa null.
pub fn parse_gresik(json: &serde_json::Value) -> Vec<Cam> {
    let mut out = Vec::new();
    if let Some(data) = json.get("items").and_then(|v| v.as_array()) {
        for o in data {
            let (name, hls) = (s_of(o, "name"), s_of(o, "hls_url"));
            if name.is_empty() || hls.is_empty() {
                continue;
            }
            let url = if let Some(rest) = hls.strip_prefix('/') {
                format!("https://cctvkanjeng.gresikkab.go.id/{rest}")
            } else {
                hls
            };
            out.push(
                Cam::new(&name, "Gresik", "Diskominfo Kab. Gresik", url, "hls", false)
                    .at(f_of(o, "latitude"), f_of(o, "longitude")),
            );
        }
    }
    out
}

/// Cirebon: [{slug, name, lat, lon}] — pola stream resmi /hls/<slug>/index.m3u8.
pub fn parse_cirebon(json: &serde_json::Value) -> Vec<Cam> {
    let mut out = Vec::new();
    if let Some(data) = json.as_array() {
        for o in data {
            let (name, slug) = (s_of(o, "name"), s_of(o, "slug"));
            if name.is_empty() || slug.is_empty() {
                continue;
            }
            out.push(
                Cam::new(
                    &name,
                    "Cirebon",
                    "DKIS Kota Cirebon",
                    format!("https://cctv.cirebonkota.go.id/hls/{slug}/index.m3u8"),
                    "hls",
                    false,
                )
                .at(f_of(o, "lat"), f_of(o, "lon")),
            );
        }
    }
    out
}

/// Penajam Paser Utara: [{name, category, lat, lng, videoId}] — hanya kategori cctv.
pub fn parse_penajam(json: &serde_json::Value) -> Vec<Cam> {
    let mut out = Vec::new();
    if let Some(data) = json.as_array() {
        for o in data {
            if s_of(o, "category") != "cctv" {
                continue;
            }
            let vid = s_of(o, "videoId");
            let raw = s_of(o, "name");
            if vid.is_empty() || raw.is_empty() {
                continue;
            }
            let name = raw
                .strip_prefix("CCTV - ")
                .or_else(|| raw.strip_prefix("CCTV "))
                .unwrap_or(&raw)
                .to_string();
            out.push(
                Cam::new(
                    &name,
                    "Penajam Paser Utara",
                    "Diskominfo Kab. Penajam Paser Utara",
                    format!("https://cctv.penajamkab.go.id/{vid}/index.m3u8"),
                    "hls",
                    false,
                )
                .at(f_of(o, "lat"), f_of(o, "lng")),
            );
        }
    }
    out
}

/// Kab. Banjar: {data:[{name, lat, lng, stream_url:"proxy.php?id=N"}]} —
/// stream diputar ffmpeg dengan cookie sesi portal + Referer (lihat net).
pub fn parse_banjar(json: &serde_json::Value) -> Vec<Cam> {
    let mut out = Vec::new();
    if let Some(data) = json.get("data").and_then(|v| v.as_array()) {
        for o in data {
            let (name, stream) = (s_of(o, "name"), s_of(o, "stream_url"));
            if name.is_empty() || stream.is_empty() {
                continue;
            }
            let url = if stream.starts_with("http") {
                stream
            } else {
                format!("https://cctv.banjarkab.go.id/{stream}")
            };
            out.push(
                Cam::new(&name, "Kab. Banjar", "Pemkab Banjar", url, "hls", false)
                    .at(f_of(o, "lat"), f_of(o, "lng")),
            );
        }
    }
    out
}

/// Banggai: json gabungan {"token": "<JWT publik>", "list": <respons API>}.
/// Stream MJPEG ZoneMinder (ffmpeg bisa membacanya); field rtsp internal
/// di respons API SENGAJA tidak dibaca/dipakai.
pub fn parse_banggai(json: &serde_json::Value) -> Vec<Cam> {
    let mut out = Vec::new();
    let token = json.get("token").and_then(|v| v.as_str()).unwrap_or("");
    if token.is_empty() {
        return out;
    }
    if let Some(cams) = json
        .get("list")
        .and_then(|l| l.get("data"))
        .and_then(|d| d.get("camera"))
        .and_then(|c| c.as_array())
    {
        for o in cams {
            if o.get("is_public_access").and_then(|v| v.as_i64()) != Some(1) {
                continue;
            }
            let name = s_of(o, "nama");
            let api = s_of(o, "zoneminder_api_url");
            let mid = o.get("zoneminder_id").and_then(|v| v.as_i64()).unwrap_or(0);
            if name.is_empty() || api.is_empty() || mid == 0 {
                continue;
            }
            let (mut lat, mut lng) = (0.0, 0.0);
            if let Some(g) = o.get("camera_geolocation") {
                lng = f_of(g, "x");
                lat = f_of(g, "y");
            }
            out.push(
                Cam::new(
                    &name,
                    "Banggai",
                    "DKISP Kab. Banggai",
                    format!("{api}/cgi-bin/nph-zms?scale=75&mode=jpeg&maxfps=8&monitor={mid}&token={token}"),
                    "hls",
                    false,
                )
                .at(lat, lng),
            );
        }
    }
    out
}

pub fn fetch_banjarmasin(client: &reqwest::blocking::Client) -> Result<Vec<Cam>, String> {
    Ok(parse_banjarmasin(&fetch_json(client, BANJARMASIN_API, &[])?))
}

pub fn fetch_bukittinggi(client: &reqwest::blocking::Client) -> Result<Vec<Cam>, String> {
    Ok(parse_bukittinggi(&fetch_json(client, BUKITTINGGI_API, &[])?))
}

pub fn fetch_gresik(client: &reqwest::blocking::Client) -> Result<Vec<Cam>, String> {
    Ok(parse_gresik(&fetch_json(client, GRESIK_API, &[])?))
}

pub fn fetch_cirebon(client: &reqwest::blocking::Client) -> Result<Vec<Cam>, String> {
    Ok(parse_cirebon(&fetch_json(client, CIREBON_API, &[])?))
}

/// Lamandau: {"data":[{location_name, stream_url, latitude, longitude,
/// is_active}]} — API publik resmi Diskominfo Kab. Lamandau.
pub fn parse_lamandau(v: &serde_json::Value) -> Vec<Cam> {
    let mut out = Vec::new();
    if let Some(arr) = v.get("data").and_then(|d| d.as_array()) {
        for o in arr {
            if o.get("is_active").and_then(|x| x.as_i64()).unwrap_or(1) != 1 {
                continue;
            }
            let name = o.get("location_name").and_then(|x| x.as_str()).unwrap_or("").trim();
            let url = o.get("stream_url").and_then(|x| x.as_str()).unwrap_or("").trim();
            if name.is_empty() || url.is_empty() {
                continue;
            }
            let lat = o
                .get("latitude")
                .and_then(|v| v.as_f64().or_else(|| v.as_str().and_then(|s| s.trim().parse::<f64>().ok())))
                .unwrap_or(0.0);
            let lng = o
                .get("longitude")
                .and_then(|v| v.as_f64().or_else(|| v.as_str().and_then(|s| s.trim().parse::<f64>().ok())))
                .unwrap_or(0.0);
            out.push(
                Cam::new(name, "Lamandau", "Diskominfo Kab. Lamandau", url.to_string(), "hls", false)
                    .at(lat, lng),
            );
        }
    }
    out
}

pub fn fetch_lamandau(client: &reqwest::blocking::Client) -> Result<Vec<Cam>, String> {
    Ok(parse_lamandau(&fetch_json(client, LAMANDAU_API, &[])?))
}

/// Lebak: [{name, mainStreamUrl, subStreamUrl, status}] — API publik
/// resmi Diskominfo Kab. Lebak (Rangkasbitung). Dipakai mainStreamUrl.
pub fn parse_lebak(v: &serde_json::Value) -> Vec<Cam> {
    let mut out = Vec::new();
    if let Some(arr) = v.as_array() {
        for o in arr {
            let name = o.get("name").and_then(|x| x.as_str()).unwrap_or("").trim();
            let url = o.get("mainStreamUrl").and_then(|x| x.as_str()).unwrap_or("").trim();
            if name.is_empty() || url.is_empty() {
                continue;
            }
            out.push(Cam::new(name, "Lebak", "Diskominfo Kab. Lebak", url.to_string(), "hls", false));
        }
    }
    out
}

pub fn fetch_lebak(client: &reqwest::blocking::Client) -> Result<Vec<Cam>, String> {
    Ok(parse_lebak(&fetch_json(client, LEBAK_API, &[])?))
}

pub fn fetch_penajam(client: &reqwest::blocking::Client) -> Result<Vec<Cam>, String> {
    Ok(parse_penajam(&fetch_json(client, PENAJAM_API, &[])?))
}

/// Banjar: ambil cookie sesi publik dari halaman portal dulu (untuk
/// probe & pemutar — pola Malang), simpan ke cache net, baru ambil daftar.
pub fn fetch_banjar(client: &reqwest::blocking::Client) -> Result<Vec<Cam>, String> {
    if let Ok(resp) = client.get(BANJAR_PAGE).send() {
        let mut cookies: Vec<String> = Vec::new();
        for v in resp.headers().get_all(reqwest::header::SET_COOKIE).iter() {
            if let Ok(s) = v.to_str() {
                let pair = s.split(';').next().unwrap_or("").trim();
                if !pair.is_empty() {
                    cookies.push(pair.to_string());
                }
            }
        }
        if !cookies.is_empty() {
            crate::net::set_banjar_cookies(cookies.join("; "));
        }
        let _ = resp.text();
    }
    let ck = crate::net::banjar_cookie_header().unwrap_or_default();
    Ok(parse_banjar(&fetch_json(client, BANJAR_API, &[("Cookie", &ck)])?))
}

/// Banggai: token JWT publik (endpoint anonim portal, umur ±2 jam) + daftar.
pub fn fetch_banggai(client: &reqwest::blocking::Client) -> Result<Vec<Cam>, String> {
    let tj = fetch_json(client, BANGGAI_TOKEN_API, &[])?;
    let token = tj
        .get("data")
        .and_then(|d| d.get("zoneminder_token"))
        .and_then(|v| v.as_str())
        .unwrap_or("")
        .to_string();
    if token.is_empty() {
        return Err("token Banggai tidak didapat".to_string());
    }
    let list = fetch_json(client, BANGGAI_API, &[])?;
    Ok(parse_banggai(&serde_json::json!({"token": token, "list": list})))
}

/// Provinsi untuk sebuah daerah — tingkat 2 hierarki pulau → provinsi → kota.
pub fn province_of(area: &str) -> &'static str {
    match area {
        "Banda Aceh" => "Aceh",
        "Medan" | "Pematangsiantar" | "Asahan" => "Sumatera Utara",
        "Padang" | "Bukittinggi" | "Solok" => "Sumatera Barat",
        "Pekanbaru" => "Riau",
        "Batam" => "Kepulauan Riau",
        "Jambi" => "Jambi",
        "Bengkulu" => "Bengkulu",
        "Palembang" | "Lubuklinggau" | "Kab. Banyuasin" => "Sumatera Selatan",
        "Bandar Lampung" => "Lampung",
        "Serang" | "Tangerang" | "Kab. Tangerang" | "Tangerang Selatan" => "Banten",
        "Jakarta" => "DKI Jakarta",
        "Bandung" | "Bandung Barat" | "Kab. Bandung" | "Cimahi" | "Bekasi" | "Bogor"
        | "Depok" | "Cirebon" | "Kab. Cirebon" | "Tasikmalaya" | "Banjar" => "Jawa Barat",
        "Semarang" | "Solo" | "Salatiga" | "Magelang" | "Banyumas" | "Kab. Kudus"
        | "Kab. Jepara" | "Kab. Cilacap" | "Kab. Pati" | "Pekalongan" | "Sukoharjo" => {
            "Jawa Tengah"
        }
        "Yogyakarta" => "DI Yogyakarta",
        "Malang" | "Mojokerto" | "Gresik" | "Kediri" | "Madiun" | "Pasuruan" | "Bojonegoro"
        | "Banyuwangi" | "Bondowoso" | "Situbondo" | "Tulungagung" | "Nganjuk" | "Jombang"
        | "Tuban" => "Jawa Timur",
        "Pontianak" | "Singkawang" => "Kalimantan Barat",
        "Pangkalan Bun" | "Barito Utara" => "Kalimantan Tengah",
        "Banjarmasin" | "Kab. Banjar" | "Banjarbaru" | "Kotabaru" | "Tabalong"
        | "Hulu Sungai Selatan" => "Kalimantan Selatan",
        "Samarinda" | "Balikpapan" | "Bontang" | "Penajam Paser Utara" => "Kalimantan Timur",
        "Banggai" => "Sulawesi Tengah",
        "Gowa" | "Makassar" => "Sulawesi Selatan",
        "Kendari" => "Sulawesi Tenggara",
        "Bali" | "Denpasar" | "Badung" | "Jembrana" | "Buleleng" | "Denpasar, Bali"
        | "Jembrana, Bali" => "Bali",
        "Mataram" | "Mataram, Lombok" | "Bima" => "Nusa Tenggara Barat",
        "Ende" => "Nusa Tenggara Timur",
        "Nasional" | "Jalan Tol" | "Jalan Nasional" => "Nasional",
                "Aceh Tengah" => "Aceh",
        "Karo" => "Sumatera Utara",
        "Padang Panjang" | "Pesisir Selatan" => "Sumatera Barat",
        "Bengkalis" | "Kepulauan Meranti" => "Riau",
        "Ogan Komering Ulu" => "Sumatera Selatan",
        "Belitung" => "Kepulauan Bangka Belitung",
        "Pringsewu" => "Lampung",
        "Lebak" | "Kab. Serang" => "Banten",
        "Cianjur" | "Indramayu" | "Kab. Bogor" | "Kuningan" | "Sumedang" | "Ciamis" | "Kab. Tasikmalaya" | "Kab. Sukabumi" | "Garut" | "Pangandaran" => "Jawa Barat",
        "Demak" | "Karanganyar" | "Kebumen" | "Kab. Purworejo" | "Rembang" | "Temanggung" | "Kab. Magelang" | "Wonosobo" | "Grobogan" | "Blora" | "Boyolali" | "Klaten" | "Brebes" | "Pemalang" | "Kendal" | "Wonogiri" => "Jawa Tengah",
        "Kab. Kediri" | "Bangkalan" | "Magetan" | "Kab. Pasuruan" => "Jawa Timur",
        "Mempawah" | "Kayong Utara" => "Kalimantan Barat",
        "Lamandau" => "Kalimantan Tengah",
        "Balangan" | "Tanah Bumbu" => "Kalimantan Selatan",
        "Paser" | "Kutai Timur" => "Kalimantan Timur",
        "Sigi" => "Sulawesi Tengah",
        _ => "Lainnya",
    }
}

/// Pulau untuk sebuah daerah — tingkat 1 hierarki (dari provinsinya).
pub fn region_of(area: &str) -> &'static str {
    match province_of(area) {
        "Aceh" | "Sumatera Utara" | "Sumatera Barat" | "Riau" | "Kepulauan Riau" | "Jambi"
        | "Bengkulu" | "Sumatera Selatan" | "Kepulauan Bangka Belitung" | "Lampung" => "Sumatera",
        "Banten" | "DKI Jakarta" | "Jawa Barat" | "Jawa Tengah" | "DI Yogyakarta"
        | "Jawa Timur" => "Jawa",
        "Kalimantan Barat" | "Kalimantan Tengah" | "Kalimantan Selatan" | "Kalimantan Timur"
        | "Kalimantan Utara" => "Kalimantan",
        "Sulawesi Utara" | "Gorontalo" | "Sulawesi Tengah" | "Sulawesi Barat"
        | "Sulawesi Selatan" | "Sulawesi Tenggara" => "Sulawesi",
        "Bali" | "Nusa Tenggara Barat" | "Nusa Tenggara Timur" => "Bali & Nusa Tenggara",
        "Maluku" | "Maluku Utara" => "Maluku",
        "Papua" | "Papua Barat" | "Papua Barat Daya" | "Papua Tengah" | "Papua Pegunungan"
        | "Papua Selatan" => "Papua",
        "Nasional" => "Nasional",
        _ => "Lainnya",
    }
}

pub const ISLAND_ORDER: [&str; 8] = [
    "Sumatera", "Jawa", "Kalimantan", "Sulawesi", "Papua", "Bali & Nusa Tenggara", "Maluku",
    "Nasional",
];

pub fn fetch_extra(client: &reqwest::blocking::Client) -> Vec<Cam> {
    let mut out = Vec::new();
    if let Ok(v) = fetch_bekasi(client) {
        out.extend(v);
    }
    if let Ok(v) = fetch_jogja(client) {
        out.extend(v);
    }
    if let Ok(v) = fetch_palembang(client) {
        out.extend(v);
    }
    if let Ok(v) = fetch_samarinda(client) {
        out.extend(v);
    }
    if let Ok(v) = fetch_malang(client) {
        out.extend(v);
    }
    if let Ok(v) = fetch_banjarmasin(client) {
        out.extend(v);
    }
    if let Ok(v) = fetch_bukittinggi(client) {
        out.extend(v);
    }
    if let Ok(v) = fetch_gresik(client) {
        out.extend(v);
    }
    if let Ok(v) = fetch_cirebon(client) {
        out.extend(v);
    }
    if let Ok(v) = fetch_penajam(client) {
        out.extend(v);
    }
    if let Ok(v) = fetch_banjar(client) {
        out.extend(v);
    }
    if let Ok(v) = fetch_banggai(client) {
        out.extend(v);
    }
    if let Ok(v) = fetch_lamandau(client) {
        out.extend(v);
    }
    if let Ok(v) = fetch_lebak(client) {
        out.extend(v);
    }
    out
}
