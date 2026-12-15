package id.pantau.cctv;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class Catalog {

    public static final String BANDUNG_API = "https://pelindung.bandung.go.id:8443/api/cek";
    public static final String BALI_API = "https://balisatudata.baliprov.go.id/api/v1/report-cctv";

    // API dinamis kota lain (riset 4 Des 2026 — semua API publik resmi pemkot,
    // tanpa login/kredensial; Jogja memakai header ajax standar situsnya,
    // Samarinda wajib User-Agent browser). Kunci dipakai untuk cache & parser.
    public static final String BEKASI_API = "https://bekasikota.go.id/api/cctv";
    public static final String JOGJA_API = "https://cctv.jogjakota.go.id/home/getdata";
    public static final String PALEMBANG_API = "https://cctv.palembang.go.id/api/cctv";
    public static final String SAMARINDA_API = "https://samarindakota.go.id/api/cctv/streams";
    public static final String MALANG_API = "https://cctv.malangkota.go.id/api/v2/get-cameras";
    public static final String MALANG_PAGE = "https://cctv.malangkota.go.id/sebaran-cctv";
    // API dinamis ekspansi pulau (riset 8 Des 2026 — semua API publik resmi
    // pemda tanpa login/kredensial tertanam).
    public static final String BANJARMASIN_API = "https://atcs.banjarmasinkota.go.id/api/public/cameras";
    public static final String BUKITTINGGI_API = "https://hls.bukittinggikota.go.id/api/get-list-camera";
    public static final String GRESIK_API = "https://cctvkanjeng.gresikkab.go.id/api/v1/public/cctv?page=1&page_size=100";
    public static final String CIREBON_API = "https://cctv.cirebonkota.go.id/api/status";
    public static final String PENAJAM_API = "https://diskominfo.penajamkab.go.id/api/mappoints";
    public static final String BANJAR_API = "https://cctv.banjarkab.go.id/api_cctv.php";
    public static final String BANGGAI_API = "https://pantau-cctv.banggaikab.go.id/api/get-camera-list?offset=0&limit=1000&is_public_access=1";
    public static final String BANGGAI_TOKEN_API = "https://pantau-cctv.banggaikab.go.id/api/token";
    public static final String LAMANDAU_API = "https://cctv.lamandaukab.go.id/api/cctv/map";
    public static final String LEBAK_API = "https://cctv.lebakkab.go.id/api/public/cameras";
    public static final String[] DYN_KEYS = {"bekasi", "jogja", "palembang", "samarinda", "malang",
            "banjarmasin", "bukittinggi", "gresik", "cirebon", "penajam", "banjar", "banggai", "lamandau", "lebak"};

    public static String dynApi(String key) {
        if ("bekasi".equals(key)) return BEKASI_API;
        if ("jogja".equals(key)) return JOGJA_API;
        if ("palembang".equals(key)) return PALEMBANG_API;
        if ("malang".equals(key)) return MALANG_API;
        if ("banjarmasin".equals(key)) return BANJARMASIN_API;
        if ("bukittinggi".equals(key)) return BUKITTINGGI_API;
        if ("gresik".equals(key)) return GRESIK_API;
        if ("cirebon".equals(key)) return CIREBON_API;
        if ("penajam".equals(key)) return PENAJAM_API;
        if ("banjar".equals(key)) return BANJAR_API;
        if ("banggai".equals(key)) return BANGGAI_API;
        if ("lamandau".equals(key)) return LAMANDAU_API;
        if ("lebak".equals(key)) return LEBAK_API;
        return SAMARINDA_API;
    }

    /** Parse API dinamis per kota. json mentah dari API resmi masing-masing. */
    public static List<Cam> parseDyn(String key, String json) {
        if ("bekasi".equals(key)) return parseBekasi(json);
        if ("jogja".equals(key)) return parseJogja(json);
        if ("palembang".equals(key)) return parsePalembang(json);
        if ("malang".equals(key)) return parseMalang(json);
        if ("banjarmasin".equals(key)) return parseBanjarmasin(json);
        if ("bukittinggi".equals(key)) return parseBukittinggi(json);
        if ("gresik".equals(key)) return parseGresik(json);
        if ("cirebon".equals(key)) return parseCirebon(json);
        if ("penajam".equals(key)) return parsePenajam(json);
        if ("banjar".equals(key)) return parseBanjar(json);
        if ("banggai".equals(key)) return parseBanggai(json);
        if ("lamandau".equals(key)) return parseLamandau(json);
        if ("lebak".equals(key)) return parseLebak(json);
        return parseSamarinda(json);
    }

    /** Banjarmasin: [{name, lat, lng, stream}] — API publik Dishub (ATCS). */
    public static List<Cam> parseBanjarmasin(String json) {
        List<Cam> out = new ArrayList<Cam>();
        try {
            JSONArray data = new JSONArray(json);
            for (int i = 0; i < data.length(); i++) {
                JSONObject o = data.optJSONObject(i);
                if (o == null) continue;
                String name = o.optString("name", "").trim();
                String url = o.optString("stream", "");
                if (name.length() == 0 || url.length() == 0) continue;
                double lat = 0, lng = 0;
                try {
                    lat = Double.parseDouble(o.optString("lat", "0"));
                    lng = Double.parseDouble(o.optString("lng", "0"));
                } catch (Exception ignored) { }
                out.add(new Cam(name, "Banjarmasin", "Dishub Kota Banjarmasin (ATCS)", url, "hls", false).at(lat, lng));
            }
        } catch (Exception ignored) { }
        return out;
    }

    /** Bukittinggi: [{nama_lokasi, latitude, longitude, listCamera:[{nama_kamera, stream_url}]}]. */
    public static List<Cam> parseBukittinggi(String json) {
        List<Cam> out = new ArrayList<Cam>();
        try {
            JSONArray data = new JSONArray(json);
            for (int i = 0; i < data.length(); i++) {
                JSONObject loc = data.optJSONObject(i);
                if (loc == null) continue;
                String lname = loc.optString("nama_lokasi", "").trim();
                double lat = 0, lng = 0;
                try {
                    lat = Double.parseDouble(loc.optString("latitude", "0"));
                    lng = Double.parseDouble(loc.optString("longitude", "0"));
                } catch (Exception ignored) { }
                JSONArray cams = loc.optJSONArray("listCamera");
                if (cams == null) continue;
                for (int j = 0; j < cams.length(); j++) {
                    JSONObject o = cams.optJSONObject(j);
                    if (o == null) continue;
                    String url = o.optString("stream_url", "");
                    if (url.length() == 0) continue;
                    String name = (lname + " " + o.optString("nama_kamera", "")).trim();
                    out.add(new Cam(name, "Bukittinggi", "Diskominfo Kota Bukittinggi", url, "hls", false).at(lat, lng));
                }
            }
        } catch (Exception ignored) { }
        return out;
    }

    /** Gresik: {items:[{name, hls_url, latitude, longitude}]} — hls_url bisa null (kamera offline). */
    public static List<Cam> parseGresik(String json) {
        List<Cam> out = new ArrayList<Cam>();
        try {
            JSONArray data = new JSONObject(json).optJSONArray("items");
            if (data == null) return out;
            for (int i = 0; i < data.length(); i++) {
                JSONObject o = data.optJSONObject(i);
                if (o == null) continue;
                String name = o.optString("name", "").trim();
                String hls = o.optString("hls_url", "");
                if (name.length() == 0 || hls.length() == 0) continue;
                String url = hls.startsWith("/") ? "https://cctvkanjeng.gresikkab.go.id" + hls : hls;
                out.add(new Cam(name, "Gresik", "Diskominfo Kab. Gresik", url, "hls", false)
                        .at(o.optDouble("latitude", 0), o.optDouble("longitude", 0)));
            }
        } catch (Exception ignored) { }
        return out;
    }

    /** Cirebon: [{slug, name, lat, lon}] — pola stream resmi /hls/<slug>/index.m3u8. */
    public static List<Cam> parseCirebon(String json) {
        List<Cam> out = new ArrayList<Cam>();
        try {
            JSONArray data = new JSONArray(json);
            for (int i = 0; i < data.length(); i++) {
                JSONObject o = data.optJSONObject(i);
                if (o == null) continue;
                String name = o.optString("name", "").trim();
                String slug = o.optString("slug", "");
                if (name.length() == 0 || slug.length() == 0) continue;
                out.add(new Cam(name, "Cirebon", "DKIS Kota Cirebon",
                        "https://cctv.cirebonkota.go.id/hls/" + slug + "/index.m3u8", "hls", false)
                        .at(o.optDouble("lat", 0), o.optDouble("lon", 0)));
            }
        } catch (Exception ignored) { }
        return out;
    }

    /** Penajam Paser Utara: [{name, category, lat, lng, videoId}] — hanya kategori cctv.
     *  Pola stream resmi dari JS peta Diskominfo: cctv.penajamkab.go.id/<videoId>/index.m3u8. */
    public static List<Cam> parsePenajam(String json) {
        List<Cam> out = new ArrayList<Cam>();
        try {
            JSONArray data = new JSONArray(json);
            for (int i = 0; i < data.length(); i++) {
                JSONObject o = data.optJSONObject(i);
                if (o == null) continue;
                if (!"cctv".equals(o.optString("category", ""))) continue;
                if (o.isNull("videoId")) continue;
                String vid = o.optString("videoId", "");
                String name = o.optString("name", "").trim();
                if (vid.length() == 0 || name.length() == 0) continue;
                name = name.replaceFirst("(?i)^CCTV\\s*-\\s*", "").replaceFirst("(?i)^CCTV\\s+", "");
                out.add(new Cam(name, "Penajam Paser Utara", "Diskominfo Kab. Penajam Paser Utara",
                        "https://cctv.penajamkab.go.id/" + vid + "/index.m3u8", "hls", false)
                        .at(o.optDouble("lat", 0), o.optDouble("lng", 0)));
            }
        } catch (Exception ignored) { }
        return out;
    }

    /** Kab. Banjar: {data:[{name, lat, lng, stream_url:"proxy.php?id=N"}]} —
     *  tipe hlsweb + sesi portal (lihat PortalSession), pola seperti Malang. */
    public static List<Cam> parseBanjar(String json) {
        List<Cam> out = new ArrayList<Cam>();
        try {
            JSONArray data = new JSONObject(json).optJSONArray("data");
            if (data == null) return out;
            for (int i = 0; i < data.length(); i++) {
                JSONObject o = data.optJSONObject(i);
                if (o == null) continue;
                String name = o.optString("name", "").trim();
                String stream = o.optString("stream_url", "");
                if (name.length() == 0 || stream.length() == 0) continue;
                String url = stream.startsWith("http") ? stream : "https://cctv.banjarkab.go.id/" + stream;
                out.add(new Cam(name, "Kab. Banjar", "Pemkab Banjar", url, "hlsweb", false)
                        .at(o.optDouble("lat", 0), o.optDouble("lng", 0)));
            }
        } catch (Exception ignored) { }
        return out;
    }

    /** Lamandau: {"data":[{location_name, stream_url, latitude, longitude,
     *  is_active}]} — API publik resmi Diskominfo Kab. Lamandau. */
    public static List<Cam> parseLamandau(String json) {
        List<Cam> out = new ArrayList<Cam>();
        try {
            JSONArray arr = new JSONObject(json).optJSONArray("data");
            if (arr == null) return out;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                if (o.optInt("is_active", 1) != 1) continue;
                String name = o.optString("location_name", "").trim();
                String url = o.optString("stream_url", "").trim();
                if (name.length() == 0 || url.length() == 0) continue;
                double lat = o.optDouble("latitude", 0), lng = o.optDouble("longitude", 0);
                out.add(new Cam(name, "Lamandau", "Diskominfo Kab. Lamandau", url, "hls", false).at(lat, lng));
            }
        } catch (Exception ignored) { }
        return out;
    }

    /** Lebak: [{name, mainStreamUrl, subStreamUrl, status}] — API publik
     *  resmi Diskominfo Kab. Lebak (Rangkasbitung). Dipakai mainStreamUrl. */
    public static List<Cam> parseLebak(String json) {
        List<Cam> out = new ArrayList<Cam>();
        try {
            JSONArray arr = new JSONArray(json);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                String name = o.optString("name", "").trim();
                String url = o.optString("mainStreamUrl", "").trim();
                if (name.length() == 0 || url.length() == 0) continue;
                out.add(new Cam(name, "Lebak", "Diskominfo Kab. Lebak", url, "hls", false));
            }
        } catch (Exception ignored) { }
        return out;
    }

    /** Banggai: json gabungan buatan MainActivity.fetchBanggaiJson:
     *  {"token":"<JWT publik>", "list":<respons API daftar>}. Stream MJPEG
     *  ZoneMinder wajib token segar itu. Field rtsp internal di respons API
     *  SENGAJA tidak dibaca/dipakai — hanya nama, id ZoneMinder, host & geo. */
    public static List<Cam> parseBanggai(String json) {
        List<Cam> out = new ArrayList<Cam>();
        try {
            JSONObject root = new JSONObject(json);
            String token = root.optString("token", "");
            JSONObject list = root.optJSONObject("list");
            if (list == null || token.length() == 0) return out;
            JSONObject data = list.optJSONObject("data");
            if (data == null) return out;
            JSONArray cams = data.optJSONArray("camera");
            if (cams == null) return out;
            for (int i = 0; i < cams.length(); i++) {
                JSONObject o = cams.optJSONObject(i);
                if (o == null) continue;
                if (o.optInt("is_public_access", 0) != 1) continue;
                String name = o.optString("nama", "").trim();
                String api = o.optString("zoneminder_api_url", "");
                int mid = o.optInt("zoneminder_id", 0);
                if (name.length() == 0 || api.length() == 0 || mid == 0) continue;
                double lat = 0, lng = 0;
                JSONObject geo = o.optJSONObject("camera_geolocation");
                if (geo != null) { lng = geo.optDouble("x", 0); lat = geo.optDouble("y", 0); }
                String url = api + "/cgi-bin/nph-zms?scale=75&mode=jpeg&maxfps=8&monitor=" + mid + "&token=" + token;
                out.add(new Cam(name, "Banggai", "DKISP Kab. Banggai", url, "img", false).at(lat, lng));
            }
        } catch (Exception ignored) { }
        return out;
    }

    /** Pulau untuk sebuah daerah — tingkat 1 hierarki pulau → provinsi →
     *  kota (struktur wilayah dari pengguna 8 Des 2026). */
    public static final String[] ISLAND_ORDER = {"Sumatera", "Jawa", "Kalimantan", "Sulawesi",
            "Papua", "Bali & Nusa Tenggara", "Maluku", "Nasional"};

    public static String regionOf(String area) {
        String p = provinceOf(area);
        switch (p) {
            case "Aceh": case "Sumatera Utara": case "Sumatera Barat": case "Riau":
            case "Kepulauan Riau": case "Jambi": case "Bengkulu":
            case "Sumatera Selatan": case "Kepulauan Bangka Belitung": case "Lampung":
                return "Sumatera";
            case "Banten": case "DKI Jakarta": case "Jawa Barat": case "Jawa Tengah":
            case "DI Yogyakarta": case "Jawa Timur":
                return "Jawa";
            case "Kalimantan Barat": case "Kalimantan Tengah": case "Kalimantan Selatan":
            case "Kalimantan Timur": case "Kalimantan Utara":
                return "Kalimantan";
            case "Sulawesi Utara": case "Gorontalo": case "Sulawesi Tengah":
            case "Sulawesi Barat": case "Sulawesi Selatan": case "Sulawesi Tenggara":
                return "Sulawesi";
            case "Bali": case "Nusa Tenggara Barat": case "Nusa Tenggara Timur":
                return "Bali & Nusa Tenggara";
            case "Maluku": case "Maluku Utara":
                return "Maluku";
            case "Papua": case "Papua Barat": case "Papua Barat Daya":
            case "Papua Tengah": case "Papua Pegunungan": case "Papua Selatan":
                return "Papua";
            case "Nasional":
                return "Nasional";
            default:
                return "Lainnya";
        }
    }

    /** Provinsi untuk sebuah daerah — tingkat 2 hierarki. */
    public static String provinceOf(String area) {
        if (area == null) return "Lainnya";
        switch (area) {
            // Sumatera
            case "Banda Aceh": return "Aceh";
            case "Medan": case "Pematangsiantar": case "Asahan": return "Sumatera Utara";
            case "Padang": case "Bukittinggi": case "Solok": return "Sumatera Barat";
            case "Pekanbaru": return "Riau";
            case "Batam": return "Kepulauan Riau";
            case "Jambi": return "Jambi";
            case "Bengkulu": return "Bengkulu";
            case "Palembang": case "Lubuklinggau": case "Kab. Banyuasin": return "Sumatera Selatan";
            case "Bandar Lampung": return "Lampung";
            // Jawa
            case "Serang": case "Tangerang": case "Kab. Tangerang":
            case "Tangerang Selatan": return "Banten";
            case "Jakarta": return "DKI Jakarta";
            case "Bandung": case "Bandung Barat": case "Kab. Bandung": case "Cimahi":
            case "Bekasi": case "Bogor": case "Depok": case "Cirebon":
            case "Kab. Cirebon": case "Tasikmalaya": case "Banjar": return "Jawa Barat";
            case "Semarang": case "Solo": case "Salatiga": case "Magelang":
            case "Banyumas": case "Kab. Kudus": case "Kab. Jepara":
            case "Kab. Cilacap": case "Kab. Pati": case "Pekalongan":
            case "Sukoharjo": return "Jawa Tengah";
            case "Yogyakarta": return "DI Yogyakarta";
            case "Malang": case "Mojokerto": case "Gresik": case "Kediri":
            case "Madiun": case "Pasuruan": case "Bojonegoro": case "Banyuwangi":
            case "Bondowoso": case "Situbondo": case "Tulungagung": case "Nganjuk":
            case "Jombang": case "Tuban": return "Jawa Timur";
            // Kalimantan
            case "Pontianak": case "Singkawang": return "Kalimantan Barat";
            case "Pangkalan Bun": case "Barito Utara": return "Kalimantan Tengah";
            case "Banjarmasin": case "Kab. Banjar": case "Banjarbaru": case "Kotabaru":
            case "Tabalong": case "Hulu Sungai Selatan": return "Kalimantan Selatan";
            case "Samarinda": case "Balikpapan": case "Bontang":
            case "Penajam Paser Utara": return "Kalimantan Timur";
            // Sulawesi
            case "Banggai": return "Sulawesi Tengah";
            case "Gowa": case "Makassar": return "Sulawesi Selatan";
            case "Kendari": return "Sulawesi Tenggara";
            // Bali & Nusa Tenggara
            case "Bali": case "Denpasar": case "Badung": case "Jembrana": case "Buleleng":
            case "Denpasar, Bali": case "Jembrana, Bali": return "Bali";
            case "Mataram": case "Mataram, Lombok": case "Bima": return "Nusa Tenggara Barat";
            case "Ende": return "Nusa Tenggara Timur";
            // Nasional
            case "Nasional": case "Jalan Tol": case "Jalan Nasional": return "Nasional";
                        case "Aceh Tengah": return "Aceh";
            case "Karo": return "Sumatera Utara";
            case "Padang Panjang": return "Sumatera Barat";
            case "Pesisir Selatan": return "Sumatera Barat";
            case "Bengkalis": return "Riau";
            case "Kepulauan Meranti": return "Riau";
            case "Ogan Komering Ulu": return "Sumatera Selatan";
            case "Belitung": return "Kepulauan Bangka Belitung";
            case "Pringsewu": return "Lampung";
            case "Lebak": return "Banten";
            case "Kab. Serang": return "Banten";
            case "Cianjur": return "Jawa Barat";
            case "Indramayu": return "Jawa Barat";
            case "Kab. Bogor": return "Jawa Barat";
            case "Kuningan": return "Jawa Barat";
            case "Sumedang": return "Jawa Barat";
            case "Ciamis": return "Jawa Barat";
            case "Kab. Tasikmalaya": return "Jawa Barat";
            case "Kab. Sukabumi": return "Jawa Barat";
            case "Garut": return "Jawa Barat";
            case "Pangandaran": return "Jawa Barat";
            case "Demak": return "Jawa Tengah";
            case "Karanganyar": return "Jawa Tengah";
            case "Kebumen": return "Jawa Tengah";
            case "Kab. Purworejo": return "Jawa Tengah";
            case "Rembang": return "Jawa Tengah";
            case "Temanggung": return "Jawa Tengah";
            case "Kab. Magelang": return "Jawa Tengah";
            case "Wonosobo": return "Jawa Tengah";
            case "Grobogan": return "Jawa Tengah";
            case "Blora": return "Jawa Tengah";
            case "Boyolali": return "Jawa Tengah";
            case "Klaten": return "Jawa Tengah";
            case "Brebes": return "Jawa Tengah";
            case "Pemalang": return "Jawa Tengah";
            case "Kendal": return "Jawa Tengah";
            case "Wonogiri": return "Jawa Tengah";
            case "Kab. Kediri": return "Jawa Timur";
            case "Bangkalan": return "Jawa Timur";
            case "Magetan": return "Jawa Timur";
            case "Kab. Pasuruan": return "Jawa Timur";
            case "Mempawah": return "Kalimantan Barat";
            case "Kayong Utara": return "Kalimantan Barat";
            case "Lamandau": return "Kalimantan Tengah";
            case "Balangan": return "Kalimantan Selatan";
            case "Tanah Bumbu": return "Kalimantan Selatan";
            case "Paser": return "Kalimantan Timur";
            case "Kutai Timur": return "Kalimantan Timur";
            case "Sigi": return "Sulawesi Tengah";
            default: return "Lainnya";
        }
    }

    /** Malang: {msg_detail:{list_data:[{name, stream_id, latitude, longitude, status}]}} —
     *  stream dibangun dari pola resmi situs: /cctv-stream/streams/<stream_id>.m3u8.
     *  API-nya butuh cookie sesi publik dari GET /sebaran-cctv (lihat
     *  MainActivity.fetchMalangJson). Dinamis sejak v1.28 (sebelumnya snapshot
     *  statis); snapshot tetap dipakai sebagai cadangan bila pengambilan gagal. */
    public static List<Cam> parseMalang(String json) {
        List<Cam> out = new ArrayList<Cam>();
        try {
            JSONObject detail = new JSONObject(json).optJSONObject("msg_detail");
            if (detail == null) return out;
            JSONArray data = detail.optJSONArray("list_data");
            if (data == null) return out;
            for (int i = 0; i < data.length(); i++) {
                JSONObject o = data.optJSONObject(i);
                if (o == null) continue;
                if (o.has("status") && !"1".equals(o.optString("status", "1"))) continue;
                String name = o.optString("name", "").trim();
                String sid = o.optString("stream_id", "");
                if (name.length() == 0 || sid.length() == 0) continue;
                double lat = 0, lng = 0;
                try {
                    lat = Double.parseDouble(o.optString("latitude", "0"));
                    lng = Double.parseDouble(o.optString("longitude", "0"));
                } catch (Exception ignored) { }
                // Tipe hlsweb (bukan hls): gerbang stream Malang menolak
                // pemutar bawaan — harus lewat pemutar web bergaya browser
                // (cookie sesi + Referer resmi, lihat MalangSession/WebPlayer).
                out.add(new Cam(name, "Malang", "Diskominfo Kota Malang",
                        "https://cctv.malangkota.go.id/cctv-stream/streams/" + sid + ".m3u8",
                        "hlsweb", false).at(lat, lng));
            }
        } catch (Exception ignored) { }
        return out;
    }

    /** Bekasi: {data:[{title, stream:"/api/cctv/stream/<nama>.m3u8"}]} — proxy same-origin. */
    public static List<Cam> parseBekasi(String json) {
        List<Cam> out = new ArrayList<Cam>();
        try {
            JSONArray data = new JSONObject(json).optJSONArray("data");
            if (data == null) return out;
            for (int i = 0; i < data.length(); i++) {
                JSONObject o = data.optJSONObject(i);
                if (o == null) continue;
                String name = o.optString("title", "");
                String stream = o.optString("stream", "");
                if (name.length() == 0 || stream.length() == 0) continue;
                String url = stream.startsWith("/") ? "https://bekasikota.go.id" + stream : stream;
                out.add(new Cam(name, "Bekasi", "Pemkot Bekasi", url, "hls", false));
            }
        } catch (Exception ignored) { }
        return out;
    }

    /** Yogyakarta: [{cctv_title, cctv_link, cctv_latitude, cctv_longitude}] — Wowza HLS + koordinat. */
    public static List<Cam> parseJogja(String json) {
        List<Cam> out = new ArrayList<Cam>();
        try {
            JSONArray data = new JSONArray(json);
            for (int i = 0; i < data.length(); i++) {
                JSONObject o = data.optJSONObject(i);
                if (o == null) continue;
                String name = o.optString("cctv_title", "");
                String url = o.optString("cctv_link", "");
                if (name.length() == 0 || url.length() == 0) continue;
                double lat = 0, lng = 0;
                try {
                    lat = Double.parseDouble(o.optString("cctv_latitude", "0"));
                    lng = Double.parseDouble(o.optString("cctv_longitude", "0"));
                } catch (Exception ignored) { }
                out.add(new Cam(name, "Yogyakarta", "Diskominfosan Kota Yogyakarta", url, "hls", false)
                        .at(lat, lng));
            }
        } catch (Exception ignored) { }
        return out;
    }

    /** Palembang: {data:[{_id, cctv_title, location:{coordinates:[lng,lat]}}]} —
     *  stream dibangun dari pola resmi situs: /api/cctv/<_id>/playback/index.m3u8. */
    public static List<Cam> parsePalembang(String json) {
        List<Cam> out = new ArrayList<Cam>();
        try {
            JSONArray data = new JSONObject(json).optJSONArray("data");
            if (data == null) return out;
            for (int i = 0; i < data.length(); i++) {
                JSONObject o = data.optJSONObject(i);
                if (o == null) continue;
                String id = o.optString("_id", "");
                String name = o.optString("cctv_title", "");
                if (id.length() == 0 || name.length() == 0) continue;
                name = name.replaceFirst("(?i)^CCTV\\s+", "");
                double lat = 0, lng = 0;
                JSONObject loc = o.optJSONObject("location");
                if (loc != null) {
                    JSONArray co = loc.optJSONArray("coordinates");
                    if (co != null && co.length() >= 2) {
                        lng = co.optDouble(0, 0);
                        lat = co.optDouble(1, 0);
                    }
                }
                out.add(new Cam(name, "Palembang", "Diskominfo Kota Palembang",
                        "https://cctv.palembang.go.id/api/cctv/" + id + "/playback/index.m3u8",
                        "hls", false).at(lat, lng));
            }
        } catch (Exception ignored) { }
        return out;
    }

    /** Samarinda: {data:[{youtubeId, title, live}]} — hanya yang live hari ini
     *  (ID berganti tiap hari, makanya dinamis). Diputar sebagai embed YouTube
     *  (tipe web), persis cara portal resminya memutar. Tanpa koordinat. */
    public static List<Cam> parseSamarinda(String json) {
        List<Cam> out = new ArrayList<Cam>();
        try {
            JSONArray data = new JSONObject(json).optJSONArray("data");
            if (data == null) return out;
            for (int i = 0; i < data.length(); i++) {
                JSONObject o = data.optJSONObject(i);
                if (o == null || !o.optBoolean("live", false)) continue;
                String id = o.optString("youtubeId", "");
                if (id.length() == 0) continue;
                String name = o.optString("title", "");
                int dash = name.indexOf(" - ");
                if (dash >= 0) name = name.substring(dash + 3);
                name = name.replaceAll("\\s+\\d{2}/\\d{2}/\\d{4}\\s*$", "").trim();
                if (name.length() == 0) name = id;
                out.add(new Cam("CCTV " + name, "Samarinda", "Diskominfo Kota Samarinda",
                        "https://www.youtube.com/embed/" + id, "web", false));
            }
        } catch (Exception ignored) { }
        return out;
    }

    /** Parse API Bali Satu Data: {data:{id:{ch_name, ch_id, lat, lng}}} → HLS transcode.baliprov.go.id/cctv/<ch_id>/index.m3u8 */
    public static List<Cam> parseBali(String json) {
        List<Cam> out = new ArrayList<Cam>();
        try {
            JSONObject root = new JSONObject(json);
            JSONObject data = root.optJSONObject("data");
            if (data == null) return out;
            java.util.Iterator<String> keys = data.keys();
            while (keys.hasNext()) {
                JSONObject o = data.optJSONObject(keys.next());
                if (o == null) continue;
                String chId = o.optString("ch_id", "");
                String name = o.optString("ch_name", "");
                if (chId.length() == 0 || name.length() == 0) continue;
                double lat = o.optDouble("lat", 0), lng = o.optDouble("lng", 0);
                out.add(new Cam(name, baliArea(lat, lng), "Bali Satu Data Prov. Bali",
                        "https://transcode.baliprov.go.id/cctv/" + chId + "/index.m3u8", "hls", false)
                        .at(lat, lng));
            }
        } catch (Exception ignored) { }
        return out;
    }

    /** Perkiraan kabupaten dari koordinat (untuk pengelompokan chip daerah Bali). */
    public static String baliArea(double lat, double lng) {
        if (lat == 0 || lng == 0) return "Bali";
        if (lng < 114.92) return "Jembrana, Bali";
        if (lat > -8.30 && lng < 115.30) return "Buleleng, Bali";
        if (lng >= 115.42) return "Karangasem, Bali";
        if (lng >= 115.36 && lat <= -8.44) return "Klungkung, Bali";
        if (lat > -8.36 && lng >= 115.27) return "Bangli, Bali";
        if (lng >= 115.28) return "Gianyar, Bali";
        if (lng >= 115.17 && lng < 115.28 && lat <= -8.55) return "Denpasar, Bali";
        if (lng < 115.14) return "Tabanan, Bali";
        if (lng >= 115.25) return "Gianyar, Bali";
        return "Badung, Bali";
    }

    /** Kamera contoh Bandung — URL HLS terverifikasi langsung (HTTP 200, playlist valid). */
    public static List<Cam> seeds() {
        List<Cam> l = new ArrayList<Cam>();
        String b = "https://pelindung.bandung.go.id:3443/video/DAHUA/";
        l.add(new Cam("Alun-Alun 01 - Banceuy", "Bandung", "Pelindung Diskominfo Bandung", b + "DepanTo.m3u8", "hls", false).at(-6.921062009055424, 107.60639444644745));
        l.add(new Cam("Alun-Alun 02 - Asia Afrika", "Bandung", "Pelindung Diskominfo Bandung", b + "DepanTop.m3u8", "hls", false).at(-6.92109329535628, 107.60658220109161));
        l.add(new Cam("Batas Kota 01", "Bandung", "Pelindung Diskominfo Bandung", b + "BatasKo.m3u8", "hls", false).at(-6.910573, 107.569273));
        l.add(new Cam("Batas Kota 02 - Cibeureum", "Bandung", "Pelindung Diskominfo Bandung", b + "cibeurem.m3u8", "hls", false).at(-6.910573, 107.568274));
        l.add(new Cam("Katamso 01", "Bandung", "Pelindung Diskominfo Bandung", b + "Katamsok.m3u8", "hls", false).at(-6.903044, 107.633035));
        l.add(new Cam("Jalan Riau - ASMTB 01", "Bandung", "Pelindung Diskominfo Bandung", "https://pelindung.bandung.go.id:3443/video/HIKSVISION/riauasmtb.m3u8", "hls", false).at(-6.906089212168959, 107.62024113457598));
        return l;
    }

    /**
     * CCTV Kota Mataram, Lombok — relay resmi Dishub Kota Mataram (MediaMTX).
     * Daftar slug diambil dari data resmi cctv.mataramkota.go.id; HLS = /<slug>/index.m3u8.
     *
     * PENTING (perbaikan v1.6): relay MediaMTX menyajikan LL-HLS dengan segmen fMP4
     * (EXT-X-MAP + segmen .mp4, EXT-X-VERSION:10) yang TIDAK bisa diputar pemutar video
     * bawaan Android (VideoView) di banyak HP — layar hitam/error meski playlist-nya
     * sehat. Situs resminya memutar lewat hls.js di browser. Karena itu kamera Mataram
     * bertipe "hlsweb": diputar lewat halaman pemutar web minimal (WebPlayer) yang
     * menjalankan library hls.js dari relay resmi itu sendiri.
     * URL yang disimpan tetap URL index.m3u8 (kunci pin/nama custom pengguna tidak berubah).
     *
     * Status uji 1 Des 2026 ±13:30 WITA: 24/28 playlist membalas 200; 4 offline dari
     * sumbernya: sp3-sweta-ptz, sp4-airlangga-ptz, sp4-rembiga-ptz, tugu-metro-fix.
     * (Situs resmi juga menandai Dasan Cermen & Epicentrum offline total — tidak ada stream-nya.)
     */

    /** URL halaman player web MediaMTX dari URL HLS-nya (buang "index.m3u8"). */
    public static String mtxPage(String hlsUrl) {
        if (hlsUrl != null && hlsUrl.endsWith("index.m3u8")) {
            return hlsUrl.substring(0, hlsUrl.length() - "index.m3u8".length());
        }
        return hlsUrl;
    }
    public static List<Cam> mataram() {
        // Koordinat per simpang dari data resmi cctv.mataramkota.go.id (diambil 2 Des 2026);
        // kamera multi-channel berbagi koordinat simpangnya.
        String[][] data = {
            {"Bundaran Tugu Pesawat", "bundaran-pesawat-ptz", "-8.563636", "116.103646"},
            {"Bundaran Tugu Metro", "tugu-metro-fix", "-8.619258", "116.097536"},
            {"Simpang 4 Sweta", "sp4-sweta-ptz", "-8.591199", "116.146975"},
            {"Simpang 3 Sweta", "sp3-sweta-ptz", "-8.593843", "116.146984"},
            {"Simpang 3 Turide", "sp3-turide-ptz", "-8.605277", "116.149385"},
            {"Simpang 4 Rembiga", "sp4-rembiga-ptz", "-8.562503", "116.109297"},
            {"Simpang 4 BI", "sp4-bi-ptz", "-8.581252", "116.10181"},
            {"Simpang 4 Walikota", "sp4-walikota-ptz", "-8.582868", "116.108718"},
            {"Simpang 4 Kamboja", "sp4-kamboja-ptz", "-8.584443", "116.10839"},
            {"Simpang 4 AMM", "sp4-amm-median-ptz", "-8.582999", "116.101473"},
            {"Simpang 4 AMM - Bahu Jalan", "sp4-amm-bahu-ptz", "-8.582999", "116.101473"},
            {"Simpang 4 Airlangga", "sp4-airlangga-ptz", "-8.584771", "116.101087"},
            {"Simpang 4 Golkar", "sp4-golkar-ptz", "-8.594304", "116.112818"},
            {"Simpang 4 Golkar - Fix Barat", "sp4-golkar-fix-barat", "-8.594304", "116.112818"},
            {"Simpang 4 Golkar - Fix Selatan", "sp4-golkar-fix-selatan", "-8.594304", "116.112818"},
            {"Simpang 4 Golkar - Fix Utara", "sp4-golkar-fix-utara", "-8.594304", "116.112818"},
            {"Simpang 4 Pagesangan", "sp4-pagesangan-ptz", "-8.599421", "116.101625"},
            {"Simpang 4 Pagesangan - Fix Selatan", "sp4-pagesangan-fix-selatan", "-8.599421", "116.101625"},
            {"Simpang 4 Taman", "sp4-taman-ptz", "-8.594775", "116.107775"},
            {"Simpang 4 Taman - Utara", "sp4-taman-utara-ptz", "-8.594775", "116.107775"},
            {"Simpang 4 Tanah Aji - Fix Barat", "sp4-tanaaji-fix-barat", "-8.594694", "116.100864"},
            {"Simpang 4 Tanah Aji - Fix Selatan", "sp4-tanaaji-fix-selatan", "-8.594694", "116.100864"},
            {"Simpang 4 Tanah Aji - Fix Timur", "sp4-tanaaji-fix-timur", "-8.594694", "116.100864"},
            {"Simpang 4 Tanah Aji - Fix Utara", "sp4-tanaaji-fix-utara", "-8.594694", "116.100864"},
            {"Pelican Crossing Udayana", "pelican-udayana-ptz", "-8.571216", "116.102811"},
            {"Jl. Sultan Kaharudin", "jl-sultan-kaharudin", "-8.599421", "116.101625"},
            {"Jl. Gajah Mada Utara", "jl-gajahmada-utara", "-8.599421", "116.101625"},
            {"Jl. Tuan Guru Bangkol", "jl-tuanguru-bangkol", "-8.599421", "116.101625"},
        };
        List<Cam> l = new ArrayList<Cam>();
        for (String[] d : data) {
            l.add(new Cam(d[0], "Mataram, Lombok", "Dishub Kota Mataram",
                    "https://relay-cctv.mataramkota.go.id/" + d[1] + "/index.m3u8", "hlsweb", false)
                    .at(Double.parseDouble(d[2]), Double.parseDouble(d[3])));
        }
        return l;
    }

    /** URL Google Maps untuk lokasi kamera: pin koordinat bila ada, selain itu pencarian nama+daerah. */
    public static String mapUrl(String name, String area, double lat, double lng) {
        if (lat != 0 && lng != 0) {
            return "https://www.google.com/maps/search/?api=1&query=" + lat + "," + lng;
        }
        try {
            String q = java.net.URLEncoder.encode(name + ", " + area, "UTF-8");
            return "https://www.google.com/maps/search/?api=1&query=" + q;
        } catch (Exception e) {
            return "https://www.google.com/maps/search/?api=1&query=" + name;
        }
    }

    /** CCTV Kota Bogor — Diskominfo Kota Bogor (BSW), dipanen dari halaman
     *  detail resmi bsw.kotabogor.go.id/cctv (4 Des 2026): playlist HLS
     *  Restreamer per kamera. Tanpa koordinat dari sumbernya. */
    public static List<Cam> bogor() {
        List<Cam> l = new ArrayList<Cam>();
        l.add(new Cam("GANG AUT", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer2.kotabogor.go.id/memfs/64b180ce-d237-44d9-b857-c610e1d0c75c.m3u8", "hls", false));
        l.add(new Cam("TUGU KUJANG", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer2.kotabogor.go.id/memfs/5a5cf878-9d9b-4400-a73a-27a5b24a6ec4.m3u8", "hls", false));
        l.add(new Cam("DJUANDA ARAH BALAIKOTA SIMPANG BTM", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer2.kotabogor.go.id/memfs/f707b72a-5c95-421a-9f3a-2e478794bd76.m3u8", "hls", false));
        l.add(new Cam("DEPAN ALUN ALUN", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer2.kotabogor.go.id/memfs/c07c1926-288c-46e4-a19c-9f51022edc5d.m3u8", "hls", false));
        l.add(new Cam("PASAR BOGOR", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer2.kotabogor.go.id/memfs/b43066d4-b1e4-4e90-8e17-86c15a9a944e.m3u8", "hls", false));
        l.add(new Cam("JUANDA", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer2.kotabogor.go.id/memfs/62cded1f-90d0-4af6-b330-dc40af5fdd67.m3u8", "hls", false));
        l.add(new Cam("SEKETENG SURKEN", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer2.kotabogor.go.id/memfs/3d51d3a1-0d90-4230-956c-60dea3c11ac3.m3u8", "hls", false));
        l.add(new Cam("OTISTA", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer2.kotabogor.go.id/memfs/b75e84e5-d033-48fb-aa67-fc48c5e11091.m3u8", "hls", false));
        l.add(new Cam("SEKETENG GUDANG", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer2.kotabogor.go.id/memfs/1083f9b4-b193-490d-aa45-31cbc69913fb.m3u8", "hls", false));
        l.add(new Cam("PEDATI ARAH GUDANG", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer2.kotabogor.go.id/memfs/b22b4de5-8c27-4a6b-81eb-70d68455c627.m3u8", "hls", false));
        l.add(new Cam("SIMPANG DEPOM", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer2.kotabogor.go.id/memfs/2942b8fd-1f48-4c2c-b368-d0df0526367c.m3u8", "hls", false));
        l.add(new Cam("PEDATI SURKEN", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer2.kotabogor.go.id/memfs/2ac495a8-1cf3-4451-ae8d-529b805acb71.m3u8", "hls", false));
        l.add(new Cam("LAWANG SEKETENG", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer2.kotabogor.go.id/memfs/0557f29a-ab7a-4c03-85fa-bcb696d7ab0c.m3u8", "hls", false));
        l.add(new Cam("PEDATI LAWANG", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer2.kotabogor.go.id/memfs/7e657898-5798-48c3-8f62-63f360243ad9.m3u8", "hls", false));
        l.add(new Cam("DJUANDA ARAH SURKEN", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer3.kotabogor.go.id/memfs/f6b50f38-9184-418e-b3f9-05faaa9b387d.m3u8", "hls", false));
        l.add(new Cam("DJUANDA ARAH EMPANG", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer3.kotabogor.go.id/memfs/31b05614-19d8-492e-b244-903e8aa28292.m3u8", "hls", false));
        l.add(new Cam("KOMINFO ARAH TAJUR", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer2.kotabogor.go.id/memfs/a688d9a6-2db5-405c-9810-7e8205e214c9.m3u8", "hls", false));
        l.add(new Cam("SIMPANG DENPOM ARAH PINTU UTAMA ISTANA", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer3.kotabogor.go.id/memfs/67ebf216-fa63-4a6a-9ea8-1e5604257f74.m3u8", "hls", false));
        l.add(new Cam("MA SALMUN ARAH MAWAR", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer.kotabogor.go.id/memfs/aaa81ab7-5f96-4073-8090-e33d882a5dff.m3u8", "hls", false));
        l.add(new Cam("MA SALMUN ARAH DEWI SARTIKA", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer.kotabogor.go.id/memfs/ee837053-a8e7-4fde-84ed-fc88ad26d3a5.m3u8", "hls", false));
        l.add(new Cam("MA SALMUN ARAH JEMBATAN MERAH", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer.kotabogor.go.id/memfs/e7609045-eeaf-4579-8eca-fc3e61502eac.m3u8", "hls", false));
        l.add(new Cam("TAMAN CORAT CORET", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer.kotabogor.go.id/memfs/d6ef0d86-68f1-42c9-acd7-667d05bfa463.m3u8", "hls", false));
        l.add(new Cam("TAMAN CORAT CORET ARAH DISDUKCAPIL", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer.kotabogor.go.id/memfs/cdfdab2e-7f7d-4bd1-8a7a-698559837d91.m3u8", "hls", false));
        l.add(new Cam("TAMAN HEULANG 4", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer.kotabogor.go.id/memfs/a5658165-b05c-4a10-a8ca-951551985530.m3u8", "hls", false));
        l.add(new Cam("TAMAN SEMPUR 2", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer2.kotabogor.go.id/memfs/81d53543-1607-45df-9d17-db70c9960345.m3u8", "hls", false));
        l.add(new Cam("POMAD ARAH BOGOR", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer.kotabogor.go.id/memfs/bb88ed9f-e6c6-433b-8f12-26c249e8e8f9.m3u8", "hls", false));
        l.add(new Cam("TAMAN HEULANG I", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer.kotabogor.go.id/memfs/a01c12ab-7fad-428c-9289-cef83ea2a64d.m3u8", "hls", false));
        l.add(new Cam("TAMAN HEULANG 2", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer.kotabogor.go.id/memfs/f9d2816e-3e6c-46aa-9d63-4bc1379eec51.m3u8", "hls", false));
        l.add(new Cam("TAMAN HEULANG 3", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer.kotabogor.go.id/memfs/aab243a3-6711-4e12-8956-b030bad6375b.m3u8", "hls", false));
        l.add(new Cam("TAMAN KENCANA 1", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer.kotabogor.go.id/memfs/bbee8545-0296-478a-b1dc-5312d0acab1d.m3u8", "hls", false));
        l.add(new Cam("TAMAN KENCANA 2", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer.kotabogor.go.id/memfs/b397dea2-8884-4c22-b6a9-f0acd0a204ea.m3u8", "hls", false));
        l.add(new Cam("LAPANGAN SEMPUR", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer2.kotabogor.go.id/memfs/3a33b052-0526-429f-b8ac-c10865626acd.m3u8", "hls", false));
        l.add(new Cam("TAMAN EKSPRESI 2", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer2.kotabogor.go.id/memfs/1bcb7d49-9573-4d87-9e74-b6b1a4cfdcfc.m3u8", "hls", false));
        l.add(new Cam("TAMAN-PANGRANGO", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer.kotabogor.go.id/memfs/ce8e9840-f59d-4ae3-a82d-39e978dd0a56.m3u8", "hls", false));
        l.add(new Cam("JL. JUANDA ARAH BALAIKOTA", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer3.kotabogor.go.id/memfs/519d2368-103e-4e7c-860c-35d66a7f6352.m3u8", "hls", false));
        l.add(new Cam("JL. JUANDA DEPAN BALAIKOTA", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer3.kotabogor.go.id/memfs/e7d14e54-b9bd-474a-8976-dd08baec4498.m3u8", "hls", false));
        l.add(new Cam("JL. JUANDA ARAH KANTOR POS", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer3.kotabogor.go.id/memfs/e2d12ced-bcc3-4826-b872-97fcce335e93.m3u8", "hls", false));
        l.add(new Cam("PERTIGA JL. MAWAR ARAH MERDEKA", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer3.kotabogor.go.id/memfs/8b39d204-4039-4352-b236-01635b3f5e7a.m3u8", "hls", false));
        l.add(new Cam("JL. MAWAR ARAH SEMERU", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer3.kotabogor.go.id/memfs/3b191b4b-6473-401d-9508-fe4a61be876b.m3u8", "hls", false));
        l.add(new Cam("PASIR KUDA ARAH PANCASAN", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer2.kotabogor.go.id/memfs/a95b5688-fb04-42bc-88cb-fc9119323d72.m3u8", "hls", false));
        l.add(new Cam("PASIR KUDA ARAH GUNUNG BATU", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer2.kotabogor.go.id/memfs/b36180e0-e368-42ba-a50d-48f95db42787.m3u8", "hls", false));
        l.add(new Cam("PUTERAN ARAH BONDES 2", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer5.kotabogor.go.id/memfs/22d63eda-40bb-4fed-95c3-7c4eeef51cbf.m3u8", "hls", false));
        l.add(new Cam("SIMPANG SINDANG BARANG 2", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer5.kotabogor.go.id/memfs/534eb46c-159d-43c9-ae35-2f273245f257.m3u8", "hls", false));
        l.add(new Cam("SIMPANG SINDANG BARANG 1", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer5.kotabogor.go.id/memfs/83eb5f01-df58-4cc1-8cd0-2f507be57649.m3u8", "hls", false));
        l.add(new Cam("SIMPANG SINDANG BARANG 3", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer5.kotabogor.go.id/memfs/b85b93a4-22dd-418a-ae88-8322f0bc479f.m3u8", "hls", false));
        l.add(new Cam("PASAR GUNUNG BATU 2", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer5.kotabogor.go.id/memfs/c749c699-6399-446f-9207-478be7de226d.m3u8", "hls", false));
        l.add(new Cam("SIMPANG BUBULAK 1", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer4.kotabogor.go.id/memfs/d8e16825-1d69-4eee-9bb9-1368131a56e7.m3u8", "hls", false));
        l.add(new Cam("PASAR GUNUNG BATU 1", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer5.kotabogor.go.id/memfs/a4e728ef-9bbc-4c89-a303-9d4a160cb940.m3u8", "hls", false));
        l.add(new Cam("BELAKANG PASAR MAWAR -F", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer5.kotabogor.go.id/memfs/09ca573e-e121-4689-aac7-c4ee4b1278fa.m3u8", "hls", false));
        l.add(new Cam("SIMPANG ARAH DRAMAGA", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer4.kotabogor.go.id/memfs/51e9eed5-4b9a-4d45-bd04-8e3fc7485a67.m3u8", "hls", false));
        l.add(new Cam("BELAKANG PASAR MAWAR 1 -P", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer5.kotabogor.go.id/memfs/baccd872-4c65-4832-9f33-c5b4d467e777.m3u8", "hls", false));
        l.add(new Cam("JL. FALAK 2 -P", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer6.kotabogor.go.id/memfs/d2ef4780-f867-46f4-86a7-9923306a4701.m3u8", "hls", false));
        l.add(new Cam("SIMPANG BUBULAK 2", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer4.kotabogor.go.id/memfs/09fc93cb-7267-407c-8809-c8b06b004b4a.m3u8", "hls", false));
        l.add(new Cam("JL.SEMERU 2", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer6.kotabogor.go.id/memfs/fd60e020-303a-42fa-9673-ed01778a4380.m3u8", "hls", false));
        l.add(new Cam("JL. SEMERU 1 -P", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer6.kotabogor.go.id/memfs/f5bed50e-775c-4260-8817-679a36c950d2.m3u8", "hls", false));
        l.add(new Cam("TAMAN SEMPUR BELAKANG", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer4.kotabogor.go.id/memfs/b5af80c7-6bd1-4b1e-9fb3-f847e012cb80.m3u8", "hls", false));
        l.add(new Cam("TAMAN HEULANG DEPAN SMKN 1", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer6.kotabogor.go.id/memfs/e64599b3-b253-4dcd-acca-87e158932ae4.m3u8", "hls", false));
        l.add(new Cam("SIMPANG A. YANI - DADALI 2 -F", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer6.kotabogor.go.id/memfs/e41c3780-b023-4083-af93-3ece32c6c098.m3u8", "hls", false));
        l.add(new Cam("SIMPANG JL. DREDED -P", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer6.kotabogor.go.id/memfs/1616c078-596f-434f-96bc-d6ba04c3b85c.m3u8", "hls", false));
        l.add(new Cam("SIMPANG PAHLAWAN 2 -F", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer6.kotabogor.go.id/memfs/fd56d0ac-e4c7-4915-87d3-0d8e59edef1b.m3u8", "hls", false));
        l.add(new Cam("SIMPANG PAHLAWAN 1 -F", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer6.kotabogor.go.id/memfs/427eb879-7e41-469f-b1f0-dd2954d154d9.m3u8", "hls", false));
        l.add(new Cam("JL.BARU-CIBADAK -P", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer6.kotabogor.go.id/memfs/a0db3c9b-7dcc-4296-b5a2-e4a740fd3b5f.m3u8", "hls", false));
        l.add(new Cam("JL.BARU - CIBADAK 2 -F", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer6.kotabogor.go.id/memfs/676bd3d3-fbd3-48b4-b40c-15bb4105876f.m3u8", "hls", false));
        l.add(new Cam("JL.BARU - CIBADAK 3 -F", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer6.kotabogor.go.id/memfs/0ce422a1-9367-40f7-8af4-71b19f32ea5a.m3u8", "hls", false));
        l.add(new Cam("JL. BARU DEPAN YOGYA 2", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer4.kotabogor.go.id/memfs/c9fdf5ba-ae6c-477c-bec2-f1599f534950.m3u8", "hls", false));
        l.add(new Cam("JL. RAYA TAJUR 1", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer6.kotabogor.go.id/memfs/53f19db7-f6e7-4c32-aea5-9f73507e2106.m3u8", "hls", false));
        l.add(new Cam("JL. RAYA TAJUR 2", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer6.kotabogor.go.id/memfs/5ed5116a-52c7-45b9-bf9b-e2ff355c225e.m3u8", "hls", false));
        l.add(new Cam("DEPAN PINTU TOL KAYUMANIS 2 - 1", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer6.kotabogor.go.id/memfs/cdac6674-51b9-4987-95b0-be37ecff1c15.m3u8", "hls", false));
        l.add(new Cam("JL. BARU DEPAN YOGYA 1", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer4.kotabogor.go.id/memfs/f35a34ac-7528-4582-96bb-1f5f0a226f07.m3u8", "hls", false));
        l.add(new Cam("DEPAN PINTU TOL KAYUMANIS 2 - 2", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer6.kotabogor.go.id/memfs/6195a071-3f0c-48ad-b9b0-c69f9b17d38c.m3u8", "hls", false));
        l.add(new Cam("PARUNG BANTENG", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer4.kotabogor.go.id/memfs/069413b0-dc6c-4c76-b3c1-2a41b427c61c.m3u8", "hls", false));
        l.add(new Cam("PARUNG BANTENG 2", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer4.kotabogor.go.id/memfs/438bb41f-5bc2-40f6-8bb1-fa99cb3fa721.m3u8", "hls", false));
        l.add(new Cam("SIMPANG KATULAMPA 1", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer4.kotabogor.go.id/memfs/7c1016d7-cba8-4ed0-995d-6bbd44920698.m3u8", "hls", false));
        l.add(new Cam("SIMPANG KATULAMPA 2", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer4.kotabogor.go.id/memfs/f22e94b8-f52c-4d15-9b09-1b2ab05e980a.m3u8", "hls", false));
        l.add(new Cam("KOL AHMAD SYAM 3-1", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer4.kotabogor.go.id/memfs/0fc635f9-5c54-427a-86f3-0843626ee719.m3u8", "hls", false));
        l.add(new Cam("KOL AHMAD SYAM 3-2", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer4.kotabogor.go.id/memfs/58f8870f-b68b-4f4b-9a8b-d9b7169c9317.m3u8", "hls", false));
        l.add(new Cam("KOL AHMAD SYAM 1-2", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer4.kotabogor.go.id/memfs/83608f94-69a9-4341-a821-beb90fdee6e3.m3u8", "hls", false));
        l.add(new Cam("KOL AHMAD SYAM 1-1", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer4.kotabogor.go.id/memfs/f03456d3-1d6c-4156-b301-e66e85e1b52e.m3u8", "hls", false));
        l.add(new Cam("KOL AHMAD SYAM 2", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer4.kotabogor.go.id/memfs/244ee10c-bbb3-4f48-852a-b7bd6fbf5aa1.m3u8", "hls", false));
        l.add(new Cam("DEPAN BALEBINARUM 2", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer5.kotabogor.go.id/memfs/3f83b5c2-ad43-4ecd-a935-feab4ebe5654.m3u8", "hls", false));
        l.add(new Cam("JL. BARU SEBELUM UNDERPASS 1", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer5.kotabogor.go.id/memfs/d220d1d8-ff5f-40ee-a3f8-019deb6bd019.m3u8", "hls", false));
        l.add(new Cam("JL. BARU SEBELUM UNDERPASS 2", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer5.kotabogor.go.id/memfs/9c47a00d-90ce-44de-835e-1a4d704f7901.m3u8", "hls", false));
        l.add(new Cam("SIMPANG MANUNGGAL", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer5.kotabogor.go.id/memfs/fafe128b-2570-4c74-9ca1-da1286fdf59d.m3u8", "hls", false));
        l.add(new Cam("SIMPANG YASMIN 1", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer5.kotabogor.go.id/memfs/c18014c9-7e81-4fc4-a799-b71fe2718e08.m3u8", "hls", false));
        l.add(new Cam("SIMPANG YASMIN 2", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer5.kotabogor.go.id/memfs/fa74138a-dd7e-4f10-8174-69475584073d.m3u8", "hls", false));
        l.add(new Cam("JL. BARU DEPAN UNDERPASS 2", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer5.kotabogor.go.id/memfs/ad7725b1-5f9a-4ccb-97e2-9f5a68990865.m3u8", "hls", false));
        l.add(new Cam("JL.BARU DEPAN UNDERPASS 1", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer5.kotabogor.go.id/memfs/807907af-8920-439d-9ae6-b67daa216818.m3u8", "hls", false));
        l.add(new Cam("PUTERAN ARAH BONDES 1", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer5.kotabogor.go.id/memfs/97adb406-257a-472d-af1f-cd2978c89bdb.m3u8", "hls", false));
        l.add(new Cam("SIMPANG RSUD KOTA BOGOR", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer4.kotabogor.go.id/memfs/5ef1d418-65ba-41da-83db-edee5beec4ff.m3u8", "hls", false));
        l.add(new Cam("TUGU ARAH OTISTA", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer6.kotabogor.go.id/memfs/c1f83df4-edda-4a5b-aff6-a3543236c1a6.m3u8", "hls", false));
        l.add(new Cam("Simpang A.Yani Dadali 1 -p", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer6.kotabogor.go.id/memfs/c7615c34-0764-4770-995a-7ef81ebb1e21.m3u8", "hls", false));
        l.add(new Cam("UNDERPASS ARAH PINTU 4", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer6.kotabogor.go.id/memfs/cdc14643-b8fb-4509-bb43-98240d8f275a.m3u8", "hls", false));
        l.add(new Cam("DEPAN KEJAKSAAN", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer6.kotabogor.go.id/memfs/c9528b78-2359-440c-a71f-d3b789936cf7.m3u8", "hls", false));
        l.add(new Cam("LAWANG 9 DUA FULL", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer6.kotabogor.go.id/memfs/316a6b6b-8dac-4f88-9897-09afb660b1b6.m3u8", "hls", false));
        l.add(new Cam("LAWANG 9 PILAR", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer6.kotabogor.go.id/memfs/0746e33c-b986-46b2-b936-5139d1d144bd.m3u8", "hls", false));
        l.add(new Cam("ARAH LAWANG SURYA KENCANA", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer6.kotabogor.go.id/memfs/dc0ab61e-b71e-41b9-8931-919a24ef61bb.m3u8", "hls", false));
        l.add(new Cam("OTISTA DEPAN WARUNG BOGOR", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer6.kotabogor.go.id/memfs/3ebeb29f-9d77-4adf-aff7-f361b22ffb4f.m3u8", "hls", false));
        l.add(new Cam("TAMAN PERANGINAN 1", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer4.kotabogor.go.id/memfs/05b64ed8-299d-4f04-9460-ddc6dee6bcd8.m3u8", "hls", false));
        l.add(new Cam("TAMAN PERANGINAN 2", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer4.kotabogor.go.id/memfs/fd480445-836b-4374-98b5-253a5c525d34.m3u8", "hls", false));
        l.add(new Cam("BUNDERAN EKALOKASARI", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer4.kotabogor.go.id/memfs/fe897984-bf97-443a-bc8d-e33ad338c470.m3u8", "hls", false));
        l.add(new Cam("SIMPANG DEWI SARTIKA 2-f", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer6.kotabogor.go.id/memfs/ac4c90d4-28cc-40ef-93a9-71ab1175ff63.m3u8", "hls", false));
        l.add(new Cam("SIMPANG DEWI SARTIKA 1-p", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer6.kotabogor.go.id/memfs/90031f93-8c52-4238-a51f-ee3b595e7bf7.m3u8", "hls", false));
        l.add(new Cam("SIMPANG CIAWI ARAH PUNCAK", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer6.kotabogor.go.id/memfs/2d363c58-e099-4d78-a01e-5c15726a1e3c.m3u8", "hls", false));
        l.add(new Cam("SUDIRMAN", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer3.kotabogor.go.id/memfs/2ca21e72-597e-40d2-80d0-c39fa668ad4d.m3u8", "hls", false));
        l.add(new Cam("SIMPANG JAMBU DUA", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer5.kotabogor.go.id/memfs/f7a26f45-60c4-4ea6-a450-2a765a1ae292.m3u8", "hls", false));
        l.add(new Cam("BORR ARAH KEDUNG HALANG", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer5.kotabogor.go.id/memfs/a2f66732-01a5-460f-a11b-79b4f7e9c1da.m3u8", "hls", false));
        l.add(new Cam("BORR ARAH WARUNG JAMBU", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer5.kotabogor.go.id/memfs/5ddece95-5e07-4f52-b75e-65939caa26bc.m3u8", "hls", false));
        l.add(new Cam("BAJAWA ARAH MAWAR", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer8.kotabogor.go.id/memfs/33b6816d-0a64-452e-a0c8-9d1c0544c38e.m3u8", "hls", false));
        l.add(new Cam("SIMPANG PMI", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer8.kotabogor.go.id/memfs/bb1717b5-d8ec-40dc-ad64-5cdbad2e3ebc.m3u8", "hls", false));
        l.add(new Cam("DEPAN FRANSISKUS", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer8.kotabogor.go.id/memfs/dde4a84d-e040-41d1-a111-efe170489992.m3u8", "hls", false));
        l.add(new Cam("TERMINAL PINTU MASUK 1", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer7.kotabogor.go.id/memfs/7d2f45e4-e704-44e7-8886-41f120260e16.m3u8", "hls", false));
        l.add(new Cam("TERMINAL PINTU MASUK 2", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer7.kotabogor.go.id/memfs/a15b0abd-b4f5-4edc-bfde-012d77b48d17.m3u8", "hls", false));
        l.add(new Cam("TERMINAL PINTU KELUAR 1", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer7.kotabogor.go.id/memfs/87af1b97-f978-42e9-a570-f6e3ad82ea7e.m3u8", "hls", false));
        l.add(new Cam("TAJUR BABADAK 3", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer7.kotabogor.go.id/memfs/e935708d-28d0-4609-81da-10d47a06d10d.m3u8", "hls", false));
        l.add(new Cam("TAJUR BABADAK 2", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer7.kotabogor.go.id/memfs/78ca7515-6547-43a1-9a42-15fac5f1e00d.m3u8", "hls", false));
        l.add(new Cam("TAJUR BABADAK 1", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer7.kotabogor.go.id/memfs/f3176a14-69ee-4905-90c3-26b499bfd73c.m3u8", "hls", false));
        l.add(new Cam("SIMPANG PAKUAN PADI 1", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer7.kotabogor.go.id/memfs/50f2caf1-075a-4f5f-8c12-4c2e0cb9802d.m3u8", "hls", false));
        l.add(new Cam("SIMPANG PAKUAN PADI 2", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer7.kotabogor.go.id/memfs/2ca2a98b-d245-4abf-8933-6e0a7f44d066.m3u8", "hls", false));
        l.add(new Cam("SIMPANG DUREN RAYA 1", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer7.kotabogor.go.id/memfs/ca494a1c-f7c4-425f-ab0c-87504f0261a7.m3u8", "hls", false));
        l.add(new Cam("SIMPANG DUREN RAYA 2", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer7.kotabogor.go.id/memfs/53adc799-f040-41b8-968b-3ee6f7e89c12.m3u8", "hls", false));
        l.add(new Cam("SIMPANG DUREN RAYA 3", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer7.kotabogor.go.id/memfs/9d200341-d196-48c9-88bc-51eb12382c3e.m3u8", "hls", false));
        l.add(new Cam("TERMINAL PINTU KELUAR 2", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer7.kotabogor.go.id/memfs/39d1b918-bb9b-4fed-9144-0fddf77bd362.m3u8", "hls", false));
        l.add(new Cam("SEMPLAK ARAH TUGU HELI", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer8.kotabogor.go.id/memfs/064c5a95-3163-4861-9a61-d55684e027aa.m3u8", "hls", false));
        l.add(new Cam("SEMPLAK ARAH TUGU HELI 2", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer8.kotabogor.go.id/memfs/239e36cb-7f91-4891-961f-e14d9e9b56a9.m3u8", "hls", false));
        l.add(new Cam("K SIMPANG SEMPLAK 1", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer8.kotabogor.go.id/memfs/7ca779ef-4747-4b06-bb43-cbeaf28f78d3.m3u8", "hls", false));
        l.add(new Cam("K SIMPANG SEMPLAK 2", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer8.kotabogor.go.id/memfs/5d28b336-2fed-41ad-91f0-526ae18e6c11.m3u8", "hls", false));
        l.add(new Cam("K SIMPANG SEMPLAK 3", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer8.kotabogor.go.id/memfs/5297ae51-c80e-4f94-86ef-c6b073cf0aba.m3u8", "hls", false));
        l.add(new Cam("K PTZ SIMPANG SEMPLAK 4", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer8.kotabogor.go.id/memfs/5c0bbe9a-4e6f-4f9f-a1d7-acc978dbaaf3.m3u8", "hls", false));
        l.add(new Cam("RE.MARTADINATA -k", "Bogor", "Diskominfo Kota Bogor (BSW)", "https://restreamer7.kotabogor.go.id/memfs/448c1669-819b-4032-93b1-b090951810a2.m3u8", "hls", false));
        return l;
    }

    /** CCTV Kota Semarang — Diskominfo Kota Semarang (Pantau Semar), data
     *  resmi tertanam di pantausemar.semarangkota.go.id (4 Des 2026),
     *  lengkap dengan koordinat. */
    public static List<Cam> semarang() {
        List<Cam> l = new ArrayList<Cam>();
        l.add(new Cam("KYAI SALEH", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/e56031eb-9a3c-4e21-80dc-611acf97828e/index.m3u8", "hls", false).at(-6.986660206981591, 110.41393529540247));
        l.add(new Cam("THAMRIN PANDANARAN 360", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/b764939d-d4d5-4f2a-9dd4-10977ab894ac/index.m3u8", "hls", false).at(-6.9874484, 110.417212));
        l.add(new Cam("Ki MANGUN SARKORO", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/d5b18bf3-5790-4000-aafb-13f81c696275/index.m3u8", "hls", false).at(-6.992885146595283, 110.42882619962751));
        l.add(new Cam("BANGKONG", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/8cd08262-38e8-4838-897a-674bff3b49c8/index.m3u8", "hls", false).at(-6.994344663219261, 110.43197296940994));
        l.add(new Cam("MILO", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/ebd1c768-2bc3-4fe4-ab53-f7ca581be26f/index.m3u8", "hls", false).at(-6.9950313677355265, 110.43384148159886));
        l.add(new Cam("KALIBANTENG", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/84c11d7d-2ff6-41cb-b0ae-6becdb560d76/index.m3u8", "hls", false).at(-6.9845739281732975, 110.38351440522527));
        l.add(new Cam("KALIBANTENG 2", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/d6bc1bc1-82a5-4e2f-9931-6f57825f00ab/index.m3u8", "hls", false).at(-6.9845739281732975, 110.38351440522527));
        l.add(new Cam("SIMP EXIT TOL KRAPYAK 360", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/78d51366-b070-476f-93c5-9857d9d64ed8/index.m3u8", "hls", false).at(-6.987905205244879, 110.36834198834495));
        l.add(new Cam("SIMPANG KARIADI PTZ", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/f2d13091-a98d-4a18-b71c-5fd0eaeb3bb2/index.m3u8", "hls", false).at(-6.994456408986015, 110.40679725503159));
        l.add(new Cam("KARIADI", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/17d3f3c1-aed4-4232-a4e4-8266cdf23dc5/index.m3u8", "hls", false).at(-6.994456408986015, 110.40679725503159));
        l.add(new Cam("POLDA 360", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/d355ee82-33d3-469e-908f-63cf2af33459/index.m3u8", "hls", false).at(-6.99734554026615, 110.41946265584971));
        l.add(new Cam("SUPRIYADI", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/88f169d7-2e24-425c-89c4-c5e152a5b7ce/index.m3u8", "hls", false).at(-7.005675113011601, 110.45437382622522));
        l.add(new Cam("PETERONGAN", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/974722c1-3f94-4553-96b1-3f2354532d30/index.m3u8", "hls", false).at(-7.004603253707012, 110.43217969316407));
        l.add(new Cam("FATMAWATI", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/f9523689-b298-41e7-bec5-4c2762bf15a7/index.m3u8", "hls", false).at(-7.0111193118503525, 110.47278279634085));
        l.add(new Cam("JRAKAH", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/aee224e9-ff3f-4e57-8fe8-ec0487ba30e7/index.m3u8", "hls", false).at(-6.98662715622268, 110.36059956505855));
        l.add(new Cam("GAJAHMADA", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/fbffa9c9-acc1-4c2e-87fa-74fc18aaef85/index.m3u8", "hls", false).at(-6.9860048697136055, 110.4223593333952));
        l.add(new Cam("PASAR KAMBING 360", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/94e727b4-74ee-47f4-9239-51f53541efd5/index.m3u8", "hls", false).at(-7.008614450590608, 110.43267639966359));
        l.add(new Cam("SP. AKPOL", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/f7b49dcd-b771-40ed-85c5-d5c76060fc08/index.m3u8", "hls", false).at(-7.015755239902285, 110.41839208187575));
        l.add(new Cam("HANOMAN", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/0f6c286d-0fbf-41e6-9366-6cabac852a42/index.m3u8", "hls", false).at(-6.986628722356102, 110.37508515409023));
        l.add(new Cam("Tugumuda 3", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/70a8f153-d107-4780-9448-f837735f7d5b/index.m3u8", "hls", false).at(-6.983552591745231, 110.41007168405561));
        l.add(new Cam("BALAIKOTA", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/b5161247-a6b6-4c55-b5da-72b0d53ac393/index.m3u8", "hls", false).at(-6.981802885757487, 110.41203745360802));
        l.add(new Cam("SIMPANG LIMA 1 360", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/91ea3171-b08b-46f0-b50f-f7f2006f1ad4/index.m3u8", "hls", false).at(-6.989453409357332, 110.42248309240397));
        l.add(new Cam("SIMPANG LIMA 2", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/12789d4f-c993-4b78-8bb1-4e40a0e4a3c1/index.m3u8", "hls", false).at(-6.989701906091162, 110.4239394386692));
        l.add(new Cam("KALIWIRU", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/5f2562e1-de76-481e-8877-f3c0eaaa1a6b/index.m3u8", "hls", false).at(-7.0234963601843, 110.42039310747082));
        l.add(new Cam("PUCANG GADING", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/cae75ce7-bbef-40ca-b0a0-f8e5c80d99b4/index.m3u8", "hls", false).at(-7.0180394, 110.4896678));
        l.add(new Cam("Bea Cukai", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/a97372d7-39b5-441a-8aeb-2554e2f46cc9/index.m3u8", "hls", false).at(-6.962162914166672, 110.39435494849369));
        l.add(new Cam("Tugumuda 2 Wide", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/e289a4c8-5a46-4c7d-9618-b9af1acba513/index.m3u8", "hls", false).at(-6.984085673745568, 110.40957461560829));
        l.add(new Cam("Tugumuda 3-2", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/234971ef-a929-4587-a39c-c15cb002e886/index.m3u8", "hls", false).at(-6.984085673745568, 110.40957461560829));
        l.add(new Cam("INDRAPRASTA-IMAM BONJOL", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/f28be961-ca2c-4f07-aecc-dda8b5c2cda1/index.m3u8", "hls", false).at(-6.97857137309681, 110.41163595541559));
        l.add(new Cam("BERGOTA 360", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/ccda23ec-cda2-4c9f-aa0a-96eb934de1af/index.m3u8", "hls", false).at(-6.993292725367926, 110.4137406704881));
        l.add(new Cam("SIMPANG THAMRIN", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/1905a250-dd58-4aaa-98e4-44760504c55d/index.m3u8", "hls", false).at(-6.985533103185366, 110.41761658090108));
        l.add(new Cam("BATAN-THAMRIN", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/61aaf83a-f444-4094-9de1-b7e58c0e712c/index.m3u8", "hls", false).at(-6.985533103185366, 110.41761658090108));
        l.add(new Cam("Exit Tol Srondol", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/72ec9e52-d1e3-4372-8b9a-915e397b9b3b/index.m3u8", "hls", false).at(-7.0610319210434955, 110.4136417797885));
        l.add(new Cam("Simp Sukun", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/823b9c82-a538-4c24-b5f0-37bfb3d513ed/index.m3u8", "hls", false).at(-7.062605567256019, 110.4129704721982));
        l.add(new Cam("BUNDARAN DIPONEGORO", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/81f4de86-c2f0-4ce9-9065-186c9b468f86/index.m3u8", "hls", false).at(-7.007793814036264, 110.41604327781859));
        l.add(new Cam("TUGUMUDA", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/713dbae4-652c-4bf2-b5fc-9383fbfc8d61/index.m3u8", "hls", false).at(-6.9843574, 110.40915));
        l.add(new Cam("KALIGARANG", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/78fd4c68-2f12-4baf-bdd1-c09ee78240e8/index.m3u8", "hls", false).at(-6.995766634139341, 110.40231267560914));
        l.add(new Cam("TLOGOSARI", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/27e06af3-4e72-4c5b-94a2-2524ecd3c653/index.m3u8", "hls", false).at(-6.9910759, 110.4579919));
        l.add(new Cam("TITIK NOL", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/b91429fa-2f03-4d71-81cb-fa4cdcc18c3b/index.m3u8", "hls", false).at(-6.9688885, 110.4246946));
        l.add(new Cam("Jembatan Mberok", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/aa0cfde6-1789-4446-9f9d-5f24b3cdcbd6/index.m3u8", "hls", false).at(-6.968559914132089, 110.42504213633904));
        l.add(new Cam("Fly Over Jatingaleh WIde", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/0bd87283-1111-4f8a-b384-c029cde027d6/index.m3u8", "hls", false).at(-7.031379565095236, 110.41811864815716));
        l.add(new Cam("DPU-Kel.Wonosari", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/1711fd37-c987-41c4-9df2-d457c9baf933/index.m3u8", "hls", false).at(-6.974747423836861, 110.31560102777037));
        l.add(new Cam("DPU-Terowongan Soetta USM", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/664955ba-3413-4e25-8767-37d86e131eed/index.m3u8", "hls", false).at(-6.979362074903987, 110.45117518523813));
        l.add(new Cam("DPU_Pahlawan", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/84ae2024-2f6a-4a5e-ac96-011c02f5a8f6/index.m3u8", "hls", false).at(-6.992240022320623, 110.42185968058838));
        l.add(new Cam("Fly Over Jatingaleh", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/2ce4226b-a538-42b0-8d1d-a7d243a876c8/index.m3u8", "hls", false).at(-7.030798827358735, 110.41818059590902));
        l.add(new Cam("Bukit Sari", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/b701bbe5-f0c6-4aa2-be91-e9034144b941/index.m3u8", "hls", false).at(-7.043874961260227, 110.42157761119759));
        l.add(new Cam("Patung Diponegoro 360", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/78e94e1f-7672-4428-a8fd-e2772e8470f7/index.m3u8", "hls", false).at(-7.048618184210592, 110.41965451794837));
        l.add(new Cam("Pasar Banyumanik", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/1d3169bb-7430-4cc7-9a19-ca1f171e5a2e/index.m3u8", "hls", false).at(-7.073300281863589, 110.41115190419555));
        l.add(new Cam("COUNTING BANYUMANIK", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/9cd24b30-1cdb-4578-9e5e-430805246835/index.m3u8", "hls", false).at(-7.074309653496582, 110.41118334226366));
        l.add(new Cam("Counting Krapyak", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/0cb2c211-3639-41b9-80e5-6eb2315af128/index.m3u8", "hls", false).at(-6.987779431038806, 110.36820064210754));
        l.add(new Cam("Bawah Tol X3W_IN", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/24a08fe2-8867-4cde-b105-d5f23942b53d/index.m3u8", "hls", false).at(-6.956617414460944, 110.45134081788028));
        l.add(new Cam("Bundaran Madukoro", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/7aa6c09d-fb2f-4432-a907-26ffa5d77de4/index.m3u8", "hls", false).at(-6.980879592814979, 110.39905219218345));
        l.add(new Cam("Tugumuda 2", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/0557d3aa-f522-4ad0-a0c2-012ab68b37f7/index.m3u8", "hls", false).at(-6.984831335934285, 110.41013985942459));
        l.add(new Cam("Camera 01", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/f47376f9-8fd4-4ac6-92f3-24bc5edfa057/index.m3u8", "hls", false).at(-7.072943100573512, 110.41118323453831));
        l.add(new Cam("PAHLAWAN PTZ 1", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/50796dd8-cafa-4ee4-9fca-1758a9084cf6/index.m3u8", "hls", false).at(-6.9945187357073335, 110.42081059423737));
        l.add(new Cam("PAHLAWAN PTZ 2", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/2555a05d-49cd-4fed-832c-1a312b8ee380/index.m3u8", "hls", false).at(-6.9945187357073335, 110.42081059423737));
        l.add(new Cam("PAHLAWAN 180", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/1b35ab4b-9813-4e75-bcaa-1ee784da76dc/index.m3u8", "hls", false).at(-6.9945187357073335, 110.42081059423737));
        l.add(new Cam("ARAH TUGU TUNAS", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/3e595e8a-0451-4836-838f-6a7a1cf8ed87/index.m3u8", "hls", false).at(-6.9928050474372645, 110.42072595566216));
        l.add(new Cam("PEMUDA - GAJAHMADA", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/d348b013-34ce-4e7d-8b92-269b5d8f8d70/index.m3u8", "hls", false).at(-6.973747366261158, 110.41997868344541));
        l.add(new Cam("MT Haryono", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/f949a738-867c-452b-b823-dc9d25b8da56/index.m3u8", "hls", false).at(-6.9856571373555285, 110.43158898843247));
        l.add(new Cam("SRIWIJAYA 02", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/ea96cd81-018e-40a0-ac2a-9867c51e70db/index.m3u8", "hls", false).at(-7.001459211428023, 110.42441362970271));
        l.add(new Cam("SRIWIJAYA 01", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/fd47f2a2-05ae-4a32-bc85-9b694c08f030/index.m3u8", "hls", false).at(-7.001459211428023, 110.42441362970271));
        l.add(new Cam("SIMPANG TENTREM MALL", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/354d525c-a889-4c19-b903-b68815f5fe43/index.m3u8", "hls", false).at(-6.986070372503007, 110.42239339565648));
        l.add(new Cam("ARAH PANDANARAN", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/107393a3-f088-4781-bbf1-3ec667369396/index.m3u8", "hls", false).at(-6.9915460998662855, 110.42001900715552));
        l.add(new Cam("SIMPANG WAGISAN TAMAN KASMARAN", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/f01f7fd1-2f09-477f-b80f-a799d3729535/index.m3u8", "hls", false).at(-6.991401779097943, 110.4063248690095));
        l.add(new Cam("METRO JOHAR", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/89810d94-3507-49e5-b941-056825f2936d/index.m3u8", "hls", false).at(-6.971095117010179, 110.42277318994154));
        l.add(new Cam("Counting Exit Srondol", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/ff9520de-5ece-4822-b1ab-9a5bcca8e948/index.m3u8", "hls", false).at(-7.060907545084942, 110.41384472546832));
        l.add(new Cam("Counting KIW", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/d4331eb0-1882-4510-9059-223af2133205/index.m3u8", "hls", false).at(-6.980712583389211, 110.33444443806523));
        l.add(new Cam("Sam Poo Kong ke timur", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/482d6c7e-f71f-450f-87bd-6e8ca13571f9/index.m3u8", "hls", false).at(-6.9948348624975925, 110.39924880659301));
        l.add(new Cam("Simpang Paragon", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/eb734347-515d-49d7-889a-af7192672cb6/index.m3u8", "hls", false).at(-6.977594829865367, 110.41648579644745));
        l.add(new Cam("Gajah ke barat", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/b68f8da3-c8a9-4f39-a3a3-293571d409ba/index.m3u8", "hls", false).at(-6.9998110477197955, 110.44499082654086));
        l.add(new Cam("RUAS KERAPYAK", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/721ecde4-006d-44a5-85db-0f831a82d106/index.m3u8", "hls", false).at(-6.987600326282743, 110.36876663570018));
        l.add(new Cam("Karangayu ke timur", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/c7f6bec5-6424-42c2-a8da-73977033e253/index.m3u8", "hls", false).at(-6.982547251583242, 110.39172256228));
        l.add(new Cam("Karangayu ke barat", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/77379954-493b-40d9-87cf-39a7f8bfb49d/index.m3u8", "hls", false).at(-6.982547251583242, 110.39172256228));
        l.add(new Cam("Sam Poo Kong ke barat", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/23af8322-deb5-4bd9-918a-0b16694e26a6/index.m3u8", "hls", false).at(-6.994830867612991, 110.39940912943106));
        l.add(new Cam("JPO JALAN AHMAD YANI", "Semarang", "Diskominfo Kota Semarang (Pantau Semar)", "https://livepantau.semarangkota.go.id/65ff833c-1a6a-499d-ab84-b03de5d19ab8/index.m3u8", "hls", false).at(-6.9909267384127345, 110.42445237707864));
        return l;
    }

    /** CCTV Kota Malang — Diskominfo Kota Malang, daftar resmi dari API
     *  cctv.malangkota.go.id (4 Des 2026), lengkap dengan koordinat.
     *  CATATAN: gateway stream-nya memblokir IP pusat data (403
     *  IP_FORBIDDEN dari VM pengujian) — putar dari jaringan pengguna
     *  belum terverifikasi. */
    public static List<Cam> malang() {
        List<Cam> l = new ArrayList<Cam>();
        l.add(new Cam("Jl. Borobudur Arah Barat", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/307023650278212238808482.m3u8", "hlsweb", false).at(-7.9416950782559, 112.64203512082));
        l.add(new Cam("Jl. Panji Suroso Arah Utara", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/884548119530974853338399.m3u8", "hlsweb", false).at(-7.9322357759493, 112.64993749254));
        l.add(new Cam("Jl. Raden Intan Arah Timur", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/712057197220164117651869.m3u8", "hlsweb", false).at(-7.9331417417516, 112.65815011001));
        l.add(new Cam("Jl. Terusan Sulfat Arah Timur", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/408048032842553451896390.m3u8", "hlsweb", false).at(-7.9630748957441, 112.65486782729));
        l.add(new Cam("Jl. L.A Sucipto Arah Timur (Rel Kereta)", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/383058139820804059897454.m3u8", "hlsweb", false).at(-7.9415939481937, 112.64432260627));
        l.add(new Cam("Jl. A. Yani Arah Selatan (Fly Over)", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/957992467319427676437983.m3u8", "hlsweb", false).at(-7.9294328515218, 112.64884897849));
        l.add(new Cam("Jl. A Yani Arah Utara (Masjid Sabilillah)", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/719653317344542196173839.m3u8", "hlsweb", false).at(-7.9415921968143, 112.64225097144));
        l.add(new Cam("Jl. Ahmad Yani Arah Utara", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/178242276523301631131466.m3u8", "hlsweb", false).at(-7.9406434237077, 112.64263210443));
        l.add(new Cam("Jl. Raden Panji Suroso Arah Selatan", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/654598878424524457231701.m3u8", "hlsweb", false).at(-7.9355883653782, 112.64971840569));
        l.add(new Cam("Jl. SP Sudarmo Arah Selatan", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/436037012487980953940187.m3u8", "hlsweb", false).at(-7.9572207868104, 112.64401245585));
        l.add(new Cam("Jl. Raya Balearjosari Arah Utara", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/984300820927127330245429.m3u8", "hlsweb", false).at(-7.9252397352771, 112.650938367));
        l.add(new Cam("Jl. Panji Suroso Arah Selatan", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/323299835038577603023529.m3u8", "hlsweb", false).at(-7.9323745503225, 112.64989777426));
        l.add(new Cam("Jl. Terusan Sulfat Arah Barat", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/212852265924619178576872.m3u8", "hlsweb", false).at(-7.9648242672158, 112.65724367439));
        l.add(new Cam("Jl. Raden Intan Arah Barat", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/053338675520352467621994.m3u8", "hlsweb", false).at(-7.9301999522752, 112.65062387599));
        l.add(new Cam("Jl. Juanda Arah Timur", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/121335965337329637078039.m3u8", "hlsweb", false).at(-7.9832375841373, 112.63715869748));
        l.add(new Cam("Jl. Panji Suroso Arah Timur", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/196782209615539550198936.m3u8", "hlsweb", false).at(-7.9322898596193, 112.64992025405));
        l.add(new Cam("Jl. A Yani Utara", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/195874189915723862555674.m3u8", "hlsweb", false).at(-7.9254333849433, 112.65102476912));
        l.add(new Cam("Kampung Tridi", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/756753165339510713064459.m3u8", "hlsweb", false).at(-7.982161852701667, 112.63808362627057));
        l.add(new Cam("Jl. Sudirman Arah Utara", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/366629122294580263258917.m3u8", "hlsweb", false).at(-7.9736465799843, 112.63850530227));
        l.add(new Cam("Jl. A. Yani Arah Utara", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/300544351200121565371840.m3u8", "hlsweb", false).at(-7.9292582728922, 112.6487715069));
        l.add(new Cam("Jl. Tumenggung Suryo Arah Utara", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/444403449139429455057068.m3u8", "hlsweb", false).at(-7.9668594204155, 112.63858632769));
        l.add(new Cam("Jl. Ahmad Yani Arah Selatan", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/348389393952249311802450.m3u8", "hlsweb", false).at(-7.9408167597241, 112.64265873793));
        l.add(new Cam("Jl. Martadinata Arah Selatan", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/006065046819333616502324.m3u8", "hlsweb", false).at(-7.9872651424444, 112.63563623857));
        l.add(new Cam("Jl. L.A Sucipto Arah Timur", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/506397672406115725994991.m3u8", "hlsweb", false).at(-7.9407759934185, 112.6427713907));
        l.add(new Cam("Jl. Raden Panji Suroso Arah Utara", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/563924488881364781254566.m3u8", "hlsweb", false).at(-7.9435549315168, 112.648303373));
        l.add(new Cam("Jl. Terusan Sulfat Arah Timur", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/778411640624267613516944.m3u8", "hlsweb", false).at(-7.9649247039489, 112.65728096499));
        l.add(new Cam("Jl. Gatot Subroto Arah Selatan", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/239025669818857831915521.m3u8", "hlsweb", false).at(-7.9809990571082, 112.63789356981));
        l.add(new Cam("Jl. Laksda Adi Sucipto Arah Timur", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/340493797437204668929658.m3u8", "hlsweb", false).at(-7.943790038499, 112.64836138797));
        l.add(new Cam("Jl. Gatot Subroto Arah Selatan", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/192101052696608982929523.m3u8", "hlsweb", false).at(-7.9832088702797, 112.63701272616));
        l.add(new Cam("Jl. Simpang Sulfat Arah Utara", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/823145150519459797757495.m3u8", "hlsweb", false).at(-7.9629932799338, 112.6548386024));
        l.add(new Cam("Jl. Urip Sumoharjo Arah Timur", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/490601680936121642601185.m3u8", "hlsweb", false).at(-7.9734726714543, 112.63840644718));
        l.add(new Cam("Jl. Raden Intan Arah Timur", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/925153886443577207350912.m3u8", "hlsweb", false).at(-7.9291574562534, 112.64881969448));
        l.add(new Cam("Jl .Tumenggung Suryo Arah Utara", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/966506717989378844885521.m3u8", "hlsweb", false).at(-7.9610105904316, 112.64198109359));
        l.add(new Cam("Jl. Kesatrian Arah Selatan", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/031608321985243356752404.m3u8", "hlsweb", false).at(-7.977528818545, 112.64345728334));
        l.add(new Cam("Jl. Urip Sumoharjo Arah Barat", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/498383745389554459491639.m3u8", "hlsweb", false).at(-7.9774681732751, 112.64342693784));
        l.add(new Cam("Jl. A Yani Arah Selatan (Masjid Sabilillah)", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/982131430615781858979987.m3u8", "hlsweb", false).at(-7.9419060164408, 112.64210819678));
        l.add(new Cam("Jl. Raden Intan Arah Barat", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/902490552268458858290479.m3u8", "hlsweb", false).at(-7.9330458923099, 112.65808259375));
        l.add(new Cam("Jl. Zainal Zakse Arah Barat", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/420501415743258073902708.m3u8", "hlsweb", false).at(-7.9887092508954, 112.63863498137));
        l.add(new Cam("Jl. Zainal Zakse Arah Timur", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/505886570472987236280044.m3u8", "hlsweb", false).at(-7.9871937968553, 112.63592515072));
        l.add(new Cam("Jl. Juanda Arah Utara", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/247723564512685003488446.m3u8", "hlsweb", false).at(-7.9887376059222, 112.63890588448));
        l.add(new Cam("Jl. Mayjen Wiyono Arah Timur", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/973041049647521784083717.m3u8", "hlsweb", false).at(-7.9775254589273, 112.6435220588));
        l.add(new Cam("Jl. Terusan Sulfat Arah Timur", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/753337323046986013041375.m3u8", "hlsweb", false).at(-7.9656329828642, 112.6575678448));
        l.add(new Cam("Jl. Panji Suroso Arah Selatan", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/466452347587002114136805.m3u8", "hlsweb", false).at(-7.9303282640499, 112.65073911879));
        l.add(new Cam("Jl. Gatot Subroto Arah Utara (Jembatan Brantas)", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/717880005188495257691864.m3u8", "hlsweb", false).at(-7.9829624402492, 112.63707992976));
        l.add(new Cam("Jl. Untung Suropati Arah Timur", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/427283423567089689597287.m3u8", "hlsweb", false).at(-7.9809071060389, 112.63792468473));
        l.add(new Cam("Jl. Raden Panji Suroso Arah Utara", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/044906552951351361548373.m3u8", "hlsweb", false).at(-7.9361586934758, 112.65037504027));
        l.add(new Cam("Jl. Laksda Adi Sucipto Arah Barat", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/272315206096758266726516.m3u8", "hlsweb", false).at(-7.9436808088967, 112.64812513013));
        l.add(new Cam("Jl. Kesatrian Arah Utara", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/786150212613240322734192.m3u8", "hlsweb", false).at(-7.9774600837325, 112.64349334693));
        l.add(new Cam("Jl. Muharto Arah Timur", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/023076357712194374375085.m3u8", "hlsweb", false).at(-7.9889135431247, 112.63888729389));
        l.add(new Cam("Jl .Tumenggung Suryo Arah Selatan", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/795110064442531890711535.m3u8", "hlsweb", false).at(-7.9610427987875, 112.64196317727));
        l.add(new Cam("Jl. LA Sucipto Arah Barat (Perbatasan)", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/537255318919087826651532.m3u8", "hlsweb", false).at(-7.9501648738256, 112.66417854753));
        l.add(new Cam("Jl. Merdeka Utara Arah Utara", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/375341952336011589690586.m3u8", "hlsweb", false).at(-7.981779115765, 112.63174579237));
        l.add(new Cam("Jl Pasar Besar Arah Timur", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/791662500424223576621102.m3u8", "hlsweb", false).at(-7.9859859938322, 112.6334058263));
        l.add(new Cam("Jl. Veteran Arah Barat", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/838413871917489102204055.m3u8", "hlsweb", false).at(-7.9599377065654, 112.62158622143));
        l.add(new Cam("Jl. Arif Margono Arah Utara", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/652269633484216664565215.m3u8", "hlsweb", false).at(-7.9866500451534, 112.62348234253));
        l.add(new Cam("Jl. Semeru Arah Barat", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/717958972035700755246088.m3u8", "hlsweb", false).at(-7.9759253749755, 112.62685908502));
        l.add(new Cam("Jl. Kawi Arah Timur (BRI Kawi)", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/269060901340905226381917.m3u8", "hlsweb", false).at(-7.9799339704206, 112.62621703132));
        l.add(new Cam("Jl. Ijen Arah Utara", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/467561291886570342820693.m3u8", "hlsweb", false).at(-7.9755911663497, 112.62072907383));
        l.add(new Cam("Jl. Letjend Sutoyo Arah Selatan (Hotel Savana)", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/435572404308262635105603.m3u8", "hlsweb", false).at(-7.962092861193, 112.636167138));
        l.add(new Cam("Jl. Nusakambangan Arah Barat", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/212039658036127116733044.m3u8", "hlsweb", false).at(-7.9878276102681, 112.62577336634));
        l.add(new Cam("Jl. Patimura Arah Barat", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/008689729209182017615333.m3u8", "hlsweb", false).at(-7.9734210532331, 112.63662250924));
        l.add(new Cam("Jl. Merdeka Barat Arah Utara", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/662201042760075959506830.m3u8", "hlsweb", false).at(-7.9830090364441, 112.62999084052));
        l.add(new Cam("Jl. Aris Munandar Arah Timur", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/002327922068835068551525.m3u8", "hlsweb", false).at(-7.9817282523094, 112.63488263025));
        l.add(new Cam("Jl. Zainul Arifin Arah Utara", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/394839611609021690258370.m3u8", "hlsweb", false).at(-7.9842511637337, 112.63400107763));
        l.add(new Cam("Jl. Pahlawan Trip", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/603889351830833340753818.m3u8", "hlsweb", false).at(-7.9684717137907, 112.62314575185));
        l.add(new Cam("Jl. Merdeka Timur Arah Selatan", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/293434869573645632741268.m3u8", "hlsweb", false).at(-7.981990281737, 112.63166709143));
        l.add(new Cam("Jl. Yulius Usman Arah Timur", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/530280435954205770660031.m3u8", "hlsweb", false).at(-7.9859976732094, 112.62661966646));
        l.add(new Cam("Jl. Syarif Al Qodri Arah Selatan", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/333495472392613611434090.m3u8", "hlsweb", false).at(-7.9847601051597, 112.62879684933));
        l.add(new Cam("Jl. Semeru Arah Timur", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/253598743355115924306355.m3u8", "hlsweb", false).at(-7.9760132257155, 112.62704336163));
        l.add(new Cam("Jl. Kawi Arah barat (SMPN6)", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/067883214706611879049144.m3u8", "hlsweb", false).at(-7.9791369717037, 112.62512178637));
        l.add(new Cam("Jl Basuki Rachmad Kayutangan Zebra Cross", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/383467698805698590809269.m3u8", "hlsweb", false).at(-7.9789212698058, 112.62944868195));
        l.add(new Cam("Jl. W.R. Supratman Arah Barat", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/465602083379458835437909.m3u8", "hlsweb", false).at(-7.9665753600178, 112.6381462263));
        l.add(new Cam("Jl. Ijen Arah Selatan (Simpang Balapan)", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/383651772119550945722301.m3u8", "hlsweb", false).at(-7.9654473106679, 112.62526334093));
        l.add(new Cam("Jl. Nusakambangan Arah Timur", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/259213973885550105439889.m3u8", "hlsweb", false).at(-7.9865637188768, 112.62355612285));
        l.add(new Cam("Jl. Patimura Arah Selatan", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/643592251459005888214586.m3u8", "hlsweb", false).at(-7.9713053456857, 112.63329163058));
        l.add(new Cam("Jl. Langsep Arah Selatan", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/573357726087672833075775.m3u8", "hlsweb", false).at(-7.9735138945672, 112.6130609291));
        l.add(new Cam("Jl. Arif Margono Arah Selatan", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/713846259452297607019995.m3u8", "hlsweb", false).at(-7.9851823940611, 112.62470431944));
        l.add(new Cam("Jl. Kawi Arah Barat", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/494044159463642643864378.m3u8", "hlsweb", false).at(-7.9781031395978, 112.62377097938));
        l.add(new Cam("Jl. KH. Hasyim Ashari Arah Selatan", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/171664895247859983097279.m3u8", "hlsweb", false).at(-7.9826879471469, 112.62682418555));
        l.add(new Cam("Jl. Tugu Arah Selatan (Balaikota)", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/188896189032493229715252.m3u8", "hlsweb", false).at(-7.9773249658189, 112.63465412321));
        l.add(new Cam("Jl.  Merdeka Barat", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/818599107354393628794315.m3u8", "hlsweb", false).at(-7.9831737398119, 112.62991857046));
        l.add(new Cam("Jl. Pasar Besar Arah Timur", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/787400068366441690070099.m3u8", "hlsweb", false).at(-7.9852556187818, 112.63110894774));
        l.add(new Cam("Jl. Jaksa Agung Suprapto Arah Timur", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/660120947895309721081787.m3u8", "hlsweb", false).at(-7.9647753636826, 112.63479507623));
        l.add(new Cam("Jl. Yulius Usman Arah Timur", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/620853484047521997472024.m3u8", "hlsweb", false).at(-7.9851784507742, 112.62475294416));
        l.add(new Cam("Jl. Agus Salim Arah Timur", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/117940938424194503584011.m3u8", "hlsweb", false).at(-7.9836514537034, 112.63132011235));
        l.add(new Cam("Jl. Patimura Arah Barat", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/846669458386847680283620.m3u8", "hlsweb", false).at(-7.9731615836321, 112.63455004652));
        l.add(new Cam("Jl. Patimura Arah Barat", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/844727028021085216938269.m3u8", "hlsweb", false).at(-7.9713392134144, 112.63320330628));
        l.add(new Cam("Jl. Semeru Arah Timur (Perpustakaan)", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/421607974337796002196100.m3u8", "hlsweb", false).at(-7.9724481766569, 112.62197542391));
        l.add(new Cam("Jl. Ijen Arah Utara (Poltekes)", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/098343692068108583411220.m3u8", "hlsweb", false).at(-7.9655728222683, 112.62486253928));
        l.add(new Cam("Jl. Arif Margono Arah Selatan", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/789762621921935268666704.m3u8", "hlsweb", false).at(-7.9841459293288, 112.62611115799));
        l.add(new Cam("Jl. Terusan Ijen Arah Selatan", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/495229592063339988032865.m3u8", "hlsweb", false).at(-7.975682460697, 112.62043425845));
        l.add(new Cam("Jl. Jaksa Agung Suprapto Arah Utara", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/092075042505129095657722.m3u8", "hlsweb", false).at(-7.972844347692, 112.63074021452));
        l.add(new Cam("Jl. Basuki Rahmat Arah Selatan", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/876263708687156206364361.m3u8", "hlsweb", false).at(-7.9744003771114, 112.62979392116));
        l.add(new Cam("Jl. Trunojoyo Arah Selatan", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/027277786580967639165024.m3u8", "hlsweb", false).at(-7.9777776777458, 112.63687422811));
        l.add(new Cam("Jl. Bromo Arah Utara (GKI Bromo)", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/664697529898892981084889.m3u8", "hlsweb", false).at(-7.9790722501546, 112.62526556398));
        l.add(new Cam("Jl. Panglima Sudirman Arah Selatan", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/281336549789753967841481.m3u8", "hlsweb", false).at(-7.9671540052596, 112.63825343409));
        l.add(new Cam("Jl. Basuki Rahmat Arah Selatan", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/771615331018457682499213.m3u8", "hlsweb", false).at(-7.9765568193952, 112.62938479567));
        l.add(new Cam("Jl. Ijen Arah Selatan", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/742158442433359267079827.m3u8", "hlsweb", false).at(-7.9635130965252, 112.62538075902));
        l.add(new Cam("Jl. Aris Munandar Arah Barat", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/491236279805146068523382.m3u8", "hlsweb", false).at(-7.9816351157523, 112.63466394904));
        l.add(new Cam("Jl. Ijen Arah Utara", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/408386140723144623861301.m3u8", "hlsweb", false).at(-7.9687423955713, 112.623686703));
        l.add(new Cam("Jl. Veteran Arah Selatan", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/440008799417875731945423.m3u8", "hlsweb", false).at(-7.9598377716445, 112.62178774821));
        l.add(new Cam("Jl. Ade Irma Suryani Arah Timur", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/096052317426605718543303.m3u8", "hlsweb", false).at(-7.984652924575, 112.62884529204));
        l.add(new Cam("Jl. KH Ahmad Dahlan Arah Timur", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/422383028253759413095916.m3u8", "hlsweb", false).at(-7.9844351061273, 112.63407770918));
        l.add(new Cam("Jl. Kawi Arah Timur", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/642085663280892020139410.m3u8", "hlsweb", false).at(-7.9757838519385, 112.62065559703));
        l.add(new Cam("Jl. Husni Tamrin Arah Utara", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/824468526355652946351265.m3u8", "hlsweb", false).at(-7.9731576817215, 112.63460322804));
        l.add(new Cam("Jl. Jendral Sudirman Arah Selatan (smpn 5)", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/054856199643889577039217.m3u8", "hlsweb", false).at(-7.9675634227276, 112.6383922785));
        l.add(new Cam("Jl. Wahidin Arah Utara", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/028590945630518341489747.m3u8", "hlsweb", false).at(-7.9691442912965, 112.63630916385));
        l.add(new Cam("Jl. Gatot Subroto Arah Utara", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/938035466891117643541014.m3u8", "hlsweb", false).at(-7.9870238760987, 112.63572782514));
        l.add(new Cam("Jl. Kauman Arah Timur", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/913339812782937126202419.m3u8", "hlsweb", false).at(-7.9825136778617, 112.62700689146));
        l.add(new Cam("Jl. Kahuripan Arah Timur", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/994477999826297213214297.m3u8", "hlsweb", false).at(-7.9764020923109, 112.62954323459));
        l.add(new Cam("Jl. Kawi Arah Barat", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/060929711024394280433963.m3u8", "hlsweb", false).at(-7.9808202773976085, 112.62762728831831));
        l.add(new Cam("JL. Merdeka Utara Arah Timur", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/836932175769604266560282.m3u8", "hlsweb", false).at(-7.9815556639614, 112.63019742355));
        l.add(new Cam("Jl. Trunojoyo Arah Barat", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/188475135081668166134552.m3u8", "hlsweb", false).at(-7.9808355434006, 112.6378441011));
        l.add(new Cam("Jl. Galungung Arah Selatan", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/889779720689036295934998.m3u8", "hlsweb", false).at(-7.9674016151997, 112.61350948649));
        l.add(new Cam("Jl. Merbabu Arah Selatan", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/653722151300593309331609.m3u8", "hlsweb", false).at(-7.9658629817514, 112.62536890787));
        l.add(new Cam("Jl. Bandung Arah Barat (Bundaran UKS)", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/699355759296848496652742.m3u8", "hlsweb", false).at(-7.9622672931418, 112.62564722251));
        l.add(new Cam("Jl. Arjuno Arah Utara (BRI Kawi)", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/599118267175295987908194.m3u8", "hlsweb", false).at(-7.9798029805368, 112.62619448083));
        l.add(new Cam("Jl. Sutan Syahrir Arah Selatan", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/112214116527259160582301.m3u8", "hlsweb", false).at(-7.9853327934448, 112.63091800772));
        l.add(new Cam("Jl. Hasyim Ashari Arah Selatan", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/584894580391537462827774.m3u8", "hlsweb", false).at(-7.98100091568454, 112.62764875379338));
        l.add(new Cam("Jl. Sulawesi Arah Selatan", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/346702335161875943863648.m3u8", "hlsweb", false).at(-7.9861297618618, 112.62655917045));
        l.add(new Cam("Jl. Basuki Rahmat arah utara", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/291214161756678285690451.m3u8", "hlsweb", false).at(-7.9802024549855, 112.63039082456));
        l.add(new Cam("Jl. Ijen Arah Utara", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/627129209468594400740829.m3u8", "hlsweb", false).at(-7.9720342789587, 112.62187618007));
        l.add(new Cam("Jl. Jenderal Sudirman Arah Barat", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/855876619782149417527265.m3u8", "hlsweb", false).at(-7.9668162894629, 112.63841239235));
        l.add(new Cam("Jl. KH. Hasyim Ashari Arah Utara", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/406217477871280304673887.m3u8", "hlsweb", false).at(-7.9822871253877, 112.62695060708));
        l.add(new Cam("Jl. Cokroaminoto Arah Utara", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/462406715974251335062174.m3u8", "hlsweb", false).at(-7.9733948897679, 112.6366761213));
        l.add(new Cam("Jl. Dieng Arah Timur", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/547359693237078797537666.m3u8", "hlsweb", false).at(-7.9732906622822, 112.61329216201));
        l.add(new Cam("Jl. Ijen Arah Selatan", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/735506210316890709562691.m3u8", "hlsweb", false).at(-7.9687934770834, 112.62392151894));
        l.add(new Cam("JL. Merdeka Utara Arah Utara", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/472503741586852378929425.m3u8", "hlsweb", false).at(-7.9815751975434, 112.63042387909));
        l.add(new Cam("Taman Ijen 2", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/611606309979396608294034.m3u8", "hlsweb", false).at(-7.9665759290361, 112.62426270159));
        l.add(new Cam("Jl. Yulius Usman Arah Barat", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/920796867173871680340694.m3u8", "hlsweb", false).at(-7.9859869889643, 112.62656234937));
        l.add(new Cam("Jl. Agus Salim Arah Barat", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/222512201418345708685754.m3u8", "hlsweb", false).at(-7.9843361760881, 112.63379264662));
        l.add(new Cam("Jl. Panglima Sudirman Arah Utara", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/320035756896441723894425.m3u8", "hlsweb", false).at(-7.9734076388565, 112.63848787099));
        l.add(new Cam("Jl. Jaksa Agung Suprapto Arah Selatan", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/655224432137058620115166.m3u8", "hlsweb", false).at(-7.9726039540491, 112.63081703466));
        l.add(new Cam("Jl Retawu Arah Museum", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/996051630808365936867998.m3u8", "hlsweb", false).at(-7.9717736667782, 112.62144370125));
        l.add(new Cam("Jl. Zainul Arifin Arah Selatan", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/888598335546629776669925.m3u8", "hlsweb", false).at(-7.9845694615764, 112.63389029793));
        l.add(new Cam("Jl. Galunggung Arah Utara", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/879779063216883395653396.m3u8", "hlsweb", false).at(-7.9671798845705, 112.6135961468));
        l.add(new Cam("Jl Veteran Depan Matos", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/203191103351222911095423.m3u8", "hlsweb", false).at(-7.9574683260931, 112.61883999679));
        l.add(new Cam("Jl. Semeru Arah Barat", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/776763144322125195609829.m3u8", "hlsweb", false).at(-7.9764125575545, 112.62916901708));
        l.add(new Cam("Jl Kyai Tamin Arah Timur", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/373262875962388363723269.m3u8", "hlsweb", false).at(-7.9873753596968, 112.63033321498));
        l.add(new Cam("Jl. Kawi Arah Timur.", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/192932202274819493009134.m3u8", "hlsweb", false).at(-7.9782704417049, 112.62397772459));
        l.add(new Cam("Jl. Basuki Rahmat Arah Utara", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/134679292061611148844449.m3u8", "hlsweb", false).at(-7.9762154935754, 112.62937765799));
        l.add(new Cam("Jl. AR. Hakim Arah Timur", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/079331433202834680650395.m3u8", "hlsweb", false).at(-7.980841541881919, 112.62731615991213));
        l.add(new Cam("Jl. Majapahit Arah Utara", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/116009283303235824630445.m3u8", "hlsweb", false).at(-7.9802423098069, 112.63089616965));
        l.add(new Cam("Jl. Tugu Arah Utara", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/621626709539809832237018.m3u8", "hlsweb", false).at(-7.9768770504848, 112.63349791746));
        l.add(new Cam("Jl. Brigjend Slamet Riadi Arah Barat", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/654189372598870108548003.m3u8", "hlsweb", false).at(-7.9742567692522, 112.62976551479));
        l.add(new Cam("Jl. Kawi Arah Barat (BRI Kawi)", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/244729190133053856685781.m3u8", "hlsweb", false).at(-7.9798254151343, 112.62608608785));
        l.add(new Cam("JL. Ijen Arah Utara", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/268660637162985239935545.m3u8", "hlsweb", false).at(-7.9633115011586, 112.62540840759));
        l.add(new Cam("Jl. Basuki Rahmat Arah Selatan", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/825109914933198114646936.m3u8", "hlsweb", false).at(-7.9806017505387, 112.63055525549));
        l.add(new Cam("Jl. Agus Salim Arah Timur", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/217486301753431654065609.m3u8", "hlsweb", false).at(-7.9835125563269, 112.63137031522));
        l.add(new Cam("Jl. Trunojoyo Arah Utara", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/853226045901551050379815.m3u8", "hlsweb", false).at(-7.9773796247967, 112.63682801673));
        l.add(new Cam("Jl. Galunggung Arah Utara", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/710655546702615517203062.m3u8", "hlsweb", false).at(-7.9669408157606, 112.61355573485));
        l.add(new Cam("Jl. Sudirman Arah Selatan", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/024271174990073130193626.m3u8", "hlsweb", false).at(-7.9735734527294, 112.63851073613));
        l.add(new Cam("Jl. Kawi Arah Timur (GKI Bromo)", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/433161038569412405938175.m3u8", "hlsweb", false).at(-7.97929323909, 112.62533821228));
        l.add(new Cam("JL. Ade Irma Suryani Arah Timur", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/585001585243656697946585.m3u8", "hlsweb", false).at(-7.9841023208587, 112.62626487433));
        l.add(new Cam("Jl. WR. Supratman Arah Selatan", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/540407055746756125950976.m3u8", "hlsweb", false).at(-7.9645622164363, 112.6350697533));
        l.add(new Cam("Jl. Pasar Besar Arah Barat", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/623797234825519031426274.m3u8", "hlsweb", false).at(-7.9869815091865, 112.6354541434));
        l.add(new Cam("Jl. Tugu Arah Selatan", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/938791837334761355142482.m3u8", "hlsweb", false).at(-7.9770357920207, 112.63345641439));
        l.add(new Cam("Jl. SW Pranoto Arah Utara", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/629217349359529662387028.m3u8", "hlsweb", false).at(-7.9851811207356, 112.63094513485));
        l.add(new Cam("Jl. Jaksa Agung Suprapto Arah Utara", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/395810883923327543094739.m3u8", "hlsweb", false).at(-7.974189093092, 112.6298633605));
        l.add(new Cam("Jl. Tugu Arah Utara", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/012071430581878807503129.m3u8", "hlsweb", false).at(-7.9770874644213, 112.63467063147));
        l.add(new Cam("Jl. Kawi Arah Barat", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/322877538584592778525433.m3u8", "hlsweb", false).at(-7.9756429406335, 112.62061926357));
        l.add(new Cam("Jl. Bromo Arah Utara", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/898902535875476482823426.m3u8", "hlsweb", false).at(-7.9758821152916, 112.62675137498));
        l.add(new Cam("Jl. Galunggung Arah Utara", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/564510132783646943412082.m3u8", "hlsweb", false).at(-7.9729859379202, 112.6131400908));
        l.add(new Cam("Jl. Patimura Arah Timur", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/057943232109594939574526.m3u8", "hlsweb", false).at(-7.9731927582015, 112.63461349074));
        l.add(new Cam("Jl. Ade Irma Suryani Arah Barat", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/340486331612923975414024.m3u8", "hlsweb", false).at(-7.9846157376916, 112.62875066297));
        l.add(new Cam("Jl. Kertanegara Arah Barat", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/231554183770498281450318.m3u8", "hlsweb", false).at(-7.9775599677685, 112.6366878558));
        l.add(new Cam("Jl. Danau Bratan Arah Timur", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/511560590871402984783229.m3u8", "hlsweb", false).at(-7.975619743812436, 112.6617547053065));
        l.add(new Cam("Jl. Danau Bratan Arah Barat", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/392886608131064314613341.m3u8", "hlsweb", false).at(-7.975502868155886, 112.66156695067546));
        l.add(new Cam("Jl. Kyai Parseh Jaya Arah Utara", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/791264717746791807536169.m3u8", "hlsweb", false).at(-8.0245590074592, 112.63351631963));
        l.add(new Cam("Jl. Terusan Sulfat Arah Barat", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/051869339713065045968859.m3u8", "hlsweb", false).at(-7.9662925808599, 112.65969447066));
        l.add(new Cam("Jl. Ki Ageng Gribig Arah Selatan", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/919248977431029784415723.m3u8", "hlsweb", false).at(-7.9745092328817, 112.67245976856));
        l.add(new Cam("Jl. Mayjen Sungkono Arah Selatan (Gor Ken Arok)", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/246296455949996661977887.m3u8", "hlsweb", false).at(-8.0133238335934, 112.64353480274));
        l.add(new Cam("Jl. Rajasa Arah Barat", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/390518457780656230115714.m3u8", "hlsweb", false).at(-8.0265864675627, 112.64285225973));
        l.add(new Cam("Jl. Terusan Sulfat Arah Barat", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/255437547268502386905563.m3u8", "hlsweb", false).at(-7.9652876918478, 112.6574405095));
        l.add(new Cam("Jl. Muharto Arah Barat", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/284039786620080380014346.m3u8", "hlsweb", false).at(-7.9939098777072, 112.64768527232));
        l.add(new Cam("Jl. Raya Cemorokandang Arah Timur", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/143725395052441804689699.m3u8", "hlsweb", false).at(-7.9796596345044, 112.68398991818));
        l.add(new Cam("Jl. Kebalen Wetan Arah Timur", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/839830267892971466247721.m3u8", "hlsweb", false).at(-7.9939005881375, 112.63364104707));
        l.add(new Cam("Jl. Ranugrati Arah Barat", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/007769084157082641425855.m3u8", "hlsweb", false).at(-7.9808962888885, 112.65356039733));
        l.add(new Cam("Jl. Mayjen Sungkono Arah Selatan", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/872337836594410225468546.m3u8", "hlsweb", false).at(-8.0266821298389, 112.64285641359));
        l.add(new Cam("Jl. Danau Kerinci Arah Utara", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/892431741317523091394671.m3u8", "hlsweb", false).at(-7.9712337609891, 112.66411783584));
        l.add(new Cam("Jl. Danau Toba Arah Barat", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/037075518670899465560926.m3u8", "hlsweb", false).at(-7.9790869759775, 112.65953897435));
        l.add(new Cam("Jl. Mayjend Sungkono Arah Utara (Block Office)", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/648109998063016154575665.m3u8", "hlsweb", false).at(-8.0324356945612, 112.64265223647));
        l.add(new Cam("Jl. Danau Toba Arah Timur", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/799063606348608223030193.m3u8", "hlsweb", false).at(-7.979106297252, 112.65968375923));
        l.add(new Cam("Jl. Danau Kerinci Arah Utara", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/931466165340267193793620.m3u8", "hlsweb", false).at(-7.978996655219, 112.65965216595));
        l.add(new Cam("Jl. Martadinata Arah Utara", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/359461418488526462162650.m3u8", "hlsweb", false).at(-7.9938247531935, 112.63356035779));
        l.add(new Cam("Jl. Mayjen Sungkono Arah Selatan (Jembatan)", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/424989231290086461229636.m3u8", "hlsweb", false).at(-7.9939030466594, 112.64780478967));
        l.add(new Cam("Jl. Mayjend Sungkono Arah Utara (Gor Ken Arok)", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/247069575513558870999554.m3u8", "hlsweb", false).at(-8.0132643690914, 112.64353469034));
        l.add(new Cam("Jl. Kebalen Wetan Arah Selatan", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/453382724774773485227390.m3u8", "hlsweb", false).at(-7.989048761795, 112.63872368841));
        l.add(new Cam("Jl. Danau Kerinci Arah Selatan", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/148960239776637882670743.m3u8", "hlsweb", false).at(-7.9712384586829, 112.66398784702));
        l.add(new Cam("Jl. Raya Cemorokandang Arah Barat", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/748163626141039645450448.m3u8", "hlsweb", false).at(-7.9794081568667, 112.68341922528));
        l.add(new Cam("Jl. Rajasa Arah Barat", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/256581523014055687826746.m3u8", "hlsweb", false).at(-8.0244734918604, 112.63356716214));
        l.add(new Cam("Jl. Ki Ageng Gribig Arah Utara", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/817521846151282907919064.m3u8", "hlsweb", false).at(-7.9742168153195, 112.67259470513));
        l.add(new Cam("Jl. Ki Ageng Gribig Arah Selatan", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/748385964560314122807188.m3u8", "hlsweb", false).at(-7.9808859838311, 112.66261624078));
        l.add(new Cam("Jl. LA Sucipto Arah Timur (Perbatasan)", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/886421518518743577298499.m3u8", "hlsweb", false).at(-7.9502961908227, 112.66467304435));
        l.add(new Cam("Jl. Danau Toba Arah Timur", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/004708955419442040752767.m3u8", "hlsweb", false).at(-7.9809960182299, 112.65377079464));
        l.add(new Cam("Jl. Mayjend Sungkono Arah Selatan (Block Office)", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/341249267574702296399925.m3u8", "hlsweb", false).at(-8.0326239922323, 112.64262576999));
        l.add(new Cam("Jl. Gribig Arah Utara (Jembatan)", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/397487832387359645963672.m3u8", "hlsweb", false).at(-7.9940003315615, 112.64773556238));
        l.add(new Cam("Jl. Danau Toba Arah Barat", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/133105391563125665089003.m3u8", "hlsweb", false).at(-7.9807161688601, 112.66270762353));
        l.add(new Cam("Jl. Satsuit Tubun Arah Timur", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/336686011348989661063244.m3u8", "hlsweb", false).at(-8.0200841637518, 112.61910327085));
        l.add(new Cam("Jl. Gadang Pasar Arah Timur", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/292570058740218968707392.m3u8", "hlsweb", false).at(-8.0227794419722, 112.62773707736));
        l.add(new Cam("JL. Ir. Rais Arah Timur", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/215572611631850575823115.m3u8", "hlsweb", false).at(-7.9835246189301, 112.61444523284));
        l.add(new Cam("Jl. S. Supriyadi (Arah Klaytan III)", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/045410553225288501472916.m3u8", "hlsweb", false).at(-8.0058564271663, 112.6184631227));
        l.add(new Cam("Jl. Kol Sugiono Arah Selatan", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/519874872010984433957942.m3u8", "hlsweb", false).at(-8.0039351751878, 112.63040588491));
        l.add(new Cam("Jl. S. Supriadi Arah Utara", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/721240097001535400904802.m3u8", "hlsweb", false).at(-8.0059712835952, 112.6182287727));
        l.add(new Cam("Jl. S. Supriyadi Arah Selatan (Klaytan III)", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/906088015550297661590404.m3u8", "hlsweb", false).at(-8.0061651949277, 112.61858669291));
        l.add(new Cam("Jl. Halmahera Arah Selatan", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/836708782306919156448722.m3u8", "hlsweb", false).at(-7.992390350705, 112.62829070372));
        l.add(new Cam("Jl. Raya Gadang Arah Selatan", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/772701504430563728087236.m3u8", "hlsweb", false).at(-8.0230311937224, 112.62758801291));
        l.add(new Cam("Jl. S. Supriadi Arah Selatan", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/077782103576869531500342.m3u8", "hlsweb", false).at(-8.0203105855512, 112.61900958212));
        l.add(new Cam("Jl. S. Supriadi Arah Utara", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/215178419587511478247119.m3u8", "hlsweb", false).at(-8.0202448789982, 112.61916730166));
        l.add(new Cam("Jl. Mergan Lori Arah Selatan", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/473307088033186544380122.m3u8", "hlsweb", false).at(-7.9835682572161, 112.61429173535));
        l.add(new Cam("Jl. Janti Barat Arah Timur", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/171077206204474544672476.m3u8", "hlsweb", false).at(-8.0004348388294, 112.61820046456));
        l.add(new Cam("Jl. Halmahera Arah Selatan", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/858976621501627801724527.m3u8", "hlsweb", false).at(-7.9912448241828, 112.6287927154));
        l.add(new Cam("Jl. Jupri Arah Barat", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/425250660135490708615779.m3u8", "hlsweb", false).at(-7.9835724656652, 112.6141778857));
        l.add(new Cam("Jl. Terusan Dieng Arah Barat", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/077636403437244032401245.m3u8", "hlsweb", false).at(-7.9732569575768, 112.61281063468));
        l.add(new Cam("Jl. Raya Langsep Arah Utara", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/448993781462444492103703.m3u8", "hlsweb", false).at(-7.9834186723348, 112.61437460039));
        l.add(new Cam("Jl. Kolonel Sugiono Arah Utara", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/983215248854190957425299.m3u8", "hlsweb", false).at(-8.0039793407998, 112.63039603679));
        l.add(new Cam("Jl. S. Supriadi Arah Utara", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/456402990956810340846657.m3u8", "hlsweb", false).at(-8.0003828080402, 112.61814488693));
        l.add(new Cam("Jl. Tidar Arah Barat", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/697348239578014654770613.m3u8", "hlsweb", false).at(-7.967129678414, 112.61342987975));
        l.add(new Cam("Jl. Tlogomas Arah Barat", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/572534477246123479166921.m3u8", "hlsweb", false).at(-7.9239952304502, 112.59879614928));
        l.add(new Cam("Jl. Gajayana Arah Selatan (Sardo)", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/385150101635081489243344.m3u8", "hlsweb", false).at(-7.9472848993973, 112.60882818468));
        l.add(new Cam("Jl. Melati Arah Selatan", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/006104464277312024187785.m3u8", "hlsweb", false).at(-7.9515234941649, 112.63163609006));
        l.add(new Cam("Jl. Sarangan Arah Timur", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/997694327434970434059156.m3u8", "hlsweb", false).at(-7.9589822903855, 112.63118669617));
        l.add(new Cam("Jl. Soekarno Hatta Arah Utara", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/490076087057536757601215.m3u8", "hlsweb", false).at(-7.9421960881843, 112.62167294894));
        l.add(new Cam("Jl. Soekarno Hatta Arah Utara", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/003687850006099691498995.m3u8", "hlsweb", false).at(-7.9492444183822, 112.61582183111));
        l.add(new Cam("Jl. Bendungan Sutami Arah Selatan", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/386132036661026320418844.m3u8", "hlsweb", false).at(-7.9567833460861, 112.61293111321));
        l.add(new Cam("JL. Veteran Arah Timur", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/636589114401733445781917.m3u8", "hlsweb", false).at(-7.9565403203483, 112.61300124641));
        l.add(new Cam("Jl MT Haryono Arah Barat", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/446907421280943044413749.m3u8", "hlsweb", false).at(-7.9432724138806, 112.61047403325));
        l.add(new Cam("Jl. Tlogomas Arah Barat", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/318197263503692449077822.m3u8", "hlsweb", false).at(-7.9331659845176, 112.60341637719));
        l.add(new Cam("Jembatan TunggulMas", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/522539750301519499247770.m3u8", "hlsweb", false).at(-7.9260975033872, 112.60198299892));
        l.add(new Cam("Jl. Sarangan Arah Barat", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/608341519678952535574036.m3u8", "hlsweb", false).at(-7.9617709052327, 112.63610953633));
        l.add(new Cam("Jl. Kalpataru Arah Barat", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/553368650971977610920123.m3u8", "hlsweb", false).at(-7.9507950091217, 112.6314669223));
        l.add(new Cam("Jl. Tlogomas Arah Timur", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/963661947392775741127849.m3u8", "hlsweb", false).at(-7.9206147193538, 112.5944402632));
        l.add(new Cam("Jl Tlogomas Arah Timur", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/180731272173025410229793.m3u8", "hlsweb", false).at(-7.9242160621092, 112.5991563917));
        l.add(new Cam("Jl. Candi Panggung Arah selatan", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/895502928116887610228060.m3u8", "hlsweb", false).at(-7.9331367806487, 112.61330513623));
        l.add(new Cam("Jl. Sigura-Gura Arah Barat", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/967823448439028638648911.m3u8", "hlsweb", false).at(-7.9567892735972, 112.61274532687));
        l.add(new Cam("Jl. Gajayana Arah Utara (Sardo)", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/455597782591873967365987.m3u8", "hlsweb", false).at(-7.9469843339316, 112.60889705726));
        l.add(new Cam("Jl. Soekarno Hatta Arah Selatan", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/889793263483161081015834.m3u8", "hlsweb", false).at(-7.9367338416675, 112.62656451163));
        l.add(new Cam("Jl. Panjaitan Arah Timur", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/673512185163543498056968.m3u8", "hlsweb", false).at(-7.9500002979033, 112.61555390881));
        l.add(new Cam("Jl. Tlogomas Arah Barat", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/764851199443964636246450.m3u8", "hlsweb", false).at(-7.9204336552247, 112.59424422085));
        l.add(new Cam("Jl. Gajayana Arah Selatan", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/715337494726392556880466.m3u8", "hlsweb", false).at(-7.9470124795052, 112.60870793038));
        l.add(new Cam("Pertigaan Tunggulmas", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/097779292771471341955457.m3u8", "hlsweb", false).at(-7.9263343108193, 112.60173586196));
        l.add(new Cam("Jl. Letjend Sutoyo Arah Utara", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/274808309434970115761531.m3u8", "hlsweb", false).at(-7.9642636501319, 112.635084682));
        l.add(new Cam("Jl. Borobudur Arah Timur", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/807179387709306202506877.m3u8", "hlsweb", false).at(-7.9390908860831, 112.63316259019));
        l.add(new Cam("Jl. MT. Haryono Arah Barat", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/373865942595202639251772.m3u8", "hlsweb", false).at(-7.9496715479629, 112.61520040957));
        l.add(new Cam("Jl. Tlogomas Arah Timur", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/704720868465795037095760.m3u8", "hlsweb", false).at(-7.9334268650853, 112.60360962848));
        l.add(new Cam("Jl. Soekarno Hatta Arah Timur", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/184398221253246434285173.m3u8", "hlsweb", false).at(-7.937129662437, 112.62615645963));
        l.add(new Cam("Jl. Cengger Ayam Arah Utara", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/289833992881029327755836.m3u8", "hlsweb", false).at(-7.9506892197304, 112.6316346668));
        l.add(new Cam("Jl. Sumber Sari Arah Utara", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/639466428930627267991858.m3u8", "hlsweb", false).at(-7.9565649765027, 112.6127142895));
        l.add(new Cam("Jl. Soekarno Hatta Arah Selatan", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/227920422769509645238654.m3u8", "hlsweb", false).at(-7.9424349556736, 112.621711381));
        l.add(new Cam("Jl. Kedawung Arah Timur", "Malang", "Diskominfo Kota Malang", "https://cctv.malangkota.go.id/cctv-stream/streams/032716732487147302736608.m3u8", "hlsweb", false).at(-7.9508745054178, 112.63172470939));
        return l;
    }

    /** Portal CCTV resmi per daerah — dibuka di dalam aplikasi (tipe web). */
    /** ATCS Dishub Kota Bandung — endpoint ajax resmi atcs-dishub.bandung.go.id (diambil 4 Des 2026). */
    public static List<Cam> atcsBandung() {
        String[][] data = {
            {"VID GEDEBAGE (Dari Arah Barat)", "https://atcs-dishub.bandung.go.id:1990/GedeBar/index.m3u8", "-6.93703", "107.692679"},
            {"VID GEDEBAGE (Dari Arah Selatan)", "https://atcs-dishub.bandung.go.id:1990/GedeSel/index.m3u8", "-6.93703", "107.692679"},
            {"SP SAMSAT", "https://atcs-dishub.bandung.go.id:1990/Samsat/index.m3u8", "-6.945427", "107.641883"},
            {"VID SAMSAT (Dari Arah Barat)", "https://atcs-dishub.bandung.go.id:1990/SamsatBar/index.m3u8", "-6.945427", "107.641883"},
            {"VID SAMSAT (Dari Arah Selatan)", "https://atcs-dishub.bandung.go.id:1990/SamsatSel/index.m3u8", "-6.945427", "107.641883"},
            {"VID SAMSAT (Dari Arah Utara)", "https://atcs-dishub.bandung.go.id:1990/SamsatUt/index.m3u8", "-6.945427", "107.641883"},
            {"SP BUAHBATU", "https://atcs-dishub.bandung.go.id:1990/Buahbatu/index.m3u8", "-6.948012", "107.633519"},
            {"VID BUAH BATU (Dari Arah Timur)", "https://atcs-dishub.bandung.go.id:1990/BubatTim/index.m3u8", "-6.948012", "107.633519"},
            {"VID BUAH BATU (Dari Arah Barat)", "https://atcs-dishub.bandung.go.id:1990/BubatBar/index.m3u8", "-6.948012", "107.633519"},
            {"VID BUAH BATU (Dari Arah Utara)", "https://atcs-dishub.bandung.go.id:1990/BubatUt/index.m3u8", "-6.948012", "107.633519"},
            {"SP BATUNUNGGAL", "https://atcs-dishub.bandung.go.id:1990/Batununggal/index.m3u8", "-6.949489", "107.626006"},
            {"VID BATUNUNGGAL (Dari Arah Barat)", "https://atcs-dishub.bandung.go.id:1990/BatuBar/index.m3u8", "-6.949489", "107.626006"},
            {"SP TAMBLONG", "https://atcs-dishub.bandung.go.id:1990/Tamblong/index.m3u8", "-6.921806", "107.611913"},
            {"SP LIMA", "https://atcs-dishub.bandung.go.id:1990/SimpangLima/index.m3u8", "-6.922399", "107.617551"},
            {"SP PASIR KALIKI BARU ( IP CAM )", "https://atcs-dishub.bandung.go.id:1990/PaskalPTZ2/index.m3u8", "-6.900317", "107.597399"},
            {"VID PASKAL - RSHS (Dari Arah Barat)", "https://atcs-dishub.bandung.go.id:1990/PaskalBar/index.m3u8", "-6.900317", "107.597399"},
            {"VID PASKAL - RSHS (Dari Arah Utara)", "https://atcs-dishub.bandung.go.id:1990/PaskalUt/index.m3u8", "-6.900317", "107.597399"},
            {"VID PASKAL - RSHS (Dari Arah Timur)", "https://atcs-dishub.bandung.go.id:1990/PaskalTim/index.m3u8", "-6.900317", "107.597399"},
            {"SP CIPAGANTI", "https://atcs-dishub.bandung.go.id:1990/Cipaganti/index.m3u8", "-6.900291", "107.602294"},
            {"SP CIHAMPELAS PTZ", "https://atcs-dishub.bandung.go.id:1990/CihampelasPtz/index.m3u8", "-6.900245", "107.604242"},
            {"SP CIHAMPELAS Barat", "https://atcs-dishub.bandung.go.id:1990/CihampelasBar/index.m3u8", "-6.900245", "107.604242"},
            {"SP CIHAMPELAS UTARA", "https://atcs-dishub.bandung.go.id:1990/CihampelasUt/index.m3u8", "-6.900245", "107.604242"},
            {"SP CIHAMPELAS TIMUR", "https://atcs-dishub.bandung.go.id:1990/CihampelasTim/index.m3u8", "-6.900245", "107.604242"},
            {"SP PAHLAWAN", "https://atcs-dishub.bandung.go.id:1990/Pahlawan/index.m3u8", "-6.89775", "107.634197"},
            {"SP CIKUTRA", "https://atcs-dishub.bandung.go.id:1990/Cikutra/index.m3u8", "-6.899872", "107.643426"},
            {"SP CIMUNCANG", "https://atcs-dishub.bandung.go.id:1990/Cimuncang/index.m3u8", "-6.901719", "107.649846"},
            {"SP PADASUKA", "https://atcs-dishub.bandung.go.id:1990/Padasuka/index.m3u8", "-6.901942", "107.65357"},
            {"SP CICAHEUM", "https://atcs-dishub.bandung.go.id:1990/Cicaheum/index.m3u8", "-6.902065", "107.655038"},
            {"SP Sumatera - Lembong", "https://atcs-dishub.bandung.go.id:1990/SumLembong/index.m3u8", "-6.917983", "107.612753"},
        };
        List<Cam> l = new ArrayList<Cam>();
        for (String[] d : data) {
            l.add(new Cam(d[0], "Bandung", "ATCS Dishub Kota Bandung", d[1], "hls", false)
                    .at(Double.parseDouble(d[2]), Double.parseDouble(d[3])));
        }
        return l;
    }

    /** Kab. Bandung — data resmi dashboard dishub.bandungkab.go.id/cctv (diambil 4 Des 2026, 12/12 live). */
    public static List<Cam> kabBandung() {
        String[][] data = {
            {"SP Pemda", "Dishub Kab. Bandung", "https://cctv.bandungkab.go.id/crIDWz6HaTfUfMzC6jvNoW4pHTcOB7/hls/dishub01/kRTdYHeHLZ/s.m3u8", "-7.0241147784790305", "107.5304421355112"},
            {"Tol Soroja", "Dishub Kab. Bandung", "https://cctv.bandungkab.go.id/crIDWz6HaTfUfMzC6jvNoW4pHTcOB7/hls/dishub01/vlWaaKJA8Y/s.m3u8", "-7.01988003081547", "107.52870011056777"},
            {"Gading Tutuka", "Dishub Kab. Bandung", "https://cctv.bandungkab.go.id/crIDWz6HaTfUfMzC6jvNoW4pHTcOB7/hls/dishub01/jkjOtg2aJB/s.m3u8", "-7.020165074665785", "107.54050640483425"},
            {"Kopo Sayati", "Dishub Kab. Bandung", "https://cctv.bandungkab.go.id/crIDWz6HaTfUfMzC6jvNoW4pHTcOB7/hls/dishub01/Xv2ERL1yXY/s.m3u8", "-6.971602399923363", "107.57361592619395"},
            {"Rancamanyar", "Dishub Kab. Bandung", "https://cctv.bandungkab.go.id/crIDWz6HaTfUfMzC6jvNoW4pHTcOB7/hls/dishub01/MLhHQFNqih/s.m3u8", "-6.985117774341624", "107.59325463229673"},
            {"Ciparay", "Dishub Kab. Bandung", "https://cctv.bandungkab.go.id/crIDWz6HaTfUfMzC6jvNoW4pHTcOB7/hls/dishub01/s0BPNnOcMS/s.m3u8", "-7.035640622026238", "107.71325022195666"},
            {"Katapang", "Dishub Kab. Bandung", "https://cctv.bandungkab.go.id/crIDWz6HaTfUfMzC6jvNoW4pHTcOB7/hls/dishub01/08fP29L14l/s.m3u8", "-6.9989718886187084", "107.5537825944597"},
            {"Jembatan Tol GBI", "Diskominfo Kab. Bandung", "https://cctv.bandungkab.go.id/crIDWz6HaTfUfMzC6jvNoW4pHTcOB7/hls/dishub01/nDLIJn8RtI/s.m3u8", "-6.9989718886187084", "107.5537825944597"},
            {"Pom Mini Arah Utara", "Diskominfo Kab. Bandung", "https://cctv.bandungkab.go.id/crIDWz6HaTfUfMzC6jvNoW4pHTcOB7/hls/dishub01/Ub72Zo7KZf/s.m3u8", "-6.9989718886187084", "107.5537825944597"},
            {"Jalan Laswi Kp.Seni Giriharja Arah Utara", "Diskominfo Kab. Bandung", "https://cctv.bandungkab.go.id/crIDWz6HaTfUfMzC6jvNoW4pHTcOB7/hls/dishub01/EwbL3FSTRI/s.m3u8", "-6.9989718886187084", "107.5537825944597"},
            {"Jalan Laswi Kp.Seni Giriharja Arah Selatan", "Diskominfo Kab. Bandung", "https://cctv.bandungkab.go.id/crIDWz6HaTfUfMzC6jvNoW4pHTcOB7/hls/dishub01/TfSf3jIO6T/s.m3u8", "-6.9989718886187084", "107.5537825944597"},
            {"Harmoni Batusari Arah Selatan", "Diskominfo Kab. Bandung", "https://cctv.bandungkab.go.id/crIDWz6HaTfUfMzC6jvNoW4pHTcOB7/hls/dishub01/4SFQu911bk/s.m3u8", "-6.9989718886187084", "107.5537825944597"},
        };
        List<Cam> l = new ArrayList<Cam>();
        for (String[] d : data) {
            l.add(new Cam(d[0], "Kab. Bandung", d[1], d[2], "hls", false)
                    .at(Double.parseDouble(d[3]), Double.parseDouble(d[4])));
        }
        return l;
    }

    /** ATCS Dishub Kab. Bandung Barat — endpoint /get-cctv resmi atcs.bandungbaratkab.go.id (diambil 4 Des 2026). */
    public static List<Cam> bandungBarat() {
        String[][] data = {
            {"Ciburuy - Cipatat", "https://atcs-dishubkbb.urbanaccess.net/memfs/9512d5e6-2424-44f0-869a-4026ea91b2ed.m3u8", "-6.833915591335607", "107.46786140543834"},
            {"Ciburuy - Tagog", "https://atcs-dishubkbb.urbanaccess.net/memfs/99057394-48a9-4806-9f61-cbbd011ae6cf.m3u8", "-6.835305754629991", "107.47008764229965"},
            {"Cikamuning - Cihaliwung", "https://atcs-dishubkbb.urbanaccess.net/memfs/341ddb06-0eb7-491b-a395-6684b4b1c835.m3u8", "-6.818731087624814", "107.47601456309565"},
            {"Cikamuning - Exit Tol", "https://atcs-dishubkbb.urbanaccess.net/memfs/f213ebc0-2e3d-4989-9552-7bbe06599d66.m3u8", "-6.817623177580955", "107.47564977113643"},
            {"Cikamuning - Purwakarta", "https://atcs-dishubkbb.urbanaccess.net/memfs/a103fb59-3c3d-4bf3-b1b1-edc8232fdf48.m3u8", "-6.816994656829876", "107.47464125344727"},
            {"Tagog Padalarang - Bandung", "https://atcs-dishubkbb.urbanaccess.net/memfs/8c6a68c4-5fa5-44b6-8be5-72860ba26ba8.m3u8", "-6.843101879276617", "107.4854323231379"},
            {"Tagog Padalarang - Purwakarta", "https://atcs-dishubkbb.urbanaccess.net/memfs/02e59fd8-d67a-40b3-bb2c-5f54c7bcadf9.m3u8", "-6.8422437545735795", "107.4852254184576"},
            {"Lembang Betrix - Bandung", "https://atcs-dishubkbb.urbanaccess.net/memfs/ef739a9d-0e90-49db-8fc2-2717f0b62ef6.m3u8", "-6.819122047368872", "107.611546992242"},
            {"Lembang Betrix - Parongpong", "https://atcs-dishubkbb.urbanaccess.net/memfs/d860bdd1-7791-49e4-9c1d-975ca897a9d1.m3u8", "-6.819122047368872", "107.61154699224176"},
            {"Citunjung - Cimareme", "https://atcs-dishubkbb.urbanaccess.net/memfs/f35c5dc6-3b5a-427e-8e4f-db475b999616.m3u8", "-6.911510245352121", "107.50231221228799"},
            {"Citunjung - Batujajar", "https://atcs-dishubkbb.urbanaccess.net/memfs/54b72fb9-43c8-426c-8fbc-9a91bf13f857.m3u8", "-6.911512245352121", "107.50222221228799"},
            {"Lembang Batas - Kota Bdg", "https://atcs-dishubkbb.urbanaccess.net/memfs/4bb50deb-d1c4-4840-ba61-dd5b6925da0b.m3u8", "-6.841858649683888", "107.59726373708864"},
            {"Farmhouse - Lembang", "https://atcs-dishubkbb.urbanaccess.net/memfs/4936192b-c8b3-43fb-ba9f-14b1099f307c.m3u8", "-6.832358026689465", "107.60527788925069"},
            {"Farmhouse - Bandung", "https://atcs-dishubkbb.urbanaccess.net/memfs/671df771-b4ea-49f4-a9e9-aac462c3a48c.m3u8", "-6.8323152", "107.6052843"},
            {"Lembang Darul Hikam - Sespim", "https://atcs-dishubkbb.urbanaccess.net/memfs/26272c4d-0f36-4a70-bc9e-2a6b0a852a78.m3u8", "-6.823156", "107.635399"},
            {"Lembang Darul Hikam - Kayu Ambon", "https://atcs-dishubkbb.urbanaccess.net/memfs/83f91fde-f8f2-4a7b-ae6d-a6e74fb4b592.m3u8", "-6.82337", "107.635608"},
            {"Lembang Unai - Cihanjuang", "https://atcs-dishubkbb.urbanaccess.net/memfs/71c2b98d-868c-40c1-baae-b34b20480adf.m3u8", "-6.80301102008044", "107.57908959234157"},
            {"Lembang Unai - Cisarua", "https://atcs-dishubkbb.urbanaccess.net/memfs/e7a94d54-466a-432a-a57b-896779a3f359.m3u8", "-6.802293076129773", "107.57853668156966"},
            {"Alun Alun Cililin - Batujajar", "https://atcs-dishubkbb.urbanaccess.net/memfs/633da1e9-5e53-4721-a03d-3312b3dcb436.m3u8", "-6.951108818432368", "107.4577649540065"},
            {"Alun Alun Cililin - Sindangkerta", "https://atcs-dishubkbb.urbanaccess.net/memfs/ec96824a-6726-4608-8194-83fbbc274a51.m3u8", "-6.951073", "107.457487"},
            {"Padalarang - Gedong 5 Bawah - Stasion", "https://atcs-dishubkbb.urbanaccess.net/memfs/5a8e5507-18f9-47ce-8c46-3524862ad6bb.m3u8", "-6.84724847811174", "107.49203582004206"},
            {"Cimareme 1 - Cimahi", "https://atcs-dishubkbb.urbanaccess.net/memfs/4a69fe99-674c-4d18-b58c-b1d3133d7626.m3u8", "-6.863497230482134", "107.50374828609174"},
            {"Lembang - Grand Hotel - Bandung", "https://atcs-dishubkbb.urbanaccess.net/memfs/1e9f3cc5-58b9-4169-b959-5e26d4283db7.m3u8", "-6.814927132857176", "107.61420613754868"},
            {"Lembang - Paratag - Cimahi", "https://atcs-dishubkbb.urbanaccess.net/memfs/b4b839d0-6a88-4f71-b96a-12f4373c9fed.m3u8", "-6.81675958695607", "107.55546751094498"},
            {"Lembang - Paratag - Lembang", "https://atcs-dishubkbb.urbanaccess.net/memfs/5a6cdfa6-c7bb-4086-96a2-125b8a562747.m3u8", "-6.81675958695607", "107.55546751094498"},
            {"Lembang - Toko Intimetal - Cijeruk", "https://atcs-dishubkbb.urbanaccess.net/memfs/f3de5bb9-89fa-4bc3-b543-e48761d317c4.m3u8", "-6.817447011490806", "107.62239800700868"},
            {"Lembang - Pasar  Lembang", "https://atcs-dishubkbb.urbanaccess.net/memfs/336b99ec-f691-4e98-ae88-7b51af8842e1.m3u8", "-6.817447011490806", "107.62239800700868"},
            {"Lembang Unai - Lembang", "https://atcs-dishubkbb.urbanaccess.net/memfs/dd2489bc-de9f-4b67-a95c-d4952fa11a69.m3u8", "-6.802683720588529", "107.57946174269867"},
            {"Padalarang - Gedong 5 Atas - Cihaliwung", "https://atcs-dishubkbb.urbanaccess.net/memfs/b50d64f1-7fdc-4c58-942d-bb018327e174.m3u8", "-6.842489797108856", "107.49553770582088"},
            {"Padalarang - Gedong 5 Atas - Kertajaya", "https://atcs-dishubkbb.urbanaccess.net/memfs/9bd7d138-361e-40e2-aabb-508d9b7d54eb.m3u8", "-6.842578", "107.496351"},
            {"Padalarang - Gedong 5 Bawah - Tol", "https://atcs-dishubkbb.urbanaccess.net/memfs/7885b4db-a93f-4e0c-ada4-9f11ca8809e5.m3u8", "-6.848028759489725", "107.49220211721891"},
            {"Padalarang - Gedong 5 Atas - Stasiun", "https://atcs-dishubkbb.urbanaccess.net/memfs/f2648f57-eef6-49bf-9180-5dc071521f4f.m3u8", "-6.842927487971092", "107.49682205487389"},
            {"Padalarang - Giant - Tagog", "https://atcs-dishubkbb.urbanaccess.net/memfs/ac902612-1f98-43ff-9d0c-b0f1a8d7d6a1.m3u8", "-6.849859376682095", "107.49488846980309"},
            {"Padalarang - Jl. Baru Kbp - Tol", "https://atcs-dishubkbb.urbanaccess.net/memfs/f7f61926-3166-4ba1-9e90-3fcf269497c7.m3u8", "-6.8513065564442766", "107.49678614112455"},
            {"Padalarang - Jl. Sundial Kbp - Kbp Tagog", "https://atcs-dishubkbb.urbanaccess.net/memfs/9d1cc825-245d-49b7-8412-34eb73d3d555.m3u8", "-6.852313", "107.494651"},
            {"Padalarang - Jl. Sundial Kbp - Tol", "https://atcs-dishubkbb.urbanaccess.net/memfs/6905a6f2-4c36-442f-9a35-b08871f9f8bd.m3u8", "-6.851823", "107.495542"},
            {"Padalarang - Purabaya - Cipatat", "https://atcs-dishubkbb.urbanaccess.net/memfs/c43816f8-f487-4b51-af04-a7cce245d4ef.m3u8", "-6.841275583629645", "107.48152527462065"},
            {"Padalarang - Purabaya - Kavaleri", "https://atcs-dishubkbb.urbanaccess.net/memfs/a8a70d7d-0265-4ddb-be0e-9e6438728604.m3u8", "-6.841682954516982", "107.48252279812449"},
            {"Padalarang - Purabaya - Tagog", "https://atcs-dishubkbb.urbanaccess.net/memfs/e6549612-e618-4dc5-8e75-086ec0d8140c.m3u8", "-6.840862717447153", "107.48069353010696"},
            {"Padalarang Flyover - Cimareme", "https://atcs-dishubkbb.urbanaccess.net/memfs/ec13c486-5008-4006-83c5-04be0b075e54.m3u8", "-6.8528057886606435", "107.49753693544172"},
            {"Padalarang Flyover - Kbp", "https://atcs-dishubkbb.urbanaccess.net/memfs/dfa0a451-adae-4309-98fb-53851b5c2e14.m3u8", "-6.851708611534994", "107.49744037456323"},
            {"Padalarang Flyover (Pintu Tol Keluar)", "https://atcs-dishubkbb.urbanaccess.net/memfs/edcfc0b5-4a59-48a4-82b0-9d587d93bc7e.m3u8", "-6.85215334138471", "107.49794194790003"},
            {"Padalarang Giant - Tol", "https://atcs-dishubkbb.urbanaccess.net/memfs/d2e6bcb6-e6d5-4c0f-81c6-134e1345c8b5.m3u8", "-6.850531", "107.495829"},
            {"Cimareme 1 - Padalarang", "https://atcs-dishubkbb.urbanaccess.net/memfs/6d7e169d-d11b-43bd-b8c1-fe58cdc60cda.m3u8", "-6.863103109411434", "107.50301872346095"},
            {"Padalarang - Cihaliwung - Cikalong", "https://atcs-dishubkbb.urbanaccess.net/memfs/67968ed3-ded3-4b14-8e65-792ad566f7fe.m3u8", "-6.836368", "107.4888369"},
            {"Padalarang - Cihaliwung - Stasiun", "https://atcs-dishubkbb.urbanaccess.net/memfs/8ec35155-b847-41a8-8387-68cfb2ad184b.m3u8", "-6.836834916625617", "107.48848128886098"},
            {"Simpang Bbs - Cililin", "https://atcs-dishubkbb.urbanaccess.net/memfs/1372824f-a99d-450b-a614-5fddb49bb96f.m3u8", "-6.935720814519057", "107.50354778846983"},
            {"Simpang Bbs - Cipatik", "https://atcs-dishubkbb.urbanaccess.net/memfs/08f471e0-ea5b-4867-bb9d-8dce1a3c26dd.m3u8", "-6.935237203257295", "107.50502550688547"},
            {"Langensari - Cibodas", "https://atcs-dishubkbb.urbanaccess.net/memfs/2946e37c-f05e-4c1c-96de-0a873d375f4c.m3u8", "-6.829739", "107.644789"},
            {"Langensari - Sespim", "https://atcs-dishubkbb.urbanaccess.net/memfs/ea81b6aa-211a-4f0b-9b5c-68a38426ca8c.m3u8", "-6.829535", "107.6448"},
            {"Cihampelas - Sayuran", "https://atcs-dishubkbb.urbanaccess.net/memfs/3d00f22f-2c26-4961-affe-9980dae9883c.m3u8", "-6.925005", "107.479486"},
            {"Cihampelas - Bbs", "https://atcs-dishubkbb.urbanaccess.net/memfs/17a9b36c-e087-4231-80f9-2ecc87b6fb00.m3u8", "-6.925062", "107.47979"},
            {"Cangkorah - Leuwigajah", "https://atcs-dishubkbb.urbanaccess.net/memfs/a1dba728-28bb-4ba5-86b4-a898cfeb1753.m3u8", "-6.8981313", "107.5023232"},
            {"Cangkorah - Cimareme", "https://atcs-dishubkbb.urbanaccess.net/memfs/86bf138e-01b3-4724-b2c1-ff5782b326fe.m3u8", "-6.8981313", "107.5023232"},
            {"Cangkorah - Batujajar", "https://atcs-dishubkbb.urbanaccess.net/memfs/71ea14f7-d25b-48db-8afe-b48531eb4206.m3u8", "-6.8981313", "107.5023232"},
            {"Warung Pulus - Cimareme", "https://atcs-dishubkbb.urbanaccess.net/memfs/372cc649-a609-4613-9414-3f38ee52e5ff.m3u8", "-6.9171836", "107.4915476"},
            {"Lembang Orchid - Bandung", "https://atcs-dishubkbb.urbanaccess.net/memfs/1206e494-60c6-4367-9780-2d6ea50ab578.m3u8", "-6.782605", "107.64978"},
            {"Lembang Orchid - Subang", "https://atcs-dishubkbb.urbanaccess.net/memfs/a260f274-0b48-41b4-90bf-ec4f1e059d5c.m3u8", "-6.782819", "107.650079"},
        };
        List<Cam> l = new ArrayList<Cam>();
        for (String[] d : data) {
            l.add(new Cam(d[0], "Bandung Barat", "ATCS Dishub Bandung Barat", d[1], "hls", false)
                    .at(Double.parseDouble(d[2]), Double.parseDouble(d[3])));
        }
        return l;
    }

    /** Snapshot resmi Diskominfo Kabupaten Asahan (riset 8 Des 2026). */
    public static List<Cam> asahan() {
        String[][] data = {
            {"Masjid Agung", "https://cctv.asahankab.go.id/video/simpangmesjidagung.m3u8", "2.989658", "99.61207"},
            {"Simpang Bunut", "https://cctv.asahankab.go.id/video/simpangbunut.m3u8", "2.986221", "99.613578"},
            {"Mas Mansyur", "https://cctv.asahankab.go.id/video/masmansyurok.m3u8", "2.985712", "99.623085"},
            {"Taman Manti Madjizat", "https://cctv.asahankab.go.id/video/tamanmadjizat.m3u8", "2.983765", "99.630585"},
            {"Pos Polisi", "https://cctv.asahankab.go.id/video/pospolisiok.m3u8", "2.98066", "99.630359"},
            {"Masjid Raya", "https://cctv.asahankab.go.id/video/masjidrayaok.m3u8", "2.978472", "99.6302"},
            {"Pangkal Titi", "https://cctv.asahankab.go.id/video/pangkaltitiok.m3u8", "2.973664", "99.628731"},
            {"Simpang Pelita", "https://cctv.asahankab.go.id/video/pelitaok.m3u8", "2.980454", "99.633702"},
            {"Simpang Stadion", "https://cctv.asahankab.go.id/video/stadionok.m3u8", "2.979823", "99.641229"},
            {"Simpang Lima", "https://cctv.asahankab.go.id/video/simpanglima.m3u8", "2.9834", "99.61939"},
            {"Simpang Enam", "https://cctv.asahankab.go.id/video/simpangenam.m3u8", "2.981526", "99.617447"},
            {"Simpang Kedai Ledang", "https://cctv.asahankab.go.id/video/simpangkedailedang.m3u8", "2.96176", "99.633814"},
            {"Simpang Kawat", "https://cctv.asahankab.go.id/video/simpangkawat.m3u8", "2.921262", "99.713694"},
            {"Pintu TOL", "https://cctv.asahankab.go.id/video/pintutol.m3u8", "2.953331", "99.586974"},
            {"Simpang Pondok Indah", "https://cctv.asahankab.go.id/video/pondokindah.m3u8", "2.971136", "99.599388"},
            {"Simpang Katarina", "https://cctv.asahankab.go.id/video/katarina.m3u8", "2.976673", "99.611846"},
            {"Simpang Perda", "https://cctv.asahankab.go.id/video/perda.m3u8", "2.986893", "99.605255"},
            {"Simpang Terminal", "https://cctv.asahankab.go.id/video/terminal.m3u8", "2.983839", "99.611659"},
            {"Depan Kantor Bupati", "https://cctv.asahankab.go.id/video/kantorbupati.m3u8", "2.988403", "99.611945"},
            {"Simpang Gambir Baru", "https://cctv.asahankab.go.id/video/gambirbaru.m3u8", "2.988296", "99.641443"},
            {"Simpang Latsitarda", "https://cctv.asahankab.go.id/video/latsitarda.m3u8", "2.970699", "99.628655"},
            {"Simpang Butong", "https://cctv.asahankab.go.id/video/butong.m3u8", "2.996985", "99.696607"},
            {"Simpang Meranti", "https://cctv.asahankab.go.id/video/meranti.m3u8", "3.068802", "99.600249"},
        };
        List<Cam> l = new ArrayList<Cam>();
        for (String[] d : data) {
            l.add(new Cam(d[0], "Asahan", "Diskominfo Kabupaten Asahan", d[1], "hls", false)
                    .at(Double.parseDouble(d[2]), Double.parseDouble(d[3])));
        }
        return l;
    }

    /** Snapshot resmi Diskominfo Kota Pekanbaru (GeoPortal) (riset 8 Des 2026). */
    public static List<Cam> pekanbaru() {
        String[][] data = {
            {"Pasar Bawah", "https://cctv.pekanbaru.go.id/hls/cam47/index.m3u8", "0.5373781", "101.4433229"},
            {"Sudirman - Gajah Mada 1", "https://cctv.pekanbaru.go.id/hls/cam1/index.m3u8", "0.517949", "101.4476466"},
            {"Sudirman - Gajah Mada 2", "https://cctv.pekanbaru.go.id/hls/cam2/index.m3u8", "0.5172731", "101.4476144"},
            {"Sudirman - Gajah Mada 3", "https://cctv.pekanbaru.go.id/hls/cam3/index.m3u8", "0.5176271", "101.4477003"},
            {"Sudirman - Tuanku Tambusai 3", "https://cctv.pekanbaru.go.id/hls/cam12/index.m3u8", "0.5101387", "101.4492399"},
            {"Depan SKA", "https://cctv.pekanbaru.go.id/hls/cam28/index.m3u8", "0.5131686", "101.4236732"},
            {"Simpang Baterai A 2", "https://cctv.pekanbaru.go.id/hls/cam36/index.m3u8", "0.4239085", "101.4377922"},
            {"Simpang Tabek Gadang 1", "https://cctv.pekanbaru.go.id/hls/cam37/index.m3u8", "0.4640654", "101.3941312"},
            {"Sudirman - Tuanku Tambusai 1", "https://cctv.pekanbaru.go.id/hls/cam11/index.m3u8", "0.5105458", "101.4338225"},
            {"DIPO - Gajah Mada 1", "https://cctv.pekanbaru.go.id/hls/cam4/index.m3u8", "0.5173428", "101.4522225"},
            {"Taman Labuai 4", "https://cctv.pekanbaru.go.id/hls/cam64/index.m3u8", "0.5225808", "101.4279308"},
            {"DIPO - Gajah Mada 2", "https://cctv.pekanbaru.go.id/hls/cam5/index.m3u8", "0.5176915", "101.452539"},
            {"DIPO - Gajah Mada 3", "https://cctv.pekanbaru.go.id/hls/cam6/index.m3u8", "0.5175466", "101.4521688"},
            {"Depan MPP 1", "https://cctv.pekanbaru.go.id/hls/cam7/index.m3u8", "0.5142155", "101.4472389"},
            {"Depan MPP 2", "https://cctv.pekanbaru.go.id/hls/cam8/index.m3u8", "0.5141243", "101.4474857"},
            {"Seberang MPP 1", "https://cctv.pekanbaru.go.id/hls/cam9/index.m3u8", "0.5140599", "101.4473355"},
            {"Seberang MPP 2", "https://cctv.pekanbaru.go.id/hls/cam10/index.m3u8", "0.5142584", "101.4474857"},
            {"Simpang Tabek Gadang 2", "https://cctv.pekanbaru.go.id/hls/cam38/index.m3u8", "0.4640976", "101.3941151"},
            {"Sudirman - Tuanku Tambusai 2", "https://cctv.pekanbaru.go.id/hls/cam13/index.m3u8", "0.5106054", "101.4492345"},
            {"Sudirman Seberang Hotel Grand Central", "https://cctv.pekanbaru.go.id/hls/cam14/index.m3u8", "0.5024035", "101.4537621"},
            {"Sudirman - Harapan Raya", "https://cctv.pekanbaru.go.id/hls/cam15/index.m3u8", "0.5092505", "101.4426262"},
            {"Sudirman - Harapan Raya 1", "https://cctv.pekanbaru.go.id/hls/cam16/index.m3u8", "0.4995926", "101.4542609"},
            {"Sudirman - Harapan Raya 2", "https://cctv.pekanbaru.go.id/hls/cam17/index.m3u8", "0.5251732", "101.4334967"},
            {"JPO MTQ 1", "https://cctv.pekanbaru.go.id/hls/cam18/index.m3u8", "0.4754644", "101.4540839"},
            {"JPO MTQ 2", "https://cctv.pekanbaru.go.id/hls/cam19/index.m3u8", "0.4754644", "101.4539444"},
            {"Depan LW", "https://cctv.pekanbaru.go.id/hls/cam27/index.m3u8", "0.5006494", "101.4196765"},
            {"Simpang Bandara", "https://cctv.pekanbaru.go.id/hls/cam20/index.m3u8", "0.4708565", "101.4540088"},
            {"Sudirman - Tengku Bey 1", "https://cctv.pekanbaru.go.id/hls/cam21/index.m3u8", "0.4647144", "101.4543682"},
            {"Sudirman - Tengku Bey 2", "https://cctv.pekanbaru.go.id/hls/cam22/index.m3u8", "0.4646501", "101.454336"},
            {"Sudirman - Tengku Bey 3", "https://cctv.pekanbaru.go.id/hls/cam23/index.m3u8", "0.4647895", "101.4543575"},
            {"Sudirman - Depan Bank Mandiri", "https://cctv.pekanbaru.go.id/hls/cam24/index.m3u8", "0.5126192", "101.4276506"},
            {"Tuanku Tambusai - Paus 1", "https://cctv.pekanbaru.go.id/hls/cam25/index.m3u8", "0.5064159", "101.4377064"},
            {"Tuanku Tambusai - Paus 2", "https://cctv.pekanbaru.go.id/hls/cam26/index.m3u8", "0.5201559", "101.4283921"},
            {"Stadion Rumbai 3", "https://cctv.pekanbaru.go.id/hls/cam56/index.m3u8", "0.5691286", "101.4300352"},
            {"Soekarno Hatta - Durian", "https://cctv.pekanbaru.go.id/hls/cam29/index.m3u8", "0.5107266", "101.4412707"},
            {"Riau - Kayu Manis", "https://cctv.pekanbaru.go.id/hls/cam30/index.m3u8", "0.5350554", "101.4214361"},
            {"Taman Labuai 5", "https://cctv.pekanbaru.go.id/hls/cam65/index.m3u8", "0.5237781", "101.4337556"},
            {"Soekarno Hatta - Arifin Ahmad 2", "https://cctv.pekanbaru.go.id/hls/cam31/index.m3u8", "0.4740911", "101.4183569"},
            {"Soekarno Hatta - Arifin Ahmad 1", "https://cctv.pekanbaru.go.id/hls/cam32/index.m3u8", "0.5070595", "101.4386703"},
            {"Pasar Pagi", "https://cctv.pekanbaru.go.id/hls/cam33/index.m3u8", "0.4639903", "101.4185447"},
            {"Depan Baterai P", "https://cctv.pekanbaru.go.id/hls/cam34/index.m3u8", "0.5139696", "101.4399721"},
            {"Simpang Baterai A 1", "https://cctv.pekanbaru.go.id/hls/cam35/index.m3u8", "0.4240426", "101.4375937"},
            {"Lobak - Delima", "https://cctv.pekanbaru.go.id/hls/cam46/index.m3u8", "0.4791013", "101.406877"},
            {"Simpang Tabek Gadang 3", "https://cctv.pekanbaru.go.id/hls/cam39/index.m3u8", "0.5180793", "101.4265594"},
            {"Simpang Garuda Sakti 1", "https://cctv.pekanbaru.go.id/hls/cam40/index.m3u8", "0.4642638", "101.3940346"},
            {"Simpang Garuda Sakti 2", "https://cctv.pekanbaru.go.id/hls/cam41/index.m3u8", "0.516125", "101.4259614"},
            {"Simpang Garuda Sakti 3", "https://cctv.pekanbaru.go.id/hls/cam42/index.m3u8", "0.5132986", "101.4272659"},
            {"Simpang AIR HITAM A", "https://cctv.pekanbaru.go.id/hls/cam43/index.m3u8", "0.4895079", "101.3548636"},
            {"Simpang AIR HITAM B", "https://cctv.pekanbaru.go.id/hls/cam44/index.m3u8", "0.4891592", "101.3552392"},
            {"Simpang Stadion Utama", "https://cctv.pekanbaru.go.id/hls/cam45/index.m3u8", "0.4876626", "101.3945496"},
            {"RTH Tunjuk Ajar (Arah Rumah Dinas)", "https://cctv.pekanbaru.go.id/hls/cam48/index.m3u8", "0.535109", "101.4429045"},
            {"Sisingamangaraja - SSQ", "https://cctv.pekanbaru.go.id/hls/cam49/index.m3u8", "0.5092999", "101.428248"},
            {"Hangtuah - Dr Sutomo", "https://cctv.pekanbaru.go.id/hls/cam50/index.m3u8", "0.5252069", "101.4399479"},
            {"Pelabuhan Sungai Duku", "https://cctv.pekanbaru.go.id/hls/cam51/index.m3u8", "0.5159854", "101.4387408"},
            {"Hangtuah - Harapan Raya", "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8", "0.5012126", "101.5101796"},
            {"Simpang BADAK", "https://cctv.pekanbaru.go.id/hls/cam53/index.m3u8", "0.5115527", "101.4249039"},
            {"Stadion Rumbai 1", "https://cctv.pekanbaru.go.id/hls/cam54/index.m3u8", "0.5692251", "101.4297295"},
            {"Stadion Rumbai 2", "https://cctv.pekanbaru.go.id/hls/cam55/index.m3u8", "0.5096082", "101.4289431"},
            {"Stadion Rumbai 4", "https://cctv.pekanbaru.go.id/hls/cam57/index.m3u8", "0.5216683", "101.4351546"},
            {"Sembilang - Sekolah 1", "https://cctv.pekanbaru.go.id/hls/cam58/index.m3u8", "0.5602455", "101.4494437"},
            {"Sembilang - Sekolah 2", "https://cctv.pekanbaru.go.id/hls/cam59/index.m3u8", "0.5605084", "101.4492077"},
            {"Sembilang - Sekolah 3", "https://cctv.pekanbaru.go.id/hls/cam60/index.m3u8", "0.5607444", "101.4495993"},
            {"Taman Labuai 1", "https://cctv.pekanbaru.go.id/hls/cam61/index.m3u8", "0.5261509", "101.4418055"},
            {"Taman Labuai 2", "https://cctv.pekanbaru.go.id/hls/cam62/index.m3u8", "0.5224413", "101.4254472"},
            {"Taman Labuai 3", "https://cctv.pekanbaru.go.id/hls/cam63/index.m3u8", "0.5117789", "101.4412102"},
            {"Rumah Singgah Tuan Kadi 1", "https://cctv.pekanbaru.go.id/hls/cam66/index.m3u8", "0.5093099", "101.4239404"},
            {"Rumah Singgah Tuan Kadi 2", "https://cctv.pekanbaru.go.id/hls/cam67/index.m3u8", "0.5236385", "101.4250289"},
            {"Rumah Singgah Tuan Kadi 3", "https://cctv.pekanbaru.go.id/hls/cam68/index.m3u8", "0.5260956", "101.4340484"},
            {"Rumah Singgah Tuan Kadi 4", "https://cctv.pekanbaru.go.id/hls/cam69/index.m3u8", "0.523822", "101.435622"},
            {"Rumah Singgah Tuan Kadi 5", "https://cctv.pekanbaru.go.id/hls/cam70/index.m3u8", "0.5185104", "101.4243433"},
        };
        List<Cam> l = new ArrayList<Cam>();
        for (String[] d : data) {
            l.add(new Cam(d[0], "Pekanbaru", "Diskominfo Kota Pekanbaru (GeoPortal)", d[1], "hls", false)
                    .at(Double.parseDouble(d[2]), Double.parseDouble(d[3])));
        }
        return l;
    }

    /** Snapshot resmi Diskominfo Kota Batam (Matanya Batam) (riset 8 Des 2026). */
    public static List<Cam> batam() {
        String[][] data = {
            {"Atap Kantor Walikota", "https://matanya.batam.go.id/cctv/atap/stream.m3u8"},
            {"Nagoya Plaza", "https://matanya.batam.go.id/cctv/cobaan/stream.m3u8"},
            {"Pelabuhan Sekupang", "https://matanya.batam.go.id/cctv/sekupang/stream.m3u8"},
            {"Depan SP Plaza Batu Aji", "https://matanya.batam.go.id/cctv/batuaji/stream.m3u8"},
            {"Pertigaan Sambau 2", "https://matanya.batam.go.id/cctv/sambau2/stream.m3u8"},
            {"Depan Delta Villa Arah Mata Kucing", "https://matanya.batam.go.id/cctv/delta2/stream.m3u8"},
            {"Gerbang Selatan Engku Putri", "https://matanya.batam.go.id/cctv/southgate/stream.m3u8"},
            {"Gerbang Utara Engku Putri", "https://matanya.batam.go.id/cctv/gerutara/stream.m3u8"},
            {"Simpang BI", "https://matanya.batam.go.id/cctv/kejaksaanbi/stream.m3u8"},
            {"Bundaran Madani Arah Sei Panas", "https://matanya.batam.go.id/cctv/madaniseipanas/stream.m3u8"},
            {"Bundaran Madani Pancuran", "https://matanya.batam.go.id/cctv/madanipancuran/stream.m3u8"},
            {"Mata Kucing", "https://matanya.batam.go.id/cctv/matakucing1/stream.m3u8"},
            {"Depan Pasar Jodoh", "https://matanya.batam.go.id/cctv/pasarjodoh2/stream.m3u8"},
            {"Pelabuhan Punggur", "https://matanya.batam.go.id/cctv/punggur1/stream.m3u8"},
            {"Depan Pura Sei Ladi", "https://matanya.batam.go.id/cctv/pura1/stream.m3u8"},
            {"Simpang Casablanca", "https://matanya.batam.go.id/cctv/casablanca2/stream.m3u8"},
            {"Simpang Kuda", "https://matanya.batam.go.id/cctv/simpkuda1/stream.m3u8"},
            {"Depan Perumahan Sukajadi", "https://matanya.batam.go.id/cctv/sukajadi2/stream.m3u8"},
            {"Tanjakan Southlink", "https://matanya.batam.go.id/cctv/southlink1/stream.m3u8"},
            {"Pertigaan Sambau 1", "https://matanya.batam.go.id/cctv/sambau1/stream.m3u8"},
            {"Simpang Sei Ladi", "https://matanya.batam.go.id/cctv/seiladi2/stream.m3u8"},
            {"Engku Hamidah", "https://matanya.batam.go.id/cctv/engkuhamidah1/stream.m3u8"},
            {"Taman Dang Anom", "https://matanya.batam.go.id/cctv/danganom1/stream.m3u8"},
            {"Taman Dang Anom Arah Jalan", "https://matanya.batam.go.id/cctv/danganom3/stream.m3u8"},
            {"Tanjakan Southlink PTZ", "https://matanya.batam.go.id/cctv/ptzsouthlink/stream.m3u8"},
            {"Depan Stadion Temenggung", "https://matanya.batam.go.id/cctv/batuajidamkar1/stream.m3u8"},
            {"Depan Stadion Temenggung Arah Batu Aji", "https://matanya.batam.go.id/cctv/batuajidamkar3/stream.m3u8"},
            {"Depan Kantor DPRD", "https://matanya.batam.go.id/cctv/dprd/stream.m3u8"},
        };
        List<Cam> l = new ArrayList<Cam>();
        for (String[] d : data) {
            l.add(new Cam(d[0], "Batam", "Diskominfo Kota Batam (Matanya Batam)", d[1], "hls", false));
        }
        return l;
    }

    /** Snapshot resmi Polresta Bandar Lampung (Ruang Kendali Kota) (riset 8 Des 2026). */
    public static List<Cam> bandarLampung() {
        String[][] data = {
            {"Depan Gedung DPRD", "https://rtsp.itn.net.id/embed/u7u9h4k42z", "-5.4398099", "105.2584018"},
            {"Bundaran Raden Intan", "https://rtsp.itn.net.id/embed/dmqz94ws1g", "-5.3615037", "105.2258579"},
            {"DEPAN TPU TJ GADING", "https://rtsp.itn.net.id/embed/nvmgnxep2o", "-5.4287712", "105.2781817"},
            {"Bawah Fly Over Kemiling (Jl Imam Bonjol)", "https://rtsp.itn.net.id/embed/wt9s8rq8sb", "-5.3926473", "105.2157004"},
            {"DPRD Kota", "https://rtsp.itn.net.id/embed/amuukjuc4d", "-5.4421167", "105.2550353"},
            {"DEPAN GEDUNG PKK (Mahan Agung)", "https://rtsp.itn.net.id/embed/acfgeriekt", "-5.429494", "105.2654976"},
            {"Depan Hotel Novotel", "https://rtsp.itn.net.id/embed/jpqxeyxaoo", "-5.4399356", "105.2892889"},
            {"DEPAN PINTU KELUAR MASJID AL-BAKRIE", "https://rtsp.itn.net.id/embed/acbh8dnehf", "-5.4206575", "105.2594359"},
            {"Dinas Kesehatan Provinsi", "https://rtsp.itn.net.id/embed/flpizmpfs1", "-5.4297967", "105.2700577"},
            {"Diponogoro - Nusa Indah", "https://rtsp.itn.net.id/embed/a8h2wzoawm", "-5.4261008", "105.2587016"},
            {"Flyover Kimaja", "https://rtsp.itn.net.id/embed/99vpdbzukl", "-5.3711479", "105.2739094"},
            {"Fly Over Pramuka Bawah", "https://rtsp.itn.net.id/embed/ms2pzsjuso", "-5.3655056", "105.2293307"},
            {"FLYOVER UNTUNG BAWAH", "https://rtsp.itn.net.id/embed/t7nuz33nxe", "-5.3611622", "105.2571561"},
            {"GATOT SUBROTO - SLAMET RIADI", "https://rtsp.itn.net.id/embed/5frrbwnpko", "-5.4359274", "105.2834629"},
            {"Gedung Hall ABC PKOR B", "https://rtsp.itn.net.id/embed/s5xyqqxwhn", "-5.376743", "105.2782925"},
            {"Gerbang Unila", "https://rtsp.itn.net.id/embed/smabdj31kd", "-5.3610126", "105.2393355"},
            {"Jalan Pramuka (SD IT Baitul Jannah) 1", "https://rtsp.itn.net.id/embed/y3kymlksy3", "-5.3860537", "105.221429"},
            {"Jl. Jend. Sudirman - A Dahlan", "https://rtsp.itn.net.id/embed/cpffivomnu", "-5.4228069", "105.2717272"},
            {"Jl. Arif R.H - Jl.Urip Sumoharjo", "https://rtsp.itn.net.id/embed/z9mjm78eop", "-5.391487", "105.281555"},
            {"Jl. Ahmad Yani - MT. Haryono", "https://rtsp.itn.net.id/embed/adht6ybzge", "-5.4216828", "105.2545746"},
            {"Jl.Diponegoro - Cut Mutia", "https://rtsp.itn.net.id/embed/mkx1j10rb9", "-5.4338339", "105.2627376"},
            {"Jl. Diponegoro - Warsito", "https://rtsp.itn.net.id/embed/1yptfvvlrt", "-5.4395406", "105.2654569"},
            {"Jl Diponogoro - Thamrin", "https://rtsp.itn.net.id/embed/cjjczw4gw8", "-5.4250327", "105.2587198"},
            {"Jl. Gajah Mada", "https://rtsp.itn.net.id/embed/scnlqt3k5z", "-5.414993", "105.2672203"},
            {"Jl. Gatot Subroto - Yos Sudarso", "https://rtsp.itn.net.id/embed/wzzvjulp0b", "-5.4444031", "105.2929495"},
            {"Jl. Jend. Sudirman - Jl. M Yamin", "https://rtsp.itn.net.id/embed/6kas7vry4r", "-5.4227883", "105.2665103"},
            {"Jl Raden Imba Kesuma - Simpang SPN Kemiling", "https://rtsp.itn.net.id/embed/0np1ixwcgj", "-5.4022381", "105.211623"},
            {"Jl. Raden Imba Kusuma - SPN Kemiling 2", "https://rtsp.itn.net.id/embed/ctfrjmccnn", "-5.4023983", "105.2116821"},
            {"Jl. Soekarno Hatta - Jl Putri Dibalau", "https://rtsp.itn.net.id/embed/u3huoen60f", "-5.4078186", "105.2938582"},
            {"JL. Kimaja BTN", "https://rtsp.itn.net.id/embed/1ikvgjmdvn", "-5.3808654", "105.2720681"},
            {"Jl Laks Malhayati (Pos Kota TBS)", "https://rtsp.itn.net.id/embed/gip5orwrq1", "-5.4488183", "105.2664245"},
            {"Jl. P Emir M Noer - Cut Nyak Dien", "https://rtsp.itn.net.id/embed/rfnszzzodg", "-5.4184768", "105.2467962"},
            {"Jl. P. Legundi - Tirtayasa", "https://rtsp.itn.net.id/embed/liuw7vosib", "-5.3952711", "105.2963347"},
            {"Jl. R. Intan - Kamboja", "https://rtsp.itn.net.id/embed/tqpwbqmw2j", "-5.4147593", "105.258201"},
            {"Jl. Rya cudu", "https://rtsp.itn.net.id/embed/cyrgbmzuwr", "-5.3631155", "105.3030298"},
            {"Jl S Hatta (Perputaran Els Coffe)", "https://rtsp.itn.net.id/embed/3fxatdhjgu", "-5.3938319", "105.2889933"},
            {"JL. WOLTER M - DRS  W (GERBANG DPRD PROV)", "https://rtsp.itn.net.id/embed/kvbncvitpx", "-5.4394147", "105.2583857"},
            {"Jl.Z.A Pagar Alam - KFC", "https://rtsp.itn.net.id/embed/ktx8xufujb", "-5.3802786", "105.2541842"},
            {"Jl.Sudirman - Jl.Cokro", "https://rtsp.itn.net.id/embed/pfjsfnbq5k", "-5.4226993", "105.2625162"},
            {"Jl.Sultan Agung (PKOR)", "https://rtsp.itn.net.id/embed/giycubwvqa", "-5.3829875", "105.2777285"},
            {"Jl. Sultan Agung (Transmart)", "https://rtsp.itn.net.id/embed/5dtjwq9rgc", "-5.3826172", "105.2815353"},
            {"Jl. Teuku Cik Ditiro 1", "https://rtsp.itn.net.id/embed/yre5twepsx", "-5.3992687", "105.2116186"},
            {"Jl. Teuku Cik Ditiro 2", "https://rtsp.itn.net.id/embed/nmmwp5xcbi", "-5.4000858", "105.2102874"},
            {"Jl.Urip S - Ki Maja", "https://rtsp.itn.net.id/embed/3bfpt4viaf", "-5.3864742", "105.2666237"},
            {"Jl. W.R Mongonsidi - Cut Mutia", "https://rtsp.itn.net.id/embed/udpk3j0x5m", "-5.434546", "105.2549337"},
            {"Jl. Z.A Pagar Alam wisma Perpustakaan Daerah", "https://rtsp.itn.net.id/embed/dtpedbgqzv", "-5.3770757", "105.2495714"},
            {"Lapangan Baruna", "https://rtsp.itn.net.id/embed/vswh0t6p2f", "-5.4818304", "105.32579"},
            {"LAPANGAN KORPRI - POLDA", "https://rtsp.itn.net.id/embed/sjzwkoxkza", "-5.4396317", "105.2584915"},
            {"P. Emir M Noer - Tamin", "https://rtsp.itn.net.id/embed/elrgwncbce", "-5.4122263", "105.2470904"},
            {"Pasar Panjang", "https://rtsp.itn.net.id/embed/5hsd30nyjg", "-5.4714318", "105.3220653"},
            {"Mall Boemi Kedaton (MBK)", "https://rtsp.itn.net.id/embed/7cz1murxuj", "-5.38239", "105.2587025"},
            {"Lapangan Sawah Brebes", "https://rtsp.itn.net.id/embed/v0jys5x1cr", "-5.405651", "105.2639365"},
            {"Mall Kartini", "https://rtsp.itn.net.id/embed/vicns0iden", "-5.4166557", "105.2542696"},
            {"Pemkot Balam", "https://rtsp.itn.net.id/embed/ze8jr4puze", "-5.4292342", "105.2630733"},
            {"Legundi - Endrosuratmin", "https://rtsp.itn.net.id/embed/nd0ggp5iyh", "-5.3867545", "105.2919122"},
            {"Pintu Masuk Lapangan Saburai", "https://rtsp.itn.net.id/embed/ea0iiqur5b", "-5.4199573", "105.2594927"},
            {"PKOR Way Halim", "https://rtsp.itn.net.id/embed/9zygjpua4h", "-5.3779749", "105.2785183"},
            {"Perempatan PU", "https://rtsp.itn.net.id/embed/rwytxvsuio", "-5.3860327", "105.2494123"},
            {"Perputaran RS Immanuel", "https://rtsp.itn.net.id/embed/svdajj5snq", "-5.3861", "105.2871979"},
            {"Pos Pol Pahoman", "https://rtsp.itn.net.id/embed/jz0c1obtu2", "-5.4249672", "105.2693453"},
            {"Perum Polda - Baypas", "https://rtsp.itn.net.id/embed/josaqwejsj", "-5.363222", "105.2612333"},
            {"Pintu Masuk Terminal Rajabasa", "https://rtsp.itn.net.id/embed/5bvjeiwq67", "-5.3681869", "105.2361596"},
            {"Perbatasan Tarahan", "https://rtsp.itn.net.id/embed/qyfeu8xkmf", "-5.5161434", "105.3486139"},
            {"Rumah Dinas Walikota", "https://rtsp.itn.net.id/embed/eycp0mtuih", "-5.4346065", "105.2785934"},
            {"Putaran SMA 5 Way Halim", "https://rtsp.itn.net.id/embed/cxcc7hcqjy", "-5.3803341", "105.2843375"},
            {"PTZ FLY OVER MBK Atas", "https://rtsp.itn.net.id/embed/enmywhvnez", "-5.3825109", "105.2588028"},
            {"PTZ Depan Gedung Sumpah Pemuda", "https://rtsp.itn.net.id/embed/1uabthwx61", "-5.3790431", "105.2784761"},
            {"Simpang 3 Jl. RA Rasyid", "https://rtsp.itn.net.id/embed/pfzdpmcxgt", "-5.3517083", "105.2635909"},
            {"PTZ PSR GINTUNG", "https://rtsp.itn.net.id/embed/zrp4z5snec", "-5.4086727", "105.255167"},
            {"PTZ Masjid AL-Bakrie", "https://rtsp.itn.net.id/embed/gfti2hsi6h", "-5.4210544", "105.2602807"},
            {"Raden Intan Katamso", "https://rtsp.itn.net.id/embed/nsooitapxn", "-5.4133767", "105.2584159"},
            {"SIMPANG BAMBU KUNING", "https://rtsp.itn.net.id/embed/lwdvrgbywn", "-5.410417", "105.256681"},
            {"Simpang Antasari Moro", "https://rtsp.itn.net.id/embed/x2lylznoqi", "-5.40334", "105.2808951"},
            {"Simpang Chandra Karang", "https://rtsp.itn.net.id/embed/glvzmxpiut", "-5.4120376", "105.2613254"},
            {"Simpang BKP", "https://rtsp.itn.net.id/embed/q1tvcih88a", "-5.39007", "105.2104186"},
            {"SIMPANG AHMAD DAHLAN", "https://rtsp.itn.net.id/embed/xr0n2vic5q", "-5.4297806", "105.2717901"},
            {"SIMPANG CHANDRA TELUK (Tugu Pagoda)", "https://rtsp.itn.net.id/embed/kgn2guiunk", "-5.4464509", "105.2650094"},
            {"Simpang Gramedia", "https://rtsp.itn.net.id/embed/lxhw6ebzpx", "-5.4175991", "105.2581617"},
            {"Simpang Itera", "https://rtsp.itn.net.id/embed/sj7jzgziio", "-5.3595279", "105.3051564"},
            {"Simpang Kejati", "https://rtsp.itn.net.id/embed/ir4mygggqu", "-5.4411412", "105.2599558"},
            {"SIMPANG KOTA KARANG", "https://rtsp.itn.net.id/embed/veifbubqpm", "-5.4542689", "105.2572507"},
            {"Simpang Pasar Tugu", "https://rtsp.itn.net.id/embed/fykg4csdmu", "-5.4100973", "105.2678229"},
            {"Simpang Polsek Teluk Betung Timur", "https://rtsp.itn.net.id/embed/eba7jqftpg", "-5.4703962", "105.2445488"},
            {"Simpang Lungsir", "https://rtsp.itn.net.id/embed/p5m3vrnjog", "-5.4288763", "105.2610295"},
            {"Simpang MH Thamrin Mongonsidi", "https://rtsp.itn.net.id/embed/4g9ukbv4ap", "-5.4243584", "105.2514395"},
            {"SIMPANG PALANG BESI", "https://rtsp.itn.net.id/embed/obwtlyxhpj", "-5.4002526", "105.2110487"},
            {"Simpang Pulau Damar", "https://rtsp.itn.net.id/embed/smwqenrpcd", "-5.3558889", "105.2882352"},
            {"Simpang R.Intan - Pangkal Pinang", "https://rtsp.itn.net.id/embed/srgocidheq", "-5.4117603", "105.2583952"},
            {"Simpang RS Abdul Moeloek", "https://rtsp.itn.net.id/embed/eiek3ti2q8", "-5.4016449", "105.2607177"},
            {"SIMPANG UIN / GOLF", "https://rtsp.itn.net.id/embed/4uvhlm4ej7", "-5.3859627", "105.3053672"},
            {"Simpang Universitas Sabuari", "https://rtsp.itn.net.id/embed/ipgyrgwgtj", "-5.3931213", "105.229547"},
            {"Jl.Soekarno H - Urip Sumoharjo", "https://rtsp.itn.net.id/embed/h8atic8uhc", "-5.3892682", "105.2882292"},
            {"Simpang Teluk Ambon Panjang", "https://rtsp.itn.net.id/embed/2vw2nu4kjd", "-5.4649377", "105.3188055"},
            {"Simpang Suban", "https://rtsp.itn.net.id/embed/prgmmvb5br", "-5.4623385", "105.321089"},
            {"Simpang Tugu Bambu", "https://rtsp.itn.net.id/embed/uaxtvbgbf8", "-5.4184679", "105.2692893"},
            {"Simpang Unsilent", "https://rtsp.itn.net.id/embed/zgyompvtdv", "-5.4066476", "105.2752788"},
            {"Simpang Wan Abdurahman", "https://rtsp.itn.net.id/embed/t9vir2ly6w", "-5.4054958", "105.1998857"},
            {"Terminal Rajabasa", "https://rtsp.itn.net.id/embed/aqajcffqu5", "-5.3674449", "105.2380746"},
            {"Teuku Umar - Makam Pahlawan", "https://rtsp.itn.net.id/embed/kmemnrp2wp", "-5.3966746", "105.2615103"},
            {"Stasiun Tanjung Karang", "https://rtsp.itn.net.id/embed/bwwd3kdydv", "-5.4089405", "105.2586584"},
            {"Terminal Kemiling", "https://rtsp.itn.net.id/embed/4tnixc8e4u", "-5.3921852", "105.2145762"},
            {"Tugu Juang", "https://rtsp.itn.net.id/embed/dvzy9g13l0", "-5.4090152", "105.2580676"},
            {"TUGU PENGANTIN", "https://rtsp.itn.net.id/embed/gmsmqoufgr", "-5.4212378", "105.2523545"},
            {"Jalan Pramuka (SD IT Baitul Jannah) 2", "https://rtsp.itn.net.id/embed/drbpicep8s", "-5.3858369", "105.2212736"},
            {"Tj Maut Susunan Baru", "https://rtsp.itn.net.id/embed/q250qcbiub", "-5.4099084", "105.2251035"},
            {"TUGU RADEN INTAN", "https://rtsp.itn.net.id/embed/3pdhfv0lsy", "-5.3615747", "105.2258652"},
            {"Bawah Fly Over Kemiling 2", "https://rtsp.itn.net.id/embed/kov8foqzry", "-5.3927424", "105.2157429"},
            {"EMBUNG CIK DITIRO", "https://rtsp.itn.net.id/embed/jhawopnhid", "-5.406138", "105.1995581"},
            {"Jl. Kartini - Katamso", "https://rtsp.itn.net.id/embed/iubc7bmdgx", "-5.4127995", "105.2557934"},
            {"Underpass Unila", "https://rtsp.itn.net.id/embed/sgint5kwiv", "-5.3727176", "105.2397898"},
            {"VIHARA TELUK", "https://rtsp.itn.net.id/embed/iaetgt2lzx", "-5.4490768", "105.2633629"},
            {"W.R Supratman - MAyor Salim Batu Bara", "https://rtsp.itn.net.id/embed/ywkbdejess", "-5.4449876", "105.2727544"},
            {"Yos Sudarso - Simpang Way Lunik", "https://rtsp.itn.net.id/embed/0tn1mhd1ph", "-5.4516401", "105.3062772"},
            {"Lampung City Mall", "https://rtsp.itn.net.id/embed/zieflz8ctx", "-5.4439837", "105.2801678"},
            {"POS-YAN BEGADANG 5", "https://rtsp.itn.net.id/embed/6kymail7bw", "-5.4212515", "105.2604765"},
            {"SIMPANG SMPN 19", "https://rtsp.itn.net.id/embed/ykrmvsoiqx", "-5.3655735", "105.2656466"},
            {"Simpang Kelurahan Sawah Lama", "https://rtsp.itn.net.id/embed/solv01vnby", "-5.4086524", "105.2616352"},
        };
        List<Cam> l = new ArrayList<Cam>();
        for (String[] d : data) {
            l.add(new Cam(d[0], "Bandar Lampung", "Polresta Bandar Lampung (Ruang Kendali Kota)", d[1], "web", false)
                    .at(Double.parseDouble(d[2]), Double.parseDouble(d[3])));
        }
        return l;
    }

    /** Snapshot resmi Dishub Kota Tasikmalaya — ATCS Kota Tasikmalaya (riset 8 Des 2026). */
    public static List<Cam> tasikmalaya() {
        String[][] data = {
            {"Simpang Bojong Jengkol Arah Wasita Kusuma", "https://atcs.tasikmalayakota.go.id/camera/bojongjengkolarahwasita.m3u8", "-7.28802586", "108.20033312"},
            {"Simpang Bojong Jengkol Arah Leuwidahu", "https://atcs.tasikmalayakota.go.id/camera/bojongjengkolarahleuwidahu.m3u8", "-7.28782898", "108.20052624"},
            {"Simpang Jati", "https://atcs.tasikmalayakota.go.id/camera/jati.m3u8", "-7.30405798", "108.20548296"},
            {"Simpang Rancabango Arah Simpang Bantar", "https://atcs.tasikmalayakota.go.id/camera/rancabangoptz.m3u8", "-7.31782823", "108.19884181"},
            {"Simpang Rancabango Arah Letnan Harun", "https://atcs.tasikmalayakota.go.id/camera/rancabangoarahletnanharun.m3u8", "-7.31827517", "108.19899738"},
            {"Simpang Mitra Batik", "https://atcs.tasikmalayakota.go.id/camera/mitrabatik.m3u8", "-7.31573718", "108.21582556"},
            {"Simpang Lima", "https://atcs.tasikmalayakota.go.id/camera/simpanglima.m3u8", "-7.31983946", "108.2199347"},
            {"Simpang Cimulu", "https://atcs.tasikmalayakota.go.id/camera/cimulu.m3u8", "-7.32110046", "108.22129726"},
            {"Simpang Masjid Agung", "https://atcs.tasikmalayakota.go.id/camera/masjidagungptz.m3u8", "-7.3258252", "108.22079837"},
            {"Simpang Nagarawangi", "https://atcs.tasikmalayakota.go.id/camera/nagarawangi.m3u8", "-7.33444986", "108.21906567"},
            {"Simpang Alun-alun Arah Otista", "https://atcs.tasikmalayakota.go.id/camera/alunalunarahotista.m3u8", "-7.32683612", "108.22484314"},
            {"Simpang Alun-alun Arah Tentara Pelajar", "https://atcs.tasikmalayakota.go.id/camera/alunalunarahtentarapelajar.m3u8", "-7.32684144", "108.22468758"},
            {"Simpang Alun-alun Arah Sutisna Senjaya", "https://atcs.tasikmalayakota.go.id/camera/alunalunarahsutsen.m3u8", "-7.3268042", "108.22466612"},
            {"Simpang Pataruman PTZ", "https://atcs.tasikmalayakota.go.id/camera/patarumanptz.m3u8", "-7.33084554", "108.21940362"},
            {"Simpang Pataruman FIX", "https://atcs.tasikmalayakota.go.id/camera/patarumanarahnagarawangi.m3u8", "-7.33067529", "108.21973622"},
            {"Simpang Panyerutan PTZ", "https://atcs.tasikmalayakota.go.id/camera/panyerutanptz.m3u8", "-7.33245617", "108.21920782"},
            {"Simpang Panyerutan FIX", "https://atcs.tasikmalayakota.go.id/camera/panyerutanarahnagarawangi.m3u8", "-7.33264771", "108.21917027"},
            {"Simpang Paseh", "https://atcs.tasikmalayakota.go.id/camera/pasehptz.m3u8", "-7.33389191", "108.21521401"},
            {"Simpang Padayungan", "https://atcs.tasikmalayakota.go.id/camera/padayunganarahkawalu.m3u8", "-7.34821456", "108.21789622"},
            {"Simpang Rumah Sakit", "https://atcs.tasikmalayakota.go.id/camera/rumahsakit.m3u8", "-7.331533", "108.222395"},
        };
        List<Cam> l = new ArrayList<Cam>();
        for (String[] d : data) {
            l.add(new Cam(d[0], "Tasikmalaya", "Dishub Kota Tasikmalaya — ATCS Kota Tasikmalaya", d[1], "hls", false)
                    .at(Double.parseDouble(d[2]), Double.parseDouble(d[3])));
        }
        return l;
    }

    /** Snapshot resmi Dishub Kota Banjar — ATCS Kota Banjar (Ant Media Server) (riset 8 Des 2026). */
    public static List<Cam> banjarKota() {
        String[][] data = {
            {"Alun Alun Arah Cimaragas", "https://atcs.banjarkota.go.id:5443/LiveApp/streams/PTZ1alun-alunkota.m3u8", "-7.369889", "108.541934"},
            {"Alun Alun Dari Parungsari", "https://atcs.banjarkota.go.id:5443/LiveApp/streams/arahparungsari.m3u8", "-7.369889", "108.541934"},
            {"Banjar Atas", "https://atcs.banjarkota.go.id:5443/LiveApp/streams/restarea.m3u8", "-7.363644", "108.541968"},
            {"Cikabuyutan", "https://atcs.banjarkota.go.id:5443/LiveApp/streams/viar.m3u8", "-7.378129", "108.541962"},
            {"Cipadung", "https://atcs.banjarkota.go.id:5443/LiveApp/streams/cipadung1.m3u8", "-7.3539", "108.528784"},
            {"Dobo Bbws", "https://atcs.banjarkota.go.id:5443/LiveApp/streams/sumanding1.m3u8", "-7.384", "108.5342"},
            {"Gang Holil CIMENYAN", "https://atcs.banjarkota.go.id:5443/LiveApp/streams/holil1.m3u8", "-7.3735", "108.539181"},
            {"Garuda", "https://atcs.banjarkota.go.id:5443/LiveApp/streams/Garuda.m3u8", "-7.37121", "108.541858"},
            {"H Ayo", "https://atcs.banjarkota.go.id:5443/LiveApp/streams/ayohaji.m3u8", "-7.37103", "108.539494"},
            {"Jembar Arah Ciamis", "https://atcs.banjarkota.go.id:5443/LiveApp/streams/PtzJembar1.m3u8", "-7.359584301299132", "108.53430013236421"},
            {"Langensari", "https://atcs.banjarkota.go.id:5443/LiveApp/streams/langensari1.m3u8", "-7.362612", "108.639589"},
            {"Lapang Bakti 1", "https://atcs.banjarkota.go.id:5443/LiveApp/streams/lapangbakti1.m3u8", "-7.369355", "108.534215"},
            {"Lapang Bakti 2", "https://atcs.banjarkota.go.id:5443/LiveApp/streams/lapangbakti2.m3u8", "-7.369461", "108.53414"},
            {"Parungsari 1", "https://atcs.banjarkota.go.id:5443/LiveApp/streams/Ptzparungsari.m3u8", "-7.366049", "108.543635"},
            {"Parungsari 2", "https://atcs.banjarkota.go.id:5443/LiveApp/streams/spbbws.m3u8", "-7.36609", "108.543645"},
            {"Pendopo Kota Banjar", "https://atcs.banjarkota.go.id:5443/LiveApp/streams/ptzpendopo.m3u8", "-7.36927", "108.541457"},
            {"Pusda'I", "https://atcs.banjarkota.go.id:5443/LiveApp/streams/pusdai1.m3u8", "-7.361712", "108.533912"},
            {"Raider 323 Bp", "https://atcs.banjarkota.go.id:5443/LiveApp/streams/raider323.m3u8", "-7.359785", "108.541526"},
            {"Rca Lama", "https://atcs.banjarkota.go.id:5443/LiveApp/streams/rcalama2.m3u8", "-7.379576", "108.538418"},
            {"Setda Kota Banjar", "https://atcs.banjarkota.go.id:5443/LiveApp/streams/setdabanjar.m3u8", "-7.362586", "108.560414"},
            {"Simpang Djarum", "https://atcs.banjarkota.go.id:5443/LiveApp/streams/DJARUM.m3u8", "-7.369612", "108.535973"},
            {"Simpang Gardu Arah Banjar", "https://atcs.banjarkota.go.id:5443/LiveApp/streams/spgardu.m3u8", "-7.374103479690305", "108.51961885112381"},
            {"Simpang Gardu Arah Cimaragas", "https://atcs.banjarkota.go.id:5443/LiveApp/streams/arahcimaragas.m3u8", "-7.374103479690305", "108.51961885112381"},
            {"Simpang PLN 1", "https://atcs.banjarkota.go.id:5443/LiveApp/streams/pln1.m3u8", "-7.372096", "108.536089"},
            {"Simpang PLN 2", "https://atcs.banjarkota.go.id:5443/LiveApp/streams/pln2.m3u8", "-7.372244", "108.536083"},
            {"Simpang Tsanawiyah", "https://atcs.banjarkota.go.id:5443/LiveApp/streams/mts2.m3u8", "-7.366291", "108.534516"},
            {"Singaperbangsa 2", "https://atcs.banjarkota.go.id:5443/LiveApp/streams/singaperbangsa2.m3u8", "-7.369598", "108.550199"},
            {"Singaperbangsa", "https://atcs.banjarkota.go.id:5443/LiveApp/streams/singaperbangsa.m3u8", "-7.369598", "108.550199"},
            {"Situ Mustika", "https://atcs.banjarkota.go.id:5443/LiveApp/streams/mustika.m3u8", "-7.362115", "108.543274"},
            {"Sman 1 Banjar", "https://atcs.banjarkota.go.id:5443/LiveApp/streams/sman1.m3u8", "-7.372052", "108.527189"},
            {"Soponyono", "https://atcs.banjarkota.go.id:5443/LiveApp/streams/SUPOYONO1.m3u8", "-7.374259", "108.541091"},
            {"Sumanding Arah Pamarican", "https://atcs.banjarkota.go.id:5443/LiveApp/streams/sumanding2.m3u8", "-7.384086", "108.534148"},
            {"Tanjungsukur Arah Pangandaran", "https://atcs.banjarkota.go.id:5443/LiveApp/streams/arahpangandaran.m3u8", "-7.386187645126776", "108.53969221872023"},
            {"Tanjungsukur Dari Banjar", "https://atcs.banjarkota.go.id:5443/LiveApp/streams/Tanjungsukur1.m3u8", "-7.386187645126776", "108.53969221872023"},
            {"Tugu Batas Jabar Arah Banjar", "https://atcs.banjarkota.go.id:5443/LiveApp/streams/cijolang1.m3u8", "-7.346056", "108.581769"},
            {"Tugu Batas Jabar Arah Jateng", "https://atcs.banjarkota.go.id:5443/LiveApp/streams/cijolang2.m3u8", "-7.369868", "108.541943"},
            {"Tugu Pahlawan Viaduct", "https://atcs.banjarkota.go.id:5443/LiveApp/streams/piadeviaduc.m3u8", "-7.376967", "108.540667"},
        };
        List<Cam> l = new ArrayList<Cam>();
        for (String[] d : data) {
            l.add(new Cam(d[0], "Banjar", "Dishub Kota Banjar — ATCS Kota Banjar (Ant Media Server)", d[1], "hls", false)
                    .at(Double.parseDouble(d[2]), Double.parseDouble(d[3])));
        }
        return l;
    }

    /** Snapshot resmi Pemprov Banten (CCTV Banten) (riset 8 Des 2026). */
    public static List<Cam> serang() {
        String[][] data = {
            {"ATCS Banten Batok Bali Barat", "https://cctv.bantenprov.go.id/service/stream-cctv/9d20643b-6988-492f-b6af-49fb4eba0c98/index.m3u8", "-6.127503206602229", "106.14416778087617"},
            {"ATCS Banten Batok Bali Selatan", "https://cctv.bantenprov.go.id/service/stream-cctv/f4dcd999-d5f1-43f3-84b1-244332ebc7ca/index.m3u8", "-6.12769522229297", "106.14402294158937"},
            {"ATCS Banten Batok Bali Timur", "https://cctv.bantenprov.go.id/service/stream-cctv/d9b5c4af-23f4-411c-b0af-b2c263a65e1f/index.m3u8", "-6.127705889829314", "106.14425897598268"},
            {"ATCS Banten Batok Bali Utara", "https://cctv.bantenprov.go.id/service/stream-cctv/b3b978b9-ec21-497e-a92d-0c03b1b83ee4/index.m3u8", "-6.127556544301025", "106.14441454410554"},
            {"ATCS Banten Boru Barat", "https://cctv.bantenprov.go.id/service/stream-cctv/1915d942-112c-4c5c-b76c-034fc5ca7c58/index.m3u8", "-6.1669556429922", "106.17952466011049"},
            {"ATCS Banten Boru Barat", "https://cctv.bantenprov.go.id/service/stream-cctv/2a9853a8-f53b-48cb-bbff-fc6edfbf0dfa/index.m3u8", "-6.1666676406855405", "106.17944955825807"},
            {"ATCS Banten Boru Selatan", "https://cctv.bantenprov.go.id/service/stream-cctv/a942d95b-e9be-422b-87df-431ba4fa1b8b/index.m3u8", "-6.167483646814782", "106.17979288101198"},
            {"ATCS Banten Boru Timur", "https://cctv.bantenprov.go.id/service/stream-cctv/ba85b7cc-eb88-40c1-b490-925d804476b9/index.m3u8", "-6.167446313228443", "106.18016839027406"},
            {"ATCS Banten Boru Utara", "https://cctv.bantenprov.go.id/service/stream-cctv/e179c444-7b37-497c-93e6-7878e0243a5d/index.m3u8", "-6.1669023092435", "106.18001818656921"},
            {"ATCS Banten Brimob Barat", "https://cctv.bantenprov.go.id/service/stream-cctv/16cd60dc-c7ad-425e-bd7d-6b96ed5e1a5b/index.m3u8", "-6.115198057115964", "106.14112615585329"},
            {"ATCS Banten Brimob Selatan", "https://cctv.bantenprov.go.id/service/stream-cctv/7c91385c-ed15-499b-8c07-e5f25b3d8228/index.m3u8", "-6.115550093938078", "106.14112615585329"},
            {"ATCS Banten Brimob Timur", "https://cctv.bantenprov.go.id/service/stream-cctv/6030cdf3-e76f-437f-8d5e-131588b834e2/index.m3u8", "-6.115961133741278", "106.14338914584971"},
            {"ATCS Banten Brimob Timur", "https://cctv.bantenprov.go.id/service/stream-cctv/5301c3c5-f007-4ce2-88a1-220ccfd20a7c/index.m3u8", "-6.1155340922693675", "106.14151775836946"},
            {"ATCS Banten Brimob Utara", "https://cctv.bantenprov.go.id/service/stream-cctv/fcf9d25c-12f4-49d5-9ff5-48336e5dbad7/index.m3u8", "-6.115043374196603", "106.14143726980517"},
            {"ATCS Banten Ciceri Selatan", "https://cctv.bantenprov.go.id/service/stream-cctv/ebbfacb6-525d-423a-a1dc-239cc01fcf8f/index.m3u8", "-6.120622598776789", "106.17185890674591"},
            {"ATCS Banten Ciceri Utara", "https://cctv.bantenprov.go.id/service/stream-cctv/87ccf2f1-d66f-4e77-a6c8-8a2d9471bbeb/index.m3u8", "-6.120691938677623", "106.17221832275392"},
            {"ATCS Banten Ciceri Utara", "https://cctv.bantenprov.go.id/service/stream-cctv/6707cf59-2bd0-4849-90d6-24e7ef0e4b96/index.m3u8", "-6.1202598976103735", "106.1719822883606"},
            {"ATCS Banten Kebun Jahe Barat", "https://cctv.bantenprov.go.id/service/stream-cctv/d5999b43-3161-4c7d-b87b-7ad417149d30/index.m3u8", "-6.125215014304683", "106.15745007991792"},
            {"ATCS Banten Kebun Jahe Selatan", "https://cctv.bantenprov.go.id/service/stream-cctv/f4901c8e-e3b2-4356-969d-ca5762d1f699/index.m3u8", "-6.125332357738018", "106.15770220756531"},
            {"ATCS Banten Kebun Jahe Timur", "https://cctv.bantenprov.go.id/service/stream-cctv/a8a5eed6-d340-4002-89b8-89cd445c9210/index.m3u8", "-6.125241683269058", "106.15787386894227"},
            {"ATCS Banten Kebun Jahe Utara", "https://cctv.bantenprov.go.id/service/stream-cctv/b9d75234-7f45-44ae-b2d8-6d185e84dff8/index.m3u8", "-6.124937656996093", "106.15779876708986"},
            {"ATCS Banten Kepandean Barat", "https://cctv.bantenprov.go.id/service/stream-cctv/eb5e795a-dfe2-4de6-b610-cef2a1e2f34c/index.m3u8", "-6.1100241558855695", "106.14275693893434"},
            {"ATCS Banten Kepandean Selatan", "https://cctv.bantenprov.go.id/service/stream-cctv/190604dd-4a61-427f-8b2b-c8c3e918f351/index.m3u8", "-6.110573551895512", "106.14269793033601"},
            {"ATCS Banten Kepandean Timur", "https://cctv.bantenprov.go.id/service/stream-cctv/e2e72734-e1b0-412e-8dd1-7eecfea6f778/index.m3u8", "-6.110696232480894", "106.14310026168825"},
            {"ATCS Banten Pal Lima Barat", "https://cctv.bantenprov.go.id/service/stream-cctv/db52373d-894f-4279-9c2f-c9d50d3bc2b1/index.m3u8", "-6.178891600924627", "106.14867925643922"},
            {"ATCS Banten Pal Lima Selatan", "https://cctv.bantenprov.go.id/service/stream-cctv/2c118679-fefa-4f8b-9c72-a48a9fe5c4c4/index.m3u8", "-6.179184929837199", "106.14867925643922"},
            {"ATCS Banten Pal Lima Timur", "https://cctv.bantenprov.go.id/service/stream-cctv/d1b25253-280d-48fa-89d8-ef2c27adda9b/index.m3u8", "-6.178363608472298", "106.14969313144685"},
            {"ATCS Banten Pal Lima Timur", "https://cctv.bantenprov.go.id/service/stream-cctv/a29a3ef6-5e5c-4bef-80cd-817538fc5a4e/index.m3u8", "-6.170080991296361", "106.15316390991211"},
            {"ATCS Banten Pal Lima Timur", "https://cctv.bantenprov.go.id/service/stream-cctv/65be9f99-c9ce-4045-a722-a51ad11aafd4/index.m3u8", "-6.1789875994957155", "106.14902794361116"},
            {"ATCS Banten Pal Lima Utara", "https://cctv.bantenprov.go.id/service/stream-cctv/535b49b5-2098-4f5b-9e48-81c698d1be8d/index.m3u8", "-6.178406274548615", "106.14924788475038"},
            {"ATCS Banten Pisang Mas Barat", "https://cctv.bantenprov.go.id/service/stream-cctv/0aa5daf2-3108-4e8b-a932-02a649e483d2/index.m3u8", "-6.118014345203078", "106.15740153262969"},
            {"ATCS Banten Pisang Mas Barat", "https://cctv.bantenprov.go.id/service/stream-cctv/89e2c32e-6782-499e-a7f2-877ec8100a19/index.m3u8", "-6.1178970001623165", "106.1575895547867"},
            {"ATCS Banten Pisang Mas Selatan", "https://cctv.bantenprov.go.id/service/stream-cctv/785bb760-4398-43c9-a08f-b054d9bd651d/index.m3u8", "-6.118201030442119", "106.15750908851625"},
            {"ATCS Banten Pisang Mas Timur", "https://cctv.bantenprov.go.id/service/stream-cctv/7b5a6593-ad43-491c-ae85-192f7744d4c3/index.m3u8", "-6.118201030442119", "106.15772902965547"},
            {"ATCS Banten Pisang Mas Utara", "https://cctv.bantenprov.go.id/service/stream-cctv/ffc44a84-39c5-4c94-92d7-c4121a4426db/index.m3u8", "-6.117864996964905", "106.15786314010622"},
            {"ATCS Banten Sayabulu Selatan", "https://cctv.bantenprov.go.id/service/stream-cctv/99cc7673-dc89-4220-a0c2-e62964e1e27c/index.m3u8", "-6.127674194246056", "106.15138285939565"},
            {"ATCS Banten Sayabulu Timur", "https://cctv.bantenprov.go.id/service/stream-cctv/6f4e33ed-f9c7-4587-bbe0-a0e71363add6/index.m3u8", "-6.126388447477396", "106.15822792053224"},
            {"ATCS Banten Sayabulu Timur", "https://cctv.bantenprov.go.id/service/stream-cctv/3b069c46-4e41-4903-ad22-22f17f0624e0/index.m3u8", "-6.1275063633374565", "106.15136263744036"},
            {"ATCS Banten Sayabulu Utara", "https://cctv.bantenprov.go.id/service/stream-cctv/70dd78e7-741b-4fb9-a0a1-7ceb6ba2f80d/index.m3u8", "-6.127475096803976", "106.15117167639801"},
            {"ATCS Banten Sempu Selatan", "https://cctv.bantenprov.go.id/service/stream-cctv/f7a5eca7-f07f-4726-8550-9c9aea4c66b5/index.m3u8", "-6.12027056529525", "106.17170333862306"},
            {"ATCS Banten Sumur Pecung Barat", "https://cctv.bantenprov.go.id/service/stream-cctv/79d696b2-7ac6-4a0b-b6f7-efc5e76e642e/index.m3u8", "-6.119486489889226", "106.16495490074159"},
            {"ATCS Banten Sumur Pecung Selatan", "https://cctv.bantenprov.go.id/service/stream-cctv/4cc041a1-3505-4f45-ae10-adf8bc000a8a/index.m3u8", "-6.119881194659184", "106.16481542587282"},
            {"ATCS Banten Sumur Pecung Timur", "https://cctv.bantenprov.go.id/service/stream-cctv/baefe319-b8ce-443e-94ab-980ab2205d3f/index.m3u8", "-6.11981718850008", "106.16511583328248"},
            {"ATCS Banten Sumur Pecung Utara", "https://cctv.bantenprov.go.id/service/stream-cctv/39506f95-da19-4b31-ba0f-d0b248ece8bc/index.m3u8", "-6.119529160689226", "106.16514265537263"},
            {"Bapenda Lantai 1", "https://cctv.bantenprov.go.id/service/stream-cctv/3f0e8fb8-7271-4c78-bf9d-8d766b4962a5/index.m3u8", "-6.160134213018165", "106.18693834527785"},
            {"Bapenda Lantai 2", "https://cctv.bantenprov.go.id/service/stream-cctv/e4019c7f-7960-435d-960c-cacdf4afe157/index.m3u8", "-6.159819539777719", "106.18720128722099"},
            {"Bapenda Parkiran", "https://cctv.bantenprov.go.id/service/stream-cctv/7e48e9e9-4161-4d76-bfcd-028d4865749e/index.m3u8", "-6.1599688762540605", "106.18735671043396"},
            {"Kp3B Gerbang 1", "https://cctv.bantenprov.go.id/service/stream-cctv/9ccff807-bbfe-44a2-b27a-80450fd8471b/index.m3u8", "-6.1752223091566805", "106.15836294874565"},
            {"Kp3B Gerbang 2 DPRD", "https://cctv.bantenprov.go.id/service/stream-cctv/83856d86-2982-44c9-b529-6665ccadea12/index.m3u8", "-6.174528980820866", "106.16101741790773"},
            {"Kp3B Pos Gerbang 1", "https://cctv.bantenprov.go.id/service/stream-cctv/30b2ec26-b449-44ef-a5c0-c2a1ee7f953b/index.m3u8", "-6.174966311107613", "106.1586785465093"},
        };
        List<Cam> l = new ArrayList<Cam>();
        for (String[] d : data) {
            l.add(new Cam(d[0], "Serang", "Pemprov Banten (CCTV Banten)", d[1], "hls", false)
                    .at(Double.parseDouble(d[2]), Double.parseDouble(d[3])));
        }
        return l;
    }

    /** Snapshot resmi DPUPR Kota Tangerang — server streaming CCTV (cctv.dpuprkotang.info) (riset 8 Des 2026). */
    public static List<Cam> tangerang() {
        String[][] data = {
            {"Angke · Duren Villa", "https://cctv.dpuprkotang.info/api/stream.m3u8?src=Duren%20Villa", "-6.2281", "106.69468"},
            {"Angke · Jembatan Polor", "https://cctv.dpuprkotang.info/api/stream.m3u8?src=Jembatan%20Polor", "-6.18914", "106.71678"},
            {"Angke · Pgp", "https://cctv.dpuprkotang.info/api/stream.m3u8?src=Pinang%20Geriya%20Permai", "-6.21577", "106.69682"},
            {"Benda", "https://cctv.dpuprkotang.info/api/stream.m3u8?src=Benda", "-6.11437", "106.68838"},
            {"Bulakan", "https://cctv.dpuprkotang.info/api/stream.m3u8?src=Bulakan%20Hulu", "-6.16152", "106.58852"},
            {"Cantiga · Ddn", "https://cctv.dpuprkotang.info/api/stream.m3u8?src=Komplek%20DDN", "-6.21134", "106.72007"},
            {"Cantiga · Karang Tengah", "https://cctv.dpuprkotang.info/api/stream.m3u8?src=Karang%20Tengah", "-6.22404", "106.71813"},
            {"Cipulir-Estate", "https://cctv.dpuprkotang.info/api/stream.m3u8?src=Cipulir%20Estate", "-6.24724", "106.7428"},
            {"Ciputat · Pintu 3", "https://cctv.dpuprkotang.info/api/stream.m3u8?src=Pintu%203%20Paninggilan", "-6.24519", "106.7072"},
            {"Cirarab · Sarakan", "https://cctv.dpuprkotang.info/api/stream.m3u8?src=Sarakan", "-6.10935", "106.5565"},
            {"Cirarab · Telesonik", "https://cctv.dpuprkotang.info/api/stream.m3u8?src=Cirarab-Telesonik", "-6.19927", "106.55278"},
            {"Cisadane · Batu Belah", "https://cctv.dpuprkotang.info/api/stream.m3u8?src=Batu%20Belah%20Bogor", "-6.51837", "106.68993"},
            {"Kali Wetan · Puri Kartika", "https://cctv.dpuprkotang.info/api/stream.m3u8?src=Puri%20Kartika", "-6.24114", "106.69823"},
            {"Ledug · Alamanda", "https://cctv.dpuprkotang.info/api/stream.m3u8?src=Alamanda", "-6.17208", "106.58521"},
            {"Ledug · Periuk", "https://cctv.dpuprkotang.info/api/stream.m3u8?src=Kaliledug", "-6.16257", "106.58643"},
            {"Sabi · Pondok Arum", "https://cctv.dpuprkotang.info/api/stream.m3u8?src=Kali%20Sabi", "-6.1639", "106.60908"},
            {"Sabi · Taman Cibodas", "https://cctv.dpuprkotang.info/api/stream.m3u8?src=Taman%20Cibodas", "-6.182", "106.59984"},
            {"Sabi · Uwung Jaya", "https://cctv.dpuprkotang.info/api/stream.m3u8?src=Kali-Sabi-UwungJaya", "-6.21653", "106.59409"},
            {"Serua · Tajur", "https://cctv.dpuprkotang.info/api/stream.m3u8?src=Serua-Tajur", "-6.24412", "106.69286"},
            {"Sp. Cicayur · Panunggangan Barat", "https://cctv.dpuprkotang.info/api/stream.m3u8?src=Panunggangan%20Barat", "-6.21477", "106.62098"},
            {"Sp. Cikoneng · Magnolia Jatake", "https://cctv.dpuprkotang.info/api/stream.m3u8?src=Magnolia%20Jatake", "-6.2018", "106.5764"},
            {"Sp. Mutiara Pluit · Periuk", "https://cctv.dpuprkotang.info/api/stream.m3u8?src=Mutiara%20Pluit%20Hulu", "-6.16411", "106.5925"},
            {"Sp. Nusa Indah · Nusajaya", "https://cctv.dpuprkotang.info/api/stream.m3u8?src=Nusajaya", "-6.1973", "106.61711"},
            {"Sp. Sumur Pacing · Galeong", "https://cctv.dpuprkotang.info/api/stream.m3u8?src=Jembatan%20Galeong", "-6.17298", "106.6123"},
        };
        List<Cam> l = new ArrayList<Cam>();
        for (String[] d : data) {
            l.add(new Cam(d[0], "Tangerang", "DPUPR Kota Tangerang — server streaming CCTV (cctv.dpuprkotang.info)", d[1], "hls", false)
                    .at(Double.parseDouble(d[2]), Double.parseDouble(d[3])));
        }
        return l;
    }

    /** Snapshot resmi DPUPR Kota Tangerang (riset 8 Des 2026). */
    public static List<Cam> tangerangSelatan() {
        String[][] data = {
            {"Kali Angke · Villa Mutiara Serpong", "https://cctv.dpuprkotang.info/api/stream.m3u8?src=Angke-Mutiara-Serpong", "-6.25546", "106.67747"},
        };
        List<Cam> l = new ArrayList<Cam>();
        for (String[] d : data) {
            l.add(new Cam(d[0], "Tangerang Selatan", "DPUPR Kota Tangerang", d[1], "hls", false)
                    .at(Double.parseDouble(d[2]), Double.parseDouble(d[3])));
        }
        return l;
    }

    /** Snapshot resmi Diskominfo/Dishub Kota Salatiga — cctv.salatiga.go.id (riset 8 Des 2026). */
    public static List<Cam> salatiga() {
        String[][] data = {
            {"Gerbang Masuk", "https://restreamer.salatiga.go.id/157deca9-af1d-4ac2-84da-421faafdb1d1/index.m3u8", "-7.331018", "110.500935"},
            {"Parkiran DPRD", "https://restreamer.salatiga.go.id/4cbc8623-6f48-47f7-a0fd-6c59e2e54f86/index.m3u8", "-7.331069", "110.501057"},
            {"Parkiran Pendopo Bung Karno", "https://stream-frontend.salatiga.go.id/28102e8e-325e-49bb-a769-ae9a2098f4ee/index.m3u8", "-7.331434", "110.501274"},
            {"Simpang Cebongan Utara", "https://restreamer.salatiga.go.id/0597120c-9a17-43eb-9748-e9436973c958/index.m3u8", "-7.364844", "110.513946"},
            {"Simpang Cebongan Selatan", "https://restreamer.salatiga.go.id/edcfccff-7407-4f5a-9666-a3e263d8c6d2/index.m3u8", "-7.364664", "110.514063"},
            {"Lapangan Barat", "https://stream-frontend.salatiga.go.id/58c8cc68-59f9-41e9-9fcf-3ead63b4cc0a/index.m3u8", "-7.331196", "110.500475"},
            {"Lapangan Timur", "https://stream-frontend.salatiga.go.id/1ba44fd3-f269-4b1e-aa5d-90256ec360a3/index.m3u8", "-7.331213", "110.500562"},
            {"Simpang Pulutan", "https://restreamer.salatiga.go.id/a5710e54-39ba-483f-8e6b-999bbf7ac21a/index.m3u8", "-7.313429", "110.476774"},
            {"Simpang Pulutan Selatan", "https://restreamer.salatiga.go.id/c9134cb6-2b82-44fc-a072-160801d6867e/index.m3u8", "-7.313423", "110.476779"},
            {"Simpang Pulutan Utara", "https://restreamer.salatiga.go.id/6257f313-5db4-4b88-8f22-0ddc9427808e/index.m3u8", "-7.313242", "110.476953"},
            {"Simpang 4 Pasar Sapi", "https://restreamer.salatiga.go.id/290488df-9871-4a19-8752-565bee426e3f/index.m3u8", "-7.336655", "110.49818"},
            {"Simpang 3 Pasar Sapi", "https://restreamer.salatiga.go.id/eddbd084-36ea-4571-807e-415f3d38122e/index.m3u8", "-7.335875", "110.497891"},
            {"Simpang Jetis", "https://restreamer.salatiga.go.id/93e5efe0-cf8e-4e21-a3f5-2a4fe51db504/index.m3u8", "-7.322276", "110.496562"},
            {"Simpang ABC (dari Solo)", "https://restreamer.salatiga.go.id/c7b21a16-6740-4576-b8d2-7438988895e7/index.m3u8", "-7.342758", "110.509912"},
            {"Simpang ABC (Jl. Argoyuwono)", "https://restreamer.salatiga.go.id/cd4244c9-d881-48cd-b348-65b8eb5375b9/index.m3u8", "-7.342891", "110.509859"},
            {"Simpang ABC (dari Kota)", "https://restreamer.salatiga.go.id/ee1e0d76-96b9-43ce-a1bb-d647245a35c0/index.m3u8", "-7.34246", "110.509921"},
            {"Simpang ABC (Jl. Argotunggal)", "https://restreamer.salatiga.go.id/476d6a15-b1a4-494c-9112-205456799aa8/index.m3u8", "-7.342458", "110.509977"},
            {"Simpang ABC (Dome)", "https://restreamer.salatiga.go.id/9ca726bb-429c-40af-9b42-6f798d53ea50/index.m3u8", "-7.342765", "110.50993"},
            {"Bundaran Ramayana", "https://restreamer.salatiga.go.id/43ce7803-4199-44ae-a886-00b0aa15325e/index.m3u8", "-7.324961", "110.504566"},
            {"BTN", "https://restreamer.salatiga.go.id/f87ee50e-6d86-461e-b142-f084223a789e/index.m3u8", "-7.324943", "110.50454"},
            {"Pertigaan Depan BRI", "https://restreamer.salatiga.go.id/6e8f97b5-221f-4541-838f-eb9dd8b8cd6f/index.m3u8", "-7.324315", "110.50362"},
            {"BRI", "https://restreamer.salatiga.go.id/f9d1c332-b429-4f91-997c-19cc29f291fe/index.m3u8", "-7.324293", "110.503791"},
            {"Pertigaan BRI", "https://restreamer.salatiga.go.id/d0477be8-96cf-4af3-8f0c-68b8c48363d5/index.m3u8", "-7.324037", "110.503536"},
            {"Gereja Paulus Miki", "https://restreamer.salatiga.go.id/3dc9728f-0684-4f81-9e72-1c147c13a5fe/index.m3u8", "-7.322544", "110.50134"},
            {"Disbudpar Timur", "https://restreamer.salatiga.go.id/63769f3e-4ce8-4401-9041-57a79fcfc2bd/index.m3u8", "-7.32191", "110.500667"},
            {"Perempatan Rutan", "https://restreamer.salatiga.go.id/2f341b77-3173-4377-94fc-9f1afdf1db17/index.m3u8", "-7.321481", "110.500134"},
            {"Depan Stella Barat", "https://restreamer.salatiga.go.id/ca603c6e-a978-47e1-991a-03b1f67411a5/index.m3u8", "-7.320588", "110.498872"},
            {"Perempatan Rutan Barat", "https://restreamer.salatiga.go.id/6ebe5a11-cd74-44f3-b244-2567a5b817a1/index.m3u8", "-7.321078", "110.499626"},
            {"GKJ", "https://restreamer.salatiga.go.id/17b95469-b1ef-450a-bce7-9555f3f5fa6c/index.m3u8", "-7.320089", "110.498598"},
            {"Gerbang UKSW Barat", "https://restreamer.salatiga.go.id/a06ffe1d-1490-4b46-9189-c2b951c7c946/index.m3u8", "-7.320077", "110.498249"},
            {"Gerbang UKSW Timur", "https://restreamer.salatiga.go.id/47c4b307-e909-4c79-bd94-f667f6676427/index.m3u8", "-7.320167", "110.498306"},
            {"Depan Pizza Hut", "https://restreamer.salatiga.go.id/7f390c90-9305-40ac-af63-621bab2f212f/index.m3u8", "-7.319822", "110.498011"},
            {"Simpang Tingkir (DOME)", "https://restreamer.salatiga.go.id/142aad5b-6baf-494c-be5a-0bbdafab3ab4/index.m3u8", "-7.36196", "110.513729"},
            {"Simpang Tingkir (Jl. Soekarno Hatta)", "https://restreamer.salatiga.go.id/fd95302c-0895-429e-bb77-2b0b1d5e491f/index.m3u8", "-7.36181", "110.513724"},
            {"Simpang Tingkir (Jl. Tingkir Raya)", "https://restreamer.salatiga.go.id/8a141a15-6083-4001-b157-94bbfc87204b/index.m3u8", "-7.36222", "110.513686"},
            {"Simpang Tingkir (Jl. Cebongan Raya)", "https://restreamer.salatiga.go.id/b094c5d7-4ec5-40e9-afdd-60b5ab030454/index.m3u8", "-7.361807", "110.513624"},
        };
        List<Cam> l = new ArrayList<Cam>();
        for (String[] d : data) {
            l.add(new Cam(d[0], "Salatiga", "Diskominfo/Dishub Kota Salatiga — cctv.salatiga.go.id", d[1], "hlsweb", false)
                    .at(Double.parseDouble(d[2]), Double.parseDouble(d[3])));
        }
        return l;
    }

    /** Snapshot resmi Dishub Kota Magelang — cctv.magelangkota.go.id (riset 8 Des 2026). */
    public static List<Cam> magelang() {
        String[][] data = {
            {"Batas Kota", "https://dev.cctv.magelangkota.go.id/memfs/7df59214-0e5b-40df-b467-75a7857b0159.m3u8"},
            {"RSJ - Utara", "https://dev.cctv.magelangkota.go.id/memfs/67338104-0028-4720-9f47-110fd4c0e7a9.m3u8"},
            {"RSJ - Selatan", "https://dev.cctv.magelangkota.go.id/memfs/c73a535b-71d2-4ac3-b1ab-c92ca9d2adc9.m3u8"},
            {"SMA PENDOWO - TIMUR", "https://dev.cctv.magelangkota.go.id/memfs/0e575a53-cdc1-421c-9563-6fc3395abd10.m3u8"},
            {"Simpang Kupatan - Utara", "https://restreamer.magelangkota.go.id/memfs/49a06574-5ad6-40ba-aeb5-9a90917b75df.m3u8"},
            {"Simpang Kupatan - PTZ", "https://restreamer.magelangkota.go.id/memfs/152c9fa2-0b6b-463f-acef-641d0930a284.m3u8"},
            {"Simpang Kupatan - Barat", "https://restreamer.magelangkota.go.id/memfs/77b482bb-6ec7-4653-b12f-8b240079f797.m3u8"},
            {"Simpang Kupatan - Selatan", "https://restreamer.magelangkota.go.id/memfs/6d8b6828-593c-49dc-b4b7-55e5cd6b4859.m3u8"},
            {"Simpang Safari - PTZ", "https://restreamer.magelangkota.go.id/memfs/cc8fd6cf-0264-4fb3-beb8-79df7cdf26f1.m3u8"},
            {"Simpang Safari - Utara", "https://restreamer.magelangkota.go.id/memfs/1ea0f193-01c7-4d98-acad-54a769744260.m3u8"},
            {"Simpang Safari - Barat", "https://restreamer.magelangkota.go.id/memfs/5407478b-43a5-447b-b622-0eddad507718.m3u8"},
            {"Simpang Safari - Selatan", "https://restreamer.magelangkota.go.id/memfs/76677aa9-81ba-4c2d-88d7-fd693ac21410.m3u8"},
            {"Simpang Menowo - Utara", "https://restreamer.magelangkota.go.id/memfs/64293a4a-346e-4941-a716-4e80cc6136fe.m3u8"},
            {"Simpang Menowo - Timur", "https://restreamer.magelangkota.go.id/memfs/16b90739-0ff7-4450-9b32-1abe14cc58f4.m3u8"},
            {"Simpang Menowo - Selatan", "https://restreamer.magelangkota.go.id/memfs/7ea08807-0e56-4cac-a496-e844ad8b89d0.m3u8"},
            {"Simpang Kebonpolo", "https://restreamer.magelangkota.go.id/memfs/31d923e7-43c6-4527-9436-8c8331855f7b.m3u8"},
            {"Simpang Kodim - PTZ", "https://restreamer.magelangkota.go.id/memfs/648cd769-e6d6-4c08-866d-9e06464a2edf.m3u8"},
            {"Simpang Kodim - Utara", "https://restreamer.magelangkota.go.id/memfs/ba5c4749-ae17-45f3-aa5e-2a9fc4dd0e7a.m3u8"},
            {"Simpang Kodim - Barat", "https://restreamer.magelangkota.go.id/memfs/bcc1abd1-e6e8-4013-80f4-ad961f6765b6.m3u8"},
            {"PSC - Selatan", "https://dev.cctv.magelangkota.go.id/memfs/342540b3-545c-41a4-b3a2-624f7d824cdc.m3u8"},
            {"Simpang CPM - Utara", "https://restreamer.magelangkota.go.id/memfs/71ec2b63-dda2-4e2a-8e75-10bb1ab19a26.m3u8"},
            {"Simpang CPM - Timur", "https://restreamer.magelangkota.go.id/memfs/ab64e148-5be2-4965-ad99-09df5ac56dcb.m3u8"},
            {"Aloon - Aloon - Gardena", "https://dev.cctv.magelangkota.go.id/memfs/8fb93fb3-cf14-4d29-8ec5-6ae8d56419df.m3u8"},
            {"Alun Alun - Panggung", "https://dev.cctv.magelangkota.go.id/memfs/2cf96a42-3def-4d0e-b38d-973173d011b7.m3u8"},
            {"Simpang Cacaban - PTZ", "https://restreamer.magelangkota.go.id/memfs/bd65a54a-deaf-43d3-aa7a-849d3f5197fa.m3u8"},
            {"Simpang Cacaban - Timur", "https://restreamer.magelangkota.go.id/memfs/30e607e7-800c-47e3-bb1f-3769db522bc3.m3u8"},
            {"Simpang Cacaban - Selatan", "https://restreamer.magelangkota.go.id/memfs/e31fdc1f-feb2-4544-8e9b-693631ba1ba6.m3u8"},
            {"Simpang Cacaban - Barat", "https://restreamer.magelangkota.go.id/memfs/e87d2aad-61a2-464c-b49e-07734a664710.m3u8"},
            {"Simpang Sumbing - Utara", "https://restreamer.magelangkota.go.id/memfs/0c799e57-868d-484d-98e2-8cac5a6327f5.m3u8"},
            {"Simpang Sumbing - PTZ", "https://restreamer.magelangkota.go.id/memfs/b588be63-2ac1-4a65-90cc-ba0e1c2b5fa2.m3u8"},
            {"Simpang Sumbing - Barat", "https://restreamer.magelangkota.go.id/memfs/e7f9865d-8b62-4028-8c4f-9473a0a616df.m3u8"},
            {"Simpang Sumber Waras - Utara", "https://dev.cctv.magelangkota.go.id/memfs/115734d1-b3f5-42c4-b57c-0444bad14cb8.m3u8"},
            {"Simpang Rejowinangun - Utara", "https://restreamer.magelangkota.go.id/memfs/5794c388-cce2-447d-a743-557fbdd6344f.m3u8"},
            {"Simpang Rejowinangun - PTZ", "https://restreamer.magelangkota.go.id/memfs/780c797e-81ea-4283-b150-79989ab068ae.m3u8"},
            {"Simpang Rejowinangun - Barat", "https://restreamer.magelangkota.go.id/memfs/c087d79e-6d6a-4289-9029-f438edeff3f8.m3u8"},
            {"Simpang Rejowinangun - Timur", "https://restreamer.magelangkota.go.id/memfs/03cc5b14-207e-4408-a7be-334d3e93e441.m3u8"},
            {"Simpang Satpol - Timur- Utara", "https://dev.cctv.magelangkota.go.id/memfs/031a639e-1e4b-478c-af0c-70ccac058fa2.m3u8"},
            {"Simpang Satpol - Selatan", "https://dev.cctv.magelangkota.go.id/memfs/a1aa0214-9e0b-477c-8264-fdad75a0528d.m3u8"},
            {"Pusk Wates - Utara", "https://dev.cctv.magelangkota.go.id/memfs/540a5d5a-c3da-4a7d-a0f9-caaf156e34e0.m3u8"},
            {"Pusk Wates - Selatan", "https://dev.cctv.magelangkota.go.id/memfs/5b1e52a8-cb29-4f3c-8916-35b5d78962ef.m3u8"},
            {"Diknas - Timur", "https://dev.cctv.magelangkota.go.id/memfs/45d3c046-0895-44f6-8e3b-3992406f90e2.m3u8"},
            {"Dinsos - Selatan", "https://dev.cctv.magelangkota.go.id/memfs/e04df6dc-17d1-4a29-b1d2-0d7ba68f0a64.m3u8"},
            {"SMK Kristen 1 - Pertigaan", "https://dev.cctv.magelangkota.go.id/memfs/b8266d83-4c6c-418f-a161-84cd07aa0b31.m3u8"},
            {"Pertigaan BNI", "https://dev.cctv.magelangkota.go.id/memfs/da9c4d13-77a6-435b-a46c-ee1d457f8ac8.m3u8"},
            {"PSC - Utara", "https://dev.cctv.magelangkota.go.id/memfs/090e1664-df75-410d-a4ea-b0db0d334329.m3u8"},
        };
        List<Cam> l = new ArrayList<Cam>();
        for (String[] d : data) {
            l.add(new Cam(d[0], "Magelang", "Dishub Kota Magelang — cctv.magelangkota.go.id", d[1], "hls", false));
        }
        return l;
    }

    /** Snapshot resmi Dishub Kab. Banyumas — atcs.banyumaskab.go.id (riset 8 Des 2026). */
    public static List<Cam> banyumas() {
        String[][] data = {
            {"CCTV SIMPANG GOR SATRIA", "https://cctv.dev.banyumaskab.go.id/cctv_simpang_gor_satria/index.m3u8", "-7.416954691896427", "109.2447088251133"},
            {"CCTV SIMPANG KEBONDALEM", "https://cctv.dev.banyumaskab.go.id/cctv_simpang_kebondalem/index.m3u8", "-7.42322634982099", "109.2439569654511"},
            {"CCTV SIMPANG SUTOSUMAN", "https://cctv.dev.banyumaskab.go.id/cctv_simpang_sutosuman/index.m3u8", "-7.427811795416042", "109.2437074498403"},
            {"CCTV SIMPANG KALIBOGOR", "https://cctv.dev.banyumaskab.go.id/cctv_simpang_kalibogor/index.m3u8", "-7.422333058138737", "109.2127679053775"},
            {"CCTV SIMPANG PATRIOT", "https://cctv.dev.banyumaskab.go.id/cctv_simpang_patriot/index.m3u8", "-7.441045549889492", "109.2393924405626"},
            {"CCTV SIMPANG KARANG BAWANG", "https://cctv.dev.banyumaskab.go.id/cctv_simpang_karang_bawang/index.m3u8", "-7.438868558538745", "109.2489050514316"},
            {"CCTV SIMPANG GOR SATRIA SELATAN", "https://cctv.dev.banyumaskab.go.id/cctv_simpang_gor_satria_selatan/index.m3u8", "-7.416954691896427", "109.2447088251133"},
            {"CCTV SIMPANG KEBONDALEM BARAT", "https://cctv.dev.banyumaskab.go.id/cctv_simpang_kebondalem_barat/index.m3u8", "-7.42322634982099", "109.2439569654511"},
            {"CCTV SIMPANG KARANG BAWANG TIMUR", "https://cctv.dev.banyumaskab.go.id/cctv_simpang_karang_bawang_timur/index.m3u8", "-7.438868558538745", "109.2489050514316"},
            {"CCTV SIMPANG KARANG BAWANG BARAT", "https://cctv.dev.banyumaskab.go.id/cctv_simpang_karang_bawang_barat/index.m3u8", "-7.438868558538745", "109.2489050514316"},
            {"CCTV SIMPANG TANJUNG UTARA", "https://cctv.dev.banyumaskab.go.id/cctv_simpang_tanjung_utara/index.m3u8", "-7.438540856273267", "109.219957747101"},
            {"CCTV RUAS PATRIOT", "https://cctv.dev.banyumaskab.go.id/cctv_ruas_patriot/index.m3u8", "-7.440661164283963", "109.2407455668224"},
            {"CCTV RUAS TUGU ADIPURA", "https://cctv.dev.banyumaskab.go.id/cctv_ruas_tugu_adipura/index.m3u8", "-7.437586", "109.264338"},
            {"CCTV SIMPANG SAWANGAN", "https://cctv.dev.banyumaskab.go.id/cctv_simpang_sawangan/index.m3u8", "-7.424356", "109.226798"},
            {"CCTV SIMPANG MUSEUM-BRI", "https://cctv.dev.banyumaskab.go.id/cctv_simpang_museum_bri/index.m3u8", "-7.424148", "109.225818"},
            {"CCTV SIMPANG ALUN ALUN", "https://cctv.dev.banyumaskab.go.id/cctv_simpang_alun_alun/index.m3u8", "-7.424932", "109.229526"},
            {"CCTV SIMPANG KEBON DALEM TIMUR", "https://cctv.dev.banyumaskab.go.id/cctv_simpang_kebon_dalem_timur/index.m3u8", "-7.42322634982099", "109.2439569654511"},
            {"CCTV SIMPANG SUTORUMAN BARAT", "https://cctv.dev.banyumaskab.go.id/cctv_simpang_sutoruman_barat/index.m3u8", "-7.42322634982099", "109.2439569654511"},
            {"CCTV SIMPANG JL MASJID", "https://cctv.dev.banyumaskab.go.id/cctv_simpang_jl_masjid/index.m3u8", "-7.41979", "109.229801"},
            {"CCTV SIMPANG SANGKAL PUTUNG", "https://cctv.dev.banyumaskab.go.id/cctv_simpang_sangkal_putung/index.m3u8", "-7.457607", "109.28733"},
            {"CCTV SIMPANG SANGKAL PUTUNG TIMUR", "https://cctv.dev.banyumaskab.go.id/cctv_simpang_sangkal_putung_timur/index.m3u8", "-7.457607", "109.28733"},
            {"CCTV SIMPANG SOKARAJA", "https://cctv.dev.banyumaskab.go.id/cctv_simpang_sokaraja/index.m3u8", "-7.457541", "109.298955"},
            {"CCTV SIMPANG SOKARAJA SELATAN", "https://cctv.dev.banyumaskab.go.id/cctv_simpang_sokaraja_selatan/index.m3u8", "-7.457541", "109.298955"},
            {"CCTV SIMPANG SOKARAJA BARAT", "https://cctv.dev.banyumaskab.go.id/cctv_simpang_sokaraja_barat/index.m3u8", "-7.457541", "109.298955"},
            {"CCTV SIMPANG SOKARAJA SELATAN 2", "https://cctv.dev.banyumaskab.go.id/cctv_simpang_sokaraja_selatan_2/index.m3u8", "-7.457541", "109.298955"},
            {"CCTV SIMPANG SITUMPUR", "https://cctv.dev.banyumaskab.go.id/cctv_simpang_situmpur/index.m3u8", "-7.429136", "109.24372"},
            {"CCTV UNDERPASS", "https://cctv.dev.banyumaskab.go.id/cctv_underpass/index.m3u8", "-7.423766", "109.223471"},
            {"CCTV SIMPANG LINGGAMAS", "https://cctv.dev.banyumaskab.go.id/cctv_simpang_linggamas/index.m3u8", "-7.464169", "109.299249"},
            {"CCTV SIMPANG KALIBAGOR", "https://cctv.dev.banyumaskab.go.id/cctv_simpang_kalibagor/index.m3u8", "-7.474381", "109.300275"},
            {"CCTV SIMPANG KARANGLO", "https://cctv.dev.banyumaskab.go.id/cctv_simpang_karanglo/index.m3u8", "-7.399235", "109.112593"},
            {"CCTV SIMPANG AJIBARANG", "https://cctv.dev.banyumaskab.go.id/cctv_simpang_ajibarang/index.m3u8", "-7.408765", "109.080156"},
            {"CCTV SIMPANG SIMPANG PATRIOT", "https://cctv.dev.banyumaskab.go.id/cctv_simpang_simpang_patriot/index.m3u8", "-7.441045549889492", "109.2393924405626"},
        };
        List<Cam> l = new ArrayList<Cam>();
        for (String[] d : data) {
            l.add(new Cam(d[0], "Banyumas", "Dishub Kab. Banyumas — atcs.banyumaskab.go.id", d[1], "hls", false)
                    .at(Double.parseDouble(d[2]), Double.parseDouble(d[3])));
        }
        return l;
    }

    /** Snapshot resmi Pemkab Kudus — stream.kuduskab.go.id (Restreamer resmi) (riset 8 Des 2026). */
    public static List<Cam> kabKudus() {
        String[][] data = {
            {"Simpang Ngembal", "https://stream.kuduskab.go.id/memfs/4ecf5ed5-7597-48df-a005-2a5840a947da.m3u8"},
            {"Simpang Barongan", "https://stream.kuduskab.go.id/memfs/8fc79897-03d6-443a-b3e6-0471e283d570.m3u8"},
            {"Wisata-Colo", "https://stream.kuduskab.go.id/memfs/e80f877d-7099-4400-aed8-117b2b2a3d68.m3u8"},
            {"SPPG Singocandi", "https://stream.kuduskab.go.id/memfs/86f403fc-15d0-4568-b2cc-fdd8d7984283.m3u8"},
            {"Simpang Jember 2", "https://stream.kuduskab.go.id/memfs/844eca36-2c0e-4ffa-b207-9dca5e4ab8fe.m3u8"},
            {"simpang-Klenteng1", "https://stream.kuduskab.go.id/memfs/a6026e65-5fda-4ca6-863b-7d14939307a3.m3u8"},
            {"Simpang Krawang 2", "https://stream.kuduskab.go.id/memfs/8b93e41c-f2fc-4b28-a356-eb6775519349.m3u8"},
            {"Simpang Jetak", "https://stream.kuduskab.go.id/memfs/8d4f74b4-28e2-409c-9593-525c3d594bc4.m3u8"},
            {"Simpang Jati", "https://stream.kuduskab.go.id/memfs/e010b9a0-6ad2-456b-8a5e-6a217ea9d67e.m3u8"},
            {"SPPG Dersalam", "https://stream.kuduskab.go.id/memfs/32f200a8-9c57-4d9c-906f-86fb88986d39.m3u8"},
            {"SPPG Margorejo 01", "https://stream.kuduskab.go.id/memfs/707d656a-7fb3-4b82-85dc-956598ef8308.m3u8"},
            {"SPPG Kirig Mejobo", "https://stream.kuduskab.go.id/memfs/67670b26-c298-4296-a5ed-617f2db87e3c.m3u8"},
            {"simpang-pegadaian", "https://stream.kuduskab.go.id/memfs/f1766611-32e0-4357-ac6a-f732986fcd19.m3u8"},
            {"simpang-klenteng2", "https://stream.kuduskab.go.id/memfs/6ac764b9-0a08-4d95-8ea6-618cf0c7cb7a.m3u8"},
            {"Simpang DPRD Arah Kota", "https://stream.kuduskab.go.id/memfs/b2e6de86-4d67-4797-a6e8-7e57871d0a0a.m3u8"},
            {"Simpang Tanjung", "https://stream.kuduskab.go.id/memfs/4685afda-b1bc-42fb-9e53-af62eb1e0f49.m3u8"},
            {"Simpang DPRD Arah Sekwan", "https://stream.kuduskab.go.id/memfs/0472115e-fc3d-4d00-9f4e-8cf243d8180b.m3u8"},
            {"Simpang Jember 1", "https://stream.kuduskab.go.id/memfs/3a840b71-0834-4b7f-af12-79ce2288ddc9.m3u8"},
            {"SPPG Blimbing Kidul", "https://stream.kuduskab.go.id/memfs/4bd9eb3e-006b-49db-bedc-a07dd2d6e2a6.m3u8"},
            {"Dawe2", "https://stream.kuduskab.go.id/memfs/4e3a10aa-5a41-4398-8334-20c9cf1edd23.m3u8"},
            {"SPPG Kedungdowo 2", "https://stream.kuduskab.go.id/memfs/262a34c8-0589-4132-ba19-891e7a14e7bc.m3u8"},
            {"SPPG Kemala Bhayangkari 2 Polres Kudus", "https://stream.kuduskab.go.id/memfs/32bedd28-d54e-4661-8882-0a53ca399f28.m3u8"},
            {"Simpang Kencing", "https://stream.kuduskab.go.id/memfs/bfb7f870-8f7c-4ff3-9da2-def6114d37ff.m3u8"},
            {"Pentol PTZ", "https://stream.kuduskab.go.id/memfs/d4aac048-02f5-49c9-a600-5265f6a846af.m3u8"},
            {"Simpang-Jepang", "https://stream.kuduskab.go.id/memfs/41c7a35d-179c-4348-ab33-09194a2101bb.m3u8"},
            {"Simpang Panjang", "https://stream.kuduskab.go.id/memfs/b97c64c2-c9d2-4ecf-9eaf-ec8b01de63ba.m3u8"},
            {"SPPG Bae Gondangmanis 2", "https://stream.kuduskab.go.id/memfs/b6ecdbd6-4b2c-4fd1-a51e-45001402ea1a.m3u8"},
            {"Simpang-Jember", "https://stream.kuduskab.go.id/memfs/5981471c-5c9e-4869-9418-2096ba08b8fa.m3u8"},
            {"Tiket Colo Keluar", "https://stream.kuduskab.go.id/memfs/c768157b-59aa-4402-89af-6e530d11cc35.m3u8"},
            {"Simpang DPRD Arah Ploso", "https://stream.kuduskab.go.id/memfs/92afed5e-f79f-48dc-9796-35683ad02956.m3u8"},
            {"Simpang-Menara", "https://stream.kuduskab.go.id/memfs/547f59c2-2b57-4927-a09b-e3b0021dd589.m3u8"},
            {"SPPG Samirejo Dawe", "https://stream.kuduskab.go.id/memfs/3f4f5053-b7ec-42fa-ae48-a2934728689d.m3u8"},
            {"simpang-sempalan", "https://stream.kuduskab.go.id/memfs/c26dd885-07be-40a4-9b6c-358bf9fa6ab1.m3u8"},
            {"Penthol dari GOR", "https://stream.kuduskab.go.id/memfs/f165093d-3bdc-482b-8a7d-05498dfaab9e.m3u8"},
            {"Simpang Jember 5", "https://stream.kuduskab.go.id/memfs/502e7443-48d2-4eb4-af61-55d3b025237d.m3u8"},
            {"Simpang DPRD Arah Demak", "https://stream.kuduskab.go.id/memfs/57857535-c053-4469-b296-2d316b4bb2b4.m3u8"},
            {"Simpang Krawang 1", "https://stream.kuduskab.go.id/memfs/103e4939-1aee-48b3-bc05-d87f75d0a731.m3u8"},
            {"Penthol dari Rendeng", "https://stream.kuduskab.go.id/memfs/7bcb07f0-68c6-438d-bcaf-2017e48147b8.m3u8"},
            {"Simpang Jember 4", "https://stream.kuduskab.go.id/memfs/da410e35-be37-41f6-8c91-47416f158e9c.m3u8"},
            {"SPPG Dawe Tergo", "https://stream.kuduskab.go.id/memfs/c5100243-e434-476e-ac6a-d49c5d00ab47.m3u8"},
            {"Tiket Masuk Colo", "https://stream.kuduskab.go.id/memfs/5c2d54ac-de10-4420-924c-d3b927599113.m3u8"},
            {"Terminal-Bakalan", "https://stream.kuduskab.go.id/memfs/b1bfef7b-4ac5-49a5-b2fc-928a2bcf5fbd.m3u8"},
            {"SPPG Getas Pejaten (Polres 3)", "https://stream.kuduskab.go.id/memfs/d7ce1337-5131-43a1-bf06-5535259db1c7.m3u8"},
            {"Sppg kudus jekulo honggosoco", "https://stream.kuduskab.go.id/memfs/7b493855-e692-4040-8e1d-89a0fde151f7.m3u8"},
            {"SPPG Bae Gondangmanis", "https://stream.kuduskab.go.id/memfs/b107e246-9adc-4d1a-b2b0-eb4624b502d7.m3u8"},
            {"Dawe1", "https://stream.kuduskab.go.id/memfs/908c5b34-ff8f-4dd2-9f6b-1ea0dca0cba1.m3u8"},
            {"Pentol dari Kota", "https://stream.kuduskab.go.id/memfs/e997882d-1a7d-43a6-ae87-93b07e469777.m3u8"},
            {"SPPG Papringan 01", "https://stream.kuduskab.go.id/memfs/a6e0dfcf-cb12-4ffa-85eb-ce394a954604.m3u8"},
            {"Penthol dari Pati", "https://stream.kuduskab.go.id/memfs/b684c726-eaf3-45c2-9495-a789694ff33c.m3u8"},
            {"Alun-alun", "https://stream.kuduskab.go.id/memfs/a5250e0e-1227-4afa-bf03-66a28eb9fa21.m3u8"},
            {"Simpang DPRD", "https://stream.kuduskab.go.id/memfs/c14c2097-e42d-4a67-b135-85a33c4e9cec.m3u8"},
            {"Simpang-Matahari", "https://stream.kuduskab.go.id/memfs/a89d331c-ed5e-483f-b9f3-dc324e48d359.m3u8"},
            {"Simpang Jember 3", "https://stream.kuduskab.go.id/memfs/005e9fe9-241a-48d2-be99-69ef0a0c8c5b.m3u8"},
            {"Simpang DPRD PTZ", "https://stream.kuduskab.go.id/memfs/1807453f-3d1c-47d8-8f31-158032482938.m3u8"},
            {"Simpang Johar", "https://stream.kuduskab.go.id/memfs/865bbc05-d698-45dc-8f8b-ee38b11855d8.m3u8"},
            {"Simpang Prima", "https://stream.kuduskab.go.id/memfs/e424b907-6835-4ed2-a7e6-06b988705b09.m3u8"},
            {"Simpang Ngembal", "https://stream.kuduskab.go.id/memfs/4ecf5ed5-7597-48df-a005-2a5840a947da.m3u8"},
            {"Simpang Barongan", "https://stream.kuduskab.go.id/memfs/8fc79897-03d6-443a-b3e6-0471e283d570.m3u8"},
            {"Wisata-Colo", "https://stream.kuduskab.go.id/memfs/e80f877d-7099-4400-aed8-117b2b2a3d68.m3u8"},
            {"SPPG Singocandi", "https://stream.kuduskab.go.id/memfs/86f403fc-15d0-4568-b2cc-fdd8d7984283.m3u8"},
            {"Simpang Jember 2", "https://stream.kuduskab.go.id/memfs/844eca36-2c0e-4ffa-b207-9dca5e4ab8fe.m3u8"},
            {"simpang-Klenteng1", "https://stream.kuduskab.go.id/memfs/a6026e65-5fda-4ca6-863b-7d14939307a3.m3u8"},
            {"Simpang Krawang 2", "https://stream.kuduskab.go.id/memfs/8b93e41c-f2fc-4b28-a356-eb6775519349.m3u8"},
            {"Simpang Jetak", "https://stream.kuduskab.go.id/memfs/8d4f74b4-28e2-409c-9593-525c3d594bc4.m3u8"},
            {"Simpang Jati", "https://stream.kuduskab.go.id/memfs/e010b9a0-6ad2-456b-8a5e-6a217ea9d67e.m3u8"},
            {"SPPG Dersalam", "https://stream.kuduskab.go.id/memfs/32f200a8-9c57-4d9c-906f-86fb88986d39.m3u8"},
            {"SPPG Margorejo 01", "https://stream.kuduskab.go.id/memfs/707d656a-7fb3-4b82-85dc-956598ef8308.m3u8"},
            {"SPPG Kirig Mejobo", "https://stream.kuduskab.go.id/memfs/67670b26-c298-4296-a5ed-617f2db87e3c.m3u8"},
            {"simpang-pegadaian", "https://stream.kuduskab.go.id/memfs/f1766611-32e0-4357-ac6a-f732986fcd19.m3u8"},
            {"simpang-klenteng2", "https://stream.kuduskab.go.id/memfs/6ac764b9-0a08-4d95-8ea6-618cf0c7cb7a.m3u8"},
            {"Simpang DPRD Arah Kota", "https://stream.kuduskab.go.id/memfs/b2e6de86-4d67-4797-a6e8-7e57871d0a0a.m3u8"},
            {"Simpang Tanjung", "https://stream.kuduskab.go.id/memfs/4685afda-b1bc-42fb-9e53-af62eb1e0f49.m3u8"},
            {"Simpang DPRD Arah Sekwan", "https://stream.kuduskab.go.id/memfs/0472115e-fc3d-4d00-9f4e-8cf243d8180b.m3u8"},
            {"Simpang Jember 1", "https://stream.kuduskab.go.id/memfs/3a840b71-0834-4b7f-af12-79ce2288ddc9.m3u8"},
            {"SPPG Blimbing Kidul", "https://stream.kuduskab.go.id/memfs/4bd9eb3e-006b-49db-bedc-a07dd2d6e2a6.m3u8"},
            {"Dawe2", "https://stream.kuduskab.go.id/memfs/4e3a10aa-5a41-4398-8334-20c9cf1edd23.m3u8"},
            {"SPPG Kedungdowo 2", "https://stream.kuduskab.go.id/memfs/262a34c8-0589-4132-ba19-891e7a14e7bc.m3u8"},
            {"SPPG Kemala Bhayangkari 2 Polres Kudus", "https://stream.kuduskab.go.id/memfs/32bedd28-d54e-4661-8882-0a53ca399f28.m3u8"},
            {"Simpang Kencing", "https://stream.kuduskab.go.id/memfs/bfb7f870-8f7c-4ff3-9da2-def6114d37ff.m3u8"},
            {"Pentol PTZ", "https://stream.kuduskab.go.id/memfs/d4aac048-02f5-49c9-a600-5265f6a846af.m3u8"},
            {"Simpang-Jepang", "https://stream.kuduskab.go.id/memfs/41c7a35d-179c-4348-ab33-09194a2101bb.m3u8"},
            {"Simpang Panjang", "https://stream.kuduskab.go.id/memfs/b97c64c2-c9d2-4ecf-9eaf-ec8b01de63ba.m3u8"},
            {"SPPG Bae Gondangmanis 2", "https://stream.kuduskab.go.id/memfs/b6ecdbd6-4b2c-4fd1-a51e-45001402ea1a.m3u8"},
            {"Simpang-Jember", "https://stream.kuduskab.go.id/memfs/5981471c-5c9e-4869-9418-2096ba08b8fa.m3u8"},
            {"Tiket Colo Keluar", "https://stream.kuduskab.go.id/memfs/c768157b-59aa-4402-89af-6e530d11cc35.m3u8"},
            {"Simpang DPRD Arah Ploso", "https://stream.kuduskab.go.id/memfs/92afed5e-f79f-48dc-9796-35683ad02956.m3u8"},
            {"Simpang-Menara", "https://stream.kuduskab.go.id/memfs/547f59c2-2b57-4927-a09b-e3b0021dd589.m3u8"},
            {"SPPG Samirejo Dawe", "https://stream.kuduskab.go.id/memfs/3f4f5053-b7ec-42fa-ae48-a2934728689d.m3u8"},
            {"simpang-sempalan", "https://stream.kuduskab.go.id/memfs/c26dd885-07be-40a4-9b6c-358bf9fa6ab1.m3u8"},
            {"Penthol dari GOR", "https://stream.kuduskab.go.id/memfs/f165093d-3bdc-482b-8a7d-05498dfaab9e.m3u8"},
            {"Simpang Jember 5", "https://stream.kuduskab.go.id/memfs/502e7443-48d2-4eb4-af61-55d3b025237d.m3u8"},
            {"Simpang DPRD Arah Demak", "https://stream.kuduskab.go.id/memfs/57857535-c053-4469-b296-2d316b4bb2b4.m3u8"},
            {"Simpang Krawang 1", "https://stream.kuduskab.go.id/memfs/103e4939-1aee-48b3-bc05-d87f75d0a731.m3u8"},
            {"Penthol dari Rendeng", "https://stream.kuduskab.go.id/memfs/7bcb07f0-68c6-438d-bcaf-2017e48147b8.m3u8"},
            {"Simpang Jember 4", "https://stream.kuduskab.go.id/memfs/da410e35-be37-41f6-8c91-47416f158e9c.m3u8"},
            {"SPPG Dawe Tergo", "https://stream.kuduskab.go.id/memfs/c5100243-e434-476e-ac6a-d49c5d00ab47.m3u8"},
            {"Tiket Masuk Colo", "https://stream.kuduskab.go.id/memfs/5c2d54ac-de10-4420-924c-d3b927599113.m3u8"},
            {"Terminal-Bakalan", "https://stream.kuduskab.go.id/memfs/b1bfef7b-4ac5-49a5-b2fc-928a2bcf5fbd.m3u8"},
            {"SPPG Getas Pejaten (Polres 3)", "https://stream.kuduskab.go.id/memfs/d7ce1337-5131-43a1-bf06-5535259db1c7.m3u8"},
            {"Sppg kudus jekulo honggosoco", "https://stream.kuduskab.go.id/memfs/7b493855-e692-4040-8e1d-89a0fde151f7.m3u8"},
            {"SPPG Bae Gondangmanis", "https://stream.kuduskab.go.id/memfs/b107e246-9adc-4d1a-b2b0-eb4624b502d7.m3u8"},
            {"Dawe1", "https://stream.kuduskab.go.id/memfs/908c5b34-ff8f-4dd2-9f6b-1ea0dca0cba1.m3u8"},
            {"Pentol dari Kota", "https://stream.kuduskab.go.id/memfs/e997882d-1a7d-43a6-ae87-93b07e469777.m3u8"},
            {"SPPG Papringan 01", "https://stream.kuduskab.go.id/memfs/a6e0dfcf-cb12-4ffa-85eb-ce394a954604.m3u8"},
            {"Penthol dari Pati", "https://stream.kuduskab.go.id/memfs/b684c726-eaf3-45c2-9495-a789694ff33c.m3u8"},
            {"Alun-alun", "https://stream.kuduskab.go.id/memfs/a5250e0e-1227-4afa-bf03-66a28eb9fa21.m3u8"},
            {"Simpang DPRD", "https://stream.kuduskab.go.id/memfs/c14c2097-e42d-4a67-b135-85a33c4e9cec.m3u8"},
            {"Simpang-Matahari", "https://stream.kuduskab.go.id/memfs/a89d331c-ed5e-483f-b9f3-dc324e48d359.m3u8"},
            {"Simpang Jember 3", "https://stream.kuduskab.go.id/memfs/005e9fe9-241a-48d2-be99-69ef0a0c8c5b.m3u8"},
            {"Simpang DPRD PTZ", "https://stream.kuduskab.go.id/memfs/1807453f-3d1c-47d8-8f31-158032482938.m3u8"},
            {"Simpang Johar", "https://stream.kuduskab.go.id/memfs/865bbc05-d698-45dc-8f8b-ee38b11855d8.m3u8"},
            {"Simpang Prima", "https://stream.kuduskab.go.id/memfs/e424b907-6835-4ed2-a7e6-06b988705b09.m3u8"},
        };
        List<Cam> l = new ArrayList<Cam>();
        for (String[] d : data) {
            l.add(new Cam(d[0], "Kab. Kudus", "Pemkab Kudus — stream.kuduskab.go.id (Restreamer resmi)", d[1], "hls", false));
        }
        return l;
    }

    /** Snapshot resmi Diskominfo Kab. Jepara — samudra.jepara.go.id/cctv (riset 8 Des 2026). */
    public static List<Cam> kabJepara() {
        String[][] data = {
            {"Alun-alun 2", "https://cctv-jepara.lifemedia.id/live/alunalun2logo.m3u8"},
            {"Alun-alun 2 (Barat)", "https://cctv-jepara.lifemedia.id/live/alunalun2barulogo.m3u8"},
            {"Jalan A.R. Hakim", "https://cctv-jepara.lifemedia.id/live/depandisparbudlogo.m3u8"},
            {"Jalan HOS Cokroaminoto 2", "https://cctv-jepara.lifemedia.id/live/depaninspektoratlogo.m3u8"},
            {"Jalan Pemuda 2", "https://cctv-jepara.lifemedia.id/live/depankfclogo.m3u8"},
            {"Jalan Pemuda 3", "https://cctv-jepara.lifemedia.id/live/disperindaglogo.m3u8"},
            {"Jalan Shima 2", "https://cctv-jepara.lifemedia.id/live/depanpertigaanmulyoharjologo.m3u8"},
            {"Jalan Soekarno-Hatta", "https://cctv-jepara.lifemedia.id/live/pertigaanpekenglogo.m3u8"},
            {"Jl. Ahmad Yani", "https://cctv-jepara.lifemedia.id/live/depanpasarpengkollogo.m3u8"},
            {"Masjid Agung", "https://cctv-jepara.lifemedia.id/live/depanmpplogo.m3u8"},
            {"Masjid Agung 2", "https://cctv-jepara.lifemedia.id/live/masjidagunglogo.m3u8"},
            {"Perempatan SCJ Kali Wiso", "https://cctv-jepara.lifemedia.id/live/scjkaliwisologo.m3u8"},
            {"Perempatan SCJ Kali Wiso 2", "https://cctv-jepara.lifemedia.id/live/scjkaliwiso2logo.m3u8"},
            {"Perempatan Tugu PKK", "https://cctv-jepara.lifemedia.id/live/tugupkklogo.m3u8"},
            {"RBRA 1", "https://cctv-jepara.lifemedia.id/live/rbra1logo.m3u8"},
            {"RBRA 2", "https://cctv-jepara.lifemedia.id/live/rbra2logo.m3u8"},
            {"RBRA 3", "https://cctv-jepara.lifemedia.id/live/rbra3logo.m3u8"},
            {"RBRA 4", "https://cctv-jepara.lifemedia.id/live/rbra4logo.m3u8"},
            {"RBRA 5", "https://cctv-jepara.lifemedia.id/live/rbra5logo.m3u8"},
            {"Simpang DPRD", "https://cctv-jepara.lifemedia.id/live/simpangdprdlogo.m3u8"},
            {"Simpang Taman Kerang", "https://cctv-jepara.lifemedia.id/live/simpangtamankeranglogo.m3u8"},
            {"Stadion Kamal Junaidi (Gate)", "https://cctv-jepara.lifemedia.id/live/kamaljunaidilogo.m3u8"},
            {"Jalan Shima", "https://cctv-jepara.lifemedia.id/live/depansdmulyoharjologo.m3u8"},
        };
        List<Cam> l = new ArrayList<Cam>();
        for (String[] d : data) {
            l.add(new Cam(d[0], "Kab. Jepara", "Diskominfo Kab. Jepara — samudra.jepara.go.id/cctv", d[1], "hls", false));
        }
        return l;
    }

    /** Snapshot resmi Dishub Kota Kediri — Live Streaming ATCS (dishub.kedirikota.go.id) (riset 8 Des 2026). */
    public static List<Cam> kediri() {
        String[][] data = {
            {"A Yani Selatan", "https://pplterpadu.kedirikota.go.id:8888/a_yani_selatan/index.m3u8"},
            {"A Yani Utara", "https://pplterpadu.kedirikota.go.id:8888/a_yani_utara/index.m3u8"},
            {"Alun Alun", "https://pplterpadu.kedirikota.go.id:8888/alun_alun/index.m3u8"},
            {"Bandar Ngalim", "https://pplterpadu.kedirikota.go.id:8888/bandar_ngalim/index.m3u8"},
            {"Baruna", "https://pplterpadu.kedirikota.go.id:8888/baruna/index.m3u8"},
            {"Dandangan", "https://pplterpadu.kedirikota.go.id:8888/dandangan/index.m3u8"},
            {"Iskandar Muda", "https://pplterpadu.kedirikota.go.id:8888/iskandar_muda/index.m3u8"},
            {"Jetis", "https://pplterpadu.kedirikota.go.id:8888/jetis/index.m3u8"},
            {"Kawi", "https://pplterpadu.kedirikota.go.id:8888/kawi/index.m3u8"},
            {"Mrican", "https://pplterpadu.kedirikota.go.id:8888/mrican/index.m3u8"},
            {"Muning", "https://pplterpadu.kedirikota.go.id:8888/muning/index.m3u8"},
            {"Nabatiasa", "https://pplterpadu.kedirikota.go.id:8888/nabatiasa/index.m3u8"},
            {"Semampir", "https://pplterpadu.kedirikota.go.id:8888/semampir/index.m3u8"},
            {"Sukorame", "https://pplterpadu.kedirikota.go.id:8888/sukorame/index.m3u8"},
            {"Tamanan", "https://pplterpadu.kedirikota.go.id:8888/tamanan/index.m3u8"},
            {"Tosaren", "https://pplterpadu.kedirikota.go.id:8888/tosaren/index.m3u8"},
            {"Water Torn", "https://pplterpadu.kedirikota.go.id:8888/water_torn/index.m3u8"},
        };
        List<Cam> l = new ArrayList<Cam>();
        for (String[] d : data) {
            l.add(new Cam(d[0], "Kediri", "Dishub Kota Kediri — Live Streaming ATCS (dishub.kedirikota.go.id)", d[1], "hls", false));
        }
        return l;
    }

    /** Snapshot resmi Dishub Kota Surakarta — Pantaulin Surakarta (ccroom-dishub.surakarta.go.id) (riset 8 Des 2026). */
    public static List<Cam> solo() {
        String[][] data = {
            {"Agas", "https://surakarta.atcsindonesia.info:8086/camera/Agas.flv"},
            {"Balaikota", "https://surakarta.atcsindonesia.info:8086/camera/BalaiKota.flv"},
            {"Balapan", "https://surakarta.atcsindonesia.info:8086/camera/Balapan01.flv"},
            {"Banjarsari", "https://surakarta.atcsindonesia.info:8086/camera/Banjarsari.flv"},
            {"Baron", "https://surakarta.atcsindonesia.info:8086/camera/Baron.flv"},
            {"Baturono", "https://surakarta.atcsindonesia.info:8086/camera/BatuRono.flv"},
            {"Bawah Flyover Purwosari", "https://surakarta.atcsindonesia.info:8086/camera/BawahFlyoverPurwosari.flv"},
            {"Bundaran Baron", "https://surakarta.atcsindonesia.info:8086/camera/BundaranBaron.flv"},
            {"Bundaran Gladag", "https://surakarta.atcsindonesia.info:8086/camera/Gladag.flv"},
            {"Bundaran Joglo", "https://surakarta.atcsindonesia.info:8086/camera/PalangJoglo.flv"},
            {"Bundaran Tipes", "https://surakarta.atcsindonesia.info:8086/camera/BundaranTipes.flv"},
            {"Cengklik", "https://surakarta.atcsindonesia.info:8086/camera/Cengklik.flv"},
            {"Dawung Selatan", "https://surakarta.atcsindonesia.info:8086/camera/DawungSelatan.flv"},
            {"DPRD", "https://surakarta.atcsindonesia.info:8086/camera/DPRD.flv"},
            {"Fajar Indah", "https://surakarta.atcsindonesia.info:8086/camera/FajarIndah.flv"},
            {"Farokah", "https://surakarta.atcsindonesia.info:8086/camera/Farokah.flv"},
            {"Flyover Purwosari", "https://surakarta.atcsindonesia.info:8086/camera/FlyoverTimur.flv"},
            {"Gading", "https://surakarta.atcsindonesia.info:8086/camera/Gading.flv"},
            {"Gemblegan", "https://surakarta.atcsindonesia.info:8086/camera/Gemblegan.flv"},
            {"Gendengan", "https://surakarta.atcsindonesia.info:8086/camera/Gendengan01.flv"},
            {"Genengan", "https://surakarta.atcsindonesia.info:8086/camera/Genengan.flv"},
            {"Gilingan", "https://surakarta.atcsindonesia.info:8086/camera/Gilingan01.flv"},
            {"Girimulyo", "https://surakarta.atcsindonesia.info:8086/camera/GiriMulyo01.flv"},
            {"Jembatan Mojo", "https://surakarta.atcsindonesia.info:8086/camera/JembatanMojo.flv"},
            {"Jembatan Tirtonadi", "https://surakarta.atcsindonesia.info:8086/camera/JembatanTirtonadi.flv"},
            {"Jongke", "https://surakarta.atcsindonesia.info:8086/camera/Jongke.flv"},
            {"Juanda", "https://surakarta.atcsindonesia.info:8086/camera/Juanda.flv"},
            {"Jurug", "https://surakarta.atcsindonesia.info:8086/camera/Jurug.flv"},
            {"Jurug Timur Fix", "https://surakarta.atcsindonesia.info:8086/camera/JurugTimur.flv"},
            {"Kabangan", "https://surakarta.atcsindonesia.info:8086/camera/Kabangan.flv"},
            {"Kandang Sapi", "https://surakarta.atcsindonesia.info:8086/camera/KandangSapi.flv"},
            {"Kawatan", "https://surakarta.atcsindonesia.info:8086/camera/Kawatan.flv"},
            {"Kelurahan Sumber", "https://surakarta.atcsindonesia.info:8086/camera/KelurahanSumber01.flv"},
            {"Kerten", "https://surakarta.atcsindonesia.info:8086/camera/Kerten.flv"},
            {"Ketandan", "https://surakarta.atcsindonesia.info:8086/camera/Ketandan.flv"},
            {"Kleco", "https://surakarta.atcsindonesia.info:8086/camera/Kleco.flv"},
            {"Klodran", "https://surakarta.atcsindonesia.info:8086/camera/Klodran.flv"},
            {"Komplang", "https://surakarta.atcsindonesia.info:8086/camera/Komplang01.flv"},
            {"Lebak", "https://surakarta.atcsindonesia.info:8086/camera/MijipinilihanLor.flv"},
            {"Loji Gandrung", "https://surakarta.atcsindonesia.info:8086/camera/LojiGandrung.flv"},
            {"Mako Brimob", "https://surakarta.atcsindonesia.info:8086/camera/Brimob01.flv"},
            {"Makutho", "https://surakarta.atcsindonesia.info:8086/camera/Makutho.flv"},
            {"Masjid Agung", "https://surakarta.atcsindonesia.info:8086/camera/MasjidAgung.flv"},
            {"Mipitan", "https://surakarta.atcsindonesia.info:8086/camera/Mipitan.flv"},
            {"Mlipahan", "https://surakarta.atcsindonesia.info:8086/camera/Mlipahan.flv"},
            {"Mojosongo", "https://surakarta.atcsindonesia.info:8086/camera/Mojosongo.flv"},
            {"Mujahidin", "https://surakarta.atcsindonesia.info:8086/camera/Mujahidin.flv"},
            {"Ngapeman", "https://surakarta.atcsindonesia.info:8086/camera/Ngapeman01.flv"},
            {"Ngemplak", "https://surakarta.atcsindonesia.info:8086/camera/Ngemplak.flv"},
            {"Ngemplak Barat", "https://surakarta.atcsindonesia.info:8086/camera/NgemplakBarat.flv"},
            {"Ngemplak Selatan", "https://surakarta.atcsindonesia.info:8086/camera/NgemplakSelatan.flv"},
            {"Ngemplak Timur", "https://surakarta.atcsindonesia.info:8086/camera/NgemplakTimur.flv"},
            {"Ngemplak Utara", "https://surakarta.atcsindonesia.info:8086/camera/NgemplakUtara.flv"},
            {"Nonongan", "https://surakarta.atcsindonesia.info:8086/camera/NononganWide.flv"},
            {"Overpass Manahan", "https://surakarta.atcsindonesia.info:8086/camera/OverpassManahan.flv"},
            {"Pajang", "https://surakarta.atcsindonesia.info:8086/camera/Pajang.flv"},
            {"Panggung", "https://surakarta.atcsindonesia.info:8086/camera/Panggung.flv"},
            {"Pasar Beling", "https://surakarta.atcsindonesia.info:8086/camera/PasarBeling.flv"},
            {"Pasar Gede", "https://surakarta.atcsindonesia.info:8086/camera/PasarGede.flv"},
            {"Pasar Kembang", "https://surakarta.atcsindonesia.info:8086/camera/PasarKembang.flv"},
            {"Pasar Klewer", "https://surakarta.atcsindonesia.info:8086/camera/PasarKlewer.flv"},
            {"Pasar Kliwon", "https://surakarta.atcsindonesia.info:8086/camera/PasarkKliwon.flv"},
            {"Pasar Legi", "https://surakarta.atcsindonesia.info:8086/camera/PasarLegi.flv"},
            {"Pasar Nongko", "https://surakarta.atcsindonesia.info:8086/camera/PasarNongko.flv"},
            {"Pasar Nusukan", "https://surakarta.atcsindonesia.info:8086/camera/PasarNusukan.flv"},
            {"Pasar Pon", "https://surakarta.atcsindonesia.info:8086/camera/PasarPon01.flv"},
            {"Pengadilan Sriwedari", "https://surakarta.atcsindonesia.info:8086/camera/PengadilanSriwedari.flv"},
            {"Pgs", "https://surakarta.atcsindonesia.info:8086/camera/PGS.flv"},
            {"Pucangsawit", "https://surakarta.atcsindonesia.info:8086/camera/GedungSerbagunaPucangsawit.flv"},
            {"Purwosari", "https://surakarta.atcsindonesia.info:8086/camera/Purwosari.flv"},
            {"Rahayu", "https://surakarta.atcsindonesia.info:8086/camera/Rahayu01.flv"},
            {"Ramayana", "https://surakarta.atcsindonesia.info:8086/camera/Ramayana.flv"},
            {"Ringroad", "https://surakarta.atcsindonesia.info:8086/camera/RingRoad.flv"},
            {"Sangkrah", "https://surakarta.atcsindonesia.info:8086/camera/Sangkrah.flv"},
            {"Sate Sumber", "https://surakarta.atcsindonesia.info:8086/camera/SateSumber01.flv"},
            {"Sekarpace", "https://surakarta.atcsindonesia.info:8086/camera/Sekarpace.flv"},
            {"Sekip", "https://surakarta.atcsindonesia.info:8086/camera/Sekip.flv"},
            {"Semanggi", "https://surakarta.atcsindonesia.info:8086/camera/Semanggi.flv"},
            {"Sholikin", "https://surakarta.atcsindonesia.info:8086/camera/Sholikin01.flv"},
            {"Singosaren", "https://surakarta.atcsindonesia.info:8086/camera/Singosaren.flv"},
            {"Spbu Pucangsawit", "https://surakarta.atcsindonesia.info:8086/camera/SPBUPucangsawit.flv"},
            {"Sraten", "https://surakarta.atcsindonesia.info:8086/camera/Sraten.flv"},
            {"Sriwedari", "https://surakarta.atcsindonesia.info:8086/camera/Sriwedari01.flv"},
            {"Sudirman", "https://surakarta.atcsindonesia.info:8086/camera/Sudirman.flv"},
            {"Timuran", "https://surakarta.atcsindonesia.info:8086/camera/Timuran.flv"},
            {"Tipes", "https://surakarta.atcsindonesia.info:8086/camera/Tipes.flv"},
            {"Tirtonadi", "https://surakarta.atcsindonesia.info:8086/camera/Tirtonadi01.flv"},
            {"Tugu Cembengan", "https://surakarta.atcsindonesia.info:8086/camera/Cembengan.flv"},
            {"Tugu Wisnu", "https://surakarta.atcsindonesia.info:8086/camera/TuguWisnu01.flv"},
            {"UNS", "https://surakarta.atcsindonesia.info:8086/camera/UNS.flv"},
            {"UNS Barat Fix", "https://surakarta.atcsindonesia.info:8086/camera/UNSBarat.flv"},
            {"UNS Timur Fix", "https://surakarta.atcsindonesia.info:8086/camera/UNSTimur.flv"},
            {"Ursulin", "https://surakarta.atcsindonesia.info:8086/camera/Ursulin.flv"},
            {"Warung Pelem", "https://surakarta.atcsindonesia.info:8086/camera/WarungPelem.flv"},
            {"Widuran", "https://surakarta.atcsindonesia.info:8086/camera/Widuran.flv"},
            {"Warung Pelem Panoramic", "https://surakarta.atcsindonesia.info:8086/camera/WarungPelemWide.flv"},
            {"DPRD Panoramic", "https://surakarta.atcsindonesia.info:8086/camera/DPRDWide.flv"},
            {"Fajar Indah Panoramic", "https://surakarta.atcsindonesia.info:8086/camera/FajarIndahWide.flv"},
            {"Girimulyo Panoramic", "https://surakarta.atcsindonesia.info:8086/camera/GiriMulyoWide.flv"},
        };
        List<Cam> l = new ArrayList<Cam>();
        for (String[] d : data) {
            l.add(new Cam(d[0], "Solo", "Dishub Kota Surakarta — Pantaulin Surakarta (ccroom-dishub.surakarta.go.id)", d[1], "hlsweb", false));
        }
        return l;
    }

    /** Snapshot resmi Dishub Kota Pontianak (YouTube resmi) (riset 8 Des 2026). */
    public static List<Cam> pontianak() {
        String[][] data = {
            {"Simpang Tanjung Raya", "https://www.youtube.com/embed/yx_v8tBjTkM"},
            {"Bundaran Kota Baru Depan SPBU", "https://www.youtube.com/embed/VsTBboCV6Po"},
            {"Simpang Patimura", "https://www.youtube.com/embed/JkmQMsXiMEs"},
            {"Parit Besar", "https://www.youtube.com/embed/MxlqkY5SVeU"},
        };
        List<Cam> l = new ArrayList<Cam>();
        for (String[] d : data) {
            l.add(new Cam(d[0], "Pontianak", "Dishub Kota Pontianak (YouTube resmi)", d[1], "web", false));
        }
        return l;
    }

    /** Snapshot resmi Diskominfosandi Kabupaten Barito Utara (portal cctv.baritoutarakab.go.id, sistem restreamer/BSW) (riset 8 Des 2026). */
    public static List<Cam> baritoUtara() {
        String[][] data = {
            {"WFC", "https://cctv.baritoutarakab.go.id/memfs/8ff63c8a-7538-4bb5-967a-0cbfd41ddd4f.m3u8"},
            {"B.BUAH ARAH B.BUP", "https://cctv.baritoutarakab.go.id/memfs/f34b13e1-9787-4309-9429-f8be1a7fa1fc.m3u8"},
            {"WATER LEVEL MONITORING", "https://cctv.baritoutarakab.go.id/memfs/ce1f255b-8508-41ee-a4ce-d82aefef0ae4.m3u8"},
            {"P3 INSANI", "https://cctv.baritoutarakab.go.id/memfs/775f2ddd-6df8-4e03-a2de-64cee861d5e2.m3u8"},
        };
        List<Cam> l = new ArrayList<Cam>();
        for (String[] d : data) {
            l.add(new Cam(d[0], "Barito Utara", "Diskominfosandi Kabupaten Barito Utara (portal cctv.baritoutarakab.go.id, sistem restreamer/BSW)", d[1], "hls", false));
        }
        return l;
    }

    /** Snapshot resmi Diskominfo Kabupaten Gowa — CCTV DISKOMINFO GOWA (paccini.gowakab.go.id) (riset 8 Des 2026). */
    public static List<Cam> gowa() {
        String[][] data = {
            {"Pintu keluar", "https://paccini.gowakab.go.id/stream/7f40dfe47c/index.m3u8", "-5.200821450842274", "119.45243999361996"},
            {"Pintu Masuk", "https://paccini.gowakab.go.id/stream/0f6f2617f2/index.m3u8", "-5.199980032792694", "119.45305824279788"},
        };
        List<Cam> l = new ArrayList<Cam>();
        for (String[] d : data) {
            l.add(new Cam(d[0], "Gowa", "Diskominfo Kabupaten Gowa — CCTV DISKOMINFO GOWA (paccini.gowakab.go.id)", d[1], "hls", false)
                    .at(Double.parseDouble(d[2]), Double.parseDouble(d[3])));
        }
        return l;
    }

    /** Snapshot resmi Pemkab Jembrana — api-cctv.jembranakab.go.id (riset 8 Des 2026). */
    public static List<Cam> jembrana() {
        String[][] data = {
            {"Perempatan Sudirman", "https://api-cctv.jembranakab.go.id/api/stream.m3u8?src=jembrana-1", "-8.358275", "114.635666"},
            {"Terminal Kargo", "https://api-cctv.jembranakab.go.id/api/stream.m3u8?src=jembrana-2", "-8.353569", "114.6044"},
        };
        List<Cam> l = new ArrayList<Cam>();
        for (String[] d : data) {
            l.add(new Cam(d[0], "Jembrana", "Pemkab Jembrana — api-cctv.jembranakab.go.id", d[1], "hls", false)
                    .at(Double.parseDouble(d[2]), Double.parseDouble(d[3])));
        }
        return l;
    }

    /** Snapshot resmi Pemerintah Kota Bima - Dinas Kominfotik (cctv.bimakota.go.id) (riset 8 Des 2026). */
    public static List<Cam> bima() {
        String[][] data = {
            {"Amahami", "https://stream.bimakota.go.id/CCTVKotaBima/streams/taman-amahami.m3u8"},
            {"Batas Kota NIU 1", "https://stream.bimakota.go.id/CCTVKotaBima/streams/batasKotaNiu1.m3u8"},
            {"Batas Kota NIU 2", "https://stream.bimakota.go.id/CCTVKotaBima/streams/batasKotaNiu2.m3u8"},
            {"Bendungan Kodo", "https://stream.bimakota.go.id/CCTVKotaBima/streams/kodo.m3u8"},
            {"Cabang Dokter Agung (Lapangan Pahlawan)", "https://stream.bimakota.go.id/CCTVKotaBima/streams/A8Hg7lYISTfs1754356691745.m3u8"},
            {"Jembatan Jatibaru", "https://stream.bimakota.go.id/CCTVKotaBima/streams/JATIBARU02.m3u8"},
            {"Jembatan Penatoi 1", "https://stream.bimakota.go.id/CCTVKotaBima/streams/Admin555555.m3u8"},
            {"Jembatan Penatoi 2", "https://stream.bimakota.go.id/CCTVKotaBima/streams/Admin666666.m3u8"},
            {"Jembatan Rontu", "https://stream.bimakota.go.id/CCTVKotaBima/streams/rontu.m3u8"},
            {"Lampu Merah Kantor POS Ranggo", "https://stream.bimakota.go.id/CCTVKotaBima/streams/ranggo.m3u8"},
            {"Lampu Merah Lewirato", "https://stream.bimakota.go.id/CCTVKotaBima/streams/Lewirato.m3u8"},
            {"Lampu Merah Pasar Raya", "https://stream.bimakota.go.id/CCTVKotaBima/streams/pasarlama.m3u8"},
            {"Lampu Merah Perempatan Sadia", "https://stream.bimakota.go.id/CCTVKotaBima/streams/cabangsadia.m3u8"},
            {"Lampu Merah Polres Bimakota", "https://stream.bimakota.go.id/CCTVKotaBima/streams/polres.m3u8"},
            {"Lampu Merah Santi", "https://stream.bimakota.go.id/CCTVKotaBima/streams/Santi.m3u8"},
            {"Lapangan Lampe", "https://stream.bimakota.go.id/CCTVKotaBima/streams/Admin333333.m3u8"},
            {"Lapangan Serasuba", "https://stream.bimakota.go.id/CCTVKotaBima/streams/v3BEXDWqfFpn1753929827044.m3u8"},
            {"Pasar Amahami", "https://stream.bimakota.go.id/CCTVKotaBima/streams/pasar02.m3u8"},
            {"Pertigaan Bulog", "https://stream.bimakota.go.id/CCTVKotaBima/streams/bulog.m3u8"},
            {"Pertigaan Duta Ban", "https://stream.bimakota.go.id/CCTVKotaBima/streams/R6W3JQW3TdSt1722585322741.m3u8"},
            {"Pertigaan Tanjung", "https://stream.bimakota.go.id/CCTVKotaBima/streams/tanjung.m3u8"},
            {"Pertigaan Terminal Kumbe", "https://stream.bimakota.go.id/CCTVKotaBima/streams/Admin444444.m3u8"},
            {"Taman Kodo", "https://stream.bimakota.go.id/CCTVKotaBima/streams/tamankodo.m3u8"},
            {"Tanjakan Ule 1", "https://stream.bimakota.go.id/CCTVKotaBima/streams/Admin888888.m3u8"},
            {"Tanjakan Ule 2", "https://stream.bimakota.go.id/CCTVKotaBima/streams/Admin999999.m3u8"},
            {"Terminal Jatibaru", "https://stream.bimakota.go.id/CCTVKotaBima/streams/JATIBARU01.m3u8"},
        };
        List<Cam> l = new ArrayList<Cam>();
        for (String[] d : data) {
            l.add(new Cam(d[0], "Bima", "Pemerintah Kota Bima - Dinas Kominfotik (cctv.bimakota.go.id)", d[1], "hls", false));
        }
        return l;
    }

    /** Snapshot resmi Diskominfo Kab. Ende — Live CCTV Endekab (cctv.endekab.go.id) (riset 8 Des 2026). */
    public static List<Cam> ende() {
        String[][] data = {
            {"Lap. SETDA", "https://saranganvision.my.id:850/stream201/file.m3u8", "-8.843258317252893", "121.66268212200855"},
            {"S5_Monumen Pancasila", "https://saranganvision.my.id:850/stream202/file.m3u8", "-8.846711673897447", "121.66302544476245"},
        };
        List<Cam> l = new ArrayList<Cam>();
        for (String[] d : data) {
            l.add(new Cam(d[0], "Ende", "Diskominfo Kab. Ende — Live CCTV Endekab (cctv.endekab.go.id)", d[1], "hls", false)
                    .at(Double.parseDouble(d[2]), Double.parseDouble(d[3])));
        }
        return l;
    }

    /** Snapshot resmi PEMATANG (Pemantauan Aceh Tengah) — Diskominfo Kab. Aceh Tengah, https://pematang.acehtengahkab.go.id (riset lanjutan 8 Des 2026). */
    public static List<Cam> acehTengah() {
        String[][] data = {
            {"Gerbang Setdakab", "https://pematang.acehtengahkab.go.id/stream/api/webrtc?src=simpang-wariji", "4.62096133", "96.84576452"},
            {"Depan Gos", "https://pematang.acehtengahkab.go.id/stream/api/webrtc?src=depan-gos", "4.62220183", "96.8448472"},
            {"Depan POLRES 2", "https://pematang.acehtengahkab.go.id/stream/api/webrtc?src=depan-polres-2", "4.62202538", "96.84662819"},
            {"Simpang 4 1", "https://pematang.acehtengahkab.go.id/stream/api/webrtc?src=simpang-4", "4.63431797", "96.84255123"},
            {"Paya Ilang 1", "https://pematang.acehtengahkab.go.id/stream/api/webrtc?src=paya-ilang-1", "4.62396312", "96.83329067"},
            {"Paya Ilang 2", "https://pematang.acehtengahkab.go.id/stream/api/webrtc?src=paya-ilang-2", "4.62417817", "96.83299544"},
            {"Paya Ilang 3", "https://pematang.acehtengahkab.go.id/stream/api/webrtc?src=paya-ilang-3", "4.62489952", "96.83370123"},
            {"Simpang 4 2", "https://pematang.acehtengahkab.go.id/stream/api/webrtc?src=simpang-4-2", "4.63477245", "96.84289455"},
            {"Simpang Lemah 1", "https://pematang.acehtengahkab.go.id/stream/api/webrtc?src=sp-lema-1", "4.62967151", "96.84386015"},
            {"Singah Mata 1", "https://pematang.acehtengahkab.go.id/stream/api/webrtc?src=singah-mata-1", "4.659774", "96.81835771"},
            {"Singah Mata 2", "https://pematang.acehtengahkab.go.id/stream/api/webrtc?src=singah-mata-2", "4.65987024", "96.81864738"},
            {"Singah Mata 3", "https://pematang.acehtengahkab.go.id/stream/api/webrtc?src=singah-mata-3", "4.66013758", "96.81851864"},
            {"Dedecer 1", "https://pematang.acehtengahkab.go.id/stream/api/webrtc?src=dedecer-1", "4.65949597", "96.81598663"},
            {"Dedecer 2", "https://pematang.acehtengahkab.go.id/stream/api/webrtc?src=dedecer-2", "4.65919656", "96.81594372"},
            {"Dermaga 1", "https://pematang.acehtengahkab.go.id/stream/api/webrtc?src=dermaga-1", "4.61403161", "96.86013579"},
            {"Dermaga 2", "https://pematang.acehtengahkab.go.id/stream/api/webrtc?src=dermaga-2", "4.6137803", "96.86092973"},
            {"Tugu Aman Dimot", "https://pematang.acehtengahkab.go.id/stream/api/webrtc?src=tugu-aman-dimot", "4.62178477", "96.84641363"},
            {"Simpang Terminal 1", "https://pematang.acehtengahkab.go.id/stream/api/webrtc?src=simpang-terminal-1", "4.62420694", "96.85109675"},
            {"Simpang Terminal 2", "https://pematang.acehtengahkab.go.id/stream/api/webrtc?src=simpang-terminal-2", "4.62406792", "96.85095727"},
            {"Simpang RSU-Jln Lintang", "https://pematang.acehtengahkab.go.id/stream/api/webrtc?src=simpang-rsu-jln-lintang", "4.63562795", "96.8531245"},
            {"Paya Tumpi 1", "https://pematang.acehtengahkab.go.id/stream/api/webrtc?src=paya-tumpi-1", "4.6491661", "96.83347464"},
            {"Paya Tumpi 2", "https://pematang.acehtengahkab.go.id/stream/api/webrtc?src=paya-tumpi-2", "4.64966869", "96.83317423"},
            {"Dedalu 1", "https://pematang.acehtengahkab.go.id/stream/api/webrtc?src=dedalu-1", "4.61565176", "96.85479283"},
            {"Dedalu 2", "https://pematang.acehtengahkab.go.id/stream/api/webrtc?src=dedalu-2", "4.61573731", "96.85459971"},
            {"Simpang Lemah 2", "https://pematang.acehtengahkab.go.id/stream/api/webrtc?src=simpang-lemah-2", "4.62944159", "96.84395671"},
            {"RSU Datu Beru 1", "https://pematang.acehtengahkab.go.id/stream/api/webrtc?src=rsu-datu-beru", "4.63617333", "96.85150981"},
            {"RSU Datu Beru 2", "https://pematang.acehtengahkab.go.id/stream/api/webrtc?src=rsu-datu-beru-2", "4.63618402", "96.85145617"},
            {"Puskesmas Kota", "https://pematang.acehtengahkab.go.id/stream/api/webrtc?src=puskesmas-kota", "4.62242106", "96.84765279"},
        };
        List<Cam> l = new ArrayList<Cam>();
        for (String[] d : data) {
            l.add(new Cam(d[0], "Aceh Tengah", "PEMATANG (Pemantauan Aceh Tengah) — Diskominfo Kab. Aceh Tengah, https://pematang.acehtengahkab.go.id", d[1], "web", false)
                    .at(Double.parseDouble(d[2]), Double.parseDouble(d[3])));
        }
        return l;
    }

    /** Snapshot resmi https://cctv.padangpanjang.go.id/ (Pemkot Padang Panjang; juga ditautkan portal resmi Pemprov Sumbar s.id/mudiksumbar) (riset lanjutan 8 Des 2026). */
    public static List<Cam> padangPanjang() {
        String[][] data = {
            {"Simpang Pasar Kamera 1", "https://mtx.padangpanjang.go.id:3443/cam15/index.m3u8"},
            {"Simpang 8 Kamera 1", "https://mtx.padangpanjang.go.id:3443/cam13/index.m3u8"},
            {"Simpang 8 Kamera 2", "https://mtx.padangpanjang.go.id:3443/cam14/index.m3u8"},
            {"Simpang SMPN 5 Kamera 1", "https://mtx.padangpanjang.go.id:3443/cam12/index.m3u8"},
            {"Simpang M.Syafe'i Kamera 1", "https://mtx.padangpanjang.go.id:3443/cam2/index.m3u8"},
            {"Simpang AB Mart Kamera 1", "https://mtx.padangpanjang.go.id:3443/cam8/index.m3u8"},
            {"Simpang AB Mart Kamera 2", "https://mtx.padangpanjang.go.id:3443/cam9/index.m3u8"},
            {"Simpang Kacang Kayu Kamera 1", "https://mtx.padangpanjang.go.id:3443/cam6/index.m3u8"},
            {"Simpang Kacang Kayu Kamera 2", "https://mtx.padangpanjang.go.id:3443/cam7/index.m3u8"},
            {"Simpang Ekor Lubuk Kamera 1", "https://mtx.padangpanjang.go.id:3443/cam3/index.m3u8"},
            {"Simpang MTSN Ganting Kamera 1", "https://mtx.padangpanjang.go.id:3443/cam4/index.m3u8"},
            {"Simpang MTSN Ganting Kamera 2", "https://mtx.padangpanjang.go.id:3443/cam5/index.m3u8"},
            {"Simpang PDAM Kamera 2", "https://mtx.padangpanjang.go.id:3443/cam10/index.m3u8"},
            {"Simpang PDAM Kamera 1", "https://mtx.padangpanjang.go.id:3443/cam11/index.m3u8"},
            {"Simpang Serambi Kamera 1", "https://mtx.padangpanjang.go.id:3443/cam1/index.m3u8"},
        };
        List<Cam> l = new ArrayList<Cam>();
        for (String[] d : data) {
            l.add(new Cam(d[0], "Padang Panjang", "https://cctv.padangpanjang.go.id/ (Pemkot Padang Panjang; juga ditautkan portal resmi Pemprov Sumbar s.id/mudiksumbar)", d[1], "hls", false));
        }
        return l;
    }

    /** Snapshot resmi https://cctv.pesisirselatankab.go.id/ — CCTV Command Center Diskominfo Kab. Pesisir Selatan (ditautkan portal resmi Pemprov Sumbar s.id/mudiksumbar) (riset lanjutan 8 Des 2026). */
    public static List<Cam> pesisirSelatan() {
        String[][] data = {
            {"Kamera Carocok 1 (Pantai Carocok Painan)", "https://live.pesisirselatankab.go.id/6d6755b8ccc552cb6ee01a1123f97b94/hls/kominfo/2qy20XfgZX/s.m3u8", "-1.351657", "100.566786"},
            {"Kamera Carocok 2 (Pantai Carocok Painan)", "https://live.pesisirselatankab.go.id/6d6755b8ccc552cb6ee01a1123f97b94/hls/kominfo/YAdOkhEh2E/s.m3u8", "-1.351637", "100.566784"},
            {"Kamera Carocok 3 (Pantai Carocok Painan)", "https://live.pesisirselatankab.go.id/6d6755b8ccc552cb6ee01a1123f97b94/hls/kominfo/1wbuTqepYN/s.m3u8", "-1.351662", "100.566771"},
            {"Taman Spora 1 (Taman Spora Painan)", "https://live.pesisirselatankab.go.id/6d6755b8ccc552cb6ee01a1123f97b94/hls/kominfo/m7cQGqqNKo/s.m3u8", "-1.344276", "100.578978"},
            {"Taman Spora 2 (Taman Spora Painan)", "https://live.pesisirselatankab.go.id/6d6755b8ccc552cb6ee01a1123f97b94/hls/kominfo/Vy91pQ56X7/s.m3u8", "-1.3441974573917503", "100.5789135981299"},
            {"Mesjid Terapung (Mesjid Terapung Carocok Painan)", "https://live.pesisirselatankab.go.id/6d6755b8ccc552cb6ee01a1123f97b94/hls/kominfo/dXr6jrlx9s/s.m3u8", "-1.352286", "100.565754"},
            {"Batas Kota 1 (Batas Kota Pesisir Selatan - Padang)", "https://live.pesisirselatankab.go.id/6d6755b8ccc552cb6ee01a1123f97b94/hls/kominfo/ttygSs99dy/s.m3u8", "-1.06891", "100.43008"},
            {"Batas kota 2 (Batas Kota Pesisir Selatan - Padang)", "https://live.pesisirselatankab.go.id/6d6755b8ccc552cb6ee01a1123f97b94/hls/kominfo/8poXDsVDvP/s.m3u8", "-1.06871", "100.42988"},
            {"Kamera Carocok 4 (Pantai carocok)", "https://live.pesisirselatankab.go.id/abed2df127e1c0ac7e702104e748717b/hls/kominfo/1wbuTqepYN/s.m3u8", "-1.3516255376750137", "100.56678219440444"},
        };
        List<Cam> l = new ArrayList<Cam>();
        for (String[] d : data) {
            l.add(new Cam(d[0], "Pesisir Selatan", "https://cctv.pesisirselatankab.go.id/ — CCTV Command Center Diskominfo Kab. Pesisir Selatan (ditautkan portal resmi Pemprov Sumbar s.id/mudiksumbar)", d[1], "hls", false)
                    .at(Double.parseDouble(d[2]), Double.parseDouble(d[3])));
        }
        return l;
    }

    /** Snapshot resmi https://cctv.bengkaliskab.go.id/ — halaman 'CCTv Bengkalis' resmi Pemkab Bengkalis (riset lanjutan 8 Des 2026). */
    public static List<Cam> bengkalis() {
        String[][] data = {
            {"AIR PUTIH - SEI SELARI (ANTREAN MOBIL)", "https://www.youtube.com/embed/CDDFTvaxGgA"},
            {"SEI SELARI - AIR PUTIH (ANTREAN MOTOR)", "https://www.youtube.com/embed/EUoGwbcVZh8"},
            {"SEI SELARI - AIR PUTIH (ANTREAN MOBIL)", "https://www.youtube.com/embed/trphlhB1wJI"},
            {"SEI SELARI - AIR PUTIH (DERMAGA)", "https://www.youtube.com/embed/4CQiWM5mF3Q"},
            {"SEI SELARI - AIR PUTIH (PORTAL MASUK DERMAGA)", "https://www.youtube.com/embed/93O0zDQt5g0"},
        };
        List<Cam> l = new ArrayList<Cam>();
        for (String[] d : data) {
            l.add(new Cam(d[0], "Bengkalis", "https://cctv.bengkaliskab.go.id/ — halaman 'CCTv Bengkalis' resmi Pemkab Bengkalis", d[1], "web", false));
        }
        return l;
    }

    /** Snapshot resmi https://cctv.merantikab.go.id/ — 'CCTV Publik Meranti' resmi Diskominfo Kepulauan Meranti (riset lanjutan 8 Des 2026). */
    public static List<Cam> kepulauanMeranti() {
        String[][] data = {
            {"Kelapa Gading", "https://cctv.merantikab.go.id/live/kelapa-gading/index.m3u8"},
            {"Kelapa Gading 2", "https://cctv.merantikab.go.id/live/kelapa-gading-2/index.m3u8"},
        };
        List<Cam> l = new ArrayList<Cam>();
        for (String[] d : data) {
            l.add(new Cam(d[0], "Kepulauan Meranti", "https://cctv.merantikab.go.id/ — 'CCTV Publik Meranti' resmi Diskominfo Kepulauan Meranti", d[1], "hls", false));
        }
        return l;
    }

    /** Snapshot resmi Pemerintah Kabupaten Lebak — CCTV Lebak (cctv.lebakkab.go.id, server HLS resmi Pemkab Lebak, kawasan Alun-Alun Rangkasbitung) (riset lanjutan 8 Des 2026). */
    public static List<Cam> lebak() {
        String[][] data = {
            {"Jl. Alun-Alun Selatan - 1 (Air Mancur)", "http://cctv.lebakkab.go.id/hls/lebak-stream/main/index.m3u8", "-6.3607", "106.2463"},
            {"Jl. Alun-Alun Selatan - 2 (Simpang 1)", "http://cctv.lebakkab.go.id/hls/lebak-stream/main/index.m3u8", "-6.360817", "106.246755"},
            {"Jl. Alun-Alun Selatan - 3 (Simpang 2)", "http://cctv.lebakkab.go.id/hls/lebak-stream/main/index.m3u8", "-6.360817", "106.246782"},
            {"Jl. Kaum - 1 (Arah Utara)", "http://cctv.lebakkab.go.id/hls/lebak-stream/main/index.m3u8", "-6.360539", "106.245596"},
            {"Jl. Kaum - 2 (Arah Timur)", "http://cctv.lebakkab.go.id/hls/lebak-stream/main/index.m3u8", "-6.360539", "106.245596"},
            {"Jl. Kaum - 3 (Tribun Alun-Alun)", "http://cctv.lebakkab.go.id/hls/lebak-stream/main/index.m3u8", "-6.359958", "106.245703"},
            {"Jl. R.M. Nata Atmaja - 1 (Simpang 1)", "http://cctv.lebakkab.go.id/hls/lebak-stream/main/index.m3u8", "-6.360922", "106.246913"},
            {"Jl. R.M. Nata Atmaja - 2 (Simpang 2)", "http://cctv.lebakkab.go.id/hls/lebak-stream/main/index.m3u8", "-6.360921", "106.246903"},
            {"Jl. R.M. Nata Atmaja - 3 (Pintu Masuk Alun-alun Timur)", "http://cctv.lebakkab.go.id/hls/lebak-stream/main/index.m3u8", "-6.360371", "106.246968"},
            {"Jl. R.T. Hardiwinangun - 1 (Simpang Tibum Timur)", "http://cctv.lebakkab.go.id/hls/lebak-stream/main/index.m3u8", "-6.361175", "106.248249"},
            {"Jl. R.T. Hardiwinangun - 2 (Simpang Tibum Balong)", "http://cctv.lebakkab.go.id/hls/lebak-stream/main/index.m3u8", "-6.361481", "106.248199"},
            {"Polda-Pos-Polisi-Alun-Alun-Utara", "http://cctv.lebakkab.go.id/hls/lebak-stream/main/index.m3u8", "-6.35941", "106.24656"},
            {"Polda-Pos-Polisi-Mandala", "http://cctv.lebakkab.go.id/hls/lebak-stream/main/index.m3u8", "-6.3484494", "106.229896"},
            {"Polda-Pos-Polisi-Pasar-1", "http://cctv.lebakkab.go.id/hls/lebak-stream/main/index.m3u8", "-6.35077", "106.251"},
            {"Polda-Pos-Polisi-Pasar-2", "http://cctv.lebakkab.go.id/hls/lebak-stream/main/index.m3u8", "-6.35113", "106.25189"},
        };
        List<Cam> l = new ArrayList<Cam>();
        for (String[] d : data) {
            l.add(new Cam(d[0], "Lebak", "Pemerintah Kabupaten Lebak — CCTV Lebak (cctv.lebakkab.go.id, server HLS resmi Pemkab Lebak, kawasan Alun-Alun Rangkasbitung)", d[1], "hls", false)
                    .at(Double.parseDouble(d[2]), Double.parseDouble(d[3])));
        }
        return l;
    }

    /** Snapshot resmi Dinas Perhubungan Kabupaten Cianjur — ATCS Cianjur (atcs.cianjurkab.go.id) (riset lanjutan 8 Des 2026). */
    public static List<Cam> cianjur() {
        String[][] data = {
            {"Ruas Jl. Abdullah Bin Nuh-2", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/VID2RuasJlAbdullahBinNuh.m3u8", "-6.8159518707098155", "107.13053280567466"},
            {"Ruas Jl. Abdullah Bin Nuh-4", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/VID4RuasJlAbdullahBinNuh.m3u8", "-6.819224541599162", "107.12936071132158"},
            {"Ruas Jl. Abdullah Bin Nuh-3", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/VID2RuasJlAbdullahBinNuh.m3u8", "-6.81866077255451", "107.12960062883394"},
            {"Ruas Jl. Abdullah Bin Nuh-1", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/VID1RuasJlAbdullahBinNuh.m3u8", "-6.815644865022598", "107.13081583863968"},
            {"Bundaran Lampu Gentur Dari Arah Dr. Muwardi", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/Tugu-Gentur-DrMuwahrdi.m3u8", "-6.81481758910053", "107.1321002893262"},
            {"Simpang 4 Pramuka PTZ 2", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/qnKKHlS27Pw41759502638300.m3u8", "-6.801244162741636", "107.17814858388748"},
            {"Bundaran Lampu Gentur Dari Arah Selakopi", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/ArahSalakopi.m3u8", "-6.81481758910053", "107.1321002893262"},
            {"Tugu Pandan Wangi Dari Arah Sukabumi", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/SP3PANDANWANGIARAHSUKABUMI.m3u8", "-6.803733634612611", "107.16942216367235"},
            {"Simpang 4 Pramuka Dari Arah Lingkar Selatan", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/PM85nUxkNyZr1759502723221.m3u8", "-6.794888", "107.173251"},
            {"Simpang 4 Pramuka Dari Arah Dr. Hafiz", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/ZB9LHGrAhu5s1759502550921.m3u8", "-6.800504584102977", "107.17798258189062"},
            {"Simpang 4 Pramuka Dari Arah Jl. Raya Bandung", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/qnKKHlS27Pw41759502638300.m3u8", "-6.794888", "107.173251"},
            {"Bundaran Lampu Gentur", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/BundaranTuguGentur.m3u8", "-6.8146475923475744", "107.1318127951852"},
            {"Simpang 4 Toko Lili Dari Arah Warujajar", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/9MISv95WwEtJ1767185263301.m3u8", "-6.819389198729251", "107.1429727785033"},
            {"Simpang 4 Toko Lili Dari Arah Suroso", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/liliarahsuroso.m3u8", "-6.819096442938201", "107.14176480971864"},
            {"Simpang 4 Bojong PTZ 2", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/xn14eApg5Xms1761841457849.m3u8", "-6.80826", "107.170778"},
            {"Simpang 4 Bojong PTZ 1", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/SP_4_Bojong.m3u8", "-6.80826", "107.170778"},
            {"Simpang 3 Leuwi Bungur", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/SP3-Lewibungur.m3u8", "-6.720109489436334", "107.21273580669258"},
            {"Simpang 3 Cikidang", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/SP3Cikidang.m3u8", "-6.82350723865452", "107.14551517105052"},
            {"Simpang 3 Moch. Ali", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/wi0mimnjBcHE1762834916806.m3u8", "-6.822774378439707", "107.14330092275755"},
            {"SP3 Ciranjang Arah Cianjur", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/JUJZgRKmDFTA1759501774067.m3u8", "-6.813559838605801", "107.25004752188994"},
            {"Tugu Tauco Arah Ramayana", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/TaucoArahRamayana.m3u8", "-6.8115313966424855", "107.14555081110112"},
            {"Sp3_Suge 2", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/SugeArahHypermart.m3u8", "-6.817927124768927", "107.13721587856955"},
            {"SP3 _Suge 1", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/SugeArahtokoLili.m3u8", "-6.818101166182151", "107.13754321368077"},
            {"Simpang 4 Warungkondang", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/5YK77KVsswMU1762835161499.m3u8", "-6.870633974656227", "107.09708971060626"},
            {"Simpang 4 BLK", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/SP4BLK.m3u8", "-6.824903583314687", "107.12743261245201"},
            {"Simpang 4 DISHUB Dari Arah Bandung", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/l6jrThL3NKVN1761906420028.m3u8", "-6.809898967195647", "107.14923534085311"},
            {"Simpang 4 DISHUB Arah Ramayana", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/SP4_Dishub_PTZ_2.m3u8", "-6.809898967195647", "107.14923534085311"},
            {"Simpang 3 RSUD Cianjur", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/SP3RSUD.m3u8", "-6.812424739856187", "107.1408027180139"},
            {"Simpang 3 Sasak", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/sasak1.m3u8", "-6.825377975270605", "107.13990428523705"},
            {"Simpang 3 Sasak Arah PUPR", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/sasak2.m3u8", "-6.825394524879044", "107.13969392297139"},
            {"Simpang 3 Joglo Toserba", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/sp3joglo.m3u8", "-6.826791109675143", "107.13643998268486"},
            {"SP 3 Ciranjang Arah Bandung", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/pjdoCuZQu1Yj1759502012203.m3u8", "-6.827774744472637", "107.3221740951167"},
            {"Simpang 4 Jebrod", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/3RLusJbozLPx1773768350125.m3u8", "-6.846115732075482", "107.13682294139079"},
            {"Jl Mangunsarkoro Toko AA", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/tokoaa.m3u8", "-6.819564344436906", "107.14244999284601"},
            {"Sp 3  Sinar", "https://atcs.cianjurkab.go.id:5443/LiveApp/streams/SP3_Sinar.m3u8", "-6.823697677987879", "107.14081260692717"},
            {"Syanghai PTZ 2", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/syanghai2.m3u8", "-6.8223819771059615", "107.14146752816202"},
            {"Tugu Tauhid", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/sp3tauhid.m3u8", "-6.846097181802137", "107.1368433695404"},
            {"SP3 Siliwangi BRI", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/sp3bri.m3u8", "-6.810656", "107.146801"},
            {"Ruas Jl Pasar Cipana", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/pasarcipanas.m3u8", "-6.846097181802137", "107.1368433695404"},
            {"SP 3 Cibodas", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/SP3Cibodas.m3u8", "-6.719804640806252", "107.03172377510343"},
            {"SP 3 Hanjawar", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/SP3Hanjawar.m3u8", "-6.712371150320106", "107.0213613772114"},
            {"Tugu Tauco Arah Dr Muwardi", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/Muwardi.m3u8", "-6.811703317166111", "107.14503114897327"},
            {"SP3 Ariaciko", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/sp3arciko.m3u8", "-6.82962857590927", "107.13520364063004"},
            {"SP 3 Warujajar", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/sp3warujajar.m3u8", "-6.820507198341648", "107.1467038448967"},
            {"SP 4 Toko Lili", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/lili2.m3u8", "-6.8189849308746", "107.14273221095668"},
            {"Ruas Jl Raya Cipanas Bogor", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/restarea.m3u8", "-6.7058450599885076", "106.9941523263228"},
            {"Alun-Alun Cianjur", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/alun2.m3u8", "-6.821176", "107.140004"},
            {"Botol Kecap Ciloto", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/3YzQ31YkgWev1761663382284.m3u8", "-6.7058450599885076", "106.9941523263228"},
            {"SP4 BLK Arah P. Hidayatullah", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/7W4ePyjThVbO1761717099598.m3u8", "-6.825206", "107.129706"},
            {"SP 4 Nagrak Ats", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/wWGgmlF4O4yZ1773763157121.m3u8", "-6.830614", "107.117596"},
            {"DPR Cianjur", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/ELMZv5LfEbhx1773759824485.m3u8", "-6.7058450599885076", "106.9941523263228"},
            {"SP3 Pasirhayam", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/bwb4Tbe5XDyC1773767462424.m3u8", "-6.848011", "107.130226"},
            {"SP3 Arwinda", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/Nv99JIMs9oIW1768059019707.m3u8", "-6.798649", "107.157884"},
            {"SP3 Pasar Domba", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/RPL1rSU4j6IJ1773767917194.m3u8", "-6.7058450599885076", "106.9941523263228"},
            {"SP Jebrod 2", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/sp4jebrod.m3u8", "-6.7058450599885076", "106.9941523263228"},
            {"Terminal Pasir Hayam", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/EQxn3obUMd0q1773768668125.m3u8", "-6.846792", "107.131282"},
            {"Tugu Meong", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/dD2zYtOKEbNi1773782706885.m3u8", "-6.7058450599885076", "106.9941523263228"},
            {"Islam Kreatif", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/ELMZv5LfEbhx1773759824485.m3u8", "-6.826729", "107.126948"},
            {"SP 3 Pasundan", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/XHoJ2K2gwaO71773842442254.m3u8", "-6.812794275126794", "107.14889922664153"},
            {"SP 3 BPK Penabur", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/97H6ydBcJiyX1773842763624.m3u8", "-6.815149843602131", "107.14842437429742"},
            {"SP 3 Waru Jajar", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/sp3warujajar.m3u8", "-6.820307128516062", "107.14673645009258"},
            {"SP 3 DINKES", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/Ng4y81piML301773843415582.m3u8", "-6.820877511216787", "107.14661750869364"},
            {"SP 3 Pasar Beas", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/WNy2drGIXPfb1773843655801.m3u8", "-6.825005002682403", "107.14503285458136"},
            {"SP 3 Pataruman", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/mny1jPJpFmm61773843673567.m3u8", "-6.828265534282023", "107.14297849851118"},
            {"SP 3 Moch Ali (Iqro)", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/MgNBwAYABDbp1773845095590.m3u8", "-6.823581603384349", "107.14556167214393"},
            {"SPBU BLK", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/yD3PioSMyiem1773845412150.m3u8", "-6.828585", "107.125249"},
            {"SP 4 Pasir Honje (H.Didi)", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/J9SGRvcZfYMa1780671285063.m3u8", "-6.813559838605801", "107.25004752188994"},
            {"Bundaran Ciloto Puncak", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/gORrsqCE1FA51782484310244.m3u8", "-6.846115732075482", "107.13682294139079"},
            {"Ciloto Arah Cianjur", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/xk1Va73CZPsk1794750744579.m3u8", "-6.801244162741636", "107.17814858388748"},
            {"Syanghai PTZ 1", "https://atcs.cianjurkab.go.id:5443/LieApp/streams/syanghai1.m3u8", "-6.824903583314687", "107.12743261245201"},
        };
        List<Cam> l = new ArrayList<Cam>();
        for (String[] d : data) {
            l.add(new Cam(d[0], "Cianjur", "Dinas Perhubungan Kabupaten Cianjur — ATCS Cianjur (atcs.cianjurkab.go.id)", d[1], "hls", false)
                    .at(Double.parseDouble(d[2]), Double.parseDouble(d[3])));
        }
        return l;
    }

    /** Snapshot resmi PANON Kuningan (Diskominfo + Dishub + Polres) — cctv.kuningankab.go.id (riset lanjutan 8 Des 2026). */
    public static List<Cam> kuningan() {
        String[][] data = {
            {"Perempatan Pasar Darurat", "https://cctv.kuningankab.go.id/stream/perempatan-pasar-darurat/playlist.m3u8", "-6.979111", "108.472485"},
            {"Perempatan Ciporang", "https://cctv.kuningankab.go.id/stream/perempatan-ciporang/playlist.m3u8", "-6.969934", "108.502416"},
            {"Tugu Sajati", "https://cctv.kuningankab.go.id/stream/tugu-sajati/playlist.m3u8", "-6.962983", "108.514519"},
            {"Tugu Ikan", "https://cctv.kuningankab.go.id/stream/tugu-ikan/playlist.m3u8", "-6.849224", "108.508124"},
            {"Pemda Utara", "https://cctv.kuningankab.go.id/stream/pemda-utara/playlist.m3u8", "-6.976039416002021", "108.48372000266086"},
            {"Depan Pendopo", "https://cctv.kuningankab.go.id/stream/depan-pendopo/playlist.m3u8", "-6.976541", "108.483372"},
            {"Taman Dahlia", "https://cctv.kuningankab.go.id/stream/taman-dahlia/playlist.m3u8", "-6.97644", "108.483467"},
            {"Oleced", "https://cctv.kuningankab.go.id/stream/oleced/playlist.m3u8", "-6.99247", "108.567856"},
            {"Kadugede", "https://cctv.kuningankab.go.id/stream/kadugede/playlist.m3u8", "-7.004740648348832", "108.4546721897343"},
            {"Koridor Siliwangi Selatan", "https://cctv.kuningankab.go.id/stream/koridor-siliwangi-selatan-2/playlist.m3u8", "-6.981654019956326", "108.47791760978981"},
            {"Koridor Siliwangi Utara", "https://cctv.kuningankab.go.id/stream/koridor-siliwangi-utara/playlist.m3u8", "-6.981991192793326", "108.47754461494422"},
            {"Citamba Siliwangi", "https://cctv.kuningankab.go.id/stream/citamba-siliwangi/playlist.m3u8", "-6.9806174732299935", "108.47877253401651"},
            {"PERTIGAAN CIRENDANG", "https://cctv.kuningankab.go.id/stream/pertigaan-cirendang/playlist.m3u8", "-6.954077658229182", "108.48886832463997"},
            {"KRAMATMULYA - KUNINGAN", "https://cctv.kuningankab.go.id/stream/kramatmulya-kuningan/playlist.m3u8", "-6.930214111851039", "108.48694692129716"},
            {"KERTAWANGUNAN-GATE DPUTR", "https://cctv.kuningankab.go.id/stream/kertawangunan-gate-dputr/playlist.m3u8", "-6.973143020092639", "108.5235660217837"},
            {"Gerbang KIC", "https://cctv.kuningankab.go.id/stream/gerbang-kic/playlist.m3u8", "-6.961921817380317", "108.47783898722653"},
            {"CITAMBA", "https://cctv.kuningankab.go.id/stream/citamba/playlist.m3u8", "-6.980704444401264", "108.47869813950686"},
            {"LPR CIJOHO", "https://cctv.kuningankab.go.id/stream/lpr-cijoho/playlist.m3u8", "-6.968954606071597", "108.48802822824527"},
            {"taman kota", "https://cctv.kuningankab.go.id/stream/taman-kota/playlist.m3u8", "-6.982797656391218", "108.47646858238309"},
            {"BAWAH PJO", "https://cctv.kuningankab.go.id/stream/bawah-pjo/playlist.m3u8", "-6.982465998826917", "108.47655066352547"},
            {"ARAH ALUN SYIARUL ISLAM", "https://cctv.kuningankab.go.id/stream/arah-alun-syiarul-islam/playlist.m3u8", "-6.9825484236313615", "108.47652130971191"},
            {"ALUN ALUN LURAGUNG", "https://cctv.kuningankab.go.id/stream/alun-alun-luragung/playlist.m3u8", "-7.018099637882632", "108.63788476868315"},
            {"POS CILIMUS", "https://cctv.kuningankab.go.id/stream/pos-cilimus/playlist.m3u8", "-6.866339119317656", "108.49820289835108"},
            {"PEREMPAT BOJONG", "https://cctv.kuningankab.go.id/stream/perempat-bojong/playlist.m3u8", "-6.881216266153422", "108.49507563090509"},
            {"PEREMPAT TIMBANG", "https://cctv.kuningankab.go.id/stream/perempat-timbang/playlist.m3u8", "-6.878587406748927", "108.50644798658294"},
            {"DPRD GERBANG TIMUR", "https://cctv.kuningankab.go.id/stream/dprd-gerbang-timur/playlist.m3u8", "-6.972066101137931", "108.51860332018558"},
            {"DPRD GERBANG UTAMA", "https://cctv.kuningankab.go.id/stream/dprd-gerbang-utama/playlist.m3u8", "-6.971963535470058", "108.518176601413"},
            {"BUNDERAN CIJOHO", "https://cctv.kuningankab.go.id/stream/bunderan-cijoho/playlist.m3u8", "-6.9684310875156905", "108.48835354491047"},
        };
        List<Cam> l = new ArrayList<Cam>();
        for (String[] d : data) {
            l.add(new Cam(d[0], "Kuningan", "PANON Kuningan (Diskominfo + Dishub + Polres) — cctv.kuningankab.go.id", d[1], "hls", false)
                    .at(Double.parseDouble(d[2]), Double.parseDouble(d[3])));
        }
        return l;
    }

    /** Snapshot resmi Diskominfo Kab. Indramayu / Indramayu Command Center — cctv.indramayukab.go.id (riset lanjutan 8 Des 2026). */
    public static List<Cam> indramayu() {
        String[][] data = {
            {"0 KM", "https://cctv.indramayukab.go.id/hls-stream/0km/index.m3u8", "-6.3264631", "108.3215187"},
            {"ADIPURA - KARANGTURI", "https://cctv.indramayukab.go.id/hls-stream/cam1-adipura/index.m3u8", "-6.328167", "108.326439"},
            {"ADIPURA - SUDIRMAN", "https://cctv.indramayukab.go.id/hls-stream/adipura---sudirman/index.m3u8", "-6.328167", "108.326439"},
            {"AJUNDA - DADAP", "https://cctv.indramayukab.go.id/hls-stream/cam-ajunda/index.m3u8", "-6.4400398", "108.4513587"},
            {"ALUN - ALUN BARAT", "https://cctv.indramayukab.go.id/hls-stream/alun-barat/index.m3u8", "-6.3270051", "108.3225784"},
            {"ALUN -ALUN TIMUR", "https://cctv.indramayukab.go.id/hls-stream/alun-timur/index.m3u8", "-6.3267331", "108.3233865"},
            {"BALONGAN - CEMARA INDAH", "https://cctv.indramayukab.go.id/hls-stream/cam-cemara/index.m3u8", "-6.3602205", "108.3860686"},
            {"BALONGAN - DEPAN BALAI DESA", "https://cctv.indramayukab.go.id/hls-stream/cam-balaidesa/index.m3u8", "-6.3579059", "108.380446"},
            {"BALONGAN - P3N KESAMBI", "https://cctv.indramayukab.go.id/hls-stream/cam-kesambi/index.m3u8", "-6.3678201", "108.3909032"},
            {"BALONGAN - PRAWIRA KULON", "https://cctv.indramayukab.go.id/hls-stream/cam-prwairakulon/index.m3u8", "-6.3499094", "108.3775413"},
            {"BALONGAN - PRAWIRA WETAN", "https://cctv.indramayukab.go.id/hls-stream/cam-prwairawetan/index.m3u8", "-6.3500561", "108.3776829"},
            {"BALONGAN - SINGKIL", "https://cctv.indramayukab.go.id/hls-stream/cam-singkil/index.m3u8", "-6.3441317", "108.3713795"},
            {"BUNDARAN KARANGTURI", "https://cctv.indramayukab.go.id/hls-stream/bundaran-karangturi/index.m3u8", "-6.3199515", "108.327443"},
            {"BUNDARAN MANGGA", "https://cctv.indramayukab.go.id/hls-stream/bundaran-mangga/index.m3u8", "-6.3529956", "108.3241312"},
            {"BUNDARAN-KIJANG", "https://cctv.indramayukab.go.id/hls-stream/bundaran-kijang/index.m3u8", "-6.3399002", "108.3389334"},
            {"DERMAGA PUTIH", "https://cctv.indramayukab.go.id/hls-stream/cam-dermaga-putih/index.m3u8", "-6.3753606", "108.3580523"},
            {"DISHUB  BANGKALOA", "https://cctv.indramayukab.go.id/hls-stream/dishub--bangkaloa/index.m3u8", "-6.4835616", "108.2953328"},
            {"DISHUB - BUNDARAN MANGGA", "https://cctv.indramayukab.go.id/hls-stream/simpang-lima/index.m3u8", "-6.3529956", "108.3241312"},
            {"DISHUB - KERTASEMAYA", "https://cctv.indramayukab.go.id/hls-stream/dishub-kertasemaya/index.m3u8", "-6.5394019", "108.352364"},
            {"DISHUB - PILANGSARI", "https://cctv.indramayukab.go.id/hls-stream/pilangsari/index.m3u8", "-6.4878796", "108.308454"},
            {"DISHUB - POS KARANGAMPEL", "https://cctv.indramayukab.go.id/hls-stream/pos-karangampel/index.m3u8", "-6.4655439", "108.4531407"},
            {"DISHUB - POS LOHBENER", "https://cctv.indramayukab.go.id/hls-stream/celeng/index.m3u8", "-6.4036926", "108.2687131"},
            {"DISHUB - POS PATROL", "https://cctv.indramayukab.go.id/hls-stream/pos-patrol/index.m3u8", "-6.3142847", "107.9920228"},
            {"DISHUB KERTAWINANGUN", "https://cctv.indramayukab.go.id/hls-stream/dishub-kertawinangun/index.m3u8", "-6.3293455", "108.0847402"},
            {"DISHUB SUKRA - JBTN SEWO", "https://cctv.indramayukab.go.id/hls-stream/jbtn-sewo/index.m3u8", "-6.3031079", "107.9238473"},
            {"DISKANLA - PABEAN UDIK", "https://cctv.indramayukab.go.id/hls-stream/cam-diskanla/index.m3u8", "-6.3179576", "108.3272663"},
            {"DLH", "https://cctv.indramayukab.go.id/hls-stream/cam-dlh/index.m3u8", "-6.3260098", "108.3207192"},
            {"DPRD", "https://cctv.indramayukab.go.id/hls-stream/dprd/index.m3u8", "-6.3366353", "108.335244"},
            {"GAPURA MANDALA", "https://cctv.indramayukab.go.id/hls-stream/gapura-mandala/index.m3u8", "-6.3756424", "108.3533651"},
            {"GERBANG DISDIK", "https://cctv.indramayukab.go.id/hls-stream/disdik/index.m3u8", "-6.3302018", "108.3193144"},
            {"GERBANG DPUPR - JALAN PAHLAWAN", "https://cctv.indramayukab.go.id/hls-stream/jalan-pahlawan/index.m3u8", "-6.335399", "108.342307"},
            {"JL PAJAJARAN RAYA", "https://cctv.indramayukab.go.id/hls-stream/marlak/index.m3u8", "-6.3270134", "108.3361067"},
            {"KARANGTURI - YOS SUDARSO", "https://cctv.indramayukab.go.id/hls-stream/karangturi-yos-sudarso/index.m3u8", "-6.3199515", "108.327443"},
            {"KARTINI - DEPAN BKAD", "https://cctv.indramayukab.go.id/hls-stream/kartini-bkad/index.m3u8", "-6.3270333", "108.3252837"},
            {"LAMPU MERAH WAIKI", "https://cctv.indramayukab.go.id/hls-stream/lampumerah-waiki/index.m3u8", "-6.3337129", "108.3258784"},
            {"LAMPU MERAH WAIKI - A.YANI", "https://cctv.indramayukab.go.id/hls-stream/cam2-waiki/index.m3u8", "-6.3337129", "108.3258784"},
            {"LANDRAAD", "https://cctv.indramayukab.go.id/hls-stream/landraad/index.m3u8", "-6.3261206", "108.3233958"},
            {"LANDRAAD PTZ", "https://cctv.indramayukab.go.id/hls-stream/cam1-landraad/index.m3u8", "-6.3260528", "108.3233178"},
            {"LANDRAAD STATIK", "https://cctv.indramayukab.go.id/hls-stream/cam2-landraad/index.m3u8", "-6.3260528", "108.3233178"},
            {"MASJID AGUNG - ALUN - ALUN", "https://cctv.indramayukab.go.id/hls-stream/alun-alun/index.m3u8", "-6.3263042", "108.3222944"},
            {"MASJID AGUNG - S. PARMAN", "https://cctv.indramayukab.go.id/hls-stream/masjid-agung-s.parman/index.m3u8", "-6.3263042", "108.3222944"},
            {"PEREMPATAN BALONGAN", "https://cctv.indramayukab.go.id/hls-stream/perempatan-balongan/index.m3u8", "-6.361829", "108.373425"},
            {"PEREMPATAN BALONGAN - CIREBON", "https://cctv.indramayukab.go.id/hls-stream/balongan-cirebon/index.m3u8", "-6.361829", "108.373425"},
            {"PEREMPATAN KARTINI", "https://cctv.indramayukab.go.id/hls-stream/perempatan-kartini/index.m3u8", "-6.3260695", "108.3244359"},
            {"PEREMPATAN OLAHRAGA", "https://cctv.indramayukab.go.id/hls-stream/perempatan-olahraga/index.m3u8", "-6.3409918", "108.3374755"},
            {"PERTIGAAN PERAHU", "https://cctv.indramayukab.go.id/hls-stream/pertigaan-perahu/index.m3u8", "-6.3349931", "108.3335373"},
            {"PERTIGAAN PERAHU - ARAH TERMINAL", "https://cctv.indramayukab.go.id/hls-stream/perahu-arah-terminal/index.m3u8", "-6.3349931", "108.3335373"},
            {"POS DPRD INDRAMAYU", "https://cctv.indramayukab.go.id/hls-stream/pos-dprd/index.m3u8", "-6.3368923", "108.3355083"},
            {"SEPAT - DADAP", "https://cctv.indramayukab.go.id/hls-stream/cam-sepat/index.m3u8", "-6.4426865", "108.4494262"},
            {"SINDANG -  MT.HARYONO", "https://cctv.indramayukab.go.id/hls-stream/sindang--mt.haryono/index.m3u8", "-6.3328807", "108.318509"},
            {"SINDANG - TERUSAN", "https://cctv.indramayukab.go.id/hls-stream/sindang-terusan/index.m3u8", "-6.3328807", "108.318509"},
            {"SUKAURIP - RAWADALEM", "https://cctv.indramayukab.go.id/hls-stream/rawadalem/index.m3u8", "-6.3719323", "108.3696739"},
            {"TAMAN CIMANUK", "https://cctv.indramayukab.go.id/hls-stream/cimanuk/index.m3u8", "-6.3264631", "108.3215187"},
            {"TUTUPAN - DADAP", "https://cctv.indramayukab.go.id/hls-stream/cam-tutupan/index.m3u8", "-6.4512745", "108.4654193"},
            {"YOGYA - DPRD", "https://cctv.indramayukab.go.id/hls-stream/yogya-dprd/index.m3u8", "-6.3366353", "108.335244"},
        };
        List<Cam> l = new ArrayList<Cam>();
        for (String[] d : data) {
            l.add(new Cam(d[0], "Indramayu", "Diskominfo Kab. Indramayu / Indramayu Command Center — cctv.indramayukab.go.id", d[1], "hls", false)
                    .at(Double.parseDouble(d[2]), Double.parseDouble(d[3])));
        }
        return l;
    }

    /** Snapshot resmi ATCS Dishub Kabupaten Sumedang - https://atcs.sumedangkab.go.id (API publik /api/v1/public/cameras) (riset lanjutan 8 Des 2026). */
    public static List<Cam> sumedang() {
        String[][] data = {
            {"Alun-alun Utara - 1", "https://atcs.sumedangkab.go.id/api/v1/media/public-relay/f3f33a8f-2557-49fe-b334-27ca41ac5962/index.m3u8", "-6.848246", "107.927322"},
            {"Alun-alun Utara - 2", "https://atcs.sumedangkab.go.id/api/v1/media/public-relay/005f86b0-abfa-429d-9268-b49d812783c3/index.m3u8", "-6.848246", "107.927322"},
            {"BJB - 1", "https://atcs.sumedangkab.go.id/api/v1/media/public-relay/97f37b00-9feb-4f6e-8346-73150f411936/index.m3u8", "-6.854539", "107.92222"},
            {"BNI - 1", "https://atcs.sumedangkab.go.id/api/v1/media/public-relay/fb20b30d-2e8a-48d2-8407-d0261e386c90/index.m3u8", "-6.852883", "107.922564"},
            {"Cimayor - 1", "https://atcs.sumedangkab.go.id/api/v1/media/public-relay/c7507832-de90-4078-84fd-cfb8ec106be4/index.m3u8", "-6.832556", "107.935492"},
            {"Cisero", "https://atcs.sumedangkab.go.id/api/v1/media/public-relay/a266ecb7-cd0f-4d0a-bf1c-6463a67f1c6e/index.m3u8", "-6.847326", "107.94386"},
            {"Griya Plaza Sumedang - 1", "https://atcs.sumedangkab.go.id/api/v1/media/public-relay/f6f1acac-43b1-40a6-8b53-494155576973/index.m3u8", "-6.840465", "107.925986"},
            {"LAPAS - 1", "https://atcs.sumedangkab.go.id/api/v1/media/public-relay/6eee1a6d-01aa-4121-b2bf-99e53ae3a5dd/index.m3u8", "-6.860276", "107.921375"},
            {"MPP - 1", "https://atcs.sumedangkab.go.id/api/v1/media/public-relay/e3e93420-1f29-47b4-b228-96fbad4b97e3/index.m3u8", "-6.860299", "107.920144"},
            {"Padasuka - 1", "https://atcs.sumedangkab.go.id/api/v1/media/public-relay/40a54e69-4f67-4077-9830-5140fd77fa5a/index.m3u8", "-6.849599", "107.913321"},
            {"Simpang Alamsari - 1", "https://atcs.sumedangkab.go.id/api/v1/media/public-relay/04670d9f-a82b-43bf-97e2-2847cb06945a/index.m3u8", "-6.83542", "107.930117"},
            {"Simpang Alamsari - 2", "https://atcs.sumedangkab.go.id/api/v1/media/public-relay/3d7db66b-9708-4aab-96ff-396ce34eba3d/index.m3u8", "-6.83542", "107.930117"},
            {"Simpang Alamsari - 5", "https://atcs.sumedangkab.go.id/api/v1/media/public-relay/e2caea76-60fa-4270-881e-b5c9bc85e1f8/index.m3u8", "-6.83542", "107.930117"},
            {"Simpang Anggrek - 2", "https://atcs.sumedangkab.go.id/api/v1/media/public-relay/33794ef8-1da4-40cc-845b-24bcfa125ac3/index.m3u8", "-6.838971", "107.926898"},
            {"Simpang Binokasih - 1", "https://atcs.sumedangkab.go.id/api/v1/media/public-relay/57f146be-b00b-4608-8c94-bc8b4224d39c/index.m3u8", "-6.860443", "107.9164"},
            {"Simpang Binokasih - 2", "https://atcs.sumedangkab.go.id/api/v1/media/public-relay/130e53c9-3924-4487-8f85-67e30d425436/index.m3u8", "-6.860443", "107.9164"},
            {"Simpang Binokasih - 2.1", "https://atcs.sumedangkab.go.id/api/v1/media/public-relay/35243638-9b92-4026-a2e4-a27b2decb652/index.m3u8", "-6.860443", "107.9164"},
            {"Simpang Kejaksaan - 1", "https://atcs.sumedangkab.go.id/api/v1/media/public-relay/9d28d300-1991-43ff-bc9d-2c8502934f26/index.m3u8", "-6.859268", "107.921448"},
            {"Simpang Ojolali - 1", "https://atcs.sumedangkab.go.id/api/v1/media/public-relay/946ade41-8e6c-4538-af54-47218a2a9c22/index.m3u8", "-6.841265", "107.925761"},
            {"Simpang Pajaji - 1", "https://atcs.sumedangkab.go.id/api/v1/media/public-relay/a212fbfc-6a60-44f7-9216-b49e8c3350dd/index.m3u8", "-6.849979", "107.923336"},
            {"Simpang RSUD -1", "https://atcs.sumedangkab.go.id/api/v1/media/public-relay/8bcad124-4105-41d8-882b-1882bb9a801e/index.m3u8", "-6.857133", "107.921748"},
            {"Simpang Taman Endog - 1", "https://atcs.sumedangkab.go.id/api/v1/media/public-relay/1cefcddf-1aa8-4900-9a7d-32fc877f2723/index.m3u8", "-6.847321", "107.924033"},
            {"Taman endog 2 - 1", "https://atcs.sumedangkab.go.id/api/v1/media/public-relay/f9c8240e-3f3d-4df3-810c-409463c3cb39/index.m3u8", "-6.847321", "107.924033"},
            {"UPI - 1", "https://atcs.sumedangkab.go.id/api/v1/media/public-relay/c008e09b-6052-40cf-a6ee-57f91b1c3548/index.m3u8", "-6.837309", "107.928271"},
        };
        List<Cam> l = new ArrayList<Cam>();
        for (String[] d : data) {
            l.add(new Cam(d[0], "Sumedang", "ATCS Dishub Kabupaten Sumedang - https://atcs.sumedangkab.go.id (API publik /api/v1/public/cameras)", d[1], "hls", false)
                    .at(Double.parseDouble(d[2]), Double.parseDouble(d[3])));
        }
        return l;
    }

    /** Snapshot resmi ATCS Dishub Kab. Ciamis — atcs.ciamiskab.go.id (riset lanjutan 8 Des 2026). */
    public static List<Cam> ciamis() {
        String[][] data = {
            {"Simpang Tonjong Arah Tyara", "https://ams.ciamiskab.go.id:5443/LiveApp/streams/XMUXif4e7LYm1dgs11233744357045.m3u8"},
            {"Simpang Rumah Sakit", "https://ams.ciamiskab.go.id:5443/LiveApp/streams/qICgFGuVziCYmcpL29436246801255.m3u8"},
            {"Simpang Graha Arah Kodim", "https://ams.ciamiskab.go.id:5443/LiveApp/streams/hh6qhYgQ4PQFkmEy11620099659764.m3u8"},
            {"Simpang Cirahong Arah Pahlawan", "https://ams.ciamiskab.go.id:5443/LiveApp/streams/ZWkyJ1Y0nbyfPDX6115497951775580.m3u8"},
            {"Simpang Pahlawan Arah Tasik", "https://ams.ciamiskab.go.id:5443/LiveApp/streams/X05ielUCi3yg0qGw11383012047454.m3u8"},
            {"Simpang Pusaka Arah Ramona", "https://ams.ciamiskab.go.id:5443/LiveApp/streams/lwIqNcCk4X9zcERz12099901714808.m3u8"},
            {"Simpang Cirahong Arah Nagrak", "https://ams.ciamiskab.go.id:5443/LiveApp/streams/087972640406421621987862.m3u8"},
            {"Simpang Tonjong Arah Alun Alun", "https://ams.ciamiskab.go.id:5443/LiveApp/streams/2lXC4ckpEIMOOeu812101585077277.m3u8"},
            {"Simpang Ramona Arah Alun alun", "https://ams.ciamiskab.go.id:5443/LiveApp/streams/2qLLaZwZ84dVBWiI11686757500847.m3u8"},
            {"Simpang Pahlawan Arah Ciamis", "https://ams.ciamiskab.go.id:5443/LiveApp/streams/T1RDCka4hOT8XaYA12331511488363.m3u8"},
            {"Simpang Kodim", "https://ams.ciamiskab.go.id:5443/LiveApp/streams/gLLoY1uqLSTTHKHN11918887577126.m3u8"},
            {"Simpang Pahlawan Arah Benteng", "https://ams.ciamiskab.go.id:5443/LiveApp/streams/jfBkbIf4VOZN1pqr12222132016316.m3u8"},
            {"Simpang Graha Arah Pusaka", "https://ams.ciamiskab.go.id:5443/LiveApp/streams/mlyBgXYmbs62oPK1115697332827732.m3u8"},
            {"Simpang Ramona Arah Stasiun", "https://ams.ciamiskab.go.id:5443/LiveApp/streams/9eeihg8mCPjdSPZA11438123584949.m3u8"},
            {"Simpang Ramona Arah Pusaka", "https://ams.ciamiskab.go.id:5443/LiveApp/streams/b9oVcRmb6mygovh711323506940850.m3u8"},
            {"Simpang Kodim Arah Islamic Center", "https://ams.ciamiskab.go.id:5443/LiveApp/streams/pSKFpYiCGcyKWWb812166747317920.m3u8"},
            {"Simpang Pasar Ciamis Arah Graha", "https://ams.ciamiskab.go.id:5443/LiveApp/streams/Gil7iBjt6ifeZweD11492401663749.m3u8"},
            {"Simpang Kodim Arah Banjar", "https://ams.ciamiskab.go.id:5443/LiveApp/streams/llKMI6Md87NqN3AA11768312384889.m3u8"},
            {"SP. Lokasana", "https://ams.ciamiskab.go.id:5443/LiveApp/streams/JxZImmEqsMsGIkvl11101292506546.m3u8"},
            {"Simpang Lokasana Arah Alun Alun", "https://ams.ciamiskab.go.id:5443/LiveApp/streams/6iDzPLcO3yq4pBzp11977624022919.m3u8"},
        };
        List<Cam> l = new ArrayList<Cam>();
        for (String[] d : data) {
            l.add(new Cam(d[0], "Ciamis", "ATCS Dishub Kab. Ciamis — atcs.ciamiskab.go.id", d[1], "hls", false));
        }
        return l;
    }

    /** Snapshot resmi CCTV Publik Kab. Tasikmalaya — cctv.tasikmalayakab.go.id (Pemkab Tasikmalaya) (riset lanjutan 8 Des 2026). */
    public static List<Cam> kabTasikmalaya() {
        String[][] data = {
            {"Pos Tapal Kuda Salawu", "https://cctv.tasikmalayakab.go.id/hls/public/tapal-kuda/index.m3u8", "-7.3439567", "107.9643907"},
            {"Simpang Alun-alun Singaparna", "https://cctv.tasikmalayakab.go.id/hls/public/alun2-singaparna/index.m3u8", "-7.349565", "108.1111423"},
            {"Jl Raya depan Masjid Agung Rajapolah", "https://cctv.tasikmalayakab.go.id/hls/public/rajapolah-depan-kaum/index.m3u8", "-7.2200185", "108.1903801"},
            {"Alun-alun Manonjaya", "https://cctv.tasikmalayakab.go.id/hls/public/alun2-manonjaya/index.m3u8", "-7.350982", "108.3080328"},
            {"Jl. Raya Karangnunggal", "https://cctv.tasikmalayakab.go.id/hls/public/jl-raya-karangnunggal/index.m3u8", "0.0", "0.0"},
            {"Jl. Raya Lingkar Gentong Kadipaten", "https://cctv.tasikmalayakab.go.id/hls/public/gentong-kadipaten/index.m3u8", "-7.1176243", "108.1320199"},
            {"Jl. Raya Cipatujah", "https://cctv.tasikmalayakab.go.id/hls/public/jl-raya-cipatujah/index.m3u8", "0.0", "0.0"},
            {"Gerbang Pemda", "https://cctv.tasikmalayakab.go.id/hls/public/gerbang-pemda/index.m3u8", "0.0", "0.0"},
        };
        List<Cam> l = new ArrayList<Cam>();
        for (String[] d : data) {
            l.add(new Cam(d[0], "Kab. Tasikmalaya", "CCTV Publik Kab. Tasikmalaya — cctv.tasikmalayakab.go.id (Pemkab Tasikmalaya)", d[1], "hls", false)
                    .at(Double.parseDouble(d[2]), Double.parseDouble(d[3])));
        }
        return l;
    }

    /** Snapshot resmi Dinas Perhubungan Kabupaten Bogor — ITS/ATCS Kabupaten Bogor (itscctv-dishub.bogorkab.go.id) (riset lanjutan 8 Des 2026). */
    public static List<Cam> kabBogor() {
        String[][] data = {
            {"Simpang Bappenda 1", "https://itscctv-dishub.bogorkab.go.id/stream/BAPPENDA1/index.m3u8", "-6.484866", "106.835879"},
            {"Simpang Bappenda", "https://itscctv-dishub.bogorkab.go.id/stream/BAPPENDA/index.m3u8", "-6.484866", "106.835879"},
            {"Simpang Bappenda 2", "https://itscctv-dishub.bogorkab.go.id/stream/BAPPENDA2/index.m3u8", "-6.484866", "106.835879"},
            {"Simpang Bappenda 3", "https://itscctv-dishub.bogorkab.go.id/stream/BAPPENDA3/index.m3u8", "-6.484866", "106.835879"},
            {"Simpang Ciawi 1", "https://itscctv-dishub.bogorkab.go.id/stream/CIAWI1/index.m3u8", "-6.655799", "106.847146"},
            {"Simpang Ciawi 2", "https://itscctv-dishub.bogorkab.go.id/stream/CIAWI2/index.m3u8", "-6.655799", "106.847146"},
            {"Simpang Ciawi 3", "https://itscctv-dishub.bogorkab.go.id/stream/CIAWI3/index.m3u8", "-6.655799", "106.847146"},
            {"Simpang Ciawi", "https://itscctv-dishub.bogorkab.go.id/stream/CIAWI/index.m3u8", "-6.655799", "106.847146"},
            {"Simpang Cibinong", "https://itscctv-dishub.bogorkab.go.id/stream/CIBINONG/index.m3u8", "-6.465406", "106.855573"},
            {"Simpang Cikaret", "https://itscctv-dishub.bogorkab.go.id/stream/CIKARET/index.m3u8", "-6.477931", "106.84496"},
            {"Simpang Gadog 1", "https://itscctv-dishub.bogorkab.go.id/stream/GADOG1/index.m3u8", "-6.655415", "106.859108"},
            {"Simpang Gadog 2", "https://itscctv-dishub.bogorkab.go.id/stream/GADOG2/index.m3u8", "-6.655415", "106.859108"},
            {"Simpang Gadog 3", "https://itscctv-dishub.bogorkab.go.id/stream/GADOG3/index.m3u8", "-6.655415", "106.859108"},
            {"Simpang Gadog (PTZ)", "https://itscctv-dishub.bogorkab.go.id/stream/GADOG/index.m3u8", "-6.655415", "106.859108"},
            {"Simpang Kantor Dishub", "https://itscctv-dishub.bogorkab.go.id/stream/KANTORDISHUB/index.m3u8", "-6.530293", "106.82958"},
            {"Simpang Pdam 1", "https://itscctv-dishub.bogorkab.go.id/stream/PDAM2/index.m3u8", "-6.482619", "106.817786"},
            {"Simpang Pdam", "https://itscctv-dishub.bogorkab.go.id/stream/PDAM/index.m3u8", "-6.482619", "106.817786"},
            {"Simpang Pdam 2", "https://itscctv-dishub.bogorkab.go.id/stream/PDAM1/index.m3u8", "-6.482619", "106.817786"},
            {"Simpang Pdam 4", "https://itscctv-dishub.bogorkab.go.id/stream/PDAM3/index.m3u8", "-6.482619", "106.817786"},
            {"Simpang Pdam PTZ (Kanal 5)", "https://itscctv-dishub.bogorkab.go.id/stream/PDAM4/index.m3u8", "-6.482619", "106.817786"},
            {"Simpang Pemda 1", "https://itscctv-dishub.bogorkab.go.id/stream/PEMDA1/index.m3u8", "-6.485058", "106.843667"},
            {"Simpang Pemda", "https://itscctv-dishub.bogorkab.go.id/stream/PEMDA/index.m3u8", "-6.485058", "106.843667"},
            {"Simpang Pemda 2", "https://itscctv-dishub.bogorkab.go.id/stream/PEMDA2/index.m3u8", "-6.485058", "106.843667"},
            {"Simpang Pemda 3", "https://itscctv-dishub.bogorkab.go.id/stream/PEMDA3/index.m3u8", "-6.485058", "106.843667"},
            {"Simpang Sentul 1", "https://itscctv-dishub.bogorkab.go.id/stream/SENTUL1/index.m3u8", "-6.518387", "106.836096"},
            {"Simpang Sentul", "https://itscctv-dishub.bogorkab.go.id/stream/SENTUL/index.m3u8", "-6.518387", "106.836096"},
            {"Simpang Sentul 2", "https://itscctv-dishub.bogorkab.go.id/stream/SENTUL2/index.m3u8", "-6.518387", "106.836096"},
            {"Simpang Sentul 3", "https://itscctv-dishub.bogorkab.go.id/stream/SENTUL3/index.m3u8", "-6.518387", "106.836096"},
            {"Simpang Sentul 4", "https://itscctv-dishub.bogorkab.go.id/stream/SENTUL4/index.m3u8", "-6.518387", "106.836096"},
            {"Taman Safari", "https://itscctv-dishub.bogorkab.go.id/stream/TAMANSAFARI/index.m3u8", "-6.687401", "106.94012"},
        };
        List<Cam> l = new ArrayList<Cam>();
        for (String[] d : data) {
            l.add(new Cam(d[0], "Kab. Bogor", "Dinas Perhubungan Kabupaten Bogor — ITS/ATCS Kabupaten Bogor (itscctv-dishub.bogorkab.go.id)", d[1], "hls", false)
                    .at(Double.parseDouble(d[2]), Double.parseDouble(d[3])));
        }
        return l;
    }

    /** Snapshot resmi Diskominfo Kab. Kebumen - CCTV Kabupaten Kebumen (cctv.kebumenkab.go.id), server stream MediaMTX stream.kebumenkab.go.id (riset lanjutan 8 Des 2026). */
    public static List<Cam> kebumen() {
        String[][] data = {
            {"Jl. Soetta", "https://stream.kebumenkab.go.id/cam1/", "-7.670680550168708", "109.66064417508508"},
            {"Jl. Soetta", "https://stream.kebumenkab.go.id/cam2/", "-7.670572452549908", "109.65985236260299"},
            {"Jl. Simpang 4 (SMP N 5 Kebumen)", "https://stream.kebumenkab.go.id/cam3/", "-7.669898659144561", "109.65530276302371"},
            {"Jl. Merdeka (Timur 1)", "https://stream.kebumenkab.go.id/cam4/", "-7.668414", "109.652847"},
            {"Jl. Merdeka (Timur 2)", "https://stream.kebumenkab.go.id/cam5/", "-7.668743", "109.652844"},
            {"Alun-Alun (Parkiran Timur)", "https://stream.kebumenkab.go.id/cam6/", "-7.668121", "109.652412"},
            {"Alun-Alun (Parkiran Selatan & Fitnes)", "https://stream.kebumenkab.go.id/cam7/", "-7.669164", "109.652318"},
            {"Alun-Alun (Pos Keamanan)", "https://stream.kebumenkab.go.id/cam8/", "-7.669294", "109.651148"},
            {"Alun-Alun (Selatan-Barat)", "https://stream.kebumenkab.go.id/cam9/", "-7.669316", "109.651687"},
            {"Alun-Alun (Selatan-Timur)", "https://stream.kebumenkab.go.id/cam10/", "-7.669334", "109.651981"},
            {"Alun-Alun (Fitnes)", "https://stream.kebumenkab.go.id/cam11/", "-7.669368", "109.652292"},
            {"Alun-Alun (Pintu Masuk Timur)", "https://stream.kebumenkab.go.id/cam12/", "-7.668696", "109.652516"},
            {"Alun-Alun (Pintu Keluar Timur)", "https://stream.kebumenkab.go.id/cam13/", "-7.668881", "109.652566"},
            {"Alun-Alun (Toilet Utara-Timur)", "https://stream.kebumenkab.go.id/cam14/", "-7.667836", "109.652326"},
            {"Alun-Alun (Lapangan Utara-Timur)", "https://stream.kebumenkab.go.id/cam18/", "-7.667967", "109.651973"},
            {"Alun-Alun (Air Mancur Timur)", "https://stream.kebumenkab.go.id/cam19/", "-7.667817", "109.65203"},
            {"Alun-Alun (Air Mancur Barat)", "https://stream.kebumenkab.go.id/cam15/", "-7.667832", "109.651499"},
            {"Alun-Alun (Teater)", "https://stream.kebumenkab.go.id/cam16/", "-7.667881", "109.651021"},
            {"Alun-Alun (Pintu Keluar Barat)", "https://stream.kebumenkab.go.id/cam17/", "-7.66861", "109.650934"},
            {"Alun-Alun (Pintu Masuk Barat)", "https://stream.kebumenkab.go.id/cam22/", "-7.668938", "109.651048"},
            {"Alun-Alun (Parkiran Barat)", "https://stream.kebumenkab.go.id/cam20/", "-7.668655", "109.651099"},
            {"Alun-Alun (Lapangan Utara Barat)", "https://stream.kebumenkab.go.id/cam21/", "-7.668038", "109.650996"},
            {"Jl. Depan Pendopo", "https://stream.kebumenkab.go.id/cam23/", "-7.667575", "109.651655"},
            {"Jl. Depan DPRD", "https://stream.kebumenkab.go.id/cam24/", "-7.669723", "109.651861"},
            {"Simpang 4 - Polres (Selatan)", "https://stream.kebumenkab.go.id/cam25/", "-7.676211", "109.670558"},
            {"Simpang 4 - Polres (Barat)", "https://stream.kebumenkab.go.id/cam26/", "-7.676104", "109.670392"},
            {"Simpang 4 - Polres (Utara)", "https://stream.kebumenkab.go.id/cam27/", "-7.675882", "109.67059"},
            {"Simpang 4 - Polres (Tengah)", "https://stream.kebumenkab.go.id/cam28/", "-7.676108", "109.670647"},
            {"Jl. Merdeka (Pintu Komplek Setda)", "https://stream.kebumenkab.go.id/cam29/", "-7.668676", "109.65288"},
            {"Jl. Soetta (Pintu Masuk Disparpud)", "https://stream.kebumenkab.go.id/cam30/", "-7.669763", "109.653454"},
        };
        List<Cam> l = new ArrayList<Cam>();
        for (String[] d : data) {
            l.add(new Cam(d[0], "Kebumen", "Diskominfo Kab. Kebumen - CCTV Kabupaten Kebumen (cctv.kebumenkab.go.id), server stream MediaMTX stream.kebumenkab.go.id", d[1], "web", false)
                    .at(Double.parseDouble(d[2]), Double.parseDouble(d[3])));
        }
        return l;
    }

    /** Snapshot resmi Dinkominfo Kab. Temanggung - CityWatch TMG / CCTV Publik Kab. Temanggung (cctv.temanggungkab.go.id) (riset lanjutan 8 Des 2026). */
    public static List<Cam> temanggung() {
        String[][] data = {
            {"CCTV Bulu", "https://cctv.temanggungkab.go.id/stream/hls/3f9c2e4b-8a6d-4f91-b7e2-1a6c9d4b52e1/index.m3u8", "-7.2907082", "110.1313228"},
            {"CCTV Candiroto", "https://cctv.temanggungkab.go.id/stream/hls/f6e8d2b7-4c5d-41de-9c3a-9a9f1b8a0a0a/index.m3u8", "-7.1732121", "110.0660405"},
            {"CCTV Carikan Ngadirejo", "https://cctv.temanggungkab.go.id/stream/hls/2c7a0f13-18d4-4c6e-8b1f-41b3b6e1a008/index.m3u8", "-7.238433", "110.0561362"},
            {"CCTV Depan Kominfo / MPP", "https://cctv.temanggungkab.go.id/stream/hls/a8d7b9c1-2e5f-4c3a-9f6b-7e1d8c4a2b90/index.m3u8", "-7.3193228", "110.1851314"},
            {"CCTV Depan Polsek Kranggan", "https://cctv.temanggungkab.go.id/stream/hls/0d73e4e1-bb69-4d91-8c6f-93c01f8c8205/index.m3u8", "-7.3502247", "110.2129875"},
            {"CCTV Geneng-Kaloran", "https://cctv.temanggungkab.go.id/stream/hls/6b4a1e88-7c12-4d7f-90ad-1d28c9b02c03/index.m3u8", "-7.3150914", "110.1990811"},
            {"CCTV Geneng-Walitelon", "https://cctv.temanggungkab.go.id/stream/hls/9a7d2f3e-6a44-4c9e-9c7f-1b3a9e0f6d02/index.m3u8", "-7.3151071", "110.1989334"},
            {"CCTV Jumo 1", "https://cctv.temanggungkab.go.id/stream/hls/2e8b4c7d-5a6f-4e91-9d77-1f3a6b7c1010/index.m3u8", "-7.227915", "110.1105263"},
            {"CCTV Jumo 2", "https://cctv.temanggungkab.go.id/stream/hls/9c6e7a3b-1f2d-4b91-8a44-5e6f7a8b1111/index.m3u8", "-7.2273529", "110.1052052"},
            {"CCTV Kaliampo Pringsurat", "https://cctv.temanggungkab.go.id/stream/hls/4fa1c7de-7e3a-4b2f-98b2-7e4a2b91fa06/index.m3u8", "-7.362649", "110.2775136"},
            {"CCTV Kaloran", "https://cctv.temanggungkab.go.id/stream/hls/8a7d6c5b-4e3f-4b21-9c10-2f3e4d5c1515/index.m3u8", "-7.2688361", "110.2431882"},
            {"CCTV Kandangan", "https://cctv.temanggungkab.go.id/stream/hls/e1f4a6b8-9c2d-4a0e-9b55-7c8d9e0f1212/index.m3u8", "-7.2543551", "110.1856665"},
            {"CCTV Kedu", "https://cctv.temanggungkab.go.id/stream/hls/1b2c3d4e-5f6a-4b91-8c77-9d0e1f2a1616/index.m3u8", "-7.2768128", "110.1524485"},
            {"CCTV Kranggan-Pringsurat", "https://cctv.temanggungkab.go.id/stream/hls/c12f4d2e-88b4-4a77-a9ef-8b22b9a5b104/index.m3u8", "-7.3500182", "110.2133431"},
            {"CCTV Maron", "https://cctv.temanggungkab.go.id/stream/hls/6b9f0c8a-1e7d-4f2b-8a91-0d3c5e6f1313/index.m3u8", "-7.2990237", "110.1776206"},
            {"CCTV Parakan Kecamatan", "https://cctv.temanggungkab.go.id/stream/hls/5c7a9e21-9b4f-47e3-88f1-0c2d4a6b0c0c/index.m3u8", "-7.2805364", "110.1004556"},
            {"CCTV Pasar Kliwon Temanggung", "https://cctv.temanggungkab.go.id/stream/hls/3f1c9e5a-2d4c-4f19-8a21-6a2a3c6c7c01/index.m3u8", "-7.3173082", "110.180837"},
            {"CCTV Pasar Ngadirejo", "https://cctv.temanggungkab.go.id/stream/hls/8b3e6f5a-1c44-4e92-b4b3-0d6f2e21b009/index.m3u8", "-7.240752", "110.0624761"},
            {"CCTV PDAM Parakan", "https://cctv.temanggungkab.go.id/stream/hls/a1e7c9b4-5f6a-4f18-b03a-9f2b6c7d0d0d/index.m3u8", "-7.2873054", "110.0929991"},
            {"CCTV Perempatan BCA", "https://cctv.temanggungkab.go.id/stream/hls/1a9d4b0c-3f2e-4b41-b17c-7e4d5c3b0b0b/index.m3u8", "-7.3164955", "110.1771925"},
            {"CCTV Pikatan", "https://cctv.temanggungkab.go.id/stream/hls/f1e2d3c4-b5a6-4f91-9c88-7e6d5c4b1818/index.m3u8", "-7.3356182", "110.1812169"},
            {"CCTV Pringsurat", "https://cctv.temanggungkab.go.id/stream/hls/7d88c0a9-5a47-43aa-8c55-9c1a3b5f9807/index.m3u8", "-7.358251", "110.2871288"},
            {"CCTV Sari Ayam 2", "https://cctv.temanggungkab.go.id/stream/hls/7f2e6c0a-9d88-4b1f-8f21-4e7a9b6c0f0f/index.m3u8", "-7.2843647", "110.1097662"},
            {"CCTV Sariayam 1", "https://cctv.temanggungkab.go.id/stream/hls/4d8b1c7f-ec44-4a92-9e91-0a3b7c6d0e0e/index.m3u8", "-7.2843319", "110.1100273"},
            {"CCTV Satpol", "https://cctv.temanggungkab.go.id/stream/hls/3d5e9b6f-8c2a-4a91-b7d0-1e2f3c4b1414/index.m3u8", "-7.2980027", "110.1830558"},
            {"CCTV Simpang 4 Geneng IP Dome", "https://cctv.temanggungkab.go.id/stream/hls/7b3e9c41-5d8f-4a72-b1e6-9f2c8d7a4e13/index.m3u8", "-7.31506", "110.1987845"},
            {"CCTV Terminal Madureso", "https://cctv.temanggungkab.go.id/stream/hls/9e8d7c6b-5a4f-4e21-8b10-3c2d1e0f1717/index.m3u8", "-7.3296479", "110.1997263"},
        };
        List<Cam> l = new ArrayList<Cam>();
        for (String[] d : data) {
            l.add(new Cam(d[0], "Temanggung", "Dinkominfo Kab. Temanggung - CityWatch TMG / CCTV Publik Kab. Temanggung (cctv.temanggungkab.go.id)", d[1], "hls", false)
                    .at(Double.parseDouble(d[2]), Double.parseDouble(d[3])));
        }
        return l;
    }

    /** Snapshot resmi MIPP Pemkab Demak (mipp.demakkab.go.id/show/214 'CCTV Lalu Lintas') -> pantau.demak.online / demak.livecctv.id (LIVE CCTV Kab. Demak) (riset lanjutan 8 Des 2026). */
    public static List<Cam> demak() {
        String[][] data = {
            {"Balai Desa Kadilangu", "https://dmk01.livecctv.id/hls/demak_balai_desa_kadilangu/index.m3u8", "-6.898869", "110.647811"},
            {"Balai Desa Ngaluran - Desa Ngaluran - Kec. Karanganyar", "https://dmk02.livecctv.id/hls/demak_balai_desa_ngaluran_desa_ngaluran_kec_karanganyar_01/index.m3u8", "-6.868235", "110.726915"},
            {"Balai Desa Sidorejo - Desa Sidorejo - Kec. Sayung", "https://dmk02.livecctv.id/hls/demak_balai_desa_sidorejo_desa_sidorejo_kec_sayung_01/index.m3u8", "-6.889976", "110.555387"},
            {"Balaidesa Dukun - Desa Dukun - Kec. Karangtengah", "https://dmk02.livecctv.id/hls/demak_balaidesa_dukun_desa_dukun_kec_karangtengah_01/index.m3u8", "-6.9261", "110.576605"},
            {"Desa Rejosari - Kec. Karangtengah", "https://dmk02.livecctv.id/hls/demak_desa_rejosari_kec_karangtengah_03/index.m3u8", "-6.90488", "110.577692"},
            {"Desa Wonoagung - Kec. Karangtengah", "https://dmk02.livecctv.id/hls/demak_desa_wonoagung_kec_karangtengah_02/index.m3u8", "-6.867452", "110.555956"},
            {"Dukuh Sawi RT.01 RW.13 - Desa Sumberejo- Kec. Bonang", "https://dmk02.livecctv.id/hls/demak_dukuh_sawi_rt01_rw13_desa_sumberejo_kec_bonang_02/index.m3u8", "-6.895181", "110.570594"},
            {"DUSUN KARANGGAWANG DESA SIDOREJO -  KEC. SAYUNG", "https://dmk02.livecctv.id/hls/demak_karanggawang_sidorejo_sayung/index.m3u8", "-6.889074", "110.555029"},
            {"Dusun Kebongunung - Desa Mangunjiwan - Kec. Demak", "https://dmk02.livecctv.id/hls/demak_dusun_kebongunung_desa_mangunjiwan_kec_demak/index.m3u8", "-6.883412", "110.620894"},
            {"Dusun Kuripan Desa Sidorejo Kec. Sayung", "https://dmk02.livecctv.id/hls/demak_dusun_kuripan_desa_sidorejo_kec_sayung/index.m3u8", "-6.897619", "110.558902"},
            {"Gagung Jl. Lowo Ijo Belakang Masjid Baitul Manan 04/05 - Getas - Kec. Wonosalam", "https://dmk02.livecctv.id/hls/demak_gagung_jl_lowo_ijo_belakang_masjid_baitul_manan_0405_kec_wonosalam/index.m3u8", "-6.925297", "110.690089"},
            {"Gapura Masuk Desa Wonowoso - Kec. Karangtengah", "https://dmk02.livecctv.id/hls/demak_gapura_masuk_desa_wonowoso_kec_karangtengah_02/index.m3u8", "-6.921089", "110.572574"},
            {"Gatak (Tegalarum) RT.04 RW.03 - Desa Donorojo - Kec. Demak", "https://dmk02.livecctv.id/hls/demak_gatak_tegalarum_rt04_rw03_desa_donorojo_kec_demak_07/index.m3u8", "-6.889059", "110.609578"},
            {"Gatak RT.01 RW.03 - Desa Donorojo - Kec. Demak", "https://dmk02.livecctv.id/hls/demak_gatak_rt01_rw03_desa_donorojo_kec_demak_06/index.m3u8", "-6.889293", "110.607903"},
            {"Gatak RT.02 RW.03 - Desa Donorojo - Kec. Demak", "https://dmk02.livecctv.id/hls/demak_gatak_rt02_rw03_desa_donorojo_kec_demak_09/index.m3u8", "-6.889456", "110.608789"},
            {"Gatak RT.03 RW.03 - Desa Donorojo - Kec. Demak", "https://dmk02.livecctv.id/hls/demak_gatak_rt03_rw03_desa_donorojo_kec_demak_05/index.m3u8", "-6.889211", "110.607479"},
            {"Gg. Melati Harjo RT.04 RW.01 - Desa Tempuran - Kec. Demak", "https://dmk02.livecctv.id/hls/demak_gg_melati_harjo_rt04_rw01_desa_tempuran_kec_demak_03/index.m3u8", "-6.878885", "110.649801"},
            {"Gg. Ringin RT.03 RW.02 Manyar - Desa Donorojo - Kec. Demak", "https://dmk02.livecctv.id/hls/demak_gg_ringin_rt03_rw02_manyar_desa_donorojo_kec_demak_03/index.m3u8", "-6.889856", "110.601771"},
            {"Gg.Depan Makam GETAS RT03/RW04 Kec. Wonosalam", "https://dmk02.livecctv.id/hls/demak_ggdepan_makam_getas_rt03rw04_kec_wonosalam_01/index.m3u8", "-6.930377", "110.691674"},
            {"Grojogan RT.01 RW.06 Sumberejo", "https://dmk02.livecctv.id/hls/demak_grojogan_rt01_rw06_sumberejo_07/index.m3u8", "-6.883988", "110.579795"},
            {"Grojogan RT.02 RW.06 Sumberejo", "https://dmk02.livecctv.id/hls/demak_grojogan_rt02_rw06_sumberejo_06/index.m3u8", "-6.885349", "110.579297"},
            {"Jalan Gaweng Arah Rejosari - Kec. Karangtengah", "https://dmk02.livecctv.id/hls/demak_jalan_gaweng_arah_rejosari_kec_karangtengah_01/index.m3u8", "-6.921277", "110.580303"},
            {"Jalan Masuk Dukuh Gagung RW.05 Desa Getas - Kec. Wonosalam", "https://dmk02.livecctv.id/hls/demak_jalan_masuk_dukuh_gagung_rw05_desa_getas_kec_wonosalam_04/index.m3u8", "-6.923661", "110.687579"},
            {"Jalan Moroasem Banjarsari  - Kec. Sayung", "https://dmk02.livecctv.id/hls/demak_jalan_moroasem_banjarsari_kec_karangtengah_01/index.m3u8", "-6.879645", "110.551645"},
            {"Jalan Protokol Wetan Desa Turirejo", "https://dmk01.livecctv.id/hls/demak_jalan_protokol_wetan_desa_turirejo/index.m3u8", "-6.840863", "110.676607"},
            {"Jalan Wonoagung - Kec. Karangtengah", "https://dmk02.livecctv.id/hls/demak_jalan_wonoagung_kec_karangtengah_03/index.m3u8", "-6.880756", "110.561232"},
            {"Jl. Beringin RT.01 RW.01 - Desa Tempuran - Kec. Demak", "https://dmk02.livecctv.id/hls/demak_live_cctv_jl_beringin_rt01_rw01_desa_tempuran_kec_demak_2/index.m3u8", "-6.882553", "110.649321"},
            {"Jl. Madrasah Getas RT.09 RW.04 - Desa Getas - Kec. Wonosalam", "https://dmk02.livecctv.id/hls/demak_jl_madrasah_getas_rt09_rw04_desa_getas_kec_wonosalam_06/index.m3u8", "-6.929764", "110.69179"},
            {"Jl. Pertigaan Arah Istambul Kec. Karangtengah", "https://dmk02.livecctv.id/hls/demak_jl_pertigaan_arah_istambul_kec_karangtengah_01/index.m3u8", "-6.861987", "110.533264"},
            {"Karangsambung 01/01 Desa Kendaldoyong", "https://dmk01.livecctv.id/hls/demak_karangsambung_01_01_desa_kendaldoyong/index.m3u8", "-6.931825", "110.641859"},
            {"Kavling Jogoloyo Asri - Kec. Demak", "https://dmk02.livecctv.id/hls/demak_kavling_jogoloyo_asri_kec_demak_01/index.m3u8", "-6.904449", "110.638709"},
            {"Kebongunung RT.02/RW.05 Kel. Mangunjiwan Kec. Demak", "https://dmk02.livecctv.id/hls/demak_kebongunung_rt02rw05_kel_mangunjiwan_kec_demak_01/index.m3u8", "-6.88397", "110.622358"},
            {"Kp. Tembiring RT.07/RW.03 Kel. Bintoro Kec. Demak", "https://dmk02.livecctv.id/hls/demak_kp_tembiring_rt07rw03_kel_bintoro_kec_demak_01/index.m3u8", "-6.90306", "110.640552"},
            {"Langgar Tengah RT.03 RW.05 Gagung - Getas- Kec. Wonosalam", "https://dmk02.livecctv.id/hls/demak_langgar_tengah_rt03_rw05_gagung_getas_kec_wonosalam_02/index.m3u8", "-6.925226", "110.69109"},
            {"Manyar RT.05 RW.02 - Desa Donorojo - Kec. Demak", "https://dmk02.livecctv.id/hls/demak_manyar_rt05_rw02_desa_donorojo_kec_demak_08/index.m3u8", "-6.889502", "110.603112"},
            {"Masjid Al-Muttaqin - Desa Tempuran - Kec. Demak", "https://dmk02.livecctv.id/hls/demak_masjid_al_muttaqin_desa_tempuran_kec_demak/index.m3u8", "-6.88118", "110.648792"},
            {"Masjid At-Taqwa Desa Banjarsari - Kec. Gajah", "https://dmk02.livecctv.id/hls/demak_waduk_desa_banjarsari_kec_gajah/index.m3u8", "-6.894415", "110.747384"},
            {"Masjid Desa Pidodo - Kec. Bonang", "https://dmk02.livecctv.id/hls/demak_masjid_desa_pidodo_kec_bonang_01/index.m3u8", "-6.869793", "110.571386"},
            {"Masjid Jami' Al Ikhlas Bogorame Demak Kec. Demak", "https://dmk02.livecctv.id/hls/demak_masjid_jami_al_ikhlas_bogorame_demak_kec_demak_cam_1/index.m3u8", "-6.899566", "110.632331"},
            {"Masjid Jami' Baitul Mutaqin - Desa Kalianyar - Kec. Wonosalam", "https://dmk02.livecctv.id/hls/demak_masjid_jami_baitul_mutaqin_desa_kalianyar_kec_wonosalam/index.m3u8", "-6.951964", "110.681566"},
            {"Perbatasan Selatan Desa Turirejo", "https://dmk01.livecctv.id/hls/demak_perbatasan_selatan_desa_turirejo/index.m3u8", "-6.838391", "110.668255"},
            {"Pertigaaan Jembatan Dusun Kebongunung 1 Mangunjiwan - Kec. Demak", "https://dmk02.livecctv.id/hls/demak_pertigaaan_jembatan_dusun_kebongunung_1_mangunjiwan_kec_demak/index.m3u8", "-6.883008", "110.621408"},
            {"Pertigaan Bonang", "https://dmk01.livecctv.id/hls/demak_pertigaan_bonang/index.m3u8", "-6.8506766", "110.5930262"},
            {"Pertigaan Krajan Desa Kalianyar - Kec. Wonosalam", "https://dmk01.livecctv.id/hls/demak_pertigaan_krajan_desa_kalianyar_kec_wonosalam/index.m3u8", "-6.948812", "110.679646"},
            {"Pertigaan Masjid Gagung RT.02 RW.05 - Kec. Wonosalam", "https://dmk02.livecctv.id/hls/demak_pertigaan_masjid_gagung_rt02_rw05_kec_wonosalam_01/index.m3u8", "-6.924714", "110.690232"},
            {"Perum Alfa Residence 9 Kec. Demak", "https://dmk02.livecctv.id/hls/demak_perum_alfa_residence_9_kec_demak/index.m3u8", "-6.882925", "110.626107"},
            {"Perumahan Griya Putra Mangunjiwan Asri Tahap 5 - Kec. Demak", "https://dmk02.livecctv.id/hls/demak_perumahan_griya_putra_mangunjiwan_asri_tahap_5_kec_demak/index.m3u8", "-6.895329", "110.624683"},
            {"Perumahan Kalikondang Pesona Asri RT.08 RW.01 - Kec. Demak", "https://dmk02.livecctv.id/hls/demak_perumahan_kalikondang_pesona_asri_rt08_rw01_kec_demak_04/index.m3u8", "-6.912649", "110.60398"},
            {"Pos Jaga Bogorame 01 - Kec. Demak", "https://dmk02.livecctv.id/hls/demak_jaga_bogorame_01_kec_demak_cam_04/index.m3u8", "-6.90133", "110.629062"},
            {"RT.01 RW.03 Desa Kalikondang- Kec. Demak", "https://dmk02.livecctv.id/hls/demak_rt01_rw03_desa_kalikondang_kec_demak_02/index.m3u8", "-6.91618", "110.602647"},
            {"RT.02 RW.03 Domenggalan Baru Bintoro - Kec. Demak", "https://dmk02.livecctv.id/hls/demak_rt02_rw03_domenggalan_baru_bintoro_kec_demak_cam_1_demak_smart_city_01/index.m3u8", "-6.8955515", "110.641058"},
            {"RT.02 RW.03 Domenggalan Baru Bintoro - Kec. Demak", "https://dmk02.livecctv.id/hls/demak_rt02_rw03_domenggalan_baru_bintoro_kec_demak/index.m3u8", "-6.8955515", "110.641058"},
            {"RT.03 RW.05 Perumahan Mustika - Jogoloyo Kec. Wonosalam", "https://dmk02.livecctv.id/hls/demak_rt03_rw05_perumahan_mustika_jogoloyo_kec_wonosalam/index.m3u8", "-6.908889", "110.621169"},
            {"RT.03 RW.06 Desa Kalianyar Depan Posyandu - Kec. Wonosalam", "https://dmk02.livecctv.id/hls/demak_rt03_rw06_desa_kalianyar_depan_posyandu_kec_wonosalam_02/index.m3u8", "-6.958673", "110.672436"},
            {"RT.06 RW.04 Desa Getas - Kec. Wonosalam", "https://dmk02.livecctv.id/hls/demak_rt06_rw04_desa_getas_kec_wonosalam_05/index.m3u8", "-6.928434", "110.692467"},
            {"RT.07 RW.08 Perum Taman Mangunjiwan Indah Kec. Demak", "https://dmk02.livecctv.id/hls/demak_rt07_rw08_perum_taman_mangunjiwan_indah_kec_demak_cam_2/index.m3u8", "-6.893305", "110.618961"},
            {"SD Negeri Wonoagung - Kec. Karangtengah", "https://dmk02.livecctv.id/hls/demak_sd_negeri_wonoagung_kec_karangtengah_02/index.m3u8", "-6.881231", "110.560933"},
            {"Taman Desa Turirejo", "https://dmk01.livecctv.id/hls/demak_taman_desa_turirejo/index.m3u8", "-6.838733", "110.67319"},
            {"Taman Impian Kalikondang Kec. Demak", "https://dmk02.livecctv.id/hls/demak_taman_impian_kalikondang_kec_demak_03/index.m3u8", "-6.911035", "110.594637"},
            {"JL. PANTURA SAYUNG DEMAK", "https://dmk01.livecctv.id/hls/demak_jl_pantura_sayung_demak_01/index.m3u8", "-6.945668", "110.496212"},
            {"JL. PANTURA SAYUNG DEMAK", "https://www.youtube.com/embed/FWJXdPvWk_I?autoplay=1&controls=0&disablekb=1&enablejsapi=1&fs=0&iv_load_policy=3&modestbranding=1&mute=0&playsinline=1&rel=0", "-6.945668", "110.496212"},
            {"ALUN - ALUN DEMAK", "https://dmk01.livecctv.id/hls/demak_alun_alun_demak_01/index.m3u8", "-6.8939455", "110.639072"},
            {"ALUN - ALUN DEMAK", "https://dmk01.livecctv.id/hls/demak_alun_alun_demak_02/index.m3u8", "-6.8939455", "110.639072"},
            {"PEREMPATAN PASAR MRANGGEN PTZ", "https://dmk01.livecctv.id/hls/demak_perempatan_pasar_mranggen_ptz_00/index.m3u8", "-7.024662", "110.510754"},
            {"PEREMPATAN PASAR MRANGGEN", "https://dmk01.livecctv.id/hls/demak_perempatan_pasar_mranggen_fix_01/index.m3u8", "-7.024662", "110.510754"},
            {"JL. PENGAPON DEMAK - DEMPET", "https://dmk01.livecctv.id/hls/demak_jl_pengapon_demak_dempet_01/index.m3u8", "-6.956357", "110.698148"},
            {"JL. PENGAPON DEMAK - DEMPET", "https://dmk01.livecctv.id/hls/demak_jl_pengapon_demak_dempet_02/index.m3u8", "-6.956357", "110.698148"},
            {"TRAFFIC LIGHT JL. SULTAN FATAH (SMP N 1) DEMAK", "https://dmk01.livecctv.id/hls/demak_traffic_light_jl_sultan_fatah_smp_n_1_demak_00/index.m3u8", "-6.905842", "110.624431"},
            {"TRAFFIC LIGHT JL. SULTAN FATAH (SMP N 1) DEMAK", "https://dmk01.livecctv.id/hls/demak_traffic_light_jl_sultan_fatah_smp_n_1_demak_02/index.m3u8", "-6.905842", "110.624431"},
            {"TRAFFIC LIGHT JL. SULTAN FATAH (SMP N 1) DEMAK", "https://dmk01.livecctv.id/hls/demak_traffic_light_jl_sultan_fatah_smp_n_1_demak_03/index.m3u8", "-6.905842", "110.624431"},
            {"EXIT TOL JL. LINGKAR DEMAK", "https://dmk01.livecctv.id/hls/demak_exit_tol_jl_lingkar_demak_02/index.m3u8", "-6.908566", "110.645548"},
            {"TRAFFIC LIGHT PERSIMPANGAN TRENGGULI DEMAK", "https://dmk01.livecctv.id/hls/demak_traffic_light_persimpangan_trengguli_demak_00/index.m3u8", "-6.87586", "110.6984"},
            {"TRAFFIC LIGHT PERSIMPANGAN TRENGGULI DEMAK", "https://dmk01.livecctv.id/hls/demak_traffic_light_persimpangan_trengguli_demak_02/index.m3u8", "-6.87586", "110.6984"},
            {"TRAFFIC LIGHT PERSIMPANGAN TRENGGULI DEMAK", "https://dmk01.livecctv.id/hls/demak_traffic_light_persimpangan_trengguli_demak_03/index.m3u8", "-6.87586", "110.6984"},
            {"TRAFFIC LIGHT JL. PANTURA JEBOR DEMAK", "https://dmk01.livecctv.id/hls/demak_traffic_light_jl_pantura_jebor_demak_01/index.m3u8", "-6.882496", "110.671116"},
            {"TRAFFIC LIGHT JL. PANTURA JEBOR DEMAK", "https://dmk01.livecctv.id/hls/demak_traffic_light_jl_pantura_jebor_demak_02/index.m3u8", "-6.882496", "110.671116"},
            {"TRAFFIC LIGHT JL. PANTURA JEBOR DEMAK", "https://dmk01.livecctv.id/hls/demak_traffic_light_jl_pantura_jebor_demak_03/index.m3u8", "-6.882496", "110.671116"},
            {"TRAFFIC LIGHT JL. LINGKAR JOGOLOYO DEMAK", "https://dmk01.livecctv.id/hls/demak_traffic_light_jl_lingkar_jogoloyo_demak_02/index.m3u8", "-6.908896", "110.634968"},
            {"TRAFFIC LIGHT JL. LINGKAR BOTOREJO DEMAK", "https://dmk01.livecctv.id/hls/demak_traffic_light_jl_lingkar_botorejo_demak_02/index.m3u8", "-6.901595", "110.652224"},
            {"JL. DEMAK - KUDUS PASAR KARANGANYAR", "https://dmk01.livecctv.id/hls/demak_jl_demak_kudus_pasar_karanganyar_ptz/index.m3u8", "-6.849223", "110.805433"},
            {"JL. DEMAK - KUDUS PASAR KARANGANYAR", "https://dmk01.livecctv.id/hls/demak_jl_demak_kudus_pasar_karanganyar_01/index.m3u8", "-6.849223", "110.805433"},
            {"PEREMPATAN PASAR KARANGAWEN", "https://dmk01.livecctv.id/hls/demak_perempatan_pasar_karangawen_01/index.m3u8", "-7.044865", "110.577868"},
            {"PASAR GAJAH", "https://dmk01.livecctv.id/hls/demak_pasar_gajah_01/index.m3u8", "-6.870452", "110.733622"},
            {"PASAR GAJAH", "https://dmk01.livecctv.id/hls/demak_pasar_gajah_02/index.m3u8", "-6.870452", "110.733622"},
            {"SIMPANG 6 ALUN-ALUN KEJAKSAAN - TAMAN PKK DEMAK", "https://dmk01.livecctv.id/hls/demak_simpang_6_alun_alun_kejaksaan_taman_pkk_demak_01/index.m3u8", "-6.895531", "110.638319"},
            {"SIMPANG 6 ALUN-ALUN KEJAKSAAN - TAMAN PKK DEMAK", "https://dmk01.livecctv.id/hls/demak_simpang_6_alun_alun_kejaksaan_taman_pkk_demak_02/index.m3u8", "-6.895531", "110.638319"},
            {"PERTIGAAN JEMBATAN KRACAAN DEMAK", "https://dmk01.livecctv.id/hls/demak_pertigaan_jembatan_kracaan_demak_00/index.m3u8", "-6.88887", "110.643223"},
            {"PERTIGAAN JEMBATAN KRACAAN DEMAK", "https://dmk01.livecctv.id/hls/demak_pertigaan_jembatan_kracaan_demak_01/index.m3u8", "-6.88887", "110.643223"},
            {"PEREMPATAN TERMINAL DEMAK", "https://dmk01.livecctv.id/hls/demak_perempatan_terminal_demak_01/index.m3u8", "-6.898225", "110.635722"},
            {"JL. PANTURA DEPAN PASAR BUYARAN DEMAK", "https://dmk01.livecctv.id/hls/demak_jl_pantura_depan_pasar_buyaran_demak_01/index.m3u8", "-6.917588", "110.601698"},
            {"PERTIGAAN DEPAN PASAR BINTORO DEMAK", "https://dmk01.livecctv.id/hls/demak_pertigaan_depan_pasar_bintoro_demak_01/index.m3u8", "-6.89039", "110.641167"},
            {"SIMPANG 3 STADIUN SULTAN FATAH", "https://dmk01.livecctv.id/hls/demak_simpang_3_stadiun_sultan_fatah_01/index.m3u8", "-6.900854", "110.628778"},
            {"SIMPANG 3 STADIUN SULTAN FATAH", "https://dmk01.livecctv.id/hls/demak_simpang_3_stadiun_sultan_fatah_02/index.m3u8", "-6.900854", "110.628778"},
            {"SIMPANG MAKAM PAHLAWAN", "https://dmk01.livecctv.id/hls/demak_simpang_makam_pahlawan_01/index.m3u8", "-6.889038", "110.632836"},
            {"SIMPANG MAKAM PAHLAWAN", "https://dmk01.livecctv.id/hls/demak_simpang_makam_pahlawan_02/index.m3u8", "-6.889038", "110.632836"},
            {"SIMPANG MAKAM PAHLAWAN", "https://dmk01.livecctv.id/hls/demak_simpang_makam_pahlawan_03/index.m3u8", "-6.889038", "110.632836"},
            {"PEREMPATAN KODIM APOTIK K24", "https://dmk01.livecctv.id/hls/demak_perempatan_kodim_apotik_k24_1/index.m3u8", "-6.891404", "110.640718"},
            {"PEREMPATAN KODIM APOTIK K24", "https://dmk01.livecctv.id/hls/demak_perempatan_kodim_apotik_k24_2/index.m3u8", "-6.891404", "110.640718"},
            {"SIMPANG 4 GARUDA", "https://dmk01.livecctv.id/hls/demak_simpang_4_garuda_1/index.m3u8", "-6.887973", "110.647188"},
            {"SIMPANG 4 GARUDA", "https://dmk01.livecctv.id/hls/demak_simpang_4_garuda_2/index.m3u8", "-6.887973", "110.647188"},
            {"PEREMPATAN JL. BHAYANGKARA DEMAK", "https://dmk01.livecctv.id/hls/demak_perempatan_jl_bhayangkara_demak_1/index.m3u8", "-6.893201", "110.634826"},
            {"PEREMPATAN JL. BHAYANGKARA DEMAK", "https://dmk01.livecctv.id/hls/demak_perempatan_jl_bhayangkara_demak_2/index.m3u8", "-6.893201", "110.634826"},
            {"JL. PANTURA ONGGORAWE JEMBATAN", "https://dmk01.livecctv.id/hls/demak_jl_pantura_onggorawe_jembatan_1/index.m3u8", "-6.931547", "110.540124"},
            {"JL. PANTURA ONGGORAWE JEMBATAN", "https://dmk01.livecctv.id/hls/demak_jl_pantura_onggorawe_jembatan_2/index.m3u8", "-6.931547", "110.540124"},
            {"U-TURN POM HALIM DEMAK", "https://dmk01.livecctv.id/hls/demak_u_turn_pom_halim_demak_1/index.m3u8", "-6.913528", "110.610387"},
            {"U-TURN POM HALIM DEMAK", "https://dmk01.livecctv.id/hls/demak_u_turn_pom_halim_demak_2/index.m3u8", "-6.913528", "110.610387"},
            {"SIMPANG DEGEGA MIJEN", "https://dmk01.livecctv.id/hls/demak_simpang_degega_mijen_01/index.m3u8", "-6.800915", "110.72688"},
            {"SIMPANG DEGEGA MIJEN", "https://dmk01.livecctv.id/hls/demak_simpang_degega_mijen_02/index.m3u8", "-6.800915", "110.72688"},
            {"SIMPANG DEGEGA MIJEN", "https://dmk01.livecctv.id/hls/demak_simpang_degega_mijen_03/index.m3u8", "-6.800915", "110.72688"},
            {"JL. PANTURA DEPAN PUSKESMAS GAJAH", "https://dmk01.livecctv.id/hls/demak_jl_pantura_depan_puskesmas_gajah_1/index.m3u8", "-6.87153", "110.726023"},
            {"JL. PANTURA DEPAN PUSKESMAS GAJAH", "https://dmk01.livecctv.id/hls/demak_jl_pantura_depan_puskesmas_gajah_2/index.m3u8", "-6.87153", "110.726023"},
            {"PEREMPATAN BULUSARI SAYUNG", "https://dmk01.livecctv.id/hls/demak_perempatan_bulusari_sayung_1/index.m3u8", "-6.987626", "110.528462"},
            {"PEREMPATAN BULUSARI SAYUNG", "https://dmk01.livecctv.id/hls/demak_perempatan_bulusari_sayung_2/index.m3u8", "-6.987626", "110.528462"},
            {"PEREMPATAN TUGU PAMONGAN GUNTUR", "https://dmk01.livecctv.id/hls/demak_perempatan_tugu_pamongan_guntur_01/index.m3u8", "-7.005449", "110.60144"},
            {"PEREMPATAN TUGU PAMONGAN GUNTUR", "https://dmk01.livecctv.id/hls/demak_perempatan_tugu_pamongan_guntur_02/index.m3u8", "-7.005449", "110.60144"},
            {"PEREMPATAN DESA BUNGO TEMPEL", "https://dmk01.livecctv.id/hls/demak_perempatan_desa_bungo_tempel_1/index.m3u8", "-6.776673", "110.624471"},
            {"PEREMPATAN DESA BUNGO TEMPEL", "https://dmk01.livecctv.id/hls/demak_perempatan_desa_bungo_tempel_2/index.m3u8", "-6.776673", "110.624471"},
            {"PEREMPATAN DESA BUNGO TEMPEL", "https://dmk01.livecctv.id/hls/demak_perempatan_desa_bungo_tempel_3/index.m3u8", "-6.776673", "110.624471"},
            {"JEMBATAN TUGU KEDUNGMUTIH", "https://dmk01.livecctv.id/hls/demak_jembatan_tugu_kedungmutih_01/index.m3u8", "-6.709313", "110.622821"},
            {"JEMBATAN TUGU KEDUNGMUTIH", "https://dmk01.livecctv.id/hls/demak_jembatan_tugu_kedungmutih_02/index.m3u8", "-6.709313", "110.622821"},
            {"PERTIGAAN MINTRENG KEBONAGUNG", "https://dmk01.livecctv.id/hls/demak_pertigaan_mintreng_kebonagung_01/index.m3u8", "-7.01823", "110.693345"},
            {"PERTIGAAN MINTRENG KEBONAGUNG", "https://dmk01.livecctv.id/hls/demak_pertigaan_mintreng_kebonagung_02/index.m3u8", "-7.01823", "110.693345"},
            {"SIMPANG 6 ALUN-ALUN PARKIRAN TIC", "https://dmk01.livecctv.id/hls/demak_simpang_6_alun_alun_parkiran_tic_01/index.m3u8", "-6.893806", "110.638053"},
            {"SIMPANG 6 ALUN-ALUN PARKIRAN TIC", "https://dmk01.livecctv.id/hls/demak_simpang_6_alun_alun_parkiran_tic_02/index.m3u8", "-6.893806", "110.638053"},
            {"PERBATASAN DEMAK GROBOGAN (GODONG)", "https://dmk01.livecctv.id/hls/demak_perbatasan_demak_grobogan_godong_01/index.m3u8", "-7.018136", "110.764259"},
            {"PERBATASAN DEMAK GROBOGAN (GODONG)", "https://dmk01.livecctv.id/hls/demak_perbatasan_demak_grobogan_godong_02/index.m3u8", "-7.018136", "110.764259"},
            {"JEMBATAN BETENGAN - BUQ DEMAK", "https://dmk01.livecctv.id/hls/demak_jembatan_betengan_buq_demak_01/index.m3u8", "-6.893244", "110.644113"},
            {"JEMBATAN BETENGAN - BUQ DEMAK", "https://dmk01.livecctv.id/hls/demak_jembatan_betengan_buq_demak_02/index.m3u8", "-6.893244", "110.644113"},
            {"PERTIGAAN GENENG MIJEN", "https://dmk01.livecctv.id/hls/demak_pertigaan_geneng_mijen_01/index.m3u8", "-6.858944", "110.715899"},
            {"PERTIGAAN GENENG MIJEN", "https://dmk01.livecctv.id/hls/demak_pertigaan_geneng_mijen_02/index.m3u8", "-6.858944", "110.715899"},
            {"DEPAN KANTOR DINAS PERHUBUNGAN KABUPATEN DEMAK", "https://dmk01.livecctv.id/hls/demak_depan_kantor_dinas_perhubungan_kabupaten_demak_02/index.m3u8", "-6.910169", "110.617662"},
            {"EXIT TOL JL. LINGKAR DEMAK", "https://dmk01.livecctv.id/hls/demak_exit_tol_jl_lingkar_demak_01/index.m3u8", "-6.908566", "110.645548"},
            {"Gedung NU Jl.Sultan Fattah", "https://dmk01.livecctv.id/hls/demak_gedung_nu_jlsultan_fattah/index.m3u8", "-6.897299", "110.636868"},
            {"Pertigaan Demung", "https://dmk01.livecctv.id/hls/demak_pertigaan_demung/index.m3u8", "-6.937413", "110.67974"},
            {"Jl. Pengapon Demak-Purwodadi (SMPN 1 Wonosalam)", "https://dmk01.livecctv.id/hls/demak_jl_pengapon_demak_purwodadi_smpn_1_wonosalam/index.m3u8", "-6.924193", "110.667214"},
            {"PERBATASAN MIJEN WELAHAN", "https://dmk01.livecctv.id/hls/demak_perbatasan_mijen_welahan/index.m3u8", "-6.792776", "110.722936"},
            {"PERBATASAN MIJEN WELAHAN", "https://dmk01.livecctv.id/hls/demak_perbatasan_mijen_welahan_02/index.m3u8", "-6.792776", "110.722936"},
            {"Balaidesa Karangmlati", "https://dmk01.livecctv.id/hls/demak_balaidesa_karangmlati/index.m3u8", "-6.865709", "110.609499"},
            {"TRAFFIC LIGHT JL. SULTAN FATAH BOGORAME DEMAK", "https://dmk01.livecctv.id/hls/demak_traffic_light_jl_sultan_fatah_bogorame_demak_01/index.m3u8", "-6.902645", "110.62883"},
            {"Jl. Karangmlati Karangpandan", "https://dmk01.livecctv.id/hls/demak_jl_karangmlati_karangpandan/index.m3u8", "-6.865709", "110.609499"},
            {"TRAFFIC LIGHT JL. SULTAN FATAH (SMP N 1) DEMAK", "https://dmk01.livecctv.id/hls/demak_traffic_light_jl_sultan_fatah_smp_n_1_demak_01/index.m3u8", "-6.905842", "110.624431"},
        };
        List<Cam> l = new ArrayList<Cam>();
        for (String[] d : data) {
            l.add(new Cam(d[0], "Demak", "MIPP Pemkab Demak (mipp.demakkab.go.id/show/214 'CCTV Lalu Lintas') -> pantau.demak.online / demak.livecctv.id (LIVE CCTV Kab. Demak)", d[1], "hls", false)
                    .at(Double.parseDouble(d[2]), Double.parseDouble(d[3])));
        }
        return l;
    }

    /** Snapshot resmi Dinkominfo Kab. Rembang - cctv.rembangkab.go.id + API publik smartcity.rembangkab.go.id/api/v1/cctv (riset lanjutan 8 Des 2026). */
    public static List<Cam> rembang() {
        String[][] data = {
            {"CCTV 3 Tugu Adipura Rembang", "https://www.youtube.com/embed/CBLVOVEtHbI?autoplay=1", "-6.704252", "111.342085"},
            {"CCTV 2 Tugu Adipura Rembang", "https://www.youtube.com/embed/voWwFrrbHOM?autoplay=1", "-6.704252", "111.342085"},
            {"CCTV Jaeni Utara 1 Rembang", "https://www.youtube.com/embed/GDVuGy3K-Eg?autoplay=1", "-6.706629", "111.34169"},
            {"CCTV Jaeni Selatan 2 Rembang", "https://www.youtube.com/embed/jtiOSi2Zw-k?autoplay=1", "-6.706629", "111.34169"},
            {"CCTV Tugu Pasar 1 Rembang", "https://www.youtube.com/embed/7YGzcqHIEbo?autoplay=1", "-6.710357", "111.341629"},
            {"CCTV Galonan 1 Rembang", "https://www.youtube.com/embed/R8Y-De53faA?autoplay=1", "-6.732886", "111.353908"},
            {"CCTV 1 Pasar Pentungan", "https://www.youtube.com/embed/Dv4w5ogyb2I?autoplay=1", "-6.702837", "111.328593"},
            {"CCTV 2 Pasar Pentungan", "https://www.youtube.com/embed/EucXm7CL0UY?autoplay=1", "-6.702837", "111.328593"},
            {"CCTV 1 Celangapan", "https://www.youtube.com/embed/8tq1dpNI_DU?autoplay=1", "-6.706864", "111.374934"},
            {"CCTV Pertigaan Soklin", "https://www.youtube.com/embed/8tq1dpNI_DU?autoplay=1", "-6.706295", "111.366786"},
            {"CCTV 1 Tugu Adipura Rembang", "https://www.youtube.com/embed/_DRe5Fvbx0o?autoplay=1", "-6.704252", "111.342085"},
            {"CCTV Stasiun Utara 1 Rembang", "https://www.youtube.com/embed/xacGzzApCWE?autoplay=1", "-6.709304", "111.341248"},
            {"CCTV Stasiun Selatan 2 Rembang", "https://www.youtube.com/embed/lHhImnzP_1E?autoplay=1", "-6.709304", "111.341248"},
            {"CCTV 1 Terminal", "https://www.youtube.com/embed/u3QHRT4QDJ0?autoplay=1", "-6.704898", "111.348161"},
            {"CCTV 2 Terminal", "https://www.youtube.com/embed/i3U6N3lz66Q?autoplay=1", "-6.704898", "111.348161"},
            {"CCTV 3 Terminal", "https://www.youtube.com/embed/NmZeA-icXNY?autoplay=1", "-6.704898", "111.348161"},
            {"CCTV 1 Taman Lasem", "https://www.youtube.com/embed/hpJMUS3dHlM?autoplay=1", "-6.697773", "111.447836"},
            {"CCTV 2 Taman Lasem", "https://www.youtube.com/embed/mxoZM-VRt3I?autoplay=1", "-6.697773", "111.447836"},
            {"CCTV 3 Taman Lasem", "https://www.youtube.com/embed/6aXgahIXOWM?autoplay=1", "-6.697773", "111.447836"},
            {"CCTV 1 Nasriah Lasem", "https://www.youtube.com/embed/DTStoKA0yVo?autoplay=1", "-6.697823", "111.450789"},
            {"CCTV 2 Nasriah Lasem", "https://www.youtube.com/embed/JP745LhEWr8?autoplay=1", "-6.697823", "111.450789"},
            {"CCTV 3 Nasriah Lasem", "https://www.youtube.com/embed/EmV4OALIzTk?autoplay=1", "-6.697823", "111.450789"},
            {"CCTV 1 Pertigaan RSUD", "https://www.youtube.com/embed/3X5xXwl89N0?autoplay=1", "-6.705695", "111.358684"},
            {"CCTV 2 Pertigaan RSUD", "https://www.youtube.com/embed/LvoGl3PA3A4?autoplay=1", "-6.705695", "111.358684"},
            {"CCTV 3 Pertigaan RSUD", "https://www.youtube.com/embed/k0TYvql6Cc0?autoplay=1", "-6.705695", "111.358684"},
            {"CCTV 1 Terminal Lasem", "https://www.youtube.com/embed/WP0gkyY_8cY?autoplay=1", "-6.692914", "111.436121"},
            {"CCTV 2 Terminal Lasem", "https://www.youtube.com/embed/twOO-vZE9U4?autoplay=1", "-6.692914", "111.436121"},
            {"CCTV 1 BKK Lasem", "https://www.youtube.com/embed/_1SR89AE_lQ?autoplay=1", "-6.692555", "111.435527"},
            {"CCTV 2 BKK Lasem", "https://www.youtube.com/embed/Dka8v9wdbYs?autoplay=1", "-6.692555", "111.435527"},
        };
        List<Cam> l = new ArrayList<Cam>();
        for (String[] d : data) {
            l.add(new Cam(d[0], "Rembang", "Dinkominfo Kab. Rembang - cctv.rembangkab.go.id + API publik smartcity.rembangkab.go.id/api/v1/cctv", d[1], "web", false)
                    .at(Double.parseDouble(d[2]), Double.parseDouble(d[3])));
        }
        return l;
    }

    /** Snapshot resmi Diskominfo Kab. Karanganyar - CCTV Kabupaten Karanganyar (cctv.karanganyarkab.go.id) (riset lanjutan 8 Des 2026). */
    public static List<Cam> karanganyar() {
        String[][] data = {
            {"Colomadu Barat", "https://cctv.karanganyarkab.go.id/stream/colomadu-barat/index.m3u8", "-7.532288", "110.74717"},
            {"Colomadu Utara", "https://cctv.karanganyarkab.go.id/stream/colomadu-utara/index.m3u8", "-7.525", "110.749"},
            {"Flyover Palur", "https://cctv.karanganyarkab.go.id/stream/flyover-palur/index.m3u8", "-7.567279", "110.869801"},
            {"Flyover Palur Bawah", "https://cctv.karanganyarkab.go.id/stream/flyover-palur-bawah/index.m3u8", "-7.5681", "110.8692"},
            {"Pundak Jati", "https://cctv.karanganyarkab.go.id/stream/pundak-jati/index.m3u8", "-7.6085", "110.9592"},
            {"Bejen Barat", "https://cctv.karanganyarkab.go.id/stream/bejen-barat/index.m3u8", "-7.604092", "110.971957"},
            {"Bejen Timur", "https://cctv.karanganyarkab.go.id/stream/bejen-timur/index.m3u8", "-7.6042", "110.9735"},
            {"Bonjot", "https://cctv.karanganyarkab.go.id/stream/bonjot/index.m3u8", "-7.593322", "110.939049"},
            {"DPRD Karanganyar", "https://cctv.karanganyarkab.go.id/stream/dprd-karanganyar/index.m3u8", "-7.5989", "110.9421"},
            {"Kodim 0727 Karanganyar", "https://cctv.karanganyarkab.go.id/stream/kodim-0727-karanganyar/index.m3u8", "-7.5998", "110.9465"},
            {"Masjid Agung Madaniyah", "https://cctv.karanganyarkab.go.id/stream/masjid-agung-madaniyah/index.m3u8", "-7.5976", "110.9482"},
            {"Masjid Mukarromah", "https://cctv.karanganyarkab.go.id/stream/masjid-mukarromah/index.m3u8", "-7.6012", "110.9521"},
            {"Papahan Barat", "https://cctv.karanganyarkab.go.id/stream/papahan-barat/index.m3u8", "-7.5891", "110.9258"},
            {"Papahan Selatan", "https://cctv.karanganyarkab.go.id/stream/papahan-selatan/index.m3u8", "-7.5902", "110.9269"},
            {"Plaza Alun-Alun Karanganyar", "https://cctv.karanganyarkab.go.id/stream/plaza-alun-alun-karanganyar/index.m3u8", "-7.596854", "110.948231"},
            {"Rumah Dinas Bupati", "https://cctv.karanganyarkab.go.id/stream/rumah-dinas-bupati/index.m3u8", "-7.597157", "110.950459"},
            {"Setda Karanganyar Belakang", "https://cctv.karanganyarkab.go.id/stream/setda-karanganyar-belakang/index.m3u8", "-7.5979", "110.9495"},
            {"Siwaluh", "https://cctv.karanganyarkab.go.id/stream/siwaluh/index.m3u8", "-7.6025", "110.9632"},
            {"Taman Air Mancur Karanganyar 1", "https://cctv.karanganyarkab.go.id/stream/taman-air-mancur-karanganyar-1/index.m3u8", "-7.594691", "110.940774"},
            {"Taman Air Mancur Karanganyar 2", "https://cctv.karanganyarkab.go.id/stream/taman-air-mancur-karanganyar-2/index.m3u8", "-7.59485", "110.9412"},
            {"Taman Pancasila", "https://cctv.karanganyarkab.go.id/stream/taman-pancasila/index.m3u8", "-7.598563", "110.949943"},
            {"Karangpandan Barat", "https://cctv.karanganyarkab.go.id/stream/karangpandan-barat/index.m3u8", "-7.6189", "111.0721"},
            {"Karangpandan Timur", "https://cctv.karanganyarkab.go.id/stream/karangpandan-timur/index.m3u8", "-7.6195", "111.0752"},
            {"Kebakkramat", "https://cctv.karanganyarkab.go.id/stream/kebakkramat/index.m3u8", "-7.531726", "110.899701"},
            {"Matesih Barat", "https://cctv.karanganyarkab.go.id/stream/matesih-barat/index.m3u8", "-7.6502", "111.0445"},
            {"Matesih Selatan", "https://cctv.karanganyarkab.go.id/stream/matesih-selatan/index.m3u8", "-7.650978", "111.046073"},
            {"Tugu Mojogedang", "https://cctv.karanganyarkab.go.id/stream/tugu-mojogedang/index.m3u8", "-7.572058", "111.023229"},
            {"Kemuning Ngargoyoso", "https://cctv.karanganyarkab.go.id/stream/kemuning-ngargoyoso/index.m3u8", "-7.5954", "111.1215"},
            {"Papahan Timur", "https://cctv.karanganyarkab.go.id/stream/papahan-timur/index.m3u8", "-7.589555", "110.927104"},
            {"Bundaran HI Tawangmangu", "https://cctv.karanganyarkab.go.id/stream/bundaran-hi-tawangmangu/index.m3u8", "-7.6625", "111.1342"},
            {"Terminal Tawangmangu", "https://cctv.karanganyarkab.go.id/stream/terminal-tawangmangu/index.m3u8", "-7.6631", "111.1328"},
        };
        List<Cam> l = new ArrayList<Cam>();
        for (String[] d : data) {
            l.add(new Cam(d[0], "Karanganyar", "Diskominfo Kab. Karanganyar - CCTV Kabupaten Karanganyar (cctv.karanganyarkab.go.id)", d[1], "hlsweb", false)
                    .at(Double.parseDouble(d[2]), Double.parseDouble(d[3])));
        }
        return l;
    }

    /** Snapshot resmi Dishub Kab. Magelang - CCTV Online ATCS (cctv.dishub.magelangkab.go.id) (riset lanjutan 8 Des 2026). */
    public static List<Cam> kabMagelang() {
        String[][] data = {
            {"Simpang Blondo", "https://www.youtube.com/embed/ywQT0IAzFV0", "-7.539212", "110.235363"},
            {"Simpang Palbapang", "https://www.youtube.com/embed/4KpVVJ3Mt-I", "-7.567518", "110.25883"},
            {"Simpang Salaman", "https://www.youtube.com/embed/aiAxtDA_CB4", "-7.581315", "110.130232"},
            {"Simpang Pakelan", "https://www.youtube.com/embed/ufMCtJKCQ5U", "-7.506737", "110.204347"},
            {"Simpang Secang", "https://www.youtube.com/embed/1UnDD-ldKCU", "-7.392296", "110.247292"},
            {"Simpang Payaman", "https://www.youtube.com/embed/pCddRaKoJy8", "-7.423042", "110.231765"},
            {"Simpang Blabak", "https://www.youtube.com/embed/HOAEUOrXNCA", "-7.5532", "110.25291"},
            {"Simpang Tanjung", "https://www.youtube.com/embed/UukmwgcP8AY", "-7.526864", "110.188011"},
            {"Simpang Sayangan", "https://www.youtube.com/embed/c8ZTxj6su5Q", "-7.582757", "110.288615"},
            {"Simpang Gulon", "https://www.youtube.com/embed/4V4wP7phOrM", "-7.597578", "110.295876"},
            {"Simpang Semen", "https://www.youtube.com/embed/zM0eUc33lEk", "-7.62419", "110.3139"},
            {"Simpang An Nur", "https://www.youtube.com/embed/MaSzFK-AKE8", "-7.593148", "110.220661"},
            {"Simpang Grabag", "https://www.youtube.com/embed/eW_9jEOcUmI", "-7.371785", "110.325532"},
            {"Simpang Tugu Ireng", "https://www.youtube.com/embed/SDtwN991O8E", "-7.642128", "110.323137"},
            {"Simpang Jumoyo", "https://www.youtube.com/embed/b5RflXyPBIA", "-7.609447", "110.303903"},
            {"Simpang Growong", "https://www.youtube.com/embed/zfqZ3qMmOI4", "-7.588507", "110.2755"},
            {"Simpang Tempuran", "https://www.youtube.com/embed/xiBbPz7tJWM", "-7.549666", "110.161112"},
            {"Simpang Kujon", "https://www.youtube.com/embed/C8pl3Ie4n_U", "-7.600324", "110.196265"},
            {"U-Turn Jetak Mungkid", "https://www.youtube.com/embed/OdVoXeRaoBs", "-7.560923", "110.25606"},
            {"Simpang Karet Mendut", "https://www.youtube.com/embed/I_yEX3bvPPE", "-7.600433", "110.223871"},
        };
        List<Cam> l = new ArrayList<Cam>();
        for (String[] d : data) {
            l.add(new Cam(d[0], "Kab. Magelang", "Dishub Kab. Magelang - CCTV Online ATCS (cctv.dishub.magelangkab.go.id)", d[1], "web", false)
                    .at(Double.parseDouble(d[2]), Double.parseDouble(d[3])));
        }
        return l;
    }

    /** Snapshot resmi Dinkominfostasandi Kab. Purworejo - LEKJO (Lensa Kabupaten Purworejo, lekjo.purworejokab.go.id), server HLS lemasjo.purworejokab.go.id:8181 (riset lanjutan 8 Des 2026). */
    public static List<Cam> kabPurworejo() {
        String[][] data = {
            {"CCTV PASAR PURWOREJO C7", "https://lemasjo.purworejokab.go.id:8181/memfs/ebd64764-8f24-40e2-bf5c-eed09d021693.m3u8", "-7.704041", "110.0184053"},
            {"CCTV PASAR PURWOREJO C1", "https://lemasjo.purworejokab.go.id:8181/memfs/61758baa-f706-479d-a6a7-1c3b1b1cb88c.m3u8", "-7.704041", "110.0184053"},
            {"CCTV MONUMEN A. YANI", "https://lemasjo.purworejokab.go.id:8181/memfs/a47f59a4-0376-4487-81bf-a098cba7c956.m3u8", "-7.727355037148556", "109.97197679913367"},
            {"CCTV TUGU CATUR ALUN-ALUN PURWOREJO", "https://lemasjo.purworejokab.go.id:8181/memfs/9615195e-bbde-42db-886d-0e88d1714015.m3u8", "-7.712725344386304", "110.01055986151421"},
            {"CCTV AREA LANDMARK ALUN-ALUN KUTOARJO", "https://lemasjo.purworejokab.go.id:8181/memfs/95aee4bc-10c0-4bee-b710-8a12047d2510.m3u8", "-7.720506423531103", "109.91466610780112"},
            {"CCTV AREA DEPAN PDAM KUTOARJO", "https://lemasjo.purworejokab.go.id:8181/memfs/128c50b6-6a70-440a-85b5-ded8ba89c7cf.m3u8", "-7.719796870877688", "109.91359115509496"},
            {"CCTV AREA DEPAN MASJID ALUN-ALUN KUTOARJO", "https://lemasjo.purworejokab.go.id:8181/memfs/ddd7ae59-4f55-4960-a9b9-409996fec51e.m3u8", "-7.719811086902849", "109.91360458733764"},
            {"CCTV AREA TUGU CLOROT ALUN-ALUN PURWOREJO", "https://lemasjo.purworejokab.go.id:8181/memfs/6472eecf-a9ec-425a-93fd-2bcb947c51c2.m3u8", "-7.711599546140973", "110.00888554230916"},
            {"CCTV AREA PATUNG DOLALAK ALUN-ALUN PURWOREJO", "https://lemasjo.purworejokab.go.id:8181/memfs/3e0b401d-c736-4388-84c4-d4a4a6f94741.m3u8", "-7.711924307109415", "110.00952405411573"},
            {"CCTV PLAYGROUND ALUN-ALUN PURWOREJO", "https://lemasjo.purworejokab.go.id:8181/memfs/58d4692d-8288-42cf-9747-83fe1fd05bb9.m3u8", "0.0", "0.0"},
            {"CCTV SIMPANG MT HARYONO KTA", "https://lemasjo.purworejokab.go.id:8181/memfs/988eef4e-186f-493d-a63c-8857865e5640.m3u8", "-7.722056651449889", "109.91076010246148"},
            {"CCTV AREA DEPAN PENDOPO", "https://lemasjo.purworejokab.go.id:8181/memfs/0d966ac4-aee6-4dd2-aab9-c60dd9c1f724.m3u8", "-7.711832934802204", "110.00940034188365"},
            {"AREA AIR MANCUR ALUN-ALUN PURWOREJO", "https://lemasjo.purworejokab.go.id:8181/memfs/533e2e72-7c21-44b8-a6a3-e93d92ce7b46.m3u8", "-7.714737279008061", "110.00925715692567"},
            {"CCTV  AREA VIDEOTRON ROMANSA KULINER", "https://lemasjo.purworejokab.go.id:8181/memfs/32e95626-6789-4d7f-be4e-5acfd7903862.m3u8", "-7.714665224869505", "110.00916908470842"},
            {"CCTV PASAR BALEDONO", "https://lemasjo.purworejokab.go.id:8181/memfs/815e5f07-59dd-4d1b-b772-dad96a3203dd.m3u8", "-7.709744986576241", "110.01882645801845"},
            {"CCTV BENDUNG BORO", "https://lemasjo.purworejokab.go.id:8181/memfs/76e7f8af-01bd-4874-b51c-afb7fc0fec49.m3u8", "-7.726067900648367", "110.0062010675761"},
            {"CCTV AREA VIDTRON KTA", "https://lemasjo.purworejokab.go.id:8181/memfs/b2435507-17af-49b2-9afe-563711b8f8af.m3u8", "-7.72054637080405", "109.91466468974093"},
            {"CCTV TERMINAL KONGSI", "https://lemasjo.purworejokab.go.id:8181/memfs/1247a978-e527-4be3-ae40-16774f970c3c.m3u8", "-7.708498264169766", "110.01751514485235"},
            {"CCTV ALUN-ALUN KUTOARJO", "https://lemasjo.purworejokab.go.id:8181/memfs/4346879f-bc6c-43f6-8aa7-a77b470c58e6.m3u8", "-7.720515257959845", "109.91477782122547"},
            {"CCTV KRESNA DUTA", "https://lemasjo.purworejokab.go.id:8181/memfs/05e8cf73-b6d8-4ecf-a195-f3603dbf5af9.m3u8", "-7.719061418506868", "110.00581544842935"},
            {"CCTV TAMAN KOTA", "https://lemasjo.purworejokab.go.id:8181/memfs/5142a33b-d7fe-4cf1-a03e-ccbfd9f20365.m3u8", "-7.701593654308409", "110.02581817013515"},
            {"CCTV SIMPANG BRENGKELAN", "https://lemasjo.purworejokab.go.id:8181/memfs/5bf16628-417d-46a7-8e13-3856f746bf81.m3u8", "-7.705041510009259", "110.01794231933943"},
            {"CCTV TAMAN BAGELEN", "https://lemasjo.purworejokab.go.id:8181/memfs/a6d3b95d-5527-463c-930b-3d878db68f02.m3u8", "-7.812006292278081", "110.01721358440874"},
            {"CCTV SIMPANG ARTA TIRTA", "https://lemasjo.purworejokab.go.id:8181/memfs/2d83522b-7910-46d5-a8ef-9597d7c275b5.m3u8", "-7.702063091336097", "110.02375162046432"},
            {"CCTV STASIUN WOJO", "https://lemasjo.purworejokab.go.id:8181/memfs/a2c8ec2f-0827-4231-a639-b9cc571a408e.m3u8", "-7.862729119045524", "110.0396328676768"},
            {"CCTV JOGO BOYO", "https://lemasjo.purworejokab.go.id:8181/memfs/ce661cdf-6ee6-4f10-a880-72263e06ed3b.m3u8", "-7.884068352807211", "110.03425048477878"},
            {"CCTV BATAS MAGELANG", "https://lemasjo.purworejokab.go.id:8181/memfs/d314142a-c749-4fa5-8cef-854fc242ea93.m3u8", "-7.576540676039513", "110.07470796470817"},
            {"CCTV BUH LIWUNG", "https://lemasjo.purworejokab.go.id:8181/memfs/c29192c1-123c-4635-964a-b0339890097b.m3u8", "-7.716868590602795", "110.02104629862569"},
            {"CCTV ROMANSA PURWOREJO", "https://lemasjo.purworejokab.go.id:8181/memfs/05bb146c-e098-4d91-b879-56379cbf9ea2.m3u8", "-7.714805623884854", "110.00877946575973"},
        };
        List<Cam> l = new ArrayList<Cam>();
        for (String[] d : data) {
            l.add(new Cam(d[0], "Kab. Purworejo", "Dinkominfostasandi Kab. Purworejo - LEKJO (Lensa Kabupaten Purworejo, lekjo.purworejokab.go.id), server HLS lemasjo.purworejokab.go.id:8181", d[1], "hls", false)
                    .at(Double.parseDouble(d[2]), Double.parseDouble(d[3])));
        }
        return l;
    }

    /** Snapshot resmi Dishub Kab. Kediri — portal resmi 'Lintas' cctvdishub.kedirikab.go.id (riset lanjutan 8 Des 2026). */
    public static List<Cam> kabKediri() {
        String[][] data = {
            {"TEPUS ARAH KOTA", "https://cctvdishub.kedirikab.go.id/streaming/TEPUS-ARAH-KOTA.m3u8", "-7.80604", "112.033974"},
            {"TEPUS UTARA", "https://cctvdishub.kedirikab.go.id/streaming/TEPUS-UTARA.m3u8", "-7.80604", "112.033974"},
            {"TEPUS SELATAN", "https://cctvdishub.kedirikab.go.id/streaming/TEPUS-SELATAN.m3u8", "-7.80604", "112.033974"},
            {"PTZ TEPUS", "https://cctvdishub.kedirikab.go.id/streaming/PTZ-TEPUS.m3u8", "-7.80604", "112.033974"},
            {"PARON BARAT", "https://cctvdishub.kedirikab.go.id/streaming/PARON-BARAT.m3u8", "-7.814014", "112.05655"},
            {"PARON UTARA", "https://cctvdishub.kedirikab.go.id/streaming/PARON-UTARA.m3u8", "-7.814014", "112.05655"},
            {"PARON TIMUR", "https://cctvdishub.kedirikab.go.id/streaming/PARON-TIMUR.m3u8", "-7.814014", "112.05655"},
            {"PARON SELATAN", "https://cctvdishub.kedirikab.go.id/streaming/PARON-SELATAN.m3u8", "-7.814014", "112.05655"},
            {"BRANGGAHAN UTARA", "https://cctvdishub.kedirikab.go.id/streaming/BRANGGAHAN-UTARA.m3u8", "-7.911236715916695", "111.98332639696396"},
            {"BRANGGAHAN SELATAN", "https://cctvdishub.kedirikab.go.id/streaming/BRANGGAHAN-SELATAN.m3u8", "-7.911236715916695", "111.98332639696396"},
            {"BRANGGAHAN TIMUR", "https://cctvdishub.kedirikab.go.id/streaming/BRANGGAHAN-TIMUR.m3u8", "-7.911236715916695", "111.98332639696396"},
            {"BRANGGAHAN BARAT", "https://cctvdishub.kedirikab.go.id/streaming/BRANGGAHAN-BARAT.m3u8", "-7.911236715916695", "111.98332639696396"},
            {"KUNJANG TIMUR", "https://cctvdishub.kedirikab.go.id/streaming/KUNJANG-TIMUR.m3u8", "-7.655064", "112.157651"},
            {"KUNJANG SELATAN", "https://cctvdishub.kedirikab.go.id/streaming/KUNJANG-SELATAN.m3u8", "-7.655064", "112.157651"},
            {"KUNJANG UTARA", "https://cctvdishub.kedirikab.go.id/streaming/KUNJANG-UTARA.m3u8", "-7.655064", "112.157651"},
            {"WONOJOYO TIMUR", "https://cctvdishub.kedirikab.go.id/streaming/WONOJOYO-TIMUR.m3u8", "-7.824517", "112.078612"},
            {"WONOJOYO UTARA", "https://cctvdishub.kedirikab.go.id/streaming/WONOJOYO-UTARA.m3u8", "-7.824517", "112.078612"},
            {"WONOJOYO SELATAN", "https://cctvdishub.kedirikab.go.id/streaming/WONOJOYO-SELATAN.m3u8", "-7.824517", "112.078612"},
            {"PTZ WONOJOYO", "https://cctvdishub.kedirikab.go.id/streaming/PTZ-WONOJOYO.m3u8", "-7.824517", "112.078612"},
            {"JONGBIRU UTARA", "https://cctvdishub.kedirikab.go.id/streaming/JONGBIRU-UTARA.m3u8", "-7.785188855654631", "112.01132398067813"},
            {"JONGBIRU SELATAN", "https://cctvdishub.kedirikab.go.id/streaming/JONGBIRU-SELATAN.m3u8", "-7.785188855654631", "112.01132398067813"},
            {"GARUDA PARE", "https://cctvdishub.kedirikab.go.id/streaming/GARUDA-PARE.m3u8", "-7.758623512899709", "112.17541167730882"},
            {"PTZ MENGKRENG", "https://cctvdishub.kedirikab.go.id/streaming/PTZ-MENGKRENG.m3u8", "-7.600819050140559", "112.11284457909717"},
            {"MENGKRENG TIMUR", "https://cctvdishub.kedirikab.go.id/streaming/MENGKRENG-TIMUR.m3u8", "-7.600819050140559", "112.11284457909717"},
            {"NGASEM UTARA", "https://cctvdishub.kedirikab.go.id/streaming/NGASEM-UTARA.m3u8", "-7.798298753442971", "112.04675606989615"},
            {"NGASEM SELATAN", "https://cctvdishub.kedirikab.go.id/streaming/NGASEM-SELATAN.m3u8", "-7.798298753442971", "112.04675606989615"},
            {"PTZ PAPAR", "https://cctvdishub.kedirikab.go.id/streaming/PTZ-PAPAR.m3u8", "-7.6950117841467724", "112.0779781372631"},
            {"PAPAR SELATAN", "https://cctvdishub.kedirikab.go.id/streaming/PAPAR-SELATAN.m3u8", "-7.6950117841467724", "112.0779781372631"},
            {"PAPAR TIMUR", "https://cctvdishub.kedirikab.go.id/streaming/PAPAR-TIMUR.m3u8", "-7.6950117841467724", "112.0779781372631"},
            {"PAPAR BARAT", "https://cctvdishub.kedirikab.go.id/streaming/PAPAR-BARAT.m3u8", "-7.6950117841467724", "112.0779781372631"},
            {"BADAS PARE", "https://cctvdishub.kedirikab.go.id/streaming/BADAS-PARE.m3u8", "-7.704268123595156", "112.21081545630247"},
            {"SP PASAR GRINGGING", "https://cctvdishub.kedirikab.go.id/streaming/SP-PASAR-GRINGGING.m3u8", "-7.744261341771076", "111.9621739997438"},
            {"POS JPL BAYE", "https://cctvdishub.kedirikab.go.id/streaming/POS-JPL-BAYE.m3u8", "-7.7424", "112.040699"},
            {"PTZ SAMBI SELATAN", "https://cctvdishub.kedirikab.go.id/streaming/PTZ-SAMBI-SELATAN.m3u8", "-7.981519", "112.034281"},
            {"SIMPANG SAMBI UTARA", "https://cctvdishub.kedirikab.go.id/streaming/SIMPANG-SAMBI-UTARA.m3u8", "-7.981519", "112.034281"},
            {"SIMPANG JOHO SUMBERJO TIMUR", "https://cctvdishub.kedirikab.go.id/streaming/SIMPANG-JOHO-SUMBERJO-TIMUR.m3u8", "-7.806713", "112.066988"},
            {"SIMPANG JOHO SUMBERJO UTARA", "https://cctvdishub.kedirikab.go.id/streaming/SIMPANG-JOHO-SUMBERJO-UTARA.m3u8", "-7.806713", "112.066988"},
            {"SIMPANG JOHO SUMBERJO BARAT", "https://cctvdishub.kedirikab.go.id/streaming/SIMPANG-JOHO-SUMBERJO-BARAT.m3u8", "-7.806713", "112.066988"},
            {"SIMPANG JOHO SUMBERJO SELATAN", "https://cctvdishub.kedirikab.go.id/streaming/SIMPANG-JOHO-SUMBERJO-SELATAN.m3u8", "-7.806713", "112.066988"},
            {"PTZ KATANG", "https://cctvdishub.kedirikab.go.id/streaming/PTZ-KATANG.m3u8", "-7.80894", "112.043032"},
            {"KATANG UTARA", "https://cctvdishub.kedirikab.go.id/streaming/KATANG-UTARA.m3u8", "-7.80894", "112.043032"},
            {"KATANG TIMUR", "https://cctvdishub.kedirikab.go.id/streaming/KATANG-TIMUR.m3u8", "-7.80894", "112.043032"},
            {"BOGO TIMUR", "https://cctvdishub.kedirikab.go.id/streaming/BOGO-TIMUR.m3u8", "-7.71236", "112.129636"},
            {"BOGO BARAT", "https://cctvdishub.kedirikab.go.id/streaming/BOGO-BARAT.m3u8", "-7.71236", "112.129636"},
            {"BOGO SELATAN", "https://cctvdishub.kedirikab.go.id/streaming/BOGO-SELATAN.m3u8", "-7.71236", "112.129636"},
            {"Simpang Bogo Utara", "https://cctvdishub.kedirikab.go.id/streaming/Simpang-Bogo-Utara.m3u8", "-7.71236", "112.129636"},
            {"SLG ARAH PARE", "https://cctvdishub.kedirikab.go.id/streaming/SLG-ARAH-PARE.m3u8", "-7.815932722740231", "112.06222614480366"},
            {"SLG ARAH KOTA", "https://cctvdishub.kedirikab.go.id/streaming/SLG-ARAH-KOTA.m3u8", "-7.815932722740231", "112.06222614480366"},
            {"SIMPANG DRAGON SELATAN", "https://cctvdishub.kedirikab.go.id/streaming/SIMPANG-DRAGON-SELATAN.m3u8", "-7.815932722740231", "112.06222614480366"},
            {"SIMPANG POLSEK NGASEM BARAT", "https://cctvdishub.kedirikab.go.id/streaming/SIMPANG-POLSEK-NGASEM-BARAT.m3u8", "-7.815932722740231", "112.06222614480366"},
            {"SIMPANG POLSEK NGASEM SELATAN", "https://cctvdishub.kedirikab.go.id/streaming/SIMPANG-POLSEK-NGASEM-SELATAN.m3u8", "-7.815932722740231", "112.06222614480366"},
            {"SIMPANG DRAGON UTARA", "https://cctvdishub.kedirikab.go.id/streaming/SIMPANG-DRAGON-UTARA.m3u8", "-7.815932722740231", "112.06222614480366"},
            {"SIMPANG DRAGON BARAT", "https://cctvdishub.kedirikab.go.id/streaming/SIMPANG-DRAGON-BARAT.m3u8", "-7.815932722740231", "112.06222614480366"},
            {"SIMPANG DISHUB SELATAN", "https://cctvdishub.kedirikab.go.id/streaming/SIMPANG-DISHUB-SELATAN.m3u8", "-7.815932722740231", "112.06222614480366"},
            {"SAMBIREJO PARE", "https://cctvdishub.kedirikab.go.id/streaming/SAMBIREJO-PARE.m3u8", "-7.76958", "112.138466"},
            {"SUKOREJO GURAH", "https://cctvdishub.kedirikab.go.id/streaming/SUKOREJO-GURAH.m3u8", "-7.806312708960035", "112.09029207316138"},
            {"GAYAM GURAH", "https://cctvdishub.kedirikab.go.id/streaming/GAYAM-GURAH.m3u8", "-7.783934631742568", "112.11962072972328"},
            {"SIMPANG KANDANGAN", "https://cctvdishub.kedirikab.go.id/streaming/SIMPANG-KANDANGAN.m3u8", "-7.756764477147059", "112.28153311347634"},
            {"SP. KANTOR POS GURAH", "https://cctvdishub.kedirikab.go.id/streaming/SP.-KANTOR-POS-GURAH.m3u8", "-7.80823940502993", "112.08723945409726"},
            {"JPL BANJAREJO", "https://cctvdishub.kedirikab.go.id/streaming/JPL-BANJAREJO.m3u8", "-7.863012", "112.004918"},
            {"S.4 MASJID ANNUR PARE TIMUR", "https://cctvdishub.kedirikab.go.id/streaming/S.4-MASJID-ANNUR-PARE-TIMUR.m3u8", "-7.763996", "112.184208"},
            {"PTZ MASJID ANNUR PARE", "https://cctvdishub.kedirikab.go.id/streaming/PTZ-MASJID-ANNUR-PARE.m3u8", "-7.763996", "112.184208"},
        };
        List<Cam> l = new ArrayList<Cam>();
        for (String[] d : data) {
            l.add(new Cam(d[0], "Kab. Kediri", "Dishub Kab. Kediri — portal resmi 'Lintas' cctvdishub.kedirikab.go.id", d[1], "hls", false)
                    .at(Double.parseDouble(d[2]), Double.parseDouble(d[3])));
        }
        return l;
    }

    /** Snapshot resmi Sarangan Vision — platform CCTV Kab. Magetan (cctv.saranganvision.com), didukung Diskominfo, Dishub, Polres, PUPR & Pariwisata Kab. Magetan (riset lanjutan 8 Des 2026). */
    public static List<Cam> magetan() {
        String[][] data = {
            {"Jl. Taman Asri - S3 Perum T. Asri", "https://server3.saranganvision.my.id/stream20/file.m3u8", "-7.629725", "111.332201"},
            {"Jl. Mayjend Sukowati - S3_KPR Asabri", "https://server1.saranganvision.my.id/stream7/file.m3u8", "-7.635146", "111.329227"},
            {"Jl. Mayjend Sungkono - S4_Pasar Sayur", "https://server4.saranganvision.my.id/stream1/file.m3u8", "-7.647783", "111.329462"},
            {"Jl. S. Parman_Asrama Kodim", "https://server3.saranganvision.my.id/stream22/file.m3u8", "-7.651096", "111.334258"},
            {"Jl. Yos Sudarso - S4_Rani Puri", "https://server1.saranganvision.my.id/stream3/file.m3u8", "-7.650444", "111.329299"},
            {"Jl. Basuki Rahmat Timur - Alun-Alun", "https://server1.saranganvision.my.id/stream2/file.m3u8", "-7.656923", "111.329187"},
            {"JL. Basuki Rahmat Barat - S4_Gubernur Suryo Alun-Alun", "https://server4.saranganvision.my.id/stream8/file.m3u8", "-7.655485", "111.32749"},
            {"S4_Jl Timor-Lombok", "https://server3.saranganvision.my.id/stream21/file.m3u8", "-7.651484", "111.32161"},
            {"Jl. Mongindisi - Blok M", "https://server3.saranganvision.my.id/stream23/file.m3u8", "-7.655555", "111.31501"},
            {"Jl. Dr. Soetomo - S3", "https://server1.saranganvision.my.id/stream5/file.m3u8", "-7.652956", "111.319648"},
            {"S4_Panekan", "https://server3.saranganvision.my.id/stream24/file.m3u8", "-7.615251", "111.296221"},
            {"S4_Cepoko", "https://server3.saranganvision.my.id/stream18/file.m3u8", "-7.628757", "111.305758"},
            {"S4_Milangasri", "https://server1.saranganvision.my.id/stream19/file.m3u8", "-7.627412", "111.329844"},
            {"Terminal Maospati", "https://server1.saranganvision.my.id/stream14/file.m3u8", "-7.596614", "111.427262"},
            {"Jl. Raya Maospati - S4_Pasar Jengglong", "https://server1.saranganvision.my.id/stream4/file.m3u8", "-7.643118", "111.352605"},
            {"Jl. Raya Maospati - S4_Bani Solan", "https://server1.saranganvision.my.id/stream6/file.m3u8", "-7.630828", "111.370557"},
            {"S4_Mandoran - Loket Wisata T. Sarangan", "https://server2.saranganvision.my.id/stream101/file.m3u8", "-7.674642", "111.224986"},
            {"S3_Singolangu Bawah - Pintu Masuk Sarangan", "https://server2.saranganvision.my.id/stream102/file.m3u8", "-7.672183", "111.229329"},
            {"Parkiran Sarangan", "https://server2.saranganvision.my.id/stream103/file.m3u8", "-7.677191", "111.223095"},
            {"Wisata Telaga Sarangan", "https://server2.saranganvision.my.id/stream105/file.m3u8", "-7.676405", "111.221386"},
            {"S3_Omah Jowo_Pintu Masuk Sarangan", "https://server2.saranganvision.my.id/stream106/file.m3u8", "-7.671269", "111.216569"},
            {"Wisata Strawberry", "https://server2.saranganvision.my.id/stream107/file.m3u8", "-7.674355", "111.230417"},
            {"Singolangu Atas - Sarangan", "https://server2.saranganvision.my.id/stream104/file.m3u8", "-7.670599", "111.227785"},
            {"S4_Parang", "https://server3.saranganvision.my.id/stream15/file.m3u8", "-7.747832", "111.334783"},
            {"S4_Ngariboyo", "https://server4.saranganvision.my.id/stream25/file.m3u8", "-7.678459", "111.339383"},
            {"S3_Carat", "https://server4.saranganvision.my.id/stream26/file.m3u8", "-7.662475", "111.34073"},
            {"S4_Terung", "https://server4.saranganvision.my.id/stream27/file.m3u8", "-7.64495", "111.31496"},
            {"S3_Polsek Takeran", "https://server4.saranganvision.my.id/stream28/file.m3u8", "-7.682663", "111.47603"},
        };
        List<Cam> l = new ArrayList<Cam>();
        for (String[] d : data) {
            l.add(new Cam(d[0], "Magetan", "Sarangan Vision — platform CCTV Kab. Magetan (cctv.saranganvision.com), didukung Diskominfo, Dishub, Polres, PUPR & Pariwisata Kab. Magetan", d[1], "hls", false)
                    .at(Double.parseDouble(d[2]), Double.parseDouble(d[3])));
        }
        return l;
    }

    /** Snapshot resmi CCTV Monitoring Pemkab Bangkalan — portal resmi cctv.bangkalankab.go.id, stream Restreamer di restreamer.bangkalankab.go.id & restreamer2.bangkalankab.go.id (riset lanjutan 8 Des 2026). */
    public static List<Cam> bangkalan() {
        String[][] data = {
            {"Banwaslu Barat", "https://res-cctv-bangkalan.inti.net.id/memfs/4b12cd18-d322-4f22-922b-25f502cd276f.m3u8", "-7.02851", "112.757845"},
            {"Banwaslu Utara", "https://restreamer.bangkalankab.go.id/memfs/00b211ba-947f-4cc2-8a13-995f5c7d17ee.m3u8", "-7.028485", "112.757608"},
            {"Cokro Selatan", "https://restreamer.bangkalankab.go.id/memfs/12236b2e-cc6d-4119-a485-7a5e36be7e5c.m3u8", "-7.030386", "112.746301"},
            {"Cokro Timur", "https://restreamer.bangkalankab.go.id/memfs/d37b45c7-c0e2-4b93-a955-5daf8ed7145b.m3u8", "-7.030203", "112.746315"},
            {"Cokro Utara", "https://restreamer.bangkalankab.go.id/memfs/144c15e4-9961-42a4-b7ca-64c86158e286.m3u8", "-7.030252", "112.746461"},
            {"Depan UTM", "https://restreamer.bangkalankab.go.id/memfs/0d5f6757-f6ec-43f6-a28e-5d2745c99500.m3u8", "-7.125549", "112.725178"},
            {"Makam Syaikhona Kholil", "https://restreamer.bangkalankab.go.id/memfs/c08b5f42-1a5b-44bb-98c4-f14083aec596.m3u8", "-7.041988", "112.722681"},
            {"Masjid Agung", "https://restreamer.bangkalankab.go.id/memfs/544b123f-91b7-4059-9b84-bc325ccc712f.m3u8", "-7.029412", "112.746866"},
            {"Naga Sakti Selatan", "https://restreamer.bangkalankab.go.id/memfs/3ca0aac0-31ce-45c1-9bd5-f64a0c0d940c.m3u8", "-7.025100357568399", "112.74967082937391"},
            {"Naga Sakti Timur", "https://restreamer.bangkalankab.go.id/memfs/c9bac43e-a021-496a-96f3-dbca844aee5f.m3u8", "-7.025089709277362", "112.74967351158271"},
            {"Naga Sakti Utara", "https://restreamer.bangkalankab.go.id/memfs/cd39862f-323d-45ed-8671-7f907043d30d.m3u8", "-7.025118482730447", "112.74967292346291"},
            {"Pecinan", "https://restreamer.bangkalankab.go.id/memfs/7e1241ef-b9e3-45d0-91ed-658a19d6c59a.m3u8", "-7.02662", "112.748694"},
            {"Pendopo Alun-Alun 2", "https://restreamer.bangkalankab.go.id/memfs/a03ff519-e136-42de-8293-890a7bb97efc.m3u8", "-7.029812", "112.749869"},
            {"Pendopo Alun-Alun", "https://restreamer.bangkalankab.go.id/memfs/cd502330-f7f6-4234-9a7c-0312e8ff0b43.m3u8", "-7.029914", "112.74994"},
            {"Pendopo Pasar Senggol", "https://restreamer.bangkalankab.go.id/memfs/ebe48c67-4df3-4d1e-a318-37f59bb8ca3e.m3u8", "-7.029769", "112.750125"},
            {"Pos Junok", "https://restreamer.bangkalankab.go.id/memfs/8aa953db-c706-41bd-8630-ad7d90734d65.m3u8", "-7.031341", "112.761468"},
            {"Puskesmas Arosbaya", "https://restreamer2.bangkalankab.go.id/memfs/a8c46d15-9a8d-44f7-8c4b-d293206946e1.m3u8", "-6.939885902969452", "112.83506251249551"},
            {"Puskesmas Bangkalan", "https://restreamer2.bangkalankab.go.id/memfs/712e7e80-2c90-4a71-961a-1e2e2788e04a.m3u8", "-7.019891076234942", "112.76444419436433"},
            {"Puskesmas Banjar", "https://restreamer2.bangkalankab.go.id/memfs/28878e16-ffeb-4d99-8f0b-f0981e971bc4.m3u8", "-7.074058291750878", "112.90409501856752"},
            {"Puskesmas Blega", "https://restreamer2.bangkalankab.go.id/memfs/d9e0fa78-b371-4583-ac60-3a4934c579c4.m3u8", "-7.126881299660243", "113.06662945485559"},
            {"Puskesmas Burneh", "https://restreamer2.bangkalankab.go.id/memfs/9466155c-bdb9-4053-b962-fef9fb1059e1.m3u8", "-7.054592113744164", "112.78675276402461"},
            {"Puskesmas Galis", "https://restreamer2.bangkalankab.go.id/memfs/d11f4551-f627-40b3-949a-75c461ddd711.m3u8", "-7.111021262341038", "112.96041792725777"},
            {"Puskesmas Geger", "https://restreamer2.bangkalankab.go.id/memfs/e890c2a5-7ce5-45fe-93f1-6ee594551f70.m3u8", "-6.991699174211841", "112.94163161066461"},
            {"Puskesmas Jaddih", "https://restreamer2.bangkalankab.go.id/memfs/c9a10060-d368-4b84-93ab-05ee78032da5.m3u8", "-7.079897486948053", "112.75011696710048"},
            {"Puskesmas Kamal", "https://restreamer2.bangkalankab.go.id/memfs/d708108c-fab5-455f-aea7-d8f87f9f01c3.m3u8", "-7.1641047378788585", "112.7206450824423"},
            {"Puskesmas Kedungdung", "https://restreamer2.bangkalankab.go.id/memfs/9cdb1d3d-1c93-4eaf-a45f-1d4fd6fcbd55.m3u8", "-7.210767900002641", "113.03471038571541"},
            {"Puskesmas Klampis", "https://restreamer2.bangkalankab.go.id/memfs/c907e077-e591-4ae8-9490-338ff8eda376.m3u8", "-6.895784065628595", "112.89876388842328"},
            {"Puskesmas Kokop", "https://restreamer2.bangkalankab.go.id/memfs/754e1cc0-327c-4332-8761-1b2726137af0.m3u8", "-6.942656330099206", "113.02976582297396"},
            {"Puskesmas Konang", "https://restreamer2.bangkalankab.go.id/memfs/6790ea85-025f-4ce3-bbe1-c22543eefe30.m3u8", "-7.076846691778724", "113.0918358960314"},
            {"Puskesmas Kwanyar", "https://restreamer2.bangkalankab.go.id/memfs/43c586dd-b8f3-426d-b4f1-a0a30c5c9d88.m3u8", "-7.1557683", "112.8578114"},
            {"Puskesmas Modung", "https://restreamer2.bangkalankab.go.id/memfs/cb118528-70bc-4222-a907-084440709b3f.m3u8", "-7.18636236985233", "112.9346981100884"},
            {"Puskesmas Sepulu", "https://restreamer2.bangkalankab.go.id/memfs/62896426-c070-4fd2-bf70-967ef1508c45.m3u8", "-6.891653624523006", "112.9600566239089"},
            {"Puskesmas Socah", "https://restreamer2.bangkalankab.go.id/memfs/3f34fb81-d4c0-46d9-956b-c50069cc0b84.m3u8", "-7.092248120099806", "112.70746648059502"},
            {"Puskesmas Sukolilo", "https://restreamer2.bangkalankab.go.id/memfs/1f12d8ce-cce0-42d5-8a54-f52e853765d3.m3u8", "-7.158101157160797", "112.78868048059579"},
            {"Puskesmas Tanah Merah", "https://restreamer2.bangkalankab.go.id/memfs/5e479c09-4c00-433b-bf19-b25020d0eb42.m3u8", "-7.088985839697756", "112.88563093826534"},
            {"Puskesmas Tanjung Bumi", "https://restreamer2.bangkalankab.go.id/memfs/d2216652-0f0e-4a45-92e1-e4cc833338cc.m3u8", "-6.890714690393402", "113.07694126709798"},
            {"Puskesmas Tongguh", "https://restreamer2.bangkalankab.go.id/memfs/300bff07-555f-4892-a04d-4f0eeab70e41.m3u8", "-6.950939943109128", "112.84796739536058"},
            {"Puskesmas Tragah", "https://restreamer2.bangkalankab.go.id/memfs/65d9e95e-15ad-41aa-9cd0-5be2649150d1.m3u8", "-7.0990329795095155", "112.82584194879713"},
            {"RS Syamrabu Poli Dalam 2", "https://restreamer2.bangkalankab.go.id/memfs/fcf5b43a-36a5-4a38-9332-3ba56b0ebd15.m3u8", "-7.02945", "112.7598"},
            {"RS Syamrabu Poli Dalam", "https://restreamer2.bangkalankab.go.id/memfs/26cee8d1-7aa4-47e4-b5da-ce42e976d31b.m3u8", "-7.029174", "112.75945"},
            {"RS Syamrabu Poli Syaraf 2", "https://restreamer2.bangkalankab.go.id/memfs/0d65412b-3c67-469f-8f15-c9efbdb2964e.m3u8", "-7.0294", "112.7591"},
            {"RS Syamrabu Poli Syaraf 3", "https://restreamer2.bangkalankab.go.id/memfs/d8ebe194-492a-4747-9963-57e97bd030a2.m3u8", "-7.02895", "112.7598"},
            {"RS Syamrabu Poli Syaraf 4", "https://restreamer2.bangkalankab.go.id/memfs/d6f67283-11e1-4cff-ac58-0b305ae917d6.m3u8", "-7.0294", "112.7598"},
            {"RS Syamrabu Poli Syaraf 5", "https://restreamer2.bangkalankab.go.id/memfs/70183910-98f0-440c-9e1d-8444f8b59711.m3u8", "-7.0288", "112.75945"},
            {"RS Syamrabu Poli Syaraf 6", "https://restreamer2.bangkalankab.go.id/memfs/7096432c-e217-4258-8a8a-604f5e3bc84b.m3u8", "-7.02955", "112.75945"},
            {"RS Syamrabu Poli Syaraf", "https://restreamer2.bangkalankab.go.id/memfs/8588930b-5957-4f93-bd7d-bd71d632cf46.m3u8", "-7.02895", "112.7591"},
            {"Simpang Sinjay", "https://restreamer.bangkalankab.go.id/memfs/4ce8cbfa-cfde-4d99-85a8-096957fbaff1.m3u8", "-7.043491", "112.778117"},
        };
        List<Cam> l = new ArrayList<Cam>();
        for (String[] d : data) {
            l.add(new Cam(d[0], "Bangkalan", "CCTV Monitoring Pemkab Bangkalan — portal resmi cctv.bangkalankab.go.id, stream Restreamer di restreamer.bangkalankab.go.id & restreamer2.bangkalankab.go.id", d[1], "hls", false)
                    .at(Double.parseDouble(d[2]), Double.parseDouble(d[3])));
        }
        return l;
    }

    /** Snapshot resmi Diskominfosan Kabupaten Balangan — cctv.balangankab.go.id (BAJALANAN) (riset lanjutan 8 Des 2026). */
    public static List<Cam> balangan() {
        String[][] data = {
            {"Kantor Bupati (utama)", "https:\\/\\/cctv.balangankab.go.id\\/hls\\/kantor-bupati-utama\\/index.m3u8", "-2.36378832", "115.46996821"},
            {"Depan Diskominfo (utama)", "https:\\/\\/cctv.balangankab.go.id\\/hls\\/depan-diskominfo-utama\\/index.m3u8", "-2.36202268", "115.4694854"},
            {"Mesjid Al Akbar (area)", "https:\\/\\/cctv.balangankab.go.id\\/hls\\/mesjid-al-akbar-area\\/index.m3u8", "-2.3542819", "115.46923178"},
            {"Simp. 3 Taman Sehati (utama)", "https:\\/\\/cctv.balangankab.go.id\\/hls\\/simp3-taman-sehati-utama\\/index.m3u8", "-2.34207359", "115.46138766"},
            {"Simp Batu Piring (utama)", "https:\\/\\/cctv.balangankab.go.id\\/hls\\/simp-batu-piring-utama\\/index.m3u8", "-2.33988327", "115.45899364"},
            {"Simp Ban Ganal (utama)", "https:\\/\\/cctv.balangankab.go.id\\/hls\\/simp-ban-ganal-utama\\/index.m3u8", "-2.33879247", "115.4576106"},
            {"Jembatan Paringin (utama)", "https:\\/\\/cctv.balangankab.go.id\\/hls\\/jembatan-paringin-utama\\/index.m3u8", "-2.33667891", "115.45918046"},
            {"Bundaran Paringin (utama)", "https:\\/\\/cctv.balangankab.go.id\\/hls\\/bundaran-paringin-utama\\/index.m3u8", "-2.33614569", "115.45989147"},
            {"Gedung Pancasila (utama)", "https:\\/\\/cctv.balangankab.go.id\\/hls\\/gedung-pancasila-utama\\/index.m3u8", "-2.33501802", "115.46110534"},
            {"Depan Bank Kalsel (utama)", "https:\\/\\/cctv.balangankab.go.id\\/hls\\/depan-bank-kalsel-utama\\/index.m3u8", "-2.33427473", "115.4614735"},
            {"Depan Dekranasda (utama)", "https:\\/\\/cctv.balangankab.go.id\\/hls\\/depan-dekranasda-utama\\/index.m3u8", "-2.33580188", "115.45881609"},
            {"Depan Indomaret Rica (area)", "https:\\/\\/cctv.balangankab.go.id\\/hls\\/depan-indomaret-rica-area\\/index.m3u8", "-2.32408876", "115.46439918"},
            {"Desa Bungin", "https:\\/\\/cctv.balangankab.go.id\\/hls\\/desa-bungin\\/index.m3u8", "-2.34369492", "115.45223715"},
            {"Desa Layap", "https:\\/\\/cctv.balangankab.go.id\\/hls\\/desa-layap\\/index.m3u8", "-2.33726701", "115.44582834"},
            {"Simp 4 Gunung Pandau (area)", "https:\\/\\/cctv.balangankab.go.id\\/hls\\/simp4-gunung-pandau-area\\/index.m3u8", "-2.3377261", "115.47711548"},
            {"Simp 4 Kecamatan Parsel (area)", "https:\\/\\/cctv.balangankab.go.id\\/hls\\/simp4-kec-parsel-area\\/index.m3u8", "-2.3511712", "115.4760788"},
            {"Jembatan Pasar Lampihong", "https:\\/\\/cctv.balangankab.go.id\\/hls\\/jembatan-pasar-lampihong\\/index.m3u8", "-2.33518549", "115.37729092"},
            {"Tugu Gula Habang Lampihong (utama)", "https:\\/\\/cctv.balangankab.go.id\\/hls\\/tugu-gula-habang-utama\\/index.m3u8", "-2.34048814", "115.37601155"},
            {"Simp 3 Polres (utama)", "https:\\/\\/cctv.balangankab.go.id\\/hls\\/simp3-polres-utama\\/index.m3u8", "-2.3757197", "115.46443612"},
            {"Simp 3 Desa Pudak", "https:\\/\\/cctv.balangankab.go.id\\/hls\\/simp3-desa-pudak\\/index.m3u8", "-2.38530768", "115.51805363"},
            {"Simp 3 Arah Pasar Awayan", "https:\\/\\/cctv.balangankab.go.id\\/hls\\/simp3-arah-pasar-awayan\\/index.m3u8", "-2.41310689", "115.52906774"},
            {"Simp 3 Kecamatan Awayan (utama)", "https:\\/\\/cctv.balangankab.go.id\\/hls\\/simp3-kec-awayan-utama\\/index.m3u8", "-2.41478429", "115.52867293"},
            {"Simpang 3 Lok Batu", "https:\\/\\/cctv.balangankab.go.id\\/hls\\/simpang3-lok-batu\\/index.m3u8", "-2.46290475", "115.49997775"},
            {"Simp 3 Muara Ninian", "https:\\/\\/cctv.balangankab.go.id\\/hls\\/simp3-muara-ninian\\/index.m3u8", "-2.29951333", "115.53231612"},
            {"Simp 3 Halong", "https:\\/\\/cctv.balangankab.go.id\\/hls\\/simp3-halong\\/index.m3u8", "-2.260929", "115.65601845"},
            {"Kecamatan Batumandi (area)", "https:\\/\\/cctv.balangankab.go.id\\/hls\\/kec-batumandi-area\\/index.m3u8", "-2.42715105", "115.42373779"},
            {"Simp 3 Mantimin", "https:\\/\\/cctv.balangankab.go.id\\/hls\\/simp3-mantimin\\/index.m3u8", "-2.40801216", "115.43192145"},
            {"Jembatan POP", "https:\\/\\/cctv.balangankab.go.id\\/hls\\/jembatan-pop\\/index.m3u8", "-2.29690165", "115.47579004"},
            {"Simp 3 Arah GM", "https:\\/\\/cctv.balangankab.go.id\\/hls\\/simp3-arah-gm\\/index.m3u8", "-2.3220326", "115.46476128"},
            {"Simp Polsek Juai", "https:\\/\\/cctv.balangankab.go.id\\/hls\\/simp-polsek-juai\\/index.m3u8", "-2.26738861", "115.57669806"},
            {"Tugu Gula Habang Lampihong (area)", "https:\\/\\/cctv.balangankab.go.id\\/hls\\/tugu-gula-habang-area\\/index.m3u8", "-2.34041698", "115.37626574"},
            {"Simp Koramil Halong", "https:\\/\\/cctv.balangankab.go.id\\/hls\\/simp-koramil-halong\\/index.m3u8", "-2.25989549", "115.65167402"},
            {"Simp 3 Bihara", "https:\\/\\/cctv.balangankab.go.id\\/hls\\/simp3-bihara\\/index.m3u8", "-2.43534931", "115.52866037"},
            {"Bundaran Paringin (area)", "https:\\/\\/cctv.balangankab.go.id\\/hls\\/bundaran-paringin-area\\/index.m3u8", "-2.33611803", "115.46003189"},
            {"Mesjid Al Akbar (utama)", "https:\\/\\/cctv.balangankab.go.id\\/hls\\/mesjid-al-akbar-utama\\/index.m3u8", "-2.35402396", "115.46910961"},
            {"Kantor Bupati (area)", "https:\\/\\/cctv.balangankab.go.id\\/hls\\/kantor-bupati-area\\/index.m3u8", "-2.36446628", "115.47005145"},
            {"Depan Diskominfo (area)", "https:\\/\\/cctv.balangankab.go.id\\/hls\\/depan-diskominfo-area\\/index.m3u8", "-2.36165934", "115.46925616"},
            {"Simp Batu Piring (area)", "https:\\/\\/cctv.balangankab.go.id\\/hls\\/simp-batu-piring-area\\/index.m3u8", "-2.34016392", "115.4588401"},
            {"Simp Ban Ganal (area)", "https:\\/\\/cctv.balangankab.go.id\\/hls\\/simp-ban-ganal-area\\/index.m3u8", "-2.33877692", "115.457325"},
            {"Jembatan Paringin (area)", "https:\\/\\/cctv.balangankab.go.id\\/hls\\/jembatan-paringin-area\\/index.m3u8", "-2.33681691", "115.45903098"},
            {"Depan Dekranasda (area)", "https:\\/\\/cctv.balangankab.go.id\\/hls\\/depan-dekranasda-area\\/index.m3u8", "-2.33576217", "115.45874937"},
            {"Simp 3 Polres (area)", "https:\\/\\/cctv.balangankab.go.id\\/hls\\/simp3-polres-area\\/index.m3u8", "-2.37572874", "115.46450234"},
            {"Simp 3 Kecamatan Awayan (area)", "https:\\/\\/cctv.balangankab.go.id\\/hls\\/simp3-kec-awayan-area\\/index.m3u8", "-2.41460586", "115.5287483"},
            {"Kecamatan Batumandi (utama)", "https:\\/\\/cctv.balangankab.go.id\\/hls\\/kec-batumandi-utama\\/index.m3u8", "-2.42698144", "115.42387531"},
            {"Simp4 Gunung Pandau (utama)", "https:\\/\\/cctv.balangankab.go.id\\/hls\\/simp4-gunung-pandau-utama\\/index.m3u8", "-2.33762839", "115.47703039"},
            {"Depan Indomaret Rica (utama)", "https:\\/\\/cctv.balangankab.go.id\\/hls\\/depan-indomaret-rica-utama\\/index.m3u8", "-2.32417829", "115.46430238"},
            {"Simp 3 Mantimin (area)", "https:\\/\\/cctv.balangankab.go.id\\/hls\\/simp3-mantimin-area\\/index.m3u8", "-2.40760412", "115.43206473"},
            {"Gedung Pancasila (area)", "https:\\/\\/cctv.balangankab.go.id\\/hls\\/gedung-pancasila-area\\/index.m3u8", "-2.335108", "115.461206"},
            {"Depan Bank Kalsel (area)", "https:\\/\\/cctv.balangankab.go.id\\/hls\\/depan-bank-kalsel-area\\/index.m3u8", "-2.333838", "115.461631"},
            {"Simp. 3 Taman Sehati (area)", "https:\\/\\/cctv.balangankab.go.id\\/hls\\/simp3-taman-sehati-area\\/index.m3u8", "-2.34172779", "115.46108304"},
            {"Simp 4 Kecamatan Parsel (utama)", "https:\\/\\/cctv.balangankab.go.id\\/hls\\/simp4-kec-parsel-utama\\/index.m3u8", "-2.3511098", "115.47629735"},
        };
        List<Cam> l = new ArrayList<Cam>();
        for (String[] d : data) {
            l.add(new Cam(d[0], "Balangan", "Diskominfosan Kabupaten Balangan — cctv.balangankab.go.id (BAJALANAN)", d[1], "hls", false)
                    .at(Double.parseDouble(d[2]), Double.parseDouble(d[3])));
        }
        return l;
    }

    /** Snapshot resmi Diskominfosp Kabupaten Tanah Bumbu — atcs.tanahbumbukab.go.id (ATCS-Tanbu, juga modul ATCS di aplikasi BerAKSI Smart Service) (riset lanjutan 8 Des 2026). */
    public static List<Cam> tanahBumbu() {
        String[][] data = {
            {"Batulicin Arah Selatan", "https://atcs.tanahbumbukab.go.id/hls/cctv_ch09_low/index.m3u8", "-3.449798", "116.002131"},
            {"Batulicin Arah Utara", "https://atcs.tanahbumbukab.go.id/hls/cctv_ch06_low/index.m3u8", "-3.449798", "116.002131"},
            {"Kecamatan Satui / Simp. 4 Sumpul", "https://atcs.tanahbumbukab.go.id/hls/cctv_ch04_low/index.m3u8", "-3.784367", "115.389232"},
            {"Lapangan 7 Februari Pagatan Arah Timur", "https://atcs.tanahbumbukab.go.id/hls/cctv_ch05_low/index.m3u8", "-3.608695", "115.932407"},
            {"Lapangan 7 Februari Pagatan Arah Utara", "https://atcs.tanahbumbukab.go.id/hls/cctv_ch03_low/index.m3u8", "-3.608695", "115.932407"},
            {"Masjid Apung", "https://atcs.tanahbumbukab.go.id/hls/cctv_ch02_low/index.m3u8", "-3.61556", "115.903759"},
            {"Satui Barat", "https://atcs.tanahbumbukab.go.id/hls/cctv_ch01_low/index.m3u8", "-3.784367", "115.389232"},
            {"Simpang 3 Kodeco Selatan", "https://atcs.tanahbumbukab.go.id/hls/cctv_ch14_low/index.m3u8", "-3.411047", "116.010343"},
            {"Simpang 3 Kodeco Utara", "https://atcs.tanahbumbukab.go.id/hls/cctv_ch13_low/index.m3u8", "-3.411047", "116.010343"},
            {"Simpang 4 Lampu Merah Barat", "https://atcs.tanahbumbukab.go.id/hls/cctv_ch10_low/index.m3u8", "-3.42401", "116.005234"},
            {"Simpang 4 Lampu Merah Utara", "https://atcs.tanahbumbukab.go.id/hls/cctv_ch07_low/index.m3u8", "-3.42401", "116.005234"},
            {"Simpang Empat Kompi Arah Timur", "https://atcs.tanahbumbukab.go.id/hls/cctv_ch11_low/index.m3u8", "-3.40144", "115.984806"},
            {"Simpang Empat Kompi Barat", "https://atcs.tanahbumbukab.go.id/hls/cctv_ch12_low/index.m3u8", "-3.40144", "115.984806"},
            {"Simpang Empat Lampu Merah Selatan", "https://atcs.tanahbumbukab.go.id/hls/cctv_ch08_low/index.m3u8", "-3.42401", "116.005234"},
        };
        List<Cam> l = new ArrayList<Cam>();
        for (String[] d : data) {
            l.add(new Cam(d[0], "Tanah Bumbu", "Diskominfosp Kabupaten Tanah Bumbu — atcs.tanahbumbukab.go.id (ATCS-Tanbu, juga modul ATCS di aplikasi BerAKSI Smart Service)", d[1], "hls", false)
                    .at(Double.parseDouble(d[2]), Double.parseDouble(d[3])));
        }
        return l;
    }

    /** Snapshot resmi Diskominfostaper Kabupaten Paser — cctv-publik.paserkab.go.id (peta resmi) + server Restreamer resmi cctv.paserkab.go.id (riset lanjutan 8 Des 2026). */
    public static List<Cam> paser() {
        String[][] data = {
            {"Jl Jendral Sudirman Jembatan Kuning Tanah Grogot", "https://cctv.paserkab.go.id/memfs/a8598869-e072-4983-abf7-53911e438055.m3u8", "-1.9046518", "116.1885401"},
            {"Jl Jendral Sudirman Simpang Awa Mangkuruku", "https://cctv.paserkab.go.id/memfs/ad2e5d6f-f150-4007-a09f-94667fdf668b.m3u8", "-1.9102514", "116.1943826"},
            {"Jl Yos Sudarso Simpang Bapenda", "https://cctv.paserkab.go.id/memfs/322ad8f6-682d-484c-adee-721d90dd3510.m3u8", "-1.9138557", "116.1992352"},
            {"Jl RM Noto Soenardi Depan Kantor Bupati", "https://cctv.paserkab.go.id/memfs/3d3a84a1-3b6a-43a9-bf7f-be2f745cf6c3.m3u8", "-1.9117405", "116.1915354"},
            {"Jl Pangeran Menteri Depan Mesjid Syuhada 2", "https://cctv.paserkab.go.id/memfs/7a7b5aa1-cda3-4940-96bb-cce0efa671b8.m3u8", "-1.8989399", "116.1935708"},
            {"Halaman Kantor Bupati Paser", "https://cctv.paserkab.go.id/memfs/9cc1954f-1b8e-419f-9d50-e0ffb60ab356.m3u8", "-1.9108791", "116.1912011"},
            {"Jl Negara Muara Komam Perbatasan Kaltim Kalsel", "https://cctv.paserkab.go.id/memfs/20963cb7-413e-474d-801e-025a70bfb6f6.m3u8", "-1.7171763", "115.6872773"},
            {"Jl Negara Simpang Kuaro", "https://cctv.paserkab.go.id/memfs/e119fd6e-a45d-4302-9dad-fcce40839ff9.m3u8", "-1.8223553", "116.0839835"},
            {"Jl Negara Long Kali Perbatasan Paser PPU", "https://cctv.paserkab.go.id/memfs/fb97fbb0-7e4a-4950-9c46-be4ed708684c.m3u8", "-1.4984359", "116.3755685"},
            {"Jl Kusuma Bangsa Simpang Taman Makam", "https://cctv.paserkab.go.id/memfs/41bcccd0-fe58-4acb-83aa-a0e7f199cdf3.m3u8", "-1.8993308", "116.1841767"},
            {"Jl RM Noto Soenardi Simpang Bina Islam", "https://cctv.paserkab.go.id/memfs/39ea185d-4f7e-4e74-b276-6760fd639154.m3u8", "-1.9163945", "116.1909824"},
            {"Jl Yos Sudarso Masjid Agung Nurul Falah", "https://cctv.paserkab.go.id/memfs/98d4c58f-35c2-4fe2-a5d8-f6b9ecebd30e.m3u8", "-1.9106429", "116.2003638"},
            {"Halaman Mesjid Agung Nurul Falah", "https://cctv.paserkab.go.id/memfs/9b6ef61b-3ffb-423b-afad-a0c5d737f09e.m3u8", "-1.9105659", "116.1991724"},
            {"Jl Kandilo Bahari Jembatan Kuning", "https://cctv.paserkab.go.id/memfs/bc796d07-47a0-45df-9b3a-9793fd708dea.m3u8", "-1.9259713", "116.1999318"},
            {"Jl Ahmad Dahlan Gerbang Mesjid Agung", "https://cctv.paserkab.go.id/memfs/e4337db5-d173-4db0-a351-54f538e75f45.m3u8", "-1.9102228", "116.1996216"},
            {"Jl Ahmad Yani Simpang Pabrik Piring", "https://cctv.paserkab.go.id/memfs/efeaed47-a0c3-43a9-ac12-2e0cecefa6e4.m3u8", "-1.9061852", "116.1972408"},
            {"Jl DI Panjaitan Simpang Tapis", "https://cctv.paserkab.go.id/memfs/03adc0ca-d4d2-4ef1-94ff-82cbba18be91.m3u8", "-1.8766297", "116.1942765"},
            {"Jl RA Kartini Simpang ACC Plaza", "https://cctv.paserkab.go.id/memfs/bfecfbf3-33d4-436d-bd13-ede19cb9581f.m3u8", "-1.9121222", "116.198624"},
            {"Jl Negara Simpang Desa Kerang", "https://cctv.paserkab.go.id/memfs/fb73a0c4-f45e-476a-870e-703c4d059b9c.m3u8", "-2.2407191", "116.08155"},
            {"Jl Negara Simpang 4 Kec Long Ikis", "https://cctv.paserkab.go.id/memfs/9746daff-7dfc-48be-8476-652aea9bbbdb.m3u8", "-1.5827222", "116.2001774"},
            {"Jl Negara Simpang Desa Padang Jaya Kuaro", "https://cctv.paserkab.go.id/memfs/6a007afe-e20b-470e-b49c-5dd77dab15d5.m3u8", "-1.8108866", "116.0840875"},
            {"Jl Negara Batu Sopang Simpang Radeot", "https://cctv.paserkab.go.id/memfs/c167e5c4-b54a-430c-a126-622064b561cd.m3u8", "-1.8285491", "115.9648342"},
            {"Jl DR Cipto Mangunkusmo", "https://cctv.paserkab.go.id/memfs/31af8114-4c26-4c40-88b3-16bee4511cc0.m3u8", "-1.9022651", "116.1892693"},
            {"Jl Negara Simpang Batu Pasir Belengkong", "https://cctv.paserkab.go.id/memfs/6a29a370-6be2-473d-9ff4-1a64b7d18d2c.m3u8", "-1.9958916", "116.2178041"},
            {"Jl Negara Pasar Banuo Pasir Belengkong", "https://cctv.paserkab.go.id/memfs/a13b5997-0b85-403c-9947-41d4d6762f51.m3u8", "-1.9511875", "116.2101461"},
            {"Jl Untung Suropati Desa Senaken", "https://cctv.paserkab.go.id/memfs/4744119d-9ccd-4f9c-94d2-765f2e1565c2.m3u8", "-1.9034516", "116.2021594"},
            {"Jl Cokro Jembatan Sungai Tuak", "https://cctv.paserkab.go.id/memfs/37aa13e3-0a56-4f74-b1dd-08dbdb0552a0.m3u8", "-1.9164254", "116.1977578"},
            {"Jl Desa Biu Muara Samu", "https://cctv.paserkab.go.id/memfs/e4a5365e-2a34-4979-9aaf-c955d21ae213.m3u8", "-1.9879904", "115.9320298"},
            {"Jl Ahmad Yani - RA Kartini", "https://cctv.paserkab.go.id/memfs/26f0783d-220b-434a-8f90-25033125553b.m3u8", "-1.9096018", "116.1951277"},
            {"Jl Sultan Adam Tanah Periuk", "https://cctv.paserkab.go.id/memfs/19ce8c0f-9f38-47a4-a166-e409bf90e660.m3u8", "-1.9275127", "116.1912585"},
            {"Jl Negara Batu Sopang Simpang Kideco", "https://cctv.paserkab.go.id/memfs/644dc11a-de77-4911-bf6c-bba394db95f5.m3u8", "-1.8189755", "115.9099078"},
            {"Area Stadion Sadurengas", "https://cctv.paserkab.go.id/memfs/18c16ecd-abf2-4e8d-90d7-fcb98a40cebc.m3u8", "-1.8901891", "116.190342"},
            {"Area Masjid Syuhada", "https://cctv.paserkab.go.id/memfs/047de870-cf07-4fcc-88b8-a22c282c2608.m3u8", "-1.8990788", "116.1933914"},
            {"Jl Pangeran Mentri Depan Mesjid Syuhada", "https://cctv.paserkab.go.id/memfs/abd53dd5-d4dc-4ba7-b295-31302d6c18ae.m3u8", "-1.8989489", "116.1932934"},
            {"Terminal Desa Lori", "https://cctv.paserkab.go.id/memfs/caac2280-85ba-47dc-ad1d-ed48496ad3ed.m3u8", "-2.0783415", "116.4012189"},
            {"Jl Simpang RSUD Panglima Sebaya", "https://cctv.paserkab.go.id/memfs/0a418d86-ee69-46d8-ac1d-317f41a1b2d2.m3u8", "-1.8719585", "116.1780872"},
            {"Area Mesjid Agung Nurul Falah", "https://cctv.paserkab.go.id/memfs/62a3fc90-f45a-4077-916e-362327efc402.m3u8", "-1.91118", "116.19916"},
            {"Jl Yos Sudarso Pasar Senaken", "https://cctv.paserkab.go.id/memfs/6ed30f2a-249f-4c4e-a653-72a9a822bf9e.m3u8", "-1.90497", "116.20875"},
        };
        List<Cam> l = new ArrayList<Cam>();
        for (String[] d : data) {
            l.add(new Cam(d[0], "Paser", "Diskominfostaper Kabupaten Paser — cctv-publik.paserkab.go.id (peta resmi) + server Restreamer resmi cctv.paserkab.go.id", d[1], "hls", false)
                    .at(Double.parseDouble(d[2]), Double.parseDouble(d[3])));
        }
        return l;
    }

    /** Snapshot resmi CCTV Pemantau Sungai Kabupaten Sigi — Pemkab Sigi bersama Mercy Corps Indonesia (portal resmi cctvsungai.sigikab.go.id), server streaming MediaMTX live.sigikab.go.id (riset lanjutan 8 Des 2026). */
    public static List<Cam> sigi() {
        String[][] data = {
            {"CCTV Dusun 1 Desa Bolapapu Sungai O", "https://live.sigikab.go.id/cctv1/index.m3u8"},
            {"CCTV Dusun 1 Desa Salua Sungai Momi", "https://live.sigikab.go.id/cctv2/index.m3u8"},
            {"CCTV Dusun 1 Desa Mataue Sungai Tolebanu", "https://live.sigikab.go.id/cctv3/index.m3u8"},
            {"CCTV Dusun 1 Desa Bangga Sungai Ore", "https://live.sigikab.go.id/cctv4/index.m3u8"},
            {"CCTV Dusun 3 Desa Pulu Sungai Pema", "https://live.sigikab.go.id/cctv5/index.m3u8"},
            {"CCTV Dusun 1 Desa Boladangko Sungai Ntalua", "https://live.sigikab.go.id/cctv6/index.m3u8"},
        };
        List<Cam> l = new ArrayList<Cam>();
        for (String[] d : data) {
            l.add(new Cam(d[0], "Sigi", "CCTV Pemantau Sungai Kabupaten Sigi — Pemkab Sigi bersama Mercy Corps Indonesia (portal resmi cctvsungai.sigikab.go.id), server streaming MediaMTX live.sigikab.go.id", d[1], "hls", false));
        }
        return l;
    }

    public static List<Cam> portals() {
        List<Cam> l = new ArrayList<Cam>();
        l.add(new Cam("Portal CCTV Karo", "Karo", "karokab-cctv (Pemkab Karo, Kabanjahe)", "https://www.karokab.go.id", "web", false));
        l.add(new Cam("Portal CCTV Belitung", "Belitung", "Portal CCTV Diskominfo Kabupaten Belitung - cctv.belitung.go.id", "https://cctv.belitung.go.id/?page=daftar", "web", false));
        l.add(new Cam("Portal CCTV Pringsewu", "Pringsewu", "CCTV Online Diskominfo Kabupaten Pringsewu - cctv.pringsewukab.go.id", "https://cctv.pringsewukab.go.id", "web", false));
        l.add(new Cam("Portal CCTV Ogan Komering Ulu", "Ogan Komering Ulu", "cctv.okukab.go.id", "https://cctv.okukab.go.id/", "web", false));
        l.add(new Cam("Portal CCTV Kab. Serang", "Kab. Serang", "Pemerintah Kabupaten Serang — CCTV Kabupaten Serang (cctv.serangkab.go.id, ZoneMinder)", "https://cctv.serangkab.go.id/zm/", "web", false));
        l.add(new Cam("Portal CCTV Garut", "Garut", "Diskominfo Kab. Garut — www.garutkab.go.id/cctv & cctv.garutkab.go.id (Peta CCTV Publik)", "https://cctv.garutkab.go.id/", "web", false));
        l.add(new Cam("Portal CCTV Pangandaran", "Pangandaran", "Diskominfo Kab. Pangandaran — cctv.pangandarankab.go.id", "https://cctv.pangandarankab.go.id/", "web", false));
        l.add(new Cam("Portal CCTV Kab. Sukabumi", "Kab. Sukabumi", "Dinas Perhubungan Kabupaten Sukabumi — Monitoring CCTV Lalu Lintas (cctv-dishub.sukabumikab.go.id)", "https://cctv-dishub.sukabumikab.go.id/", "web", false));
        l.add(new Cam("Portal CCTV Wonosobo", "Wonosobo", "Diskominfo Kab. Wonosobo - CCTV Publik Kabupaten Wonosobo (cctv.wonosobokab.go.id)", "https://cctv.wonosobokab.go.id/", "web", false));
        l.add(new Cam("Portal CCTV Kendal", "Kendal", "Pemkab Kendal - https://cctv.kendalkab.go.id/ (Dashboard CCTV Kab. Kendal), ditautkan dari beranda Dishub Kendal", "https://cctv.kendalkab.go.id/", "web", false));
        l.add(new Cam("Portal CCTV Grobogan", "Grobogan", "Dishub Kab. Grobogan - CCTV ATCS (cctv.dishub.grobogan.go.id)", "https://cctv.dishub.grobogan.go.id/", "web", false));
        l.add(new Cam("Portal CCTV Blora", "Blora", "Pemkab Blora - CCTV Pemerintah Kabupaten Blora (cctv.blorakab.go.id)", "https://cctv.blorakab.go.id/", "web", false));
        l.add(new Cam("Portal CCTV Wonogiri", "Wonogiri", "Pemkab Wonogiri - Wonogiri Smart City, menu CCTV Terintegrasi (smartcity.wonogirikab.go.id)", "https://smartcity.wonogirikab.go.id/menu/22", "web", false));
        l.add(new Cam("Portal CCTV Boyolali", "Boyolali", "Diskominfo Kab. Boyolali - Pantau Boyolali CCTV Publik (pantau.boyolali.go.id), platform Shinobi", "https://pantau.boyolali.go.id/page", "web", false));
        l.add(new Cam("Portal CCTV Klaten", "Klaten", "Diskominfo Kab. Klaten - CCTV System Public View (cctv.klaten.go.id)", "https://cctv.klaten.go.id/", "web", false));
        l.add(new Cam("Portal CCTV Brebes", "Brebes", "Pemkab Brebes - https://cctv.brebeskab.go.id/ (Laravel + hls.js, dashboard.js resmi)", "https://cctv.brebeskab.go.id/", "web", false));
        l.add(new Cam("Portal CCTV Pemalang", "Pemalang", "Pemkab Pemalang - https://cctv.pemalangkab.go.id/ (CCTV Pemalang Live Surveillance Matrix)", "https://cctv.pemalangkab.go.id/", "web", false));
        l.add(new Cam("Portal CCTV Kab. Pasuruan", "Kab. Pasuruan", "TRANSINFO Dishub Kab. Pasuruan — peta resmi dishub.pasuruankab.go.id/maps", "https://dishub.pasuruankab.go.id/maps", "web", false));
        l.add(new Cam("Portal CCTV Mempawah", "Mempawah", "Diskominfo Kabupaten Mempawah — CCTV Mempawah", "https://cctv.mempawahkab.go.id/", "web", false));
        l.add(new Cam("Portal CCTV Kayong Utara", "Kayong Utara", "Dishub Kabupaten Kayong Utara (ATCS) / cctv.kayongutarakab.go.id", "https://cctv.kayongutarakab.go.id/", "web", false));
        l.add(new Cam("Portal CCTV Kutai Timur", "Kutai Timur", "Diskominfo Staper Kabupaten Kutai Timur — cctv.kutaitimurkab.go.id (CCTV Kutai Timur / CCTV Kutim)", "https://cctv.kutaitimurkab.go.id/", "web", false));
        l.add(new Cam("Portal CCTV Jakarta", "Jakarta", "Pemprov DKI Jakarta", "https://jakcctv.jakarta.go.id/publik", "web", false));
        l.add(new Cam("Portal ATCS Bandung", "Bandung", "Dishub Kota Bandung", "https://atcs-dishub.bandung.go.id/", "web", false));
        l.add(new Cam("Portal ATCS Medan", "Medan", "Dishub Kota Medan", "https://atcsdishub.medan.go.id", "web", false));
        l.add(new Cam("Portal CCTV Mojokerto", "Mojokerto", "Dishub Kab. Mojokerto", "https://dishubcctv.mojokertokab.go.id/", "web", false));
        l.add(new Cam("CCTV Jalan Tol Indonesia", "Jalan Tol", "BPJT Kementerian PU", "https://bpjt.pu.go.id/cctv/", "web", false));
        l.add(new Cam("CCTV Jalan Nasional", "Jalan Nasional", "RTTMC Kemenhub", "https://rttmc.dephub.go.id", "web", false));
        l.add(new Cam("Portal CCTV Kota Mataram", "Mataram, Lombok", "Dishub Kota Mataram", "https://cctv.mataramkota.go.id/cctv", "web", false));
        l.add(new Cam("Portal CCTV Cimahi", "Cimahi", "Dishub Kota Cimahi (Smart City)", "https://smartcity.cimahikota.go.id/cctv", "web", false));
        l.add(new Cam("CCTV Streaming Korlantas Polri", "Nasional", "Korlantas Polri", "https://k3i.korlantas.polri.go.id/cctv_streaming/", "web", false));
        l.add(new Cam("Agregator ATCS Indonesia", "Nasional", "ATCS Indonesia", "https://atcsindonesia.com/kamera", "web", false));
        l.add(new Cam("Portal ATCS Denpasar", "Denpasar, Bali", "Dishub Kota Denpasar", "https://atcs.denpasarkota.go.id/", "web", false));
        l.add(new Cam("Portal Bali Satu Data", "Bali", "Pemprov Bali", "https://balisatudata.baliprov.go.id/", "web", false));
        l.add(new Cam("CCTV Kemenhub (Gilimanuk & Pelabuhan)", "Jembrana, Bali", "Kementerian PU / Kemenhub", "https://mudik.pu.go.id/cctv-kemenhub", "web", false));
        l.add(new Cam("Portal CCTV Banda Aceh", "Banda Aceh", "Diskominfotik Kota Banda Aceh", "https://diskominfotik.bandaacehkota.go.id", "web", false));
        l.add(new Cam("Portal CCTV Pematangsiantar", "Pematangsiantar", "Diskominfo Kota Pematangsiantar", "https://cctv.pematangsiantar.go.id/", "web", false));
        l.add(new Cam("Portal CCTV Padang", "Padang", "Dishub Kota Padang (ATCS)", "https://atcs.dishub.padang.go.id/", "web", false));
        l.add(new Cam("Portal CCTV Solok", "Solok", "Pemerintah Kota Solok", "https://cctv.solokkota.go.id/", "web", false));
        l.add(new Cam("Portal CCTV Jambi", "Jambi", "Pemerintah Kota Jambi", "https://cctv.jambikota.go.id/", "web", false));
        l.add(new Cam("Portal CCTV Lubuklinggau", "Lubuklinggau", "Pemerintah Kota Lubuklinggau (Linggau Smart Service)", "https://lss.lubuklinggaukota.go.id/frontend/cctv", "web", false));
        l.add(new Cam("Portal CCTV Kab. Banyuasin", "Kab. Banyuasin", "Diskominfo-SP Kabupaten Banyuasin", "https://tv.banyuasinkab.go.id/", "web", false));
        l.add(new Cam("Portal CCTV Bengkulu", "Bengkulu", "Diskominfo Kota Bengkulu", "https://cctv.bengkulukota.go.id/", "web", false));
        l.add(new Cam("Portal CCTV Depok", "Depok", "Dinas Perhubungan Kota Depok (dishub.depok.go.id)", "https://dishub.depok.go.id/cctv", "web", false));
        l.add(new Cam("Portal CCTV Kab. Cirebon", "Kab. Cirebon", "Diskominfo Kabupaten Cirebon — SOCAKATON (Sistem Monitoring CCTV Aktif Kabupaten Cirebon)", "https://socakaton.cirebonkab.go.id", "web", false));
        l.add(new Cam("Portal CCTV Kab. Tangerang", "Kab. Tangerang", "Dishub Kabupaten Tangerang — CCTV ATCS", "https://cctv-dishub.tangerang.go.id", "web", false));
        l.add(new Cam("Portal CCTV Pekalongan", "Pekalongan", "Dishub Kota Pekalongan via Diskominfo — cctv.pekalongankota.go.id", "https://cctv.pekalongankota.go.id/", "web", false));
        l.add(new Cam("Portal CCTV Kab. Cilacap", "Kab. Cilacap", "Pemkab Cilacap — cctv.cilacapkab.go.id (CCTV Cilacap Command Center)", "https://cctv.cilacapkab.go.id/", "web", false));
        l.add(new Cam("Portal CCTV Kab. Pati", "Kab. Pati", "Dishub Kab. Pati — cctv.patikab.go.id", "http://cctv.patikab.go.id/", "web", false));
        l.add(new Cam("Portal CCTV Tuban", "Tuban", "Diskominfo/DLHP Kabupaten Tuban — cctv.tubankab.go.id", "https://cctv.tubankab.go.id/", "web", false));
        l.add(new Cam("Portal CCTV Bojonegoro", "Bojonegoro", "Dishub Kabupaten Bojonegoro — Web GIS City / Bojonegoro TIC", "https://bojonegorokab.go.id/gis-cctv/0", "web", false));
        l.add(new Cam("Portal CCTV Madiun", "Madiun", "Pemkot Madiun — Madiun Kota On Cam (madiunkota.go.id/cctv)", "https://madiunkota.go.id/cctv", "web", false));
        l.add(new Cam("Portal CCTV Pasuruan", "Pasuruan", "Dishub Kota Pasuruan — Video (Live)", "https://dishub.pasuruankota.go.id/video-live/", "web", false));
        l.add(new Cam("Portal CCTV Banyuwangi", "Banyuwangi", "Pemkab Banyuwangi — live.banyuwangikab.go.id (Dishub/Diskominfo Kab. Banyuwangi)", "https://live.banyuwangikab.go.id/page/cctv", "web", false));
        l.add(new Cam("Portal CCTV Bondowoso", "Bondowoso", "Dishub Kabupaten Bondowoso — dishub.bondowosokab.go.id/cctv", "https://dishub.bondowosokab.go.id/cctv", "web", false));
        l.add(new Cam("Portal CCTV Situbondo", "Situbondo", "Diskominfo Kabupaten Situbondo — cctv.situbondokab.go.id", "https://cctv.situbondokab.go.id/", "web", false));
        l.add(new Cam("Portal CCTV Tulungagung", "Tulungagung", "Dishub Kabupaten Tulungagung — cctvdishub.tulungagung.go.id", "https://cctvdishub.tulungagung.go.id/", "web", false));
        l.add(new Cam("Portal CCTV Nganjuk", "Nganjuk", "Diskominfo Kabupaten Nganjuk — cctv.nganjukkab.go.id (Nganjuk Smart City)", "https://cctv.nganjukkab.go.id/", "web", false));
        l.add(new Cam("Portal CCTV Jombang", "Jombang", "Dishub Kabupaten Jombang — cctv.jombangkab.go.id", "https://cctv.jombangkab.go.id/", "web", false));
        l.add(new Cam("Portal CCTV Sukoharjo", "Sukoharjo", "Dishub Kab. Sukoharjo (cctv-dishub.sukoharjokab.go.id)", "https://cctv-dishub.sukoharjokab.go.id/", "web", false));
        l.add(new Cam("Portal CCTV Balikpapan", "Balikpapan", "Dinas Perhubungan Kota Balikpapan (B-CONNECT)", "https://bconnect.balikpapan.go.id/", "web", false));
        l.add(new Cam("Portal CCTV Bontang", "Bontang", "Diskominfo Kota Bontang (MATA BONTANG)", "https://intip.bontangkota.go.id/", "web", false));
        l.add(new Cam("Portal CCTV Banjarbaru", "Banjarbaru", "Diskominfo Kota Banjarbaru (NOC Diskominfo)", "https://cctv.banjarbarukota.go.id/", "web", false));
        l.add(new Cam("Portal CCTV Kotabaru", "Kotabaru", "Dinas Perhubungan Kabupaten Kotabaru (ATCS / Sisbar Apps)", "https://atcs.dishubkotabaru.id/", "web", false));
        l.add(new Cam("Portal CCTV Tabalong", "Tabalong", "Diskominfo Kabupaten Tabalong", "https://cctv.tabalongkab.go.id/", "web", false));
        l.add(new Cam("Portal CCTV Hulu Sungai Selatan", "Hulu Sungai Selatan", "Pemkab Hulu Sungai Selatan (layanan PUBLIK CCTV di portal hulusungaiselatankab.go.id)", "https://cctv.hulusungaiselatankab.go.id/", "web", false));
        l.add(new Cam("Portal CCTV Singkawang", "Singkawang", "Diskominfo Kota Singkawang (CCTV Pantau Kota / TCM)", "https://pantau.singkawangkota.go.id", "web", false));
        l.add(new Cam("Portal CCTV Pangkalan Bun", "Pangkalan Bun", "Diskominfo Kabupaten Kotawaringin Barat (CCTV KOBAR / Smart City Kobar)", "https://cctv.kotawaringinbaratkab.go.id/", "web", false));
        l.add(new Cam("Live CCTV Makassar (YouTube resmi)", "Makassar", "Diskominfo/Dishub Kota Makassar — War Room & kanal YouTube Lalu Lintas Kota Makassar", "https://www.youtube.com/channel/UCCi1rwi8NLEQC3PsDFNGM0Q/live", "web", false));
        l.add(new Cam("Live CCTV Kendari (YouTube resmi)", "Kendari", "Dishub Kota Kendari (kanal YouTube resmi @DISHUBKOTAKENDARI-KDI); Diskominfo Kota Kendari (SatuData)", "https://www.youtube.com/channel/UCmX6swak63r9j0Kg1TCVHzQ/live", "web", false));
        l.add(new Cam("Portal Mata Singa Buleleng", "Buleleng", "Pemkab Buleleng — Mata Singa (Diskominfosanti), ditautkan dari portal resmi SingaPinter", "https://matasinga.bulelengkab.go.id", "web", false));
        return l;
    }

    /** Parse JSON API Pelindung Bandung: [{cctv_name, stream_cctv, dinas, ...}] */
    public static List<Cam> parseBandung(String json) {
        List<Cam> out = new ArrayList<Cam>();
        try {
            JSONArray arr = new JSONArray(json);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                String url = o.optString("stream_cctv", "");
                String name = o.optString("cctv_name", "");
                if (url.length() == 0 || name.length() == 0) continue;
                name = name.replaceFirst("(?i)^CCTV\\s+", "");
                String dinas = o.optString("dinas", "Diskominfo Bandung");
                double lat = 0, lng = 0;
                try {
                    lat = Double.parseDouble(o.optString("lat", "0"));
                    lng = Double.parseDouble(o.optString("lng", "0"));
                } catch (Exception ignored) { }
                out.add(new Cam(name, "Bandung", "Pelindung " + dinas, url, "hls", false).at(lat, lng));
            }
        } catch (Exception ignored) { }
        return out;
    }

    /** Gabung semua sumber, dedupe berdasarkan URL (urutan: custom, Bandung dinamis, Bali dinamis, kota dinamis lain, statis, portal). */
    public static List<Cam> merge(List<Cam> customs, List<Cam> bandung, List<Cam> bali, List<Cam> dynExtra) {
        List<Cam> out = new ArrayList<Cam>();
        Set<String> seen = new LinkedHashSet<String>();
        List<Cam> all = new ArrayList<Cam>();
        all.addAll(customs);
        all.addAll(bandung);
        all.addAll(bali);
        all.addAll(dynExtra);
        all.addAll(BaliData.badungLive());
        all.addAll(BaliData.denpasar());
        all.addAll(mataram());
        all.addAll(atcsBandung());
        all.addAll(kabBandung());
        all.addAll(bandungBarat());
        all.addAll(bogor());
        all.addAll(semarang());
        // Malang: snapshot statis hanya cadangan bila daftar dinamisnya
        // belum terambil (pengambilan dinamis selalu didahulukan).
        boolean dynHasMalang = false;
        for (Cam c : dynExtra) if ("Malang".equals(c.area)) { dynHasMalang = true; break; }
        if (!dynHasMalang) all.addAll(malang());
        all.addAll(asahan());
        all.addAll(pekanbaru());
        all.addAll(batam());
        all.addAll(bandarLampung());
        all.addAll(tasikmalaya());
        all.addAll(banjarKota());
        all.addAll(serang());
        all.addAll(tangerang());
        all.addAll(tangerangSelatan());
        all.addAll(salatiga());
        all.addAll(magelang());
        all.addAll(banyumas());
        all.addAll(kabKudus());
        all.addAll(kabJepara());
        all.addAll(kediri());
        all.addAll(solo());
        all.addAll(pontianak());
        all.addAll(baritoUtara());
        all.addAll(gowa());
        all.addAll(jembrana());
        all.addAll(bima());
        all.addAll(ende());
        all.addAll(acehTengah());
        all.addAll(padangPanjang());
        all.addAll(pesisirSelatan());
        all.addAll(bengkalis());
        all.addAll(kepulauanMeranti());
        all.addAll(cianjur());
        all.addAll(kuningan());
        all.addAll(indramayu());
        all.addAll(sumedang());
        all.addAll(ciamis());
        all.addAll(kabTasikmalaya());
        all.addAll(kabBogor());
        all.addAll(kebumen());
        all.addAll(temanggung());
        all.addAll(demak());
        all.addAll(rembang());
        all.addAll(karanganyar());
        all.addAll(kabMagelang());
        all.addAll(kabPurworejo());
        all.addAll(kabKediri());
        all.addAll(magetan());
        all.addAll(bangkalan());
        all.addAll(balangan());
        all.addAll(tanahBumbu());
        all.addAll(paser());
        all.addAll(sigi());
        all.addAll(seeds());
        all.addAll(portals());
        for (Cam c : all) {
            if (seen.add(c.url)) out.add(c);
        }
        return out;
    }
}
