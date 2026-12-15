package id.pantau.cctv;

import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

/**
 * Halaman pemutar HLS minimal buatan sendiri untuk stream LL-HLS/fMP4
 * (tipe "hlsweb", mis. relay MediaMTX Mataram).
 *
 * Kenapa tidak memakai halaman player bawaan MediaMTX? Halaman itu diam saja
 * (layar gelap tanpa pesan) bila hls.js tidak jalan di WebView perangkat,
 * dan tampilannya tidak cocok untuk kartu pratinjau. Halaman ini:
 * - memakai library hls.min.js resmi dari relay, yang sejak v1.13 DITANAM di APK
 *   (assets/hls.min.js) dan disajikan lewat intercept yang sama — pemutar langsung
 *   jalan tanpa menunggu unduhan 512 KB; CDN hanya cadangan terakhir;
 * - disajikan lewat PlayerClient.shouldInterceptRequest dari URL semu
 *   "<player relay>/pantau-player.html", sehingga origin halaman BENAR-BENAR
 *   origin relay (bukan halaman data lokal seperti loadDataWithBaseURL yang
 *   originnya buram dan bisa membuat permintaan playlist tertahan/diblokir);
 * - menampilkan pesan status/error di layar dan mencoba ulang otomatis;
 * - melaporkan status ke aplikasi lewat JavascriptInterface "AndroidBridge"
 *   (onPlaying / onStatus) bila tersedia.
 *
 * CATATAN BATAS KONEKSI: relay hanya HTTP/1.1 dan browser/WebView membatasi
 * ±6 koneksi serentak per host. Satu pemutar LL-HLS menahan 1–2 koneksi terus-
 * menerus, jadi pratinjau Beranda yang memutar bersamaan DIBATASI (lihat
 * MainActivity.MAX_LIVE_WEB_PREVIEWS) dan memakai lowLatencyMode=false
 * (polling playlist biasa, koneksi singkat) agar tidak saling berebut.
 */
public class WebPlayer {

    /** Nama berkas semu untuk halaman pemutar di origin relay. */
    public static final String PAGE_NAME = "pantau-player.html";

    /**
     * URL halaman pemutar untuk satu stream hlsweb.
     * Umum: halaman semu di origin relay (pola Mataram). Khusus Malang:
     * URL halaman resmi /sebaran-cctv itu sendiri — PlayerClient menyajikan
     * halaman pemutar kita untuk path tersebut, sehingga dokumen pemutar
     * ber-URL persis halaman resmi dan semua permintaan hls.js membawa
     * Referer + cookie sesi persis seperti browser yang membuka situsnya
     * (gerbang stream Malang menolak permintaan di luar pola itu).
     */
    public static String pageUrlFor(String streamUrl) {
        if (MalangSession.isMalang(streamUrl)) return Catalog.MALANG_PAGE;
        // Kab. Banjar: pemutar berjalan di origin portal resmi (sesi portal,
        // lihat PortalSession) — halaman akarnya disajikan pemutar kita.
        if (streamUrl != null && streamUrl.contains("cctv.banjarkab.go.id")) {
            return "https://cctv.banjarkab.go.id/";
        }
        // Salatiga: restreamer menuntut Referer portal resmi — pemutar
        // dimuat pada URL portalnya, stream diambil lintas-origin dari sana.
        if (streamUrl != null && streamUrl.contains("restreamer.salatiga.go.id")) {
            return "https://cctv.salatiga.go.id/";
        }
        // Karanganyar: stream di host yang sama tapi dilindungi whitelist
        // Referer portal — pola Salatiga (pemutar di akar portal resmi).
        if (streamUrl != null && streamUrl.contains("cctv.karanganyarkab.go.id")) {
            return "https://cctv.karanganyarkab.go.id/";
        }
        return Catalog.mtxPage(streamUrl) + PAGE_NAME;
    }

    /** WebViewClient yang menyajikan halaman pemutar dari origin relay. */
    public static class PlayerClient extends WebViewClient {
        private final String html;

