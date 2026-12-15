package id.pantau.cctv;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Penyimpanan lokal (SharedPreferences):
 * - nama custom per kamera (kunci: url stream)
 * - daftar kamera yang tampil di Beranda (kunci: url stream)
 * - kamera tambahan buatan pengguna
 * - cache katalog Bandung terakhir (agar Beranda tetap jalan saat offline)
 */
public class Store {
    private static final String PREF = "pantau_cctv";
    private final SharedPreferences sp;

    public Store(Context ctx) {
        sp = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    // ---------- nama custom ----------
    public String customName(String url) {
        return sp.getString("name:" + url, null);
    }

    public void setCustomName(String url, String name) {
        SharedPreferences.Editor e = sp.edit();
        if (name == null || name.trim().length() == 0) e.remove("name:" + url);
        else e.putString("name:" + url, name.trim());
        e.apply();
    }

    public String displayName(Cam c) {
        String n = customName(c.url);
        return (n != null && n.length() > 0) ? n : c.name;
    }

    // ---------- tampil di Beranda ----------
    private Set<String> homeSet() {
        Set<String> s = sp.getStringSet("home_urls", null);
        if (s == null) {
            // Default pertama kali: 3 kamera Bandung terverifikasi
            s = new HashSet<String>();
            s.add("https://pelindung.bandung.go.id:3443/video/DAHUA/DepanTo.m3u8");
            s.add("https://pelindung.bandung.go.id:3443/video/DAHUA/Katamsok.m3u8");
            s.add("https://pelindung.bandung.go.id:3443/video/DAHUA/BatasKo.m3u8");
        }
        return new HashSet<String>(s);
    }

    public boolean isOnHome(String url) {
        return homeSet().contains(url);
    }

    public void setOnHome(String url, boolean on) {
        Set<String> s = homeSet();
        if (on) s.add(url); else s.remove(url);
        sp.edit().putStringSet("home_urls", s).apply();
    }

    /** Lepas SEMUA CCTV dari Beranda (menulis set kosong eksplisit, bukan menghapus kunci,
     *  agar default awal tidak muncul lagi). */
    public void clearHome() {
        sp.edit().putStringSet("home_urls", new HashSet<String>()).apply();
    }

    public int homeCount() { return homeSet().size(); }

    // ---------- CCTV yang dihapus dari daftar (katalog disembunyikan, bisa dipulihkan) ----------
    public Set<String> hiddenSet() {
        Set<String> s = sp.getStringSet("hidden_urls", null);
        return s == null ? new HashSet<String>() : new HashSet<String>(s);
    }

    public boolean isHidden(String url) {
        return hiddenSet().contains(url);
    }

    public void hide(String url) {
        Set<String> s = hiddenSet();
        s.add(url);
        sp.edit().putStringSet("hidden_urls", s).apply();
        setOnHome(url, false);
    }

    public void unhide(String url) {
        Set<String> s = hiddenSet();
        s.remove(url);
        sp.edit().putStringSet("hidden_urls", s).apply();
    }

    // ---------- kamera custom pengguna ----------
    public List<Cam> loadCustoms() {
        List<Cam> out = new ArrayList<Cam>();
        try {
            String raw = sp.getString("customs", "[]");
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                out.add(new Cam(o.optString("name"), o.optString("area", "Custom"),
                        o.optString("source", "Ditambahkan sendiri"),
                        o.optString("url"), o.optString("type", "hls"), true));
            }
        } catch (Exception ignored) { }
        return out;
    }

    public void saveCustom(Cam c) {
        List<Cam> list = loadCustoms();
        list.add(c);
        persistCustoms(list);
    }

    public void deleteCustom(String url) {
        List<Cam> list = loadCustoms();
        List<Cam> kept = new ArrayList<Cam>();
        for (Cam c : list) if (!c.url.equals(url)) kept.add(c);
        persistCustoms(kept);
        setOnHome(url, false);
        setCustomName(url, null);
    }

