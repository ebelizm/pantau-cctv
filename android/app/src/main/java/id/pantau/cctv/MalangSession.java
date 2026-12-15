package id.pantau.cctv;

import android.webkit.CookieManager;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.List;
import java.util.Map;

/**
 * Sesi publik situs CCTV Kota Malang.
 *
 * Gerbang stream Pemkot Malang (cctv.malangkota.go.id/cctv-stream/) hanya
 * melayani permintaan yang meniru browser yang membuka situs resminya:
 * membawa cookie sesi (NANCY_TOKEN_Q/W — dipasang server untuk SEMUA
 * pengunjung halaman /sebaran-cctv, bukan kredensial siapa pun) dan
 * Referer halaman tersebut. Tanpa keduanya stream ditolak (403), persis
 * yang dialami pemutar bawaan (VideoView/ffmpeg tidak mengirim cookie
 * maupun Referer browser). Kelas ini mengambil cookie itu, menyimpannya
 * di cache singkat, dan menanamnya ke CookieManager agar WebView pemutar
 * mengirimkannya otomatis seperti browser sungguhan.
 */
public class MalangSession {

    public static final String UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Safari/537.36";
    private static final long TTL = 30 * 60 * 1000L;

    private static volatile String cachedHeader = null;
    private static volatile long cachedAt = 0;

    public static boolean isMalang(String url) {
        return url != null && url.contains("cctv.malangkota.go.id");
    }

    /** Ambil cookie sesi BARU dari server (blocking — panggil dari utas latar).
     *  Sekaligus menanamnya ke CookieManager WebView. Null bila gagal. */
    public static String fetchCookieHeader() {
        try {
            HttpURLConnection page = (HttpURLConnection) new URL(Catalog.MALANG_PAGE).openConnection();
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
            // Habiskan respons agar koneksi bersih.
            try {
                BufferedReader br = new BufferedReader(new InputStreamReader(page.getInputStream(), "UTF-8"));
                while (br.readLine() != null) { }
                br.close();
            } catch (Exception ignored) { }
            if (cookie.length() == 0) return null;
            cachedHeader = cookie.toString();
            cachedAt = System.currentTimeMillis();
            primeWebViewCookies(cachedHeader);
            return cachedHeader;
        } catch (Exception e) {
            return null;
        }
    }

    /** Cookie sesi dari cache; mengambil baru bila cache kosong/kedaluwarsa
     *  (blocking — panggil dari utas latar). */
    public static String cachedCookieHeader() {
        String h = cachedHeader;
        if (h != null && System.currentTimeMillis() - cachedAt < TTL) return h;
        String fresh = fetchCookieHeader();
        return fresh != null ? fresh : h;
    }

    /** Tanam cookie sesi ke CookieManager agar semua WebView (pemutar layar
     *  penuh & pratinjau Beranda) mengirimnya ke host Malang seperti browser. */
    public static void primeWebViewCookies(String header) {
        if (header == null) return;
        try {
            CookieManager cm = CookieManager.getInstance();
            cm.setAcceptCookie(true);
            for (String pair : header.split(";")) {
                String p = pair.trim();
                if (p.length() > 0) cm.setCookie("https://cctv.malangkota.go.id/", p);
            }
            cm.flush();
        } catch (Exception ignored) { }
    }
}