        public PlayerClient(String m3u8Url, boolean fullscreen) {
            this.html = WebPlayer.html(m3u8Url, fullscreen);
        }

        @Override
        public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
            try {
                if (request != null && request.getUrl() != null
                        && request.getUrl().getPath() != null) {
                    String path = request.getUrl().getPath();
                    // Malang: halaman pemutar disajikan MENYAMAR sebagai halaman
                    // resmi /sebaran-cctv (lihat pageUrlFor) — dokumen & Referer
                    // persis situs aslinya, isi tetap pemutar kita.
                    String host = request.getUrl().getHost();
                    boolean malangPage = "cctv.malangkota.go.id".equals(host)
                            && "/sebaran-cctv".equals(path);
                    // Banjar & Salatiga: pemutar disajikan pada akar portal resmi.
                    boolean portalRootPage = ("cctv.banjarkab.go.id".equals(host)
                            || "cctv.salatiga.go.id".equals(host)
                            || "cctv.karanganyarkab.go.id".equals(host)) && "/".equals(path);
                    if (malangPage || portalRootPage || path.endsWith("/" + PAGE_NAME)) {
                        return new WebResourceResponse("text/html", "utf-8",
                                new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)));
                    }
                    // hls.min.js disajikan dari salinan yang DITANAM di APK (aset resmi
                    // dari relay itu sendiri): pemutar tidak lagi menunggu unduhan
                    // 512 KB dari relay di koneksi lambat — penyebab halaman putih
                    // berkepanjangan di v1.12 (pengawas memuat ulang sebelum halaman
                    // sempat selesai dimuat).
                    if (path.endsWith("/hls.min.js")) {
                        java.io.InputStream in = view.getContext().getAssets().open("hls.min.js");
                        java.util.Map<String, String> headers = new java.util.HashMap<>();
                        headers.put("Cache-Control", "max-age=3600");
                        WebResourceResponse resp = new WebResourceResponse(
                                "application/javascript", "utf-8", in);
                        resp.setResponseHeaders(headers);
                        return resp;
                    }
                    // flv.min.js juga ditanam di APK (untuk stream HTTP-FLV Solo).
                    if (path.endsWith("/flv.min.js")) {
                        java.io.InputStream in = view.getContext().getAssets().open("flv.min.js");
                        java.util.Map<String, String> headers = new java.util.HashMap<>();
                        headers.put("Cache-Control", "max-age=3600");
                        WebResourceResponse resp = new WebResourceResponse(
                                "application/javascript", "utf-8", in);
                        resp.setResponseHeaders(headers);
                        return resp;
                    }
                }
            } catch (Exception ignored) { }
            return null;
        }
    }

    /** Halaman statis untuk kartu pratinjau yang dijeda (di luar kuota putar bersamaan). */
    public static String pausedHtml() {
        return "<!DOCTYPE html><html><head><meta charset=\"utf-8\">"
                + "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">"
                + "<style>html,body{margin:0;padding:0;height:100%;background:#0a0f14}"
                + "div{height:100%;display:flex;align-items:center;justify-content:center;color:#9fb3c8;"
                + "font:13px Arial,sans-serif;text-align:center;padding:12px;box-sizing:border-box}</style>"
                + "</head><body><div>▶<br>Ketuk kartu untuk menonton</div></body></html>";
    }

    /**
     * @param m3u8Url    URL playlist HLS absolut.
     * @param fullscreen true = mode pemutar layar penuh (controls + object-fit contain);
     *                   false = pratinjau kartu Beranda (muted, object-fit cover, tanpa controls).
     */
    public static String html(String m3u8Url, boolean fullscreen) {
        String fit = fullscreen ? "contain" : "cover";
        String controls = fullscreen ? " controls" : "";
        return "<!DOCTYPE html><html><head><meta charset=\"utf-8\">"
                + "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1, maximum-scale=1, user-scalable=no\">"
                + "<style>html,body{margin:0;padding:0;height:100%;background:#000;overflow:hidden}"
                + "video{position:absolute;top:0;left:0;width:100%;height:100%;object-fit:" + fit + ";background:#000}"
                + "#msg{position:absolute;left:0;top:0;width:100%;height:100%;display:flex;align-items:center;justify-content:center;"
                + "color:#fff;font:13px Arial,sans-serif;text-align:center;padding:14px;box-sizing:border-box;pointer-events:none;"
                + "text-shadow:0 0 4px #000}</style></head><body>"
                + "<video id=\"v\" muted autoplay playsinline" + controls + "></video>"
                + "<div id=\"msg\">Memuat video…</div>"
                + "<script src=\"hls.min.js\"></script>"
                + "<script src=\"flv.min.js\"></script>"
                + "<script>"
                + "var v=document.getElementById('v'),msg=document.getElementById('msg');"
                + "var SRC='" + m3u8Url + "';"
                + "function note(s){msg.textContent=s;diag(s);}"
                + "function diag(s){if(window.AndroidBridge){try{AndroidBridge.onStatus(s);}catch(e){}}}"
                + "v.addEventListener('playing',function(){msg.textContent='';if(window.AndroidBridge){try{AndroidBridge.onPlaying();}catch(e){}}});"
                + "function start(){"
                + " diag('Diag: MSE='+(!!window.MediaSource)+', Hls='+(window.Hls?(Hls.isSupported()?'didukung':'tidak didukung'):'tidak termuat')); "
                + " if(SRC.indexOf('.flv')>=0){"
                + "  if(window.flvjs&&flvjs.isSupported()){"
                + "   var fp=flvjs.createPlayer({type:'flv',url:SRC,isLive:true,hasAudio:false},{enableStashBuffer:false,stashInitialSize:128});"
                + "   fp.on(flvjs.Events.ERROR,function(){try{fp.destroy();}catch(e){} note('Gangguan stream — mencoba lagi…'); setTimeout(start,3000);});"
                + "   fp.attachMediaElement(v); fp.load();"
                + "   var pf=v.play(); if(pf&&pf.catch){pf.catch(function(){note('Ketuk video untuk memutar');});}"
                + "  }else{ note('WebView tidak mendukung pemutar FLV ini.'); }"
                + "  return;"
                + " }"
                + " if(window.Hls&&Hls.isSupported()){"
                + "  var h=new Hls({maxLiveSyncPlaybackRate:1.5,xhrSetup:function(xhr){xhr.withCredentials=true;}" + (fullscreen ? "" : ",lowLatencyMode:false") + "});"
                + "  h.on(Hls.Events.ERROR,function(e,d){if(d.fatal){var det=d.details||'error';try{h.destroy();}catch(e){}"
                + "   if(d.response&&d.response.code===404){note('Kamera sedang offline dari sumbernya — mencoba lagi…');}"
                + "   else{note('Gangguan stream ('+det+') — mencoba lagi…');}"
                + "   setTimeout(start,3000);}});"
                + "  h.on(Hls.Events.MANIFEST_PARSED,function(){diag('Playlist termuat, memulai video…');var p=v.play();if(p&&p.catch){p.catch(function(){note('Ketuk video untuk memutar');});}});"
                + "  h.loadSource(SRC);h.attachMedia(v);"
                + " }else if(v.canPlayType('application/vnd.apple.mpegurl')){"
                + "  v.src=SRC;var p2=v.play();if(p2&&p2.catch){p2.catch(function(){});}"
                + " }else{"
                + "  note('WebView tidak mendukung pemutar ini. Perbarui Android System WebView / Chrome.');"
                + " }"
                + "}"
                + "function boot(){"
                + " if(window.Hls||window.flvjs){start();return;}"
                + " diag('hls.js dari relay tidak termuat — mencoba CDN…');"
                + " var s=document.createElement('script');"
                + " s.src='https://cdn.jsdelivr.net/npm/hls.js@1.5.13/dist/hls.min.js';"
                + " s.onload=function(){start();};"
                + " s.onerror=function(){note('Gagal memuat pemutar video (relay & CDN). Periksa koneksi internet.');};"
                + " document.head.appendChild(s);"
                + "}"
                + "boot();"
                + "</script></body></html>";
    }
}
