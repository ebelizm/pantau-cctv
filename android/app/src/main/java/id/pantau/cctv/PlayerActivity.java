package id.pantau.cctv;

import android.app.Activity;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.WindowManager;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.MediaController;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;

public class PlayerActivity extends Activity {
    private VideoView video;
    private WebView web;
    private ProgressBar loading;
    private TextView errorText;
    private TextView statusText;
    private String url, type, title;
    private boolean playerPlaying = false;
    private boolean pageFinished = false;
    private int playerReloads = 0;
    private long playerStartTime = 0;
    private int videoRetries = 0;
    private boolean videoPrepared = false;
    private Button retryButton;
    private boolean webRetried = false;
    private final Handler playerHandler = new Handler(Looper.getMainLooper());
    private float zoomScale = 1f;
    private View zoomTarget;
    private Button zoomResetBtn;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        url = getIntent().getStringExtra("url");
        type = getIntent().getStringExtra("type");
        title = getIntent().getStringExtra("title");
        if (url == null) { finish(); return; }
        if (type == null) type = url.contains(".m3u8") ? "hls" : "web";

        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(Ui.BG);

        LinearLayout bar = Ui.row(this);
        bar.setPadding(Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8));
        Button back = Ui.button(this, "‹ Kembali", false);
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { finish(); }
        });
        bar.addView(back);
        TextView t = Ui.text(this, title == null ? "CCTV" : title, 17, Ui.TEXT, true);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        tp.leftMargin = Ui.dp(this, 10);
        bar.addView(t, tp);
        TextView live = Ui.text(this, "● LIVE", 13, Ui.RED, true);
        bar.addView(live);
        root.addView(bar);

        loading = new ProgressBar(this);
        root.addView(loading, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        errorText = Ui.text(this, "", 14, Ui.RED, false);
        errorText.setVisibility(View.GONE);
        errorText.setPadding(Ui.dp(this, 16), Ui.dp(this, 8), Ui.dp(this, 16), Ui.dp(this, 8));
        root.addView(errorText);

        Button retry = Ui.button(this, "↻  Coba Lagi", true);
        retry.setVisibility(View.GONE);
        retry.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { recreate(); }
        });
        root.addView(retry);
        final Button retryBtn = retry;
        retryButton = retry;

        // Baris status diagnostik pemutar web (hanya dipakai tipe hlsweb):
        // menampilkan laporan dari dalam halaman pemutar (MSE/Hls/playlist/error),
        // tetap terbaca walau area video gelap.
        statusText = Ui.text(this, "", 11, Ui.MUTED, false);
        statusText.setVisibility(View.GONE);
        statusText.setPadding(Ui.dp(this, 16), Ui.dp(this, 2), Ui.dp(this, 16), Ui.dp(this, 6));
        root.addView(statusText);

        // Jalan pintas pasti-bisa untuk stream web: buka halaman player resmi di browser.
        final Button browserBtn = Ui.button(this, "🌐  Buka di Browser", false);
        browserBtn.setVisibility(View.GONE);
        browserBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                try {
                    startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,
                            android.net.Uri.parse(Catalog.mtxPage(url))));
                } catch (Exception e) {
                    toast("Tidak ada browser yang bisa dibuka");
                }
            }
        });
        // Tombol lokasi: buka titik kamera di Google Maps (semua tipe CCTV).
        final double camLat = getIntent().getDoubleExtra("lat", 0);
        final double camLng = getIntent().getDoubleExtra("lng", 0);
        final String camArea = getIntent().getStringExtra("area");
        Button mapBtn = Ui.button(this, "📍  Lokasi di Google Maps", false);
        mapBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                try {
                    startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,
                            android.net.Uri.parse(Catalog.mapUrl(
                                    title == null ? "CCTV" : title,
                                    camArea == null ? "" : camArea, camLat, camLng))));
                } catch (Exception e) {
                    toast("Tidak ada aplikasi peta yang bisa dibuka");
                }
            }
        });
        // Panggung pemutar: wadah area video. Konten yang diperbesar (zoom) di-clip
        // di dalam wadah ini, dan semua tombol kontrol diletakkan SETELAH panggung
        // (di bawah video) agar selalu tergambar di atas & tidak pernah tertutup
        // luberan video saat di-zoom (laporan pengguna v1.15).
        final android.widget.FrameLayout stage = new android.widget.FrameLayout(this);
        stage.setBackgroundColor(android.graphics.Color.BLACK);
        stage.setClipChildren(true);
        root.addView(stage, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        if ("web".equals(type) || "img".equals(type) || "hlsweb".equals(type)) {
            web = new WebView(this);
            WebSettings s = web.getSettings();
            s.setJavaScriptEnabled(true);
            s.setDomStorageEnabled(true);
            s.setMediaPlaybackRequiresUserGesture(false);
            s.setLoadWithOverviewMode(true);
            s.setUseWideViewPort(true);
            // Zoom bawaan WebView HANYA untuk portal web (halaman web sungguhan).
            // Untuk pemutar video (hlsweb) & gambar, zoom bawaan dimatikan agar tidak
            // berebut dengan zoom aplikasi (cubit + tombol) — halaman video tidak bisa
            // digeser oleh zoom bawaan, itulah sebabnya zoom terasa "tidak bisa digeser".
            s.setBuiltInZoomControls("web".equals(type));
            s.setDisplayZoomControls(false);
            web.setWebViewClient(new WebViewClient() {
                @Override public void onPageFinished(WebView v, String u) { loading.setVisibility(View.GONE); }
                @Override public void onReceivedError(WebView v, int code, String desc, String failingUrl) {
                    // Muatan pertama gagal sesaat → muat ulang sekali otomatis sebelum
                    // menyerah ke pesan error (pola "harus membuka 2 kali").
                    if (!webRetried && failingUrl != null && failingUrl.equals(v.getUrl())) {
                        webRetried = true;
                        v.reload();
                        return;
                    }
                    loading.setVisibility(View.GONE);
                    errorText.setText("Tidak bisa dimuat (" + desc + ")");
                    errorText.setVisibility(View.VISIBLE);
                    retryBtn.setVisibility(View.VISIBLE);
                }
            });
            stage.addView(web, new android.widget.FrameLayout.LayoutParams(
                    android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                    android.widget.FrameLayout.LayoutParams.MATCH_PARENT));
            if (!"web".equals(type)) {
                zoomTarget = web;
                web.setOnTouchListener(gestureListener());
            }
            if ("img".equals(type)) {
                String html = "<html><head><meta name='viewport' content='width=device-width,initial-scale=1'>"
                        + "<style>body{margin:0;background:#000;display:flex;align-items:center;justify-content:center}img{width:100%}</style></head>"
                        + "<body><img src='" + url + "'></body></html>";
                web.loadDataWithBaseURL(null, html, "text/html", "utf-8", null);
            } else if ("hlsweb".equals(type)) {
                // Stream LL-HLS/fMP4 (mis. relay MediaMTX Mataram): pemutar bawaan Android
                // tidak bisa memutarnya. Pakai halaman pemutar minimal buatan sendiri
                // (WebPlayer) yang menjalankan hls.js DARI relay resmi — halaman player
                // bawaan MediaMTX terbukti bisa diam membisu (layar gelap tanpa pesan)
                // di WebView sebagian perangkat, jadi tidak dipakai lagi sejak v1.7.
                statusText.setText("Menyiapkan pemutar…");
                statusText.setVisibility(View.VISIBLE);
                browserBtn.setVisibility(View.VISIBLE);
                web.addJavascriptInterface(new Object() {
                    @android.webkit.JavascriptInterface
                    public void onPlaying() {
                        playerPlaying = true;
                        runOnUiThread(new Runnable() {
                            public void run() {
                                loading.setVisibility(View.GONE);
                                statusText.setText("▶ Sedang memutar");
                            }
                        });
                    }
                    @android.webkit.JavascriptInterface
                    public void onStatus(final String s) {
                        runOnUiThread(new Runnable() {
                            public void run() { statusText.setText(s); }
                        });
                    }
                }, "AndroidBridge");
                // Halaman pemutar disajikan dari origin relay (PlayerClient), BUKAN
                // loadDataWithBaseURL — origin halaman data lokal bisa buram sehingga
                // permintaan playlist video tertahan (gejala: "Memuat video…" terus).
                web.setWebViewClient(new WebPlayer.PlayerClient(url, true) {
                    @Override
                    public void onPageFinished(WebView v, String u) {
                        pageFinished = true;
                        loading.setVisibility(View.GONE);
                    }
                    @Override
                    public void onReceivedError(WebView v, int code, String desc, String failingUrl) {
                        // Abaikan: halaman pemutar menampilkan statusnya sendiri di layar.
                    }
                });
                // Pengawas pemutar (lihat schedulePlayerWatchdog).
                playerPlaying = false;
                pageFinished = false;
                playerReloads = 0;
                playerStartTime = System.currentTimeMillis();
                if (MalangSession.isMalang(url) || PortalSession.isSessionUrl(url)) {
                    // Gerbang stream bersesi (Malang, Kab. Banjar) menuntut pola
                    // browser: cookie sesi tertanam + halaman pemutar ber-URL
                    // halaman resmi (WebPlayer.pageUrlFor). Tanam cookie dulu.
                    statusText.setText("Menyiapkan sesi pemutar…");
                    new Thread(new Runnable() {
                        public void run() {
                            if (MalangSession.isMalang(url)) MalangSession.cachedCookieHeader();
                            else PortalSession.primeFor(url);
                            runOnUiThread(new Runnable() {
                                public void run() {
                                    if (web == null) return;
                                    playerStartTime = System.currentTimeMillis();
                                    web.loadUrl(WebPlayer.pageUrlFor(url));
                                    schedulePlayerWatchdog();
                                }
                            });
                        }
                    }).start();
                } else {
                    web.loadUrl(WebPlayer.pageUrlFor(url));
                    schedulePlayerWatchdog();
                }
            } else {
                web.loadUrl(url);
            }
        } else {
            video = new VideoView(this);
            MediaController mc = new MediaController(this);
            mc.setAnchorView(video);
            video.setMediaController(mc);
            video.setVideoURI(Uri.parse(url));
            zoomTarget = video;
            video.setOnTouchListener(gestureListener());
            videoPrepared = false;
            video.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                public void onPrepared(MediaPlayer mp) {
                    videoPrepared = true;
                    loading.setVisibility(View.GONE);
                    mp.setLooping(false);
                    mp.start();
                }
            });
            video.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                public boolean onError(MediaPlayer mp, int what, int extra) {
                    // Percobaan pertama sering gagal sesaat (server sibuk / jaringan baru
                    // bangun) padahal percobaan kedua langsung jalan — pengguna sampai
                    // harus membuka CCTV 2 kali. Coba ulang otomatis dulu (maks 3x,
                    // berbagi kuota dengan pengawas persiapan di bawah), pesan error
                    // hanya bila semua percobaan gagal.
                    if (videoRetries < 3) {
                        videoRetries++;
                        errorText.setVisibility(View.GONE);
                        retryBtn.setVisibility(View.GONE);
                        loading.setVisibility(View.VISIBLE);
                        playerHandler.postDelayed(new Runnable() {
                            public void run() {
                                if (video == null) return;
                                try {
                                    video.stopPlayback();
                                    video.setVideoURI(Uri.parse(url));
                                    video.start();
                                } catch (Exception ignored) { }
                            }
                        }, 1500);
                        return true;
                    }
                    if (fallbackToWebPlayer()) return true;
                    loading.setVisibility(View.GONE);
                    errorText.setText(streamErrorText());
                    errorText.setVisibility(View.VISIBLE);
                    retryBtn.setVisibility(View.VISIBLE);
                    return true;
                }
            });
            stage.addView(video, new android.widget.FrameLayout.LayoutParams(
                    android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                    android.widget.FrameLayout.LayoutParams.MATCH_PARENT));
            video.start();
            scheduleVideoWatchdog();
        }

        // ===== Kontrol DI BAWAH video (selalu di atas luberan zoom) =====
        // Baris aksi: Browser (khusus pemutar web) + Lokasi Maps, sebaris rapi.
        LinearLayout actionRow = Ui.row(this);
        actionRow.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 0));
        actionRow.addView(browserBtn);
        LinearLayout.LayoutParams amp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        amp.leftMargin = Ui.dp(this, 8);
        actionRow.addView(mapBtn, amp);
        root.addView(actionRow);

        // Baris zoom: − / reset (menampilkan skala) / +.
        LinearLayout zoomRow = Ui.row(this);
        zoomRow.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 10));
        Button zoomOutBtn = Ui.button(this, "－  Zoom", false);
        zoomOutBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { doZoom(false); }
        });
        zoomRow.addView(zoomOutBtn);
        zoomResetBtn = Ui.button(this, "⟲ 1×", false);
        zoomResetBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { resetZoom(); }
        });
        LinearLayout.LayoutParams zrp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        zrp.leftMargin = Ui.dp(this, 8);
        zoomRow.addView(zoomResetBtn, zrp);
        Button zoomInBtn = Ui.button(this, "＋  Zoom", false);
        zoomInBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { doZoom(true); }
        });
        LinearLayout.LayoutParams zip = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        zip.leftMargin = Ui.dp(this, 8);
        zoomRow.addView(zoomInBtn, zip);
        root.addView(zoomRow);

        setContentView(root);
    }

    // ================= ZOOM =================
    private void doZoom(boolean in) {
        if (web != null && "web".equals(type)) {
            if (in) web.zoomIn(); else web.zoomOut();
            return;
        }
        float s = in ? Math.min(4.5f, zoomScale * 1.5f) : Math.max(1f, zoomScale / 1.5f);
        applyScale(s);
    }

    private void resetZoom() {
        if (web != null && "web".equals(type)) {
            web.loadUrl(url);
            return;
        }
        applyScale(1f);
    }

    private void applyScale(float s) {
        zoomScale = s;
        if (zoomTarget != null) {
            zoomTarget.setScaleX(s);
            zoomTarget.setScaleY(s);
            if (s <= 1.01f) {
                zoomTarget.setTranslationX(0);
                zoomTarget.setTranslationY(0);
            } else {
                clampTranslation(zoomTarget);
            }
        }
        if (zoomResetBtn != null) {
            String label = (Math.abs(s - Math.round(s)) < 0.05f)
                    ? String.valueOf(Math.round(s))
                    : String.format(java.util.Locale.US, "%.1f", s);
            zoomResetBtn.setText("⟲ " + label + "×");
        }
    }

    private void clampTranslation(View v) {
        float maxX = (zoomScale - 1f) * v.getWidth() / 2f;
        float maxY = (zoomScale - 1f) * v.getHeight() / 2f;
        v.setTranslationX(Math.max(-maxX, Math.min(maxX, v.getTranslationX())));
        v.setTranslationY(Math.max(-maxY, Math.min(maxY, v.getTranslationY())));
    }

    /**
     * Gestur zoom lengkap: CUBIT untuk memperbesar/memperkecil + SERET satu jari
     * untuk menggeser area yang diperbesar. Listener MEMEGANG gestur sejak awal
     * (ACTION_DOWN dikonsumsi) bila sedang zoom atau dua jari — versi sebelumnya
     * melepas ACTION_DOWN sehingga aliran gestur diambil alih tampilan lain dan
     * seretan tidak pernah sampai (zoom terasa tidak bisa digeser).
     */
    private View.OnTouchListener gestureListener() {
        final float[] last = new float[2];
        final android.view.ScaleGestureDetector sgd = new android.view.ScaleGestureDetector(this,
                new android.view.ScaleGestureDetector.SimpleOnScaleGestureListener() {
                    @Override
                    public boolean onScale(android.view.ScaleGestureDetector d) {
                        applyScale(Math.max(1f, Math.min(4.5f, zoomScale * d.getScaleFactor())));
                        return true;
                    }
                });
        return new View.OnTouchListener() {
            public boolean onTouch(View v, android.view.MotionEvent e) {
                sgd.onTouchEvent(e);
                if (sgd.isInProgress() || e.getPointerCount() > 1) return true;
                if (zoomScale <= 1.01f) return false;
                switch (e.getActionMasked()) {
                    case android.view.MotionEvent.ACTION_DOWN:
                        last[0] = e.getRawX();
                        last[1] = e.getRawY();
                        return true;
                    case android.view.MotionEvent.ACTION_MOVE:
                        v.setTranslationX(v.getTranslationX() + (e.getRawX() - last[0]));
                        v.setTranslationY(v.getTranslationY() + (e.getRawY() - last[1]));
                        last[0] = e.getRawX();
                        last[1] = e.getRawY();
                        clampTranslation(v);
                        return true;
                    default:
                        return false;
                }
            }
        };
    }

    /** Pesan error akhir pemutar. Khusus Malang: gerbang stream Pemkot sedang
     *  menolak jaringan publik (IP_FORBIDDEN — situs resminya sendiri pun
     *  tidak bisa memutar untuk umum sejak akhir Nov 2026). Jelaskan apa
     *  adanya agar tidak dikira kamera mati atau aplikasi rusak. */
    private String streamErrorText() {
        if (url != null && url.contains("cctv.malangkota.go.id")) {
            return "Server CCTV Pemkot Malang sedang membatasi akses dari jaringan publik — situs resminya pun sedang tidak bisa memutar video untuk umum. Ini dari pihak Pemkot Malang, bukan aplikasinya. Silakan coba lagi nanti.";
        }
        return "Stream tidak bisa diputar. Kamera mungkin offline.";
    }

    /**
     * Pengawas persiapan video HLS (v1.27): onPrepared kadang TIDAK pernah
     * terpanggil dan onError juga tidak (persiapan menggantung — playlist
     * termuat tapi segmen pertama macet, khas cold start). Tanpa pengawas ini
     * pengguna menatap spinner selamanya lalu membuka ulang aplikasi. Bila
     * 15 detik belum siap: coba ulang dengan kuota yang sama seperti jalur
     * error (total maks 3x); habis itu tampilkan pesan error + tombol Coba Lagi.
     */
    /** Beralih ke pemutar web (hls.js) bila pemutar bawaan gagal total \u2014
     *  penyebab tersering: stream HEVC yang tidak didukung MediaPlayer di HP
     *  ini (statusnya Online karena servernya memang hidup). true = peralihan
     *  dilakukan, pemanggil berhenti di sini. Sekali saja (penanda intent). */
    private boolean fallbackToWebPlayer() {
        if (!"hls".equals(type) || getIntent().getBooleanExtra("webfallback", false)) return false;
        try {
            android.content.Intent i = new android.content.Intent(getIntent());
            i.putExtra("type", "hlsweb");
            i.putExtra("webfallback", true);
            startActivity(i);
            finish();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private void scheduleVideoWatchdog() {
        playerHandler.postDelayed(new Runnable() {
            public void run() {
                if (video == null || videoPrepared || isFinishing()) return;
                if (videoRetries < 3) {
                    videoRetries++;
                    loading.setVisibility(View.VISIBLE);
                    errorText.setVisibility(View.GONE);
                    try {
                        video.stopPlayback();
                        video.setVideoURI(Uri.parse(url));
                        video.start();
                    } catch (Exception ignored) { }
                    scheduleVideoWatchdog();
                } else {
                    if (fallbackToWebPlayer()) return;
                    loading.setVisibility(View.GONE);
                    errorText.setText(streamErrorText());
                    errorText.setVisibility(View.VISIBLE);
                    if (retryButton != null) retryButton.setVisibility(View.VISIBLE);
                }
            }
        }, 15000);
    }

    /**
     * Pengawas pemutar web: periksa tiap 20 detik.
     * - Halaman selesai dimuat tapi video belum jalan → muat ulang (maks 2x).
     * - Halaman TIDAK selesai dimuat sampai >40 detik → dianggap macet, muat ulang
     *   juga (maks 2x). Dulu halaman yang belum selesai tidak pernah diganggu —
     *   akibatnya muatan pertama yang macet (WebView dingin) tidak pernah pulih
     *   sendiri dan pengguna harus membuka CCTV 2 kali. Kini aset pemutar lokal
     *   (hls.min.js tertanam), jadi halaman sehat pasti selesai dalam hitungan
     *   detik; 40 detik tanpa selesai = benar-benar macet, aman dimuat ulang.
     */
    private void schedulePlayerWatchdog() {
        playerHandler.postDelayed(new Runnable() {
            public void run() {
                if (web == null || playerPlaying) return;
                if (!pageFinished) {
                    long elapsed = System.currentTimeMillis() - playerStartTime;
                    if (elapsed > 40000 && playerReloads < 2) {
                        playerReloads++;
                        if (statusText != null) {
                            statusText.setText("Muatan pertama macet — memuat ulang (" + playerReloads + ")…");
                        }
                        playerStartTime = System.currentTimeMillis();
                        try { web.reload(); } catch (Exception ignored) { }
                    } else if (statusText != null) {
                        statusText.setText("Halaman pemutar masih dimuat (koneksi lambat)…");
                    }
                    schedulePlayerWatchdog();
                    return;
                }
                if (playerReloads < 2) {
                    playerReloads++;
                    if (statusText != null) {
                        statusText.setText("Pemutar belum jalan — memuat ulang (" + playerReloads + ")…");
                    }
                    pageFinished = false;
                    playerStartTime = System.currentTimeMillis();
                    try { web.reload(); } catch (Exception ignored) { }
                    schedulePlayerWatchdog();
                }
            }
        }, 20000);
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (video != null && video.isPlaying()) video.pause();
        if (web != null) web.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (web != null) web.onResume();
    }

    @Override
    protected void onDestroy() {
        if (video != null) video.stopPlayback();
        if (web != null) web.destroy();
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        if (web != null && web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }

    void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }
}
