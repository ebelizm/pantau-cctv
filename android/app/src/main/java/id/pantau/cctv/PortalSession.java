package id.pantau.cctv;

import android.webkit.CookieManager;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Sesi publik portal CCTV yang gerbang stream-nya menuntut pola browser
 * (generalisasi pola Malang untuk Kab. Banjar): cookie sesi yang dipasang
 * server portal untuk SEMUA pengunjung + pemutar yang berjalan di origin
 * portal itu sendiri. Cookie diambil dari halaman portal resmi, ditanam
 * ke CookieManager, dan di-cache singkat per host.
 */
public class PortalSession {

    public static final String UA = MalangSession.UA;
    private static final long TTL = 30 * 60 * 1000L;

    /** host stream/portal -> URL halaman portal yang memasang cookie sesi. */
    private static final Map<String, String> HOST_PORTAL = new HashMap<String, String>();
    static {
        HOST_PORTAL.put("cctv.banjarkab.go.id", "https://cctv.banjarkab.go.id/");
    }

    private static final Map<String, String> cache = new HashMap<String, String>();
    private static final Map<String, Long> cacheAt = new HashMap<String, Long>();

    public static boolean isSessionUrl(String url) {
        if (url == null) return false;
        for (String h : HOST_PORTAL.keySet()) if (url.contains(h)) return true;
        return false;
    }

    public static String portalOf(String url) {
        if (url == null) return null;
        for (Map.Entry<String, String> e : HOST_PORTAL.entrySet()) {
            if (url.contains(e.getKey())) return e.getValue();
        }
        return null;
    }

    private static String hostOf(String url) {
        String portal = portalOf(url);
        if (portal == null) return null;
        for (String h : HOST_PORTAL.keySet()) if (portal.contains(h)) return h;
        return null;
    }

    /** Ambil cookie sesi segar dari portal (blocking — utas latar) dan
     *  tanam ke CookieManager. Mengembalikan header Cookie atau null. */
    public static String primeFor(String url) {
        String portal = portalOf(url);
        String host = hostOf(url);
        if (portal == null || host == null) return null;
        try {
            HttpURLConnection page = (HttpURLConnection) new URL(portal).openConnection();
            page.setConnectTimeout(15000);
            page.setReadTimeout(20000);
            page.setRequestProperty("User-Agent", UA);
            StringBuilder cookie = new StringBuilder();
            for (Map.Entry<String, List<String>> e : page.getHeaderFields().entrySet()) {
                if (e.getKey() != null && e.getKey().equalsIgnoreCase("Set-Cookie") && e.getValue() != null) {
                    for (String v : e.getValue()) {
                        String pair = v.split(";", 2)[0].trim();
                        if (pair.length() > 0) {
                            if (cookie.length() > 0) cookie.append("; ");
                            cookie.append(pair);
                        }
                    }
                }
            }
            try {
                BufferedReader br = new BufferedReader(new InputStreamReader(page.getInputStream(), "UTF-8"));
                while (br.readLine() != null) { }
                br.close();
            } catch (Exception ignored) { }
            if (cookie.length() == 0) return null;
            String header = cookie.toString();
            synchronized (cache) {
                cache.put(host, header);
                cacheAt.put(host, System.currentTimeMillis());
            }
            try {
                CookieManager cm = CookieManager.getInstance();
                cm.setAcceptCookie(true);
                for (String pair : header.split(";")) {
                    String p = pair.trim();
                    if (p.length() > 0) cm.setCookie("https://" + host + "/", p);
                }
                cm.flush();
            } catch (Exception ignored) { }
            return header;
        } catch (Exception e) {
            return null;
        }
    }

    /** Cookie sesi dari cache; mengambil baru bila kosong/kedaluwarsa (blocking). */
    public static String cachedCookieFor(String url) {
        String host = hostOf(url);
        if (host == null) return null;
        synchronized (cache) {
            String h = cache.get(host);
            Long t = cacheAt.get(host);
            if (h != null && t != null && System.currentTimeMillis() - t < TTL) return h;
        }
        String fresh = primeFor(url);
        if (fresh != null) return fresh;
        synchronized (cache) { return cache.get(host); }
    }
}