    private void persistCustoms(List<Cam> list) {
        try {
            JSONArray arr = new JSONArray();
            for (Cam c : list) {
                JSONObject o = new JSONObject();
                o.put("name", c.name); o.put("area", c.area); o.put("source", c.source);
                o.put("url", c.url); o.put("type", c.type);
                arr.put(o);
            }
            sp.edit().putString("customs", arr.toString()).apply();
        } catch (Exception ignored) { }
    }

    // ---------- cache katalog Bandung ----------
    public String bandungCache() { return sp.getString("bandung_cache", null); }
    public void saveBandungCache(String json) { sp.edit().putString("bandung_cache", json).apply(); }
    public long bandungCacheTime() { return sp.getLong("bandung_cache_time", 0); }
    public void saveBandungCacheTime(long t) { sp.edit().putLong("bandung_cache_time", t).apply(); }

    // ---------- cache katalog Bali (Bali Satu Data) ----------
    // Cache generik katalog dinamis kota lain (kunci: bekasi/jogja/palembang/samarinda)
    public String dynCache(String key) { return sp.getString("dyn_cache_" + key, null); }
    public void saveDynCache(String key, String json) { sp.edit().putString("dyn_cache_" + key, json).apply(); }
    public long dynCacheTime(String key) { return sp.getLong("dyn_cache_time_" + key, 0); }
    public void saveDynCacheTime(String key, long t) { sp.edit().putLong("dyn_cache_time_" + key, t).apply(); }

    public String baliCache() { return sp.getString("bali_cache", null); }
    public void saveBaliCache(String json) { sp.edit().putString("bali_cache", json).apply(); }
    public long baliCacheTime() { return sp.getLong("bali_cache_time", 0); }
    public void saveBaliCacheTime(long t) { sp.edit().putLong("bali_cache_time", t).apply(); }

    // ---------- pengaturan (tab Pengaturan, v1.25) ----------
    /** Mode pratinjau Beranda: "live" (video memutar di kartu — default) atau
     *  "hemat" (tidak putar otomatis, hemat data/baterai). */
    public String homePreviewMode() { return sp.getString("home_preview_mode", "live"); }
    public void setHomePreviewMode(String m) { sp.edit().putString("home_preview_mode", m).apply(); }

    /** Jumlah kolom grid Beranda (2 atau 3). */
    public int homeColumns() { return sp.getInt("home_columns", 2); }
    public void setHomeColumns(int n) { sp.edit().putInt("home_columns", n).apply(); }

    /** Maks pratinjau web (Mataram) yang memutar bersamaan di Beranda. */
    public int maxWebPreviews() { return sp.getInt("max_web_previews", 6); }
    public void setMaxWebPreviews(int n) { sp.edit().putInt("max_web_previews", n).apply(); }

    // ---------- pemeliharaan data (tab Pengaturan) ----------
    public void clearCatalogCaches() {
        SharedPreferences.Editor e = sp.edit();
        e.remove("bandung_cache"); e.remove("bandung_cache_time");
        e.remove("bali_cache"); e.remove("bali_cache_time");
        for (String k : Catalog.DYN_KEYS) {
            e.remove("dyn_cache_" + k);
            e.remove("dyn_cache_time_" + k);
        }
        e.apply();
    }

    public int customNameCount() {
        int n = 0;
        for (String k : sp.getAll().keySet()) if (k.startsWith("name:")) n++;
        return n;
    }

    public void clearAllNames() {
        SharedPreferences.Editor e = sp.edit();
        for (String k : sp.getAll().keySet()) if (k.startsWith("name:")) e.remove(k);
        e.apply();
    }

    public int hiddenCount() { return hiddenSet().size(); }

    public void unhideAll() { sp.edit().remove("hidden_urls").apply(); }

    public int customCount() { return loadCustoms().size(); }

    public void clearCustoms() {
        for (Cam c : loadCustoms()) {
            setOnHome(c.url, false);
            setCustomName(c.url, null);
        }
        sp.edit().putString("customs", "[]").apply();
    }
}
