package id.pantau.cctv;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.GridLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class MainActivity extends Activity {
    private Store store;
    private List<Cam> all = new ArrayList<Cam>();
    private List<Cam> bandung = new ArrayList<Cam>();
    private List<Cam> bali = new ArrayList<Cam>();
    private final java.util.Map<String, List<Cam>> dyn = new java.util.HashMap<String, List<Cam>>();
    private final Set<String> dynFetching = new LinkedHashSet<String>();
    private boolean fetchingBali = false;
    private String baliStatus = "";
    private List<Cam> filtered = new ArrayList<Cam>();

    // Status online/offline per CCTV (hasil probe latar, cache 5 menit di memori)
    private final java.util.Map<String, Integer> camStatus = new java.util.concurrent.ConcurrentHashMap<String, Integer>();
    private final java.util.Map<String, Long> camStatusTime = new java.util.concurrent.ConcurrentHashMap<String, Long>();
    private final java.util.Set<String> camChecking = java.util.Collections.newSetFromMap(new java.util.concurrent.ConcurrentHashMap<String, Boolean>());
    private final java.util.Map<String, java.util.List<TextView>> statusViews = new java.util.HashMap<String, java.util.List<TextView>>();
    private java.util.concurrent.ExecutorService statusPool;

    private LinearLayout content;
    // Navigasi bawah gaya pil (v1.26): urutan visual Beranda, Jelajah, Peta,
    // Tambah, Atur — hanya tab aktif yang judulnya tampil (dengan animasi).
    private LinearLayout[] navPills;
    private NavIconView[] navIcons;
    private TextView[] navLabels;
    private int currentNav = -1;
    private android.animation.ValueAnimator navAnim;
    private static final int[] NAV_PASTEL = {
            android.graphics.Color.rgb(134, 239, 196), // Beranda — mint
            android.graphics.Color.rgb(165, 205, 255), // Jelajah — biru lembut
            android.graphics.Color.rgb(253, 224, 130), // Peta — kuning lembut
            android.graphics.Color.rgb(216, 180, 254), // Tambah — ungu lembut
            android.graphics.Color.rgb(251, 182, 206), // Atur — merah muda
    };
    private static final int NAV_DARK = android.graphics.Color.rgb(16, 22, 28);
    private String mapArea;
    private WebView mapWeb;
    private int tab = 0;
    private String query = "";
    private String areaFilter = "Semua";
    private String homeQuery = "";
    private String homeArea = "Semua";
    /** Pulau & provinsi terpilih (hierarki pulau → provinsi → kota,
     *  bersama untuk semua tab). */
    private String islandSel = "Semua";
    private String provinceSel = "Semua";
    private boolean filterOpen = false;
    private GridLayout homeGrid;
    private TextView homeTitle;
    /** Relay Mataram hanya HTTP/1.1; WebView membatasi ±6 koneksi per host dan satu
     *  pemutar LL-HLS menahan 1–2 koneksi. Jadi pratinjau web yang memutar bersamaan
     *  dibatasi (atur di tab Pengaturan, default 6) — kartu selebihnya dijeda
     *  (ketuk kartu = layar penuh, selalu bisa). */
    private int livePreviewCount = 0;
    private boolean fetching = false;
    private final java.util.List<android.widget.VideoView> homeVideos = new ArrayList<android.widget.VideoView>();
    private final java.util.List<android.webkit.WebView> homeWebs = new ArrayList<android.webkit.WebView>();
    private String fetchStatus = "";
    private LinearLayout exploreList;
    private Button exploreMore;
    private int exploreShown = 0;
    private static final int EXPLORE_PAGE = 60;
    private final Handler ui = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        store = new Store(this);
        loadStatusCache();

        String cache = store.bandungCache();
        if (cache != null) bandung = Catalog.parseBandung(cache);
        String bcache = store.baliCache();
        if (bcache != null) bali = Catalog.parseBali(bcache);
        for (String k : Catalog.DYN_KEYS) {
            String dc = store.dynCache(k);
            dyn.put(k, dc != null ? Catalog.parseDyn(k, dc) : new ArrayList<Cam>());
        }
        rebuildAll();

        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(Ui.BG);

        // Header
        LinearLayout head = Ui.col(this);
        head.setPadding(Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 10));
        head.addView(Ui.text(this, "PantauCCTV", 22, Ui.TEXT, true));
        root.addView(head);
        root.addView(Ui.divider(this));

        content = Ui.col(this);
        root.addView(content, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        // Navigasi bawah — pil melayang seperti referensi pengguna (v1.26):
        // ikon garis modern; judul hanya tampil pada tab aktif (pil berwarna).
        LinearLayout navWrap = Ui.col(this);
        navWrap.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 12));
        LinearLayout bar = Ui.row(this);
        bar.setGravity(Gravity.CENTER);
        bar.setBackground(Ui.round(Ui.CARD, 30, this));
        bar.setPadding(Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6));
        navWrap.addView(bar);
        final String[] navNames = {"Beranda", "Jelajah", "Peta", "Tambah", "Atur"};
        final int[] navIconKinds = {NavIconView.HOME, NavIconView.EXPLORE, NavIconView.MAP,
                NavIconView.ADD, NavIconView.SETTINGS};
        final int[] navTabs = {0, 1, 3, 2, 4}; // indeks nav → tab
        navPills = new LinearLayout[5];
        navIcons = new NavIconView[5];
        navLabels = new TextView[5];
        for (int i = 0; i < 5; i++) {
            final int navIdx = i;
            LinearLayout pill = Ui.row(this);
            pill.setGravity(Gravity.CENTER);
            pill.setPadding(Ui.dp(this, 10), Ui.dp(this, 7), Ui.dp(this, 10), Ui.dp(this, 7));
            NavIconView iv = new NavIconView(this, navIconKinds[i], Ui.MUTED);
            pill.addView(iv, new LinearLayout.LayoutParams(Ui.dp(this, 22), Ui.dp(this, 22)));
            TextView lb = Ui.text(this, navNames[i], 13, NAV_DARK, true);
            lb.setSingleLine(true);
            LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            llp.leftMargin = Ui.dp(this, 6);
            lb.setLayoutParams(llp);
            lb.setVisibility(View.GONE);
            pill.addView(lb);
            pill.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { showTab(navTabs[navIdx]); }
            });
            LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            if (i > 0) pp.leftMargin = Ui.dp(this, 2);
            bar.addView(pill, pp);
            navPills[i] = pill;
            navIcons[i] = iv;
            navLabels[i] = lb;
        }
        root.addView(navWrap);

        setContentView(root);
        showTab(0);
        fetchBandung(false);
        fetchBali(false);
        for (String k : Catalog.DYN_KEYS) fetchDyn(k, false);
    }

    /** Indeks navigasi visual untuk sebuah tab (urutan bar: Beranda, Jelajah,
     *  Peta, Tambah, Atur — sedangkan nomor tab: 0 Beranda, 1 Jelajah,
     *  2 Tambah, 3 Peta, 4 Atur). */
    private int navIndexForTab(int t) {
        switch (t) {
            case 0: return 0;
            case 1: return 1;
            case 3: return 2;
            case 2: return 3;
            default: return 4;
        }
    }

    /** Terapkan keadaan aktif pada navigasi pil: pil aktif berwarna pastel
     *  dengan ikon + judul; pil lain hanya ikon abu-abu. Judul tab yang baru
     *  aktif muncul dengan animasi melebar (hide/show judul seperti referensi). */
    private void setActiveNav(int navIdx, boolean animate) {
        if (navPills == null) return;
        boolean changed = navIdx != currentNav;
        currentNav = navIdx;
        if (navAnim != null) { navAnim.cancel(); navAnim = null; }
        for (int i = 0; i < navPills.length; i++) {
            boolean act = i == navIdx;
            LinearLayout pill = navPills[i];
            final TextView lb = navLabels[i];
            navIcons[i].setColor(act ? NAV_DARK : Ui.MUTED);
            navIcons[i].setKnobFill(act ? NAV_PASTEL[i] : Ui.CARD);
            if (act) {
                pill.setBackground(Ui.round(NAV_PASTEL[i], 999, this));
                pill.setPadding(Ui.dp(this, 14), Ui.dp(this, 7), Ui.dp(this, 14), Ui.dp(this, 7));
                if (lb.getVisibility() != View.VISIBLE) {
                    lb.setVisibility(View.VISIBLE);
                    if (animate && changed) {
                        lb.measure(View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
                                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
                        final int target = lb.getMeasuredWidth();
                        final LinearLayout.LayoutParams lp =
                                (LinearLayout.LayoutParams) lb.getLayoutParams();
                        lp.width = 0;
                        lb.setLayoutParams(lp);
                        lb.setAlpha(0f);
                        navAnim = android.animation.ValueAnimator.ofInt(0, Math.max(target, 1));
                        navAnim.setDuration(200);
                        navAnim.addUpdateListener(new android.animation.ValueAnimator.AnimatorUpdateListener() {
                            public void onAnimationUpdate(android.animation.ValueAnimator a) {
                                int v = (Integer) a.getAnimatedValue();
                                LinearLayout.LayoutParams p =
                                        (LinearLayout.LayoutParams) lb.getLayoutParams();
                                p.width = v;
                                lb.setLayoutParams(p);
                                lb.setAlpha(target > 0 ? v / (float) target : 1f);
                            }
                        });
                        navAnim.addListener(new android.animation.AnimatorListenerAdapter() {
                            public void onAnimationEnd(android.animation.Animator a) {
                                LinearLayout.LayoutParams p =
                                        (LinearLayout.LayoutParams) lb.getLayoutParams();
                                p.width = LinearLayout.LayoutParams.WRAP_CONTENT;
                                lb.setLayoutParams(p);
                                lb.setAlpha(1f);
                            }
                        });
                        navAnim.start();
                    } else {
                        LinearLayout.LayoutParams p =
                                (LinearLayout.LayoutParams) lb.getLayoutParams();
                        p.width = LinearLayout.LayoutParams.WRAP_CONTENT;
                        lb.setLayoutParams(p);
                        lb.setAlpha(1f);
                    }
                }
            } else {
                pill.setBackground(null);
                pill.setPadding(Ui.dp(this, 10), Ui.dp(this, 7), Ui.dp(this, 10), Ui.dp(this, 7));
                if (lb.getVisibility() == View.VISIBLE) {
                    lb.setVisibility(View.GONE);
                    LinearLayout.LayoutParams p =
                            (LinearLayout.LayoutParams) lb.getLayoutParams();
                    p.width = LinearLayout.LayoutParams.WRAP_CONTENT;
                    lb.setLayoutParams(p);
                    lb.setAlpha(1f);
                }
            }
        }
    }

    private void rebuildAll() {
        List<Cam> extra = new ArrayList<Cam>();
        for (String k : Catalog.DYN_KEYS) {
            List<Cam> l = dyn.get(k);
            if (l != null) extra.addAll(l);
        }
        all = Catalog.merge(store.loadCustoms(), bandung, bali, extra);
        applyFilter();
    }

    private void applyFilter() {
        filtered = new ArrayList<Cam>();
        String q = query.trim().toLowerCase(Locale.ROOT);
        for (Cam c : all) {
            if (store.isHidden(c.url)) continue;
            if (!inSelection(c)) continue;
            if (!"Semua".equals(areaFilter) && !areaFilter.equals(c.area)) continue;
            if (q.length() > 0) {
                String hay = (store.displayName(c) + " " + c.name + " " + c.area + " " + c.source).toLowerCase(Locale.ROOT);
                if (!hay.contains(q)) continue;
            }
            filtered.add(c);
        }
    }

    /** Pasangan {daerah, label} untuk chip daerah yang rapi: "Semua" di depan
     *  (bila diminta), sisanya urut jumlah kamera terbanyak lalu abjad; label
     *  memuat jumlahnya, mis. "Bandung (563)". */

    /** Baris tombol Filter: baris kategori (pulau → provinsi → kota)
     *  tampil/sembunyi mengikuti tombol ini — hemat ruang layar
     *  (permintaan pengguna 9 Des 2026). Pilihan aktif diringkas kecil di
     *  samping tombol; tombol \u2715 mengatur ulang filter tab ini. */
    private View filterToggle(final int tab, String areaSel) {
        LinearLayout r = Ui.row(this);
        r.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 2));
        r.setGravity(android.view.Gravity.CENTER_VERTICAL);
        Button b = Ui.button(this, filterOpen ? "Filter -" : "Filter +", filterOpen);
        if (!filterOpen) b.setTextColor(Ui.TEXT);
        b.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { filterOpen = !filterOpen; showTab(tab); }
        });
        r.addView(b);
        StringBuilder sb = new StringBuilder();
        if (!"Semua".equals(islandSel)) sb.append(islandSel);
        if (!"Semua".equals(provinceSel)) { if (sb.length() > 0) sb.append(" > "); sb.append(provinceSel); }
        if (areaSel != null && !"Semua".equals(areaSel)) { if (sb.length() > 0) sb.append(" > "); sb.append(areaSel); }
        if (sb.length() > 0) {
            TextView t = Ui.text(this, sb.toString(), 12, Ui.MUTED, false);
            LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            tp.leftMargin = Ui.dp(this, 10);
            t.setLayoutParams(tp);
            r.addView(t);
            Button x = Ui.button(this, "Reset", false);
            x.setTextColor(Ui.TEXT);
            LinearLayout.LayoutParams xp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            xp.leftMargin = Ui.dp(this, 8);
            x.setLayoutParams(xp);
            x.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    islandSel = "Semua"; provinceSel = "Semua";
                    if (tab == 0) homeArea = "Semua";
                    else if (tab == 1) areaFilter = "Semua";
                    else if (tab == 3) mapArea = "Semua";
                    showTab(tab);
                }
            });
            r.addView(x);
        }
        return r;
    }

    private List<String[]> areaChips(java.util.Map<String, Integer> counts, boolean withSemua) {
        List<java.util.Map.Entry<String, Integer>> es =
                new ArrayList<java.util.Map.Entry<String, Integer>>(counts.entrySet());
        java.util.Collections.sort(es, new java.util.Comparator<java.util.Map.Entry<String, Integer>>() {
            public int compare(java.util.Map.Entry<String, Integer> a,
                               java.util.Map.Entry<String, Integer> b) {
                int d = b.getValue() - a.getValue();
                return d != 0 ? d : a.getKey().compareTo(b.getKey());
            }
        });
        List<String[]> out = new ArrayList<String[]>();
        if (withSemua) {
            int tot = 0;
            for (int v : counts.values()) tot += v;
            out.add(new String[]{"Semua", "Semua (" + tot + ")"});
        }
        for (java.util.Map.Entry<String, Integer> e : es) {
            out.add(new String[]{e.getKey(), e.getKey() + " (" + e.getValue() + ")"});
        }
        return out;
    }

    private static void countArea(java.util.Map<String, Integer> counts, String area) {
        Integer n = counts.get(area);
        counts.put(area, n == null ? 1 : n + 1);
    }

    /** Chip pulau dari hitungan daerah: "Semua Pulau" di depan, lalu pulau
     *  berurutan Sumatra→Papua→Nasional (hanya yang punya kamera), label
     *  memuat jumlah kameranya. */
    private List<String[]> islandChips(java.util.Map<String, Integer> areaCounts) {
        java.util.Map<String, Integer> byIsland = new java.util.HashMap<String, Integer>();
        int tot = 0;
        for (java.util.Map.Entry<String, Integer> e : areaCounts.entrySet()) {
            String isl = Catalog.regionOf(e.getKey());
            Integer n = byIsland.get(isl);
            byIsland.put(isl, (n == null ? 0 : n) + e.getValue());
            tot += e.getValue();
        }
        List<String[]> out = new ArrayList<String[]>();
        out.add(new String[]{"Semua", "Semua Pulau (" + tot + ")"});
        for (String isl : Catalog.ISLAND_ORDER) {
            Integer n = byIsland.get(isl);
            if (n != null) out.add(new String[]{isl, isl + " (" + n + ")"});
        }
        if (byIsland.containsKey("Lainnya")) {
            out.add(new String[]{"Lainnya", "Lainnya (" + byIsland.get("Lainnya") + ")"});
        }
        return out;
    }

    /** Chip provinsi di pulau terpilih: "Semua Provinsi" di depan, sisanya
     *  urut jumlah kamera terbanyak lalu abjad; label memuat jumlahnya. */
    private List<String[]> provinceChips(java.util.Map<String, Integer> areaCounts) {
        java.util.Map<String, Integer> byProv = new java.util.HashMap<String, Integer>();
        int tot = 0;
        for (java.util.Map.Entry<String, Integer> e : areaCounts.entrySet()) {
            if (!"Semua".equals(islandSel) && !islandSel.equals(Catalog.regionOf(e.getKey()))) continue;
            String p = Catalog.provinceOf(e.getKey());
            Integer n = byProv.get(p);
            byProv.put(p, (n == null ? 0 : n) + e.getValue());
            tot += e.getValue();
        }
        List<java.util.Map.Entry<String, Integer>> es =
                new ArrayList<java.util.Map.Entry<String, Integer>>(byProv.entrySet());
        java.util.Collections.sort(es, new java.util.Comparator<java.util.Map.Entry<String, Integer>>() {
            public int compare(java.util.Map.Entry<String, Integer> a,
                               java.util.Map.Entry<String, Integer> b) {
                int d = b.getValue() - a.getValue();
                return d != 0 ? d : a.getKey().compareTo(b.getKey());
            }
        });
        List<String[]> out = new ArrayList<String[]>();
        out.add(new String[]{"Semua", "Semua Provinsi (" + tot + ")"});
        for (java.util.Map.Entry<String, Integer> e : es) {
            out.add(new String[]{e.getKey(), e.getKey() + " (" + e.getValue() + ")"});
        }
        return out;
    }

    /** Reset provinsi terpilih bila tidak ada di pulau terpilih. */
    private void sanitizeProvince(java.util.Map<String, Integer> areaCounts) {
        if ("Semua".equals(provinceSel)) return;
        for (java.util.Map.Entry<String, Integer> e : areaCounts.entrySet()) {
            if (provinceSel.equals(Catalog.provinceOf(e.getKey()))
                    && ("Semua".equals(islandSel) || islandSel.equals(Catalog.regionOf(e.getKey())))) return;
        }
        provinceSel = "Semua";
    }

    /** Salinan hitungan daerah yang hanya memuat daerah di pulau + provinsi terpilih. */
    private java.util.Map<String, Integer> countsForSelection(java.util.Map<String, Integer> counts) {
        if ("Semua".equals(islandSel) && "Semua".equals(provinceSel)) return counts;
        java.util.Map<String, Integer> out = new java.util.HashMap<String, Integer>();
        for (java.util.Map.Entry<String, Integer> e : counts.entrySet()) {
            if (!"Semua".equals(islandSel) && !islandSel.equals(Catalog.regionOf(e.getKey()))) continue;
            if (!"Semua".equals(provinceSel) && !provinceSel.equals(Catalog.provinceOf(e.getKey()))) continue;
            out.put(e.getKey(), e.getValue());
        }
        return out;
    }

    /** Kamera lolos saringan pulau + provinsi terpilih? */
    private boolean inSelection(Cam c) {
        if (!"Semua".equals(islandSel) && !islandSel.equals(Catalog.regionOf(c.area))) return false;
        return "Semua".equals(provinceSel) || provinceSel.equals(Catalog.provinceOf(c.area));
    }

    // ================= STATUS ONLINE / OFFLINE =================
    /** Ikat label status ke sebuah CCTV: tampilkan cache bila segar, selain itu periksa di latar. */
    private void bindStatus(final Cam c, final TextView tv) {
        synchronized (statusViews) {
            java.util.List<TextView> l = statusViews.get(c.url);
            if (l == null) { l = new ArrayList<TextView>(); statusViews.put(c.url, l); }
            l.add(tv);
        }
        Integer st = camStatus.get(c.url);
        Long t = camStatusTime.get(c.url);
        if (st != null) {
            // Status terakhir (termasuk dari cache disk) langsung ditampilkan;
            // penyegaran berjalan di latar bila kedaluwarsa — pengguna tidak
            // lagi menatap "Memeriksa…" setiap membuka aplikasi (v1.34).
            paintStatus(tv, st);
            long ttl = (st == 0) ? 60 * 1000L : 5 * 60 * 1000L;
            if (t == null || System.currentTimeMillis() - t >= ttl) startProbe(c);
        } else {
            paintStatus(tv, null);
            startProbe(c);
        }
    }

    private void paintStatus(TextView tv, Integer st) {
        if (st == null) {
            tv.setText("⚪ Memeriksa…");
            tv.setTextColor(Ui.MUTED);
        } else if (st == 1) {
            tv.setText("🟢 Online");
            tv.setTextColor(Ui.ACCENT);
        } else {
            tv.setText("🔴 Offline");
            tv.setTextColor(Ui.RED);
        }
    }

    // ===== Cache status persisten + circuit breaker per host (v1.34) =====
    // Status terakhir disimpan di disk: Jelajah/Peta langsung berwarna saat
    // aplikasi dibuka (cache memori saja membuat pengguna menunggu dari nol
    // setiap kali). Circuit breaker: 5 kegagalan JARINGAN beruntun ke host
    // yang sama -> host dijeda 60 dtk; probe berikutnya ke host itu langsung
    // divonis tanpa membakar timeout (ratusan kamera se-host mati tidak lagi
    // antre timeout satu per satu). Kegagalan level HTTP (server menjawab
    // tapi stream mati) TIDAK memicu breaker — host-nya hidup.
    private android.content.SharedPreferences statusPrefs;
    private final java.util.Set<String> statusDirty = java.util.Collections.newSetFromMap(
            new java.util.concurrent.ConcurrentHashMap<String, Boolean>());
    private boolean statusSaveScheduled = false;
    private final java.util.Map<String, Integer> hostFails =
            new java.util.concurrent.ConcurrentHashMap<String, Integer>();
    private final java.util.Map<String, Long> hostDownUntil =
            new java.util.concurrent.ConcurrentHashMap<String, Long>();

    private void loadStatusCache() {
        try {
            statusPrefs = getSharedPreferences("pantau_status", MODE_PRIVATE);
            long now = System.currentTimeMillis();
            for (java.util.Map.Entry<String, ?> e : statusPrefs.getAll().entrySet()) {
                if (!(e.getValue() instanceof String)) continue;
                String[] parts = ((String) e.getValue()).split(":");
                if (parts.length != 2) continue;
                long ts = Long.parseLong(parts[1]);
                if (now - ts > 24 * 3600 * 1000L) continue; // buang cache >24 jam
                camStatus.put(e.getKey(), "1".equals(parts[0]) ? 1 : 0);
                camStatusTime.put(e.getKey(), ts);
            }
        } catch (Exception ignored) { }
    }

    private void markStatusDirty(final String url) {
        statusDirty.add(url);
        synchronized (this) {
            if (statusSaveScheduled) return;
            statusSaveScheduled = true;
        }
        ui.postDelayed(new Runnable() {
            public void run() {
                synchronized (MainActivity.this) { statusSaveScheduled = false; }
                if (statusPrefs == null) return;
                try {
                    android.content.SharedPreferences.Editor ed = statusPrefs.edit();
                    for (String u : new ArrayList<String>(statusDirty)) {
                        Integer s = camStatus.get(u);
                        Long t = camStatusTime.get(u);
                        if (s != null && t != null) ed.putString(u, s + ":" + t);
                        statusDirty.remove(u);
                    }
                    ed.apply();
                } catch (Exception ignored) { }
            }
        }, 3000);
    }

    private static String hostKey(String url) {
        try {
            java.net.URL u = new java.net.URL(url);
            int p = u.getPort() >= 0 ? u.getPort() : u.getDefaultPort();
            return u.getHost() + ":" + p;
        } catch (Exception e) {
            return url;
        }
    }

    /** probeOnline dibungkus breaker. Hasil: 1 online, 0 offline (server
     *  menjawab), -1 offline (jaringan/host tidak menjawab). */
    private int probeWithBreaker(Cam c) {
        String hk = hostKey(c.url);
        Long du = hostDownUntil.get(hk);
        if (du != null && System.currentTimeMillis() < du) return 0;
        int r;
        try { r = probeOnline(c); } catch (Exception e) { r = -1; }
        if (r == 1) {
            hostFails.remove(hk);
            hostDownUntil.remove(hk);
        } else if (r == -1) {
            Integer n = hostFails.get(hk);
            int nv = (n == null ? 0 : n) + 1;
            if (nv >= 5) {
                hostDownUntil.put(hk, System.currentTimeMillis() + 60 * 1000L);
                hostFails.remove(hk);
            } else {
                hostFails.put(hk, nv);
            }
        }
        return r;
    }

    private void startProbe(final Cam c) {
        if (statusPool == null) {
            statusPool = java.util.concurrent.Executors.newFixedThreadPool(20);
        }
        if (!camChecking.add(c.url)) return;
        statusPool.execute(new Runnable() {
            public void run() {
                int r = probeWithBreaker(c);
                camStatus.put(c.url, r == 1 ? 1 : 0);
                camStatusTime.put(c.url, System.currentTimeMillis());
                markStatusDirty(c.url);
                camChecking.remove(c.url);
                final String u = c.url;
                ui.post(new Runnable() {
                    public void run() {
                        java.util.List<TextView> l;
                        synchronized (statusViews) { l = statusViews.get(u); }
                        if (l != null) {
                            for (TextView tv : new ArrayList<TextView>(l)) {
                                paintStatus(tv, camStatus.get(u));
                            }
                        }
                        // Bila tab Peta sedang terbuka, warnai titiknya sesuai status.
                        if (tab == 3 && mapWeb != null) {
                            Integer s = camStatus.get(u);
                            if (s != null) {
                                mapWeb.evaluateJavascript("setStatus('"
                                        + u.replace("\\", "\\\\").replace("'", "\\'") + "'," + s + ")", null);
                            }
                        }
                    }
                });
            }
        });
    }

    // Manajer cookie bersama untuk probe: gerbang cookieCheck/sesi (mis.
    // Penajam) memasang cookie lewat respons redirect \u2014 tanpa penyimpanan
    // cookie, probe berputar di redirect yang sama dan kamera ditandai
    // offline padahal pemutar web (punya CookieManager) bisa lolos.
    private static boolean cookieHandlerReady = false;

    private static synchronized void ensureCookieHandler() {
        if (cookieHandlerReady) return;
        try {
            java.net.CookieHandler.setDefault(new java.net.CookieManager(
                    null, java.net.CookiePolicy.ACCEPT_ALL));
        } catch (Exception ignored) { }
        cookieHandlerReady = true;
    }

    /** Header gerbang khusus per kamera (pola browser) untuk satu koneksi. */
    private void applyGateHeaders(HttpURLConnection conn, Cam c) {
        // Gerbang stream Malang hanya melayani permintaan bergaya browser:
        // cookie sesi publik + Referer halaman resmi (lihat MalangSession).
        if (MalangSession.isMalang(c.url)) {
            String ck = MalangSession.cachedCookieHeader();
            if (ck != null) conn.setRequestProperty("Cookie", ck);
            conn.setRequestProperty("Referer", Catalog.MALANG_PAGE);
        }
        // Pola sama untuk portal bersesi lain (Kab. Banjar \u2014 PortalSession).
        if (PortalSession.isSessionUrl(c.url)) {
            String ck = PortalSession.cachedCookieFor(c.url);
            if (ck != null) conn.setRequestProperty("Cookie", ck);
            conn.setRequestProperty("Referer", PortalSession.portalOf(c.url));
        }
        // Salatiga: restreamer-nya menolak tanpa Referer portal resmi.
        if (c.url.contains("restreamer.salatiga.go.id")) {
            conn.setRequestProperty("Referer", "https://cctv.salatiga.go.id/");
        }
        // Karanganyar: whitelist Referer portal resmi.
        if (c.url.contains("cctv.karanganyarkab.go.id")) {
            conn.setRequestProperty("Referer", "https://cctv.karanganyarkab.go.id/");
        }
    }

    private static class FetchResult {
        String finalUrl;
        String text;
        boolean netFail; // true = host tidak menjawab sama sekali (timeout/DNS/refused)
    }

    private static FetchResult fetchFail(boolean netFail) {
        FetchResult fr = new FetchResult();
        fr.netFail = netFail;
        return fr;
    }

    /** GET teks mengikuti redirect secara manual \u2014 termasuk lintas protokol
     *  http<->https yang TIDAK diikuti HttpURLConnection otomatis (penyebab
     *  "offline padahal terbuka": probe lama berhenti di 301/302). Maks 7
     *  lompatan; isi dibaca sampai maxBytes. Null = gagal / non-200. */
    private FetchResult httpGetText(String startUrl, Cam c, int maxBytes) {
        ensureCookieHandler();
        String current = startUrl;
        for (int hop = 0; hop < 7; hop++) {
            HttpURLConnection conn = null;
            try {
                conn = (HttpURLConnection) new URL(current).openConnection();
                conn.setConnectTimeout(6000);
                conn.setReadTimeout(8000);
                conn.setInstanceFollowRedirects(false);
                conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android) PantauCCTV");
                applyGateHeaders(conn, c);
                int code = conn.getResponseCode();
                if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                    String loc = conn.getHeaderField("Location");
                    conn.disconnect();
                    if (loc == null || loc.length() == 0) return fetchFail(false);
                    current = new URL(new URL(current), loc).toString();
                    continue;
                }
                if (code != 200) { conn.disconnect(); return fetchFail(false); }
                java.io.InputStream in = conn.getInputStream();
                java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
                byte[] buf = new byte[4096];
                int r;
                while (bos.size() < maxBytes
                        && (r = in.read(buf, 0, Math.min(buf.length, maxBytes - bos.size()))) > 0) {
                    bos.write(buf, 0, r);
                }
                try { in.close(); } catch (Exception ignored) { }
                conn.disconnect();
                FetchResult fr = new FetchResult();
                fr.finalUrl = current;
                fr.text = bos.toString("UTF-8");
                return fr;
            } catch (Exception e) {
                try { if (conn != null) conn.disconnect(); } catch (Exception ignored) { }
                return fetchFail(true);
            }
        }
        return fetchFail(false);
    }

    /** Baris URI pertama dalam playlist (baris non-kosong yang bukan tag #). */
    private static String firstUriLine(String playlist) {
        for (String line : playlist.split("\n")) {
            String t = line.trim();
            if (t.length() > 0 && !t.startsWith("#")) return t;
        }
        return null;
    }

    /** URI segmen untuk diuji: segmen NON-GAP TERAKHIR (tepi live — yang
     *  benar-benar diambil pemutar). Jebakan LL-HLS MediaMTX (Mataram):
     *  playlist sering diawali segmen #EXT-X-GAP ("gap.mp4") yang tidak
     *  pernah disajikan server (selalu 404), dan segmen terlama cepat
     *  terputar keluar dari jendela pendeknya — menguji segmen pertama
     *  membuat kamera sehat divonis Offline (perbaikan v1.35; semua tab
     *  memakai probe yang sama: Beranda, Jelajah, Peta).
     *  Fallback bila semua segmen gap: URI #EXT-X-MAP (init). */
    private static String lastSegmentUri(String playlist) {
        String last = null;
        boolean gapNext = false;
        for (String line : playlist.split("\n")) {
            String t = line.trim();
            if (t.startsWith("#EXT-X-GAP")) { gapNext = true; continue; }
            if (t.startsWith("#") || t.length() == 0) continue;
            if (!gapNext && !"gap.mp4".equals(t)) last = t;
            gapNext = false;
        }
        if (last != null) return last;
        for (String line : playlist.split("\n")) {
            String t = line.trim();
            if (t.startsWith("#EXT-X-MAP:")) {
                int a = t.indexOf("URI=\"");
                if (a >= 0) {
                    int b = t.indexOf('"', a + 5);
                    if (b > a) return t.substring(a + 5, b);
                }
            }
        }
        return null;
    }
    private static String resolveUrl(String base, String rel) {
        try { return new URL(new URL(base), rel).toString(); }
        catch (Exception e) { return rel; }
    }

    /** Online = sumber benar-benar bisa diputar, bukan sekadar menjawab.
     *  Sejak v1.33 probe meniru langkah pemutar: ikuti redirect (termasuk
     *  lintas protokol & cookie), lalu untuk HLS turun dari playlist master
     *  ke varian dan uji segmen terakhirnya (tepi live). Dulu probe berhenti di
     *  playlist master \u2014 akibatnya kamera bersegmen mati tampil Online tapi
     *  tidak terbuka, dan kamera ber-redirect tampil Offline padahal terbuka. */
    private int probeOnline(Cam c) {
        boolean stream = "hls".equals(c.type) || "hlsweb".equals(c.type);
        FetchResult fr = httpGetText(c.url, c, stream ? 24576 : 2048);
        if (fr.text == null) return fr.netFail ? -1 : 0;
        if (!stream) return 1;
        String body = fr.text;
        if (body.startsWith("FLV")) return 1; // HTTP-FLV Solo: tak ada segmen HLS
        if (!body.contains("#EXTM3U")) return 0;
        String media = body;
        String mediaUrl = fr.finalUrl;
        if (body.contains("#EXT-X-STREAM-INF")) {
            String variant = firstUriLine(body);
            if (variant == null) return 0;
            FetchResult vf = httpGetText(resolveUrl(mediaUrl, variant), c, 24576);
            if (vf.text == null) return vf.netFail ? -1 : 0;
            media = vf.text;
            mediaUrl = vf.finalUrl;
            if (!media.contains("#EXTM3U")) return 0;
        }
        String seg = lastSegmentUri(media);
        if (seg == null) return 0; // playlist kosong: publisher mati di sumber
        FetchResult sf = httpGetText(resolveUrl(mediaUrl, seg), c, 64);
        if (sf.text != null) return 1;
        return sf.netFail ? -1 : 0;
    }
    private void clearStatusViews() {
        synchronized (statusViews) { statusViews.clear(); }
    }

    private void stopHomeMedia() {
        for (android.widget.VideoView v : homeVideos) {
            try { v.stopPlayback(); } catch (Exception ignored) { }
        }
        homeVideos.clear();
        for (android.webkit.WebView w : homeWebs) {
            try { w.destroy(); } catch (Exception ignored) { }
        }
        homeWebs.clear();
    }

    private void showTab(int t) {
        stopHomeMedia();
        if (mapWeb != null) { try { mapWeb.destroy(); } catch (Exception e) { } mapWeb = null; }
        boolean changed = t != tab;
        tab = t;
        setActiveNav(navIndexForTab(t), changed);
        content.removeAllViews();
        if (t == 0) buildHome();
        else if (t == 1) buildExplore();
        else if (t == 3) buildMap();
        else if (t == 4) buildSettings();
        else buildAdd();
    }

    // ================= BERANDA =================
    private List<Cam> pinnedCams() {
        List<Cam> home = new ArrayList<Cam>();
        for (Cam c : all) if (store.isOnHome(c.url) && !store.isHidden(c.url)) home.add(c);
        return home;
    }

    private void buildHome() {
        ScrollView sv = new ScrollView(this);
        LinearLayout wrap = Ui.col(this);
        Ui.pagePad(this, wrap);

        List<Cam> home = pinnedCams();

        // Baris judul + tombol kosongkan
        LinearLayout titleRow = Ui.row(this);
        homeTitle = Ui.sectionTitle(this, "Di Beranda Kamu (" + home.size() + ")");
        titleRow.addView(homeTitle, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        if (!home.isEmpty()) {
            Button clear = Ui.button(this, "🗑 Kosongkan", false);
            clear.setTextSize(12);
            clear.setTextColor(Ui.RED);
            clear.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { confirmClearHome(); }
            });
            titleRow.addView(clear);
        }
        wrap.addView(titleRow);

        if (home.isEmpty()) {
            TextView empty = Ui.text(this, "Belum ada CCTV di Beranda.", 14, Ui.MUTED, false);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(0, Ui.dp(this, 40), 0, Ui.dp(this, 20));
            wrap.addView(empty);
            Button go = Ui.button(this, "Buka Jelajah", true);
            go.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { showTab(1); } });
            wrap.addView(go);
            sv.addView(wrap);
            content.addView(sv);
            return;
        }

        // --- Filter Beranda: cari + chip daerah (hanya dari CCTV yang di-pin) ---
        EditText search = Ui.input(this, "Filter Beranda…");
        search.setText(homeQuery);
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            public void onTextChanged(CharSequence s, int a, int b, int c) { }
            public void afterTextChanged(Editable s) {
                homeQuery = s.toString();
                refreshHomeGrid();
            }
        });
        LinearLayout.LayoutParams shp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        shp.topMargin = Ui.dp(this, 10);
        wrap.addView(search, shp);

        java.util.Map<String, Integer> areaCounts = new java.util.HashMap<String, Integer>();
        for (Cam c : home) countArea(areaCounts, c.area);
        sanitizeProvince(areaCounts);
        if (!"Semua".equals(homeArea) && !countsForSelection(areaCounts).containsKey(homeArea)) homeArea = "Semua";
        wrap.addView(filterToggle(0, homeArea));
        if (filterOpen) {
        wrap.addView(Ui.chipRow(this, islandChips(areaCounts), islandSel,
                new Ui.OnChipPick() {
                    public void pick(String s) { islandSel = s; provinceSel = "Semua"; homeArea = "Semua"; showTab(0); }
                }));
        wrap.addView(Ui.chipRow(this, provinceChips(areaCounts), provinceSel,
                new Ui.OnChipPick() {
                    public void pick(String s) { provinceSel = s; homeArea = "Semua"; showTab(0); }
                }));
        wrap.addView(Ui.chipRow(this, areaChips(countsForSelection(areaCounts), true), homeArea,
                new Ui.OnChipPick() {
                    public void pick(String a) {
                        homeArea = a;
                        showTab(0); // bangun ulang agar chip aktif & grid tersaring (media direstart oleh showTab)
                    }
                }));
        }

        homeGrid = new GridLayout(this);
        homeGrid.setColumnCount(store.homeColumns());
        wrap.addView(homeGrid);
        refreshHomeGrid();

        sv.addView(wrap);
        content.addView(sv);
    }

    /** Isi ulang grid Beranda sesuai filter (tanpa membangun ulang seluruh tab,
     *  agar kolom cari tidak kehilangan fokus saat mengetik). */
    private void refreshHomeGrid() {
        if (homeGrid == null) return;
        clearStatusViews();
        stopHomeMedia();
        livePreviewCount = 0;
        homeGrid.removeAllViews();
        List<Cam> home = pinnedCams();
        String q = homeQuery.trim().toLowerCase(Locale.ROOT);
        int shown = 0;
        for (Cam c : home) {
            if (!inSelection(c)) continue;
            if (!"Semua".equals(homeArea) && !homeArea.equals(c.area)) continue;
            if (q.length() > 0) {
                String hay = (store.displayName(c) + " " + c.name + " " + c.area + " " + c.source).toLowerCase(Locale.ROOT);
                if (!hay.contains(q)) continue;
            }
            homeGrid.addView(homeCard(c));
            shown++;
        }
        if (homeTitle != null) {
            homeTitle.setText(shown == home.size()
                    ? "Di Beranda Kamu (" + home.size() + ")"
                    : "Di Beranda Kamu (" + shown + " dari " + home.size() + ")");
        }
        if (shown == 0) {
            TextView none = Ui.text(this, "Tidak ada yang cocok.", 13, Ui.MUTED, false);
            none.setPadding(Ui.dp(this, 4), Ui.dp(this, 16), Ui.dp(this, 4), 0);
            homeGrid.addView(none);
        }
    }

    private void confirmClearHome() {
        final int n = store.homeCount();
        if (n == 0) { toast("Beranda sudah kosong"); return; }
        new AlertDialog.Builder(this)
                .setTitle("Kosongkan Beranda?")
                .setMessage("Lepas semua " + n + " CCTV dari Beranda?")
                .setPositiveButton("Ya, Kosongkan", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        store.clearHome();
                        homeArea = "Semua";
                        homeQuery = "";
                        toast("Beranda dikosongkan");
                        showTab(0);
                    }
                })
                .setNegativeButton("Batal", null)
                .show();
    }

    private View homeCard(final Cam c) {
        LinearLayout card = Ui.col(this);
        card.setBackground(Ui.round(Ui.CARD, 14, this));
        GridLayout.LayoutParams gp = new GridLayout.LayoutParams();
        gp.width = 0; gp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
        gp.setMargins(Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4));
        card.setLayoutParams(gp);

        // --- Area pratinjau langsung ---
        android.widget.FrameLayout preview = new android.widget.FrameLayout(this);
        preview.setBackgroundColor(android.graphics.Color.BLACK);
        LinearLayout.LayoutParams pv = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 118));
        card.addView(preview, pv);

        // Mode hemat (Pengaturan): kartu tidak memutar apa pun — hemat data &
        // baterai; ketuk kartu tetap membuka layar penuh yang selalu memutar.
        boolean hemat = "hemat".equals(store.homePreviewMode());
        if (hemat) {
            TextView ph = Ui.text(this, "⏸\nPratinjau hemat data\nketuk untuk menonton", 12, Ui.MUTED, false);
            ph.setGravity(Gravity.CENTER);
            preview.addView(ph, new android.widget.FrameLayout.LayoutParams(
                    android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                    android.widget.FrameLayout.LayoutParams.MATCH_PARENT));
        } else if ("hls".equals(c.type)) {
            final android.widget.VideoView vv = new android.widget.VideoView(this);
            vv.setVideoURI(android.net.Uri.parse(c.url));
            // Coba ulang otomatis bila persiapan gagal (maks 3x): pada cold start
            // jaringan/codec belum siap dan banyak pemutar berebut mulai bersamaan;
            // kegagalan pertama sering sesaat — tanpa coba ulang, kartu mati hitam
            // sampai aplikasi dibuka lagi (bug yang dilaporkan pengguna, v1.27).
            final int[] cardRetries = {0};
            vv.setOnPreparedListener(new android.media.MediaPlayer.OnPreparedListener() {
                public void onPrepared(android.media.MediaPlayer mp) {
                    cardRetries[0] = 0;
                    try { mp.setVolume(0f, 0f); } catch (Exception ignored) { }
                    mp.start();
                }
            });
            vv.setOnErrorListener(new android.media.MediaPlayer.OnErrorListener() {
                public boolean onError(android.media.MediaPlayer mp, int what, int extra) {
                    if (cardRetries[0] < 3 && homeVideos.contains(vv)) {
                        cardRetries[0]++;
                        ui.postDelayed(new Runnable() {
                            public void run() {
                                if (!homeVideos.contains(vv)) return;
                                try {
                                    vv.stopPlayback();
                                    vv.setVideoURI(android.net.Uri.parse(c.url));
                                    vv.start();
                                } catch (Exception ignored) { }
                            }
                        }, 2000);
                    }
                    return true;
                }
            });
            preview.addView(vv, new android.widget.FrameLayout.LayoutParams(
                    android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                    android.widget.FrameLayout.LayoutParams.MATCH_PARENT));
            homeVideos.add(vv);
            vv.start();
        } else if ("hlsweb".equals(c.type)) {
            // Pratinjau stream LL-HLS/fMP4 (Mataram): pakai halaman player web relay
            // (hls.js) — VideoView bawaan tidak bisa memutar format ini.
            android.webkit.WebView wv = new android.webkit.WebView(this);
            wv.getSettings().setJavaScriptEnabled(true);
            wv.getSettings().setDomStorageEnabled(true);
            wv.getSettings().setMediaPlaybackRequiresUserGesture(false);
            wv.setBackgroundColor(android.graphics.Color.BLACK);
            if (livePreviewCount < store.maxWebPreviews()) {
                // Halaman pemutar disajikan dari origin relay via PlayerClient
                // (bukan loadDataWithBaseURL — origin buram bisa menahan playlist).
                livePreviewCount++;
                wv.setWebViewClient(new WebPlayer.PlayerClient(c.url, false));
                // Pengawas: bila video belum juga jalan, muat ulang WebView (maks 2x).
                // Menyelamatkan pemuatan pertama yang gagal saat cold start.
                final android.webkit.WebView fwv = wv;
                final boolean[] playing = {false};
                final int[] reloads = {0};
                wv.addJavascriptInterface(new Object() {
                    @android.webkit.JavascriptInterface
                    public void onPlaying() { playing[0] = true; }
                    @android.webkit.JavascriptInterface
                    public void onStatus(String s) { }
                }, "AndroidBridge");
                final Runnable[] wd = new Runnable[1];
                wd[0] = new Runnable() {
                    public void run() {
                        if (!playing[0] && reloads[0] < 2) {
                            reloads[0]++;
                            try { fwv.reload(); } catch (Exception ignored) { }
                            ui.postDelayed(wd[0], 35000);
                        }
                    }
                };
                ui.postDelayed(wd[0], 35000);
                wv.loadUrl(WebPlayer.pageUrlFor(c.url));
            } else {
                // Di luar kuota putar bersamaan: kartu dijeda tanpa jaringan sama
                // sekali; ketuk kartu tetap membuka layar penuh yang selalu memutar.
                wv.setWebViewClient(new android.webkit.WebViewClient());
                wv.loadDataWithBaseURL(null, WebPlayer.pausedHtml(), "text/html", "utf-8", null);
            }
            preview.addView(wv, new android.widget.FrameLayout.LayoutParams(
                    android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                    android.widget.FrameLayout.LayoutParams.MATCH_PARENT));
            homeWebs.add(wv);
        } else if ("img".equals(c.type)) {
            android.webkit.WebView wv = new android.webkit.WebView(this);
            wv.getSettings().setJavaScriptEnabled(false);
            wv.setBackgroundColor(android.graphics.Color.BLACK);
            String html = "<html><head><meta name='viewport' content='width=device-width,initial-scale=1'>"
                    + "<style>body{margin:0;background:#000}img{width:100%;height:100%;object-fit:cover}</style></head>"
                    + "<body><img src='" + c.url + "'></body></html>";
            wv.loadDataWithBaseURL(null, html, "text/html", "utf-8", null);
            preview.addView(wv, new android.widget.FrameLayout.LayoutParams(
                    android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                    android.widget.FrameLayout.LayoutParams.MATCH_PARENT));
            homeWebs.add(wv);
        } else {
            TextView ph = Ui.text(this, "🌐\nPortal Web", 14, Ui.MUTED, true);
            ph.setGravity(Gravity.CENTER);
            preview.addView(ph, new android.widget.FrameLayout.LayoutParams(
                    android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                    android.widget.FrameLayout.LayoutParams.MATCH_PARENT));
        }

        // Badge LIVE di atas pratinjau (tidak ditampilkan pada mode hemat)
        if (!hemat) {
            TextView live = Ui.text(this, " ● LIVE ", 10, android.graphics.Color.WHITE, true);
            live.setBackground(Ui.round(Ui.RED, 6, this));
            android.widget.FrameLayout.LayoutParams lp2 = new android.widget.FrameLayout.LayoutParams(
                    android.widget.FrameLayout.LayoutParams.WRAP_CONTENT,
                    android.widget.FrameLayout.LayoutParams.WRAP_CONTENT);
            lp2.leftMargin = Ui.dp(this, 6); lp2.topMargin = Ui.dp(this, 6);
            preview.addView(live, lp2);
        }

        // Lapisan sentuh transparan di atas pratinjau (agar VideoView tidak menelan ketukan)
        View overlay = new View(this);
        overlay.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { play(c); } });
        overlay.setOnLongClickListener(new View.OnLongClickListener() {
            public boolean onLongClick(View v) { camMenu(c); return true; }
        });
        preview.addView(overlay, new android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT));

        // --- Info di bawah pratinjau ---
        LinearLayout info = Ui.col(this);
        info.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 10));
        TextView name = Ui.text(this, store.displayName(c), 14, Ui.TEXT, true);
        name.setSingleLine(true);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        info.addView(name);
        TextView meta = Ui.text(this, c.area + " • " + typeLabel(c.type), 11, Ui.MUTED, false);
        meta.setSingleLine(true);
        meta.setEllipsize(android.text.TextUtils.TruncateAt.END);
        info.addView(meta, Ui.gapTop(this, 2));
        TextView stv = Ui.text(this, "", 11, Ui.MUTED, false);
        info.addView(stv, Ui.gapTop(this, 2));
        bindStatus(c, stv);
        card.addView(info);

        card.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { play(c); } });
        card.setOnLongClickListener(new View.OnLongClickListener() {
            public boolean onLongClick(View v) { camMenu(c); return true; }
        });
        return card;
    }

    private String typeLabel(String t) {
        if ("hls".equals(t)) return "Video langsung";
        if ("hlsweb".equals(t)) return "Video langsung";
        if ("img".equals(t)) return "Gambar/MJPEG";
        return "Portal web";
    }

    // ================= JELAJAH =================
    private void buildExplore() {
        applyFilter(); // WAJIB di sini: jangan andalkan TextWatcher kolom cari (tidak terpicu bila teks tidak berubah)
        LinearLayout wrap = Ui.col(this);
        Ui.pagePad(this, wrap);

        EditText search = Ui.input(this, "Cari nama CCTV / daerah…");
        search.setText(query);
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            public void onTextChanged(CharSequence s, int a, int b, int c) { }
            public void afterTextChanged(Editable s) {
                query = s.toString();
                applyFilter();
                renderExplore(true);
            }
        });
        wrap.addView(search);

        // Chip pulau → provinsi → daerah: daerah yang ditampilkan hanya yang
        // berada di pulau + provinsi terpilih; label memuat jumlah.
        java.util.Map<String, Integer> areaCounts = new java.util.HashMap<String, Integer>();
        for (Cam c : all) if (!store.isHidden(c.url)) countArea(areaCounts, c.area);
        sanitizeProvince(areaCounts);
        if (!"Semua".equals(areaFilter) && !countsForSelection(areaCounts).containsKey(areaFilter)) areaFilter = "Semua";
        wrap.addView(filterToggle(1, areaFilter));
        if (filterOpen) {
        wrap.addView(Ui.chipRow(this, islandChips(areaCounts), islandSel,
                new Ui.OnChipPick() {
                    public void pick(String s) { islandSel = s; provinceSel = "Semua"; areaFilter = "Semua"; showTab(1); }
                }));
        wrap.addView(Ui.chipRow(this, provinceChips(areaCounts), provinceSel,
                new Ui.OnChipPick() {
                    public void pick(String s) { provinceSel = s; areaFilter = "Semua"; showTab(1); }
                }));
        wrap.addView(Ui.chipRow(this, areaChips(countsForSelection(areaCounts), true), areaFilter,
                new Ui.OnChipPick() {
                    public void pick(String a) { areaFilter = a; showTab(1); }
                }));
        }

        // CATATAN: daftar ini SENGAJA tidak memakai ListView. Di ListView, ketukan pada
        // tombol di dalam baris bisa tertelan oleh mekanisme klik baris (bug yang dialami
        // pengguna di v1.3 & v1.4: tombol "＋ Beranda" tidak bisa ditekan). Baris biasa di
        // dalam ScrollView menerima sentuhan secara normal. Agar tetap ringan dengan
        // 700+ kamera, baris dirender bertahap (EXPLORE_PAGE per halaman).
        ScrollView esv = new ScrollView(this);
        exploreList = Ui.col(this);
        esv.addView(exploreList);
        exploreMore = Ui.button(this, "Muat lebih banyak", false);
        exploreMore.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { renderExplore(false); }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1);
        lp.topMargin = Ui.dp(this, 6);
        wrap.addView(esv, lp);
        content.addView(wrap);
        renderExplore(true);
        updateStatusText();
    }

    /** Render baris Jelajah dari daftar tersaring. reset=true mulai dari halaman pertama. */
    private void renderExplore(boolean reset) {
        if (exploreList == null) return;
        if (reset) {
            clearStatusViews();
            exploreList.removeAllViews();
            exploreShown = 0;
            if (filtered.isEmpty()) {
                TextView none = Ui.text(this, "Tidak ada CCTV yang cocok.", 13, Ui.MUTED, false);
                none.setPadding(Ui.dp(this, 4), Ui.dp(this, 18), Ui.dp(this, 4), 0);
                exploreList.addView(none);
                return;
            }
        }
        if (exploreMore != null && exploreMore.getParent() == exploreList) {
            exploreList.removeView(exploreMore);
        }
        int to = Math.min(filtered.size(), exploreShown + EXPLORE_PAGE);
        for (int i = exploreShown; i < to; i++) {
            exploreList.addView(exploreRow(filtered.get(i)));
        }
        exploreShown = to;
        if (exploreShown < filtered.size() && exploreMore != null) {
            exploreMore.setText("Muat lebih banyak (" + (filtered.size() - exploreShown) + " kamera lagi)");
            LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            mp.topMargin = Ui.dp(this, 4);
            mp.bottomMargin = Ui.dp(this, 10);
            exploreList.addView(exploreMore, mp);
        }
    }

    private void stylePin(Button pin, boolean on) {
        pin.setText(on ? "★ Di Beranda" : "＋ Beranda");
        pin.setBackground(Ui.round(on ? Ui.ACCENT : Ui.CARD2, 10, this));
        pin.setTextColor(on ? Ui.DARK_ON_ACCENT : Ui.ACCENT);
    }

    private View exploreRow(final Cam c) {
        LinearLayout r = Ui.row(this);
        r.setBackground(Ui.round(Ui.CARD, 12, this));
        r.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rp.bottomMargin = Ui.dp(this, 8);
        r.setLayoutParams(rp);

        LinearLayout texts = Ui.col(this);
        texts.addView(Ui.text(this, store.displayName(c), 15, Ui.TEXT, true));
        String meta = c.area + " • " + typeLabel(c.type);
        if (c.custom) meta += " • custom";
        else if (!c.name.equals(store.displayName(c))) meta += " • nama asli: " + c.name;
        texts.addView(Ui.text(this, meta, 11, Ui.MUTED, false), Ui.gapTop(this, 2));
        TextView stv = Ui.text(this, "", 11, Ui.MUTED, false);
        texts.addView(stv, Ui.gapTop(this, 2));
        bindStatus(c, stv);
        r.addView(texts, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

        final Button pin = Ui.button(this, "", false);
        pin.setTextSize(12);
        stylePin(pin, store.isOnHome(c.url));
        pin.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                boolean now = store.isOnHome(c.url);
                store.setOnHome(c.url, !now);
                stylePin(pin, !now);
                toast(!now ? "Ditambahkan ke Beranda" : "Dilepas dari Beranda");
            }
        });
        r.addView(pin);

        r.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { play(c); }
        });
        r.setOnLongClickListener(new View.OnLongClickListener() {
            public boolean onLongClick(View v) { camMenu(c); return true; }
        });
        return r;
    }

    private void updateStatusText() {
        if (content == null) return;
        TextView st = (TextView) content.findViewWithTag("status");
        if (st != null) {
            String s = fetchStatus;
            if (baliStatus != null && baliStatus.length() > 0) s = s + "\n" + baliStatus;
            st.setText(s);
        }
    }

    // ================= TAMBAH CCTV =================
    private void buildAdd() {
        ScrollView sv = new ScrollView(this);
        LinearLayout wrap = Ui.col(this);
        Ui.pagePad(this, wrap);
        TextView addTitle = Ui.sectionTitle(this, "Tambah CCTV Sendiri");
        addTitle.setPadding(0, 0, 0, Ui.dp(this, 12));
        wrap.addView(addTitle);

        final EditText fName = field("Nama CCTV (mis. Depan Rumah)");
        final EditText fArea = field("Daerah / Kota (mis. Makassar)");
        final EditText fUrl = field("URL stream / halaman (https://…)");
        wrap.addView(fName); wrap.addView(fArea); wrap.addView(fUrl);

        TextView typeLabel = Ui.text(this, "Jenis sumber", 13, Ui.MUTED, true);
        typeLabel.setPadding(0, Ui.dp(this, 2), 0, 0);
        wrap.addView(typeLabel);
        final Spinner fType = new Spinner(this);
        ArrayAdapter<String> aa = new ArrayAdapter<String>(this, android.R.layout.simple_spinner_dropdown_item,
                new String[]{"Video langsung (.m3u8 / .mp4)", "Halaman web / portal", "Gambar / MJPEG"});
        fType.setAdapter(aa);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tp.topMargin = Ui.dp(this, 6); tp.bottomMargin = Ui.dp(this, 10);
        wrap.addView(fType, tp);

        final CheckBox fHome = new CheckBox(this);
        fHome.setText("Langsung tampilkan di Beranda");
        fHome.setTextColor(Ui.TEXT);
        fHome.setTextSize(14);
        fHome.setChecked(true);
        fHome.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
        wrap.addView(fHome);

        Button save = Ui.button(this, "Simpan CCTV", true);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        bp.topMargin = Ui.dp(this, 16);
        wrap.addView(save, bp);
        save.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                String name = fName.getText().toString().trim();
                String area = fArea.getText().toString().trim();
                String url = fUrl.getText().toString().trim();
                if (name.length() == 0 || url.length() == 0) { toast("Nama dan URL wajib diisi"); return; }
                if (!url.startsWith("http://") && !url.startsWith("https://")) { toast("URL harus diawali http:// atau https://"); return; }
                if (area.length() == 0) area = "Custom";
                String type = fType.getSelectedItemPosition() == 0 ? "hls"
                        : (fType.getSelectedItemPosition() == 1 ? "web" : "img");
                // tebakan otomatis dari akhiran URL
                if (url.contains(".m3u8") || url.endsWith(".mp4")) type = "hls";
                // relay MediaMTX Mataram = LL-HLS fMP4, wajib lewat player web
                if (url.contains("relay-cctv.mataramkota.go.id")) type = "hlsweb";
                Cam c = new Cam(name, area, "Ditambahkan sendiri", url, type, true);
                store.saveCustom(c);
                if (fHome.isChecked()) store.setOnHome(url, true);
                rebuildAll();
                toast("CCTV tersimpan");
                showTab(0);
            }
        });

        // --- Tutorial menambah CCTV (v1.27) ---
        TextView tutTitle = Ui.sectionTitle(this, "📖 Tutorial Tambah CCTV");
        LinearLayout.LayoutParams ttp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        ttp.topMargin = Ui.dp(this, 26);
        tutTitle.setPadding(0, 0, 0, Ui.dp(this, 6));
        wrap.addView(tutTitle, ttp);

        TextView pubHead = Ui.text(this, "A. CCTV Publik (kamera umum dari internet)", 14, Ui.TEXT, true);
        wrap.addView(pubHead, Ui.gapTop(this, 8));
        TextView pubBody = Ui.text(this,
                "1. Buka situs CCTV resmi daerah/lembaganya di browser (mis. situs ATCS / Dishub kota).\n"
                + "2. Salin alamat stream salah satu kameranya — umumnya berakhiran .m3u8 (alamat tautan video/playlist di situs itu).\n"
                + "3. Isi formulir di atas: Nama & Daerah bebas, tempel alamat tadi di kolom URL.\n"
                + "4. Pilih jenis \"Video langsung (.m3u8 / .mp4)\", centang \"Langsung tampilkan di Beranda\", lalu Simpan CCTV.\n"
                + "5. Ketuk CCTV-nya di Beranda/Jelajah untuk menonton. Bila yang kamu punya alamat halamannya (bukan stream), pilih jenis \"Halaman web / portal\".",
                13, Ui.MUTED, false);
        pubBody.setLineSpacing(0, 1.25f);
        wrap.addView(pubBody, Ui.gapTop(this, 4));

        TextView privHead = Ui.text(this, "B. CCTV Pribadi (kamera rumah/kantor sendiri)", 14, Ui.TEXT, true);
        wrap.addView(privHead, Ui.gapTop(this, 16));
        TextView privBody = Ui.text(this,
                "1. Cara termudah: HP dan kamera berada di Wi-Fi yang sama. Ambil alamat stream dari kamera/NVR/aplikasi kameramu — umumnya MJPEG (mis. http://192.168.1.10:8080/video) atau HLS (berakhiran .m3u8).\n"
                + "2. Contoh praktis: pasang aplikasi \"IP Webcam\" di HP Android lama, jalankan server-nya — alamatnya seperti http://192.168.1.5:8080/video, itu sudah jadi CCTV pribadi.\n"
                + "3. Isi formulir di atas: Nama mis. \"Depan Rumah\", Daerah mis. \"Rumah\", tempel alamat stream-nya.\n"
                + "4. Pilih jenis sesuai alamat: .m3u8 → \"Video langsung\"; MJPEG → \"Gambar / MJPEG\"; halaman aplikasi kamera → \"Halaman web / portal\".\n"
                + "5. Centang \"Langsung tampilkan di Beranda\", lalu Simpan CCTV.\n"
                + "Catatan: alamat rtsp:// belum bisa diputar langsung — pakai keluaran MJPEG/HLS dari kamera/NVR. Untuk menonton dari luar rumah, kamera harus bisa dijangkau dari internet (IP publik/DDNS/VPN) — berhati-hatilah membuka akses kamera ke internet.",
                13, Ui.MUTED, false);
        privBody.setLineSpacing(0, 1.25f);
        wrap.addView(privBody, Ui.gapTop(this, 4));

        // Bagian pulihkan: CCTV katalog yang pernah dihapus dari daftar.
        List<Cam> hidden = new ArrayList<Cam>();
        for (Cam c : all) if (store.isHidden(c.url) && !c.custom) hidden.add(c);
        if (!hidden.isEmpty()) {
            TextView hTitle = Ui.sectionTitle(this, "Terhapus (" + hidden.size() + ")");
            LinearLayout.LayoutParams htp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            htp.topMargin = Ui.dp(this, 24);
            hTitle.setPadding(0, 0, 0, Ui.dp(this, 10));
            wrap.addView(hTitle, htp);
            for (final Cam c : hidden) {
                LinearLayout r = Ui.row(this);
                r.setBackground(Ui.round(Ui.CARD, 12, this));
                r.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8));
                LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                rp.bottomMargin = Ui.dp(this, 8);
                r.setLayoutParams(rp);
                LinearLayout colTxt = Ui.col(this);
                colTxt.addView(Ui.text(this, store.displayName(c), 14, Ui.TEXT, true));
                colTxt.addView(Ui.text(this, c.area + " • " + c.source, 11, Ui.MUTED, false), Ui.gapTop(this, 2));
                r.addView(colTxt, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                Button restore = Ui.button(this, "↩ Pulihkan", false);
                restore.setTextColor(Ui.ACCENT);
                restore.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) {
                        store.unhide(c.url);
                        toast("CCTV dipulihkan ke daftar");
                        showTab(2);
                    }
                });
                LinearLayout.LayoutParams rbp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                rbp.leftMargin = Ui.dp(this, 8);
                r.addView(restore, rbp);
                wrap.addView(r);
            }
        }

        sv.addView(wrap);
        content.addView(sv);
    }

    private EditText field(String hint) {
        EditText e = Ui.input(this, hint);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        p.bottomMargin = Ui.dp(this, 10);
        e.setLayoutParams(p);
        return e;
    }

    // ================= PENGATURAN =================
    private interface SettingPick { void pick(int idx); }

    /** Baris pilihan baku Pengaturan: label kecil + tombol pilihan (aktif =
     *  gaya primer). Setelah memilih, tab dibangun ulang agar pilihan terlihat. */
    private void settingRow(LinearLayout wrap, String label, String[] options, int selected,
                            final SettingPick cb) {
        TextView lb = Ui.text(this, label, 13, Ui.MUTED, true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 14);
        lp.bottomMargin = Ui.dp(this, 6);
        wrap.addView(lb, lp);
        LinearLayout row = Ui.row(this);
        for (int i = 0; i < options.length; i++) {
            final int idx = i;
            Button b = Ui.button(this, options[i], i == selected);
            if (i != selected) b.setTextColor(Ui.TEXT);
            b.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { cb.pick(idx); showTab(4); }
            });
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            bp.rightMargin = Ui.dp(this, 8);
            row.addView(b, bp);
        }
        wrap.addView(row);
    }

    private void settingSection(LinearLayout wrap, String title) {
        TextView t = Ui.sectionTitle(this, title);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        p.topMargin = Ui.dp(this, 24);
        p.bottomMargin = Ui.dp(this, 4);
        wrap.addView(t, p);
    }

    private void fullBtn(LinearLayout wrap, String label, View.OnClickListener cl) {
        Button b = Ui.button(this, label, false);
        b.setTextColor(Ui.TEXT);
        b.setOnClickListener(cl);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        p.topMargin = Ui.dp(this, 8);
        wrap.addView(b, p);
    }

    private void buildSettings() {
        ScrollView sv = new ScrollView(this);
        LinearLayout wrap = Ui.col(this);
        Ui.pagePad(this, wrap);
        wrap.addView(Ui.sectionTitle(this, "Pengaturan"));

        // --- Beranda ---
        settingSection(wrap, "Beranda");
        TextView note = Ui.text(this,
                "Beranda adalah mode tonton: CCTV memutar langsung di kartunya — ketuk kartu untuk memperbesar, tanpa tombol Tonton.",
                12, Ui.MUTED, false);
        wrap.addView(note, Ui.gapTop(this, 2));
        settingRow(wrap, "Pratinjau Beranda",
                new String[]{"▶ Video langsung", "⏸ Hemat data"},
                "hemat".equals(store.homePreviewMode()) ? 1 : 0,
                new SettingPick() {
                    public void pick(int idx) {
                        store.setHomePreviewMode(idx == 1 ? "hemat" : "live");
                        toast(idx == 1 ? "Pratinjau Beranda: hemat data"
                                : "Pratinjau Beranda: video langsung");
                    }
                });
        settingRow(wrap, "Kolom Beranda",
                new String[]{"2 kolom", "3 kolom"},
                store.homeColumns() == 3 ? 1 : 0,
                new SettingPick() {
                    public void pick(int idx) { store.setHomeColumns(idx == 1 ? 3 : 2); }
                });
        final int[] webOpts = {2, 4, 6, 10};
        int webSel = 2;
        for (int i = 0; i < webOpts.length; i++) {
            if (webOpts[i] == store.maxWebPreviews()) webSel = i;
        }
        settingRow(wrap, "Pratinjau web bersamaan (khusus CCTV Mataram)",
                new String[]{"2", "4", "6", "10"}, webSel,
                new SettingPick() {
                    public void pick(int idx) { store.setMaxWebPreviews(webOpts[idx]); }
                });

        // --- Katalog ---
        settingSection(wrap, "Katalog");
        fullBtn(wrap, "↻  Segarkan katalog sekarang", new View.OnClickListener() {
            public void onClick(View v) {
                fetchBandung(true);
                fetchBali(true);
                for (String k : Catalog.DYN_KEYS) fetchDyn(k, true);
                toast("Memuat ulang katalog dari server sumber…");
            }
        });
        fullBtn(wrap, "🗑  Hapus cache katalog", new View.OnClickListener() {
            public void onClick(View v) {
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle("Hapus cache katalog?")
                        .setMessage("Daftar CCTV dinamis (Bandung, Bali, Bekasi, Jogja, Palembang, Samarinda) akan diambil ulang dari server saat aplikasi memuat berikutnya.")
                        .setPositiveButton("Hapus", new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface d, int w) {
                                store.clearCatalogCaches();
                                toast("Cache katalog dihapus");
                            }
                        })
                        .setNegativeButton("Batal", null)
                        .show();
            }
        });

        // --- Data kamu ---
        settingSection(wrap, "Data Kamu");
        fullBtn(wrap, "🗑  Kosongkan Beranda (" + store.homeCount() + " CCTV)",
                new View.OnClickListener() {
                    public void onClick(View v) { confirmClearHome(); }
                });
        fullBtn(wrap, "↩  Pulihkan semua CCTV terhapus (" + store.hiddenCount() + ")",
                new View.OnClickListener() {
                    public void onClick(View v) {
                        if (store.hiddenCount() == 0) { toast("Tidak ada CCTV terhapus"); return; }
                        store.unhideAll();
                        rebuildAll();
                        toast("Semua CCTV terhapus dipulihkan");
                        showTab(4);
                    }
                });
        fullBtn(wrap, "✎  Reset semua nama custom (" + store.customNameCount() + ")",
                new View.OnClickListener() {
                    public void onClick(View v) {
                        if (store.customNameCount() == 0) { toast("Belum ada nama custom"); return; }
                        new AlertDialog.Builder(MainActivity.this)
                                .setTitle("Reset nama custom?")
                                .setMessage("Semua nama custom dikembalikan ke nama asli dari sumbernya.")
                                .setPositiveButton("Reset", new DialogInterface.OnClickListener() {
                                    public void onClick(DialogInterface d, int w) {
                                        store.clearAllNames();
                                        toast("Nama custom direset");
                                        showTab(4);
                                    }
                                })
                                .setNegativeButton("Batal", null)
                                .show();
                    }
                });
        fullBtn(wrap, "🗑  Hapus semua CCTV tambahan (" + store.customCount() + ")",
                new View.OnClickListener() {
                    public void onClick(View v) {
                        if (store.customCount() == 0) { toast("Belum ada CCTV tambahan"); return; }
                        new AlertDialog.Builder(MainActivity.this)
                                .setTitle("Hapus semua CCTV tambahan?")
                                .setMessage("CCTV yang kamu tambahkan sendiri akan dihapus semua (termasuk dari Beranda). CCTV katalog tidak terpengaruh.")
                                .setPositiveButton("Hapus", new DialogInterface.OnClickListener() {
                                    public void onClick(DialogInterface d, int w) {
                                        store.clearCustoms();
                                        rebuildAll();
                                        toast("CCTV tambahan dihapus");
                                        showTab(4);
                                    }
                                })
                                .setNegativeButton("Batal", null)
                                .show();
                    }
                });

        // --- Tentang ---
        settingSection(wrap, "Tentang");
        String ver = "?";
        try {
            ver = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception ignored) { }
        wrap.addView(Ui.text(this, "PantauCCTV v" + ver + " • " + all.size() + " CCTV di katalog", 13, Ui.TEXT, false), Ui.gapTop(this, 4));
        wrap.addView(Ui.text(this, "Video HLS diputar langsung di aplikasi; CCTV Mataram lewat pemutar web tertanam; portal web dibuka di peramban.", 12, Ui.MUTED, false), Ui.gapTop(this, 4));

        sv.addView(wrap);
        content.addView(sv);
    }

    // ================= PETA =================
    /** Jembatan JavaScript peta → aplikasi: tombol Tonton & ＋ Beranda di popup titik CCTV. */
    public class MapBridge {
        @JavascriptInterface
        public void open(final String url) {
            runOnUiThread(new Runnable() {
                public void run() {
                    for (Cam c : all) if (c.url.equals(url)) { play(c); return; }
                }
            });
        }

        /** Tambah/lepas CCTV dari Beranda langsung dari popup peta (v1.27). */
        @JavascriptInterface
        public void pin(final String url) {
            runOnUiThread(new Runnable() {
                public void run() {
                    for (Cam c : all) {
                        if (c.url.equals(url)) {
                            boolean now = !store.isOnHome(url);
                            store.setOnHome(url, now);
                            toast(now ? "Ditambahkan ke Beranda" : "Dilepas dari Beranda");
                            if (mapWeb != null) {
                                mapWeb.evaluateJavascript("setPin('"
                                        + url.replace("\\", "\\\\").replace("'", "\\'")
                                        + "'," + (now ? "true" : "false") + ")", null);
                            }
                            return;
                        }
                    }
                }
            });
        }
    }

    private static String jsEsc(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("<", "\\u003c").replace("\n", " ");
    }

    private void buildMap() {
        LinearLayout wrap = Ui.col(this);
        Ui.pagePad(this, wrap);

        // Chip pulau → provinsi → daerah — hanya daerah berkoordinat di
        // pulau + provinsi terpilih.
        Set<String> areas = new LinkedHashSet<String>();
        java.util.Map<String, Integer> areaCounts = new java.util.HashMap<String, Integer>();
        java.util.Map<String, Integer> allCoordCounts = new java.util.HashMap<String, Integer>();
        for (Cam c : all) {
            if (!store.isHidden(c.url) && c.lat != 0 && c.lng != 0) {
                countArea(allCoordCounts, c.area);
            }
        }
        sanitizeProvince(allCoordCounts);
        for (Cam c : all) {
            if (!store.isHidden(c.url) && c.lat != 0 && c.lng != 0 && inSelection(c)) {
                areas.add(c.area);
                countArea(areaCounts, c.area);
            }
        }
        if (mapArea == null || !areas.contains(mapArea)) {
            mapArea = areas.contains("Bandung") ? "Bandung"
                    : (areas.isEmpty() ? "" : areas.iterator().next());
        }
        wrap.addView(filterToggle(3, mapArea));
        if (filterOpen) {
        wrap.addView(Ui.chipRow(this, islandChips(allCoordCounts), islandSel,
                new Ui.OnChipPick() {
                    public void pick(String s) { islandSel = s; provinceSel = "Semua"; showTab(3); }
                }));
        wrap.addView(Ui.chipRow(this, provinceChips(allCoordCounts), provinceSel,
                new Ui.OnChipPick() {
                    public void pick(String s) { provinceSel = s; showTab(3); }
                }));
        wrap.addView(Ui.chipRow(this, areaChips(areaCounts, false), mapArea,
                new Ui.OnChipPick() {
                    public void pick(String a) { mapArea = a; showTab(3); }
                }));
        }

        List<Cam> pts = new ArrayList<Cam>();
        for (Cam c : all) {
            if (!store.isHidden(c.url) && c.lat != 0 && c.lng != 0 && c.area.equals(mapArea)) pts.add(c);
        }
        TextView info = Ui.text(this, pts.size() + " CCTV di peta • merah = offline • ketuk titik: tonton / ＋ Beranda", 12, Ui.MUTED, false);
        info.setPadding(0, 0, 0, Ui.dp(this, 8));
        wrap.addView(info);

        mapWeb = new WebView(this);
        mapWeb.getSettings().setJavaScriptEnabled(true);
        mapWeb.getSettings().setDomStorageEnabled(true);
        mapWeb.addJavascriptInterface(new MapBridge(), "Peta");
        mapWeb.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                String p = r.getUrl().getPath();
                try {
                    if (p != null && p.endsWith("/leaflet.js")) {
                        return new WebResourceResponse("text/javascript", "UTF-8", getAssets().open("leaflet.js"));
                    }
                    if (p != null && p.endsWith("/leaflet.css")) {
                        return new WebResourceResponse("text/css", "UTF-8", getAssets().open("leaflet.css"));
                    }
                } catch (Exception e) { }
                return null;
            }
        });
        wrap.addView(mapWeb, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        content.addView(wrap, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.MATCH_PARENT));
        mapWeb.loadDataWithBaseURL("https://pantau.local/", mapHtml(pts), "text/html", "UTF-8", null);
        // Periksa status titik-titik di peta di latar (hasilnya mewarnai titik
        // lewat setStatus; cache segar 5 menit tidak diperiksa ulang).
        for (Cam c : pts) {
            Integer st = camStatus.get(c.url);
            Long t = camStatusTime.get(c.url);
            long ttl = (st != null && st == 0) ? 60 * 1000L : 5 * 60 * 1000L;
            if (st == null || t == null || System.currentTimeMillis() - t >= ttl) {
                startProbe(c);
            }
        }
    }

    private String mapHtml(List<Cam> pts) {
        StringBuilder js = new StringBuilder("[");
        for (int i = 0; i < pts.size(); i++) {
            Cam c = pts.get(i);
            if (i > 0) js.append(",");
            Integer stv = camStatus.get(c.url);
            Long tt = camStatusTime.get(c.url);
            int sv = (stv != null) ? stv : -1; // warna terakhir langsung tampil
            js.append("{\"n\":\"").append(jsEsc(store.displayName(c)))
              .append("\",\"u\":\"").append(jsEsc(c.url))
              .append("\",\"a\":").append(c.lat).append(",\"o\":").append(c.lng)
              .append(",\"s\":").append(sv)
              .append(",\"p\":").append(store.isOnHome(c.url) ? 1 : 0).append("}");
        }
        js.append("]");
        return "<!DOCTYPE html><html><head>"
            + "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no\">"
            + "<link rel=\"stylesheet\" href=\"leaflet.css\"><script src=\"leaflet.js\"></script>"
            + "<style>html,body{margin:0;height:100%;background:#0e1512}#m{height:100%}"
            + ".dot{width:18px;height:18px;border-radius:50%;background:#37e07b;border:2.5px solid #0b3d22;box-shadow:0 1px 4px rgba(0,0,0,.5)}"
            + ".dot.off{background:#e5484d;border-color:#4d0b0e}.dot.unk{background:#8a8f8c;border-color:#3a3f3c}"
            + ".pop b{font-size:14px}.pop button{margin-top:8px;background:#37e07b;color:#062b16;border:0;border-radius:8px;padding:9px 14px;font-size:14px;font-weight:700;width:100%}"
            + ".pop button.pin{background:#22303f;color:#e8eef2}"
            + "</style></head><body><div id=\"m\"></div><script>"
            + "var pts=" + js + ";"
            + "var map=L.map('m');"
            + "L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png',{maxZoom:19,attribution:'&copy; OpenStreetMap'}).addTo(map);"
            + "function mkIcon(cls){return L.divIcon({className:'',html:'<div class=\"dot '+cls+'\"></div>',iconSize:[18,18],iconAnchor:[9,9]});}"
            + "var icOn=mkIcon(''),icOff=mkIcon('off'),icUnk=mkIcon('unk');"
            + "var mk={};"
            + "function setStatus(u,s){var m=mk[u];if(m)m.setIcon(s===1?icOn:icOff);}"
            + "var b=[];"
            + "var pins={};var byUrl={};"
            + "function popHtml(p){return '<div class=\"pop\"><b>'+p.n+'</b>'"
            + "+'<button onclick=\"Peta.open(\\''+p.u+'\\')\">▶ Tonton</button>'"
            + "+'<button class=\"pin\" onclick=\"Peta.pin(\\''+p.u+'\\')\">'+(pins[p.u]?'★ Di Beranda — ketuk untuk melepas':'＋ Tambahkan ke Beranda')+'</button></div>';}"
            + "function setPin(u,on){pins[u]=on;var m=mk[u];if(m&&byUrl[u]){m.setPopupContent(popHtml(byUrl[u]));}}"
            + "pts.forEach(function(p){pins[p.u]=p.p===1;byUrl[p.u]=p;var m=L.marker([p.a,p.o],{icon:p.s===1?icOn:(p.s===0?icOff:icUnk)}).addTo(map);"
            + "mk[p.u]=m;"
            + "m.bindPopup(popHtml(p));"
            + "b.push([p.a,p.o]);});"
            + "if(b.length){map.fitBounds(b,{padding:[24,24]});}else{map.setView([-6.9,107.6],11);}"
            + "</script></body></html>";
    }

    // ================= AKSI KAMERA =================
    private void play(Cam c) {
        Intent i = new Intent(this, PlayerActivity.class);
        i.putExtra("url", c.url);
        i.putExtra("type", c.type);
        i.putExtra("title", store.displayName(c));
        i.putExtra("area", c.area);
        i.putExtra("lat", c.lat);
        i.putExtra("lng", c.lng);
        startActivity(i);
    }

    private void openMap(Cam c) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW,
                    android.net.Uri.parse(Catalog.mapUrl(store.displayName(c), c.area, c.lat, c.lng))));
        } catch (Exception e) {
            toast("Tidak ada aplikasi peta yang bisa dibuka");
        }
    }

    private void camMenu(final Cam c) {
        final boolean on = store.isOnHome(c.url);
        List<String> opts = new ArrayList<String>();
        opts.add("▶  Tonton");
        opts.add("📍  Lokasi di Google Maps");
        opts.add("✎  Ganti nama (custom)");
        opts.add(on ? "★  Lepas dari Beranda" : "＋  Tampilkan di Beranda");
        opts.add(c.custom ? "🗑  Hapus CCTV ini" : "🗑  Hapus dari daftar");
        new AlertDialog.Builder(this)
                .setTitle(store.displayName(c))
                .setItems(opts.toArray(new String[0]), new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int which) {
                        if (which == 0) play(c);
                        else if (which == 1) openMap(c);
                        else if (which == 2) renameDialog(c);
                        else if (which == 3) {
                            store.setOnHome(c.url, !on);
                            toast(!on ? "Ditambahkan ke Beranda" : "Dilepas dari Beranda");
                            showTab(tab);
                        } else if (which == 4) {
                            if (c.custom) {
                                store.deleteCustom(c.url);
                                rebuildAll();
                                toast("CCTV dihapus");
                            } else {
                                // CCTV katalog tidak bisa dihapus dari servernya; disembunyikan
                                // dari daftar (tersimpan, bisa dipulihkan di tab Tambah).
                                store.hide(c.url);
                                toast("Dihapus dari daftar — pulihkan di tab Tambah");
                            }
                            showTab(tab);
                        }
                    }
                })
                .show();
    }

    private void renameDialog(final Cam c) {
        final EditText input = new EditText(this);
        input.setText(store.displayName(c));
        input.setSelectAllOnFocus(true);
        input.setSingleLine(true);
        input.setPadding(Ui.dp(this, 16), Ui.dp(this, 8), Ui.dp(this, 16), Ui.dp(this, 8));
        new AlertDialog.Builder(this)
                .setTitle("Nama custom")
                .setMessage("Nama asli: " + c.name)
                .setView(input)
                .setPositiveButton("Simpan", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        store.setCustomName(c.url, input.getText().toString());
                        toast("Nama disimpan");
                        showTab(tab);
                    }
                })
                .setNeutralButton("Reset", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        store.setCustomName(c.url, null);
                        toast("Nama dikembalikan ke asli");
                        showTab(tab);
                    }
                })
                .setNegativeButton("Batal", null)
                .show();
    }

    // ================= AMBIL KATALOG BANDUNG =================
    private void fetchBandung(boolean force) {
        if (fetching) return;
        long last = store.bandungCacheTime();
        if (!force && bandung.size() > 0 && System.currentTimeMillis() - last < 6 * 3600 * 1000L) {
            fetchStatus = "Bandung: " + bandung.size() + " kamera (cache " + timeStr(last) + ") • ketuk lama kamera untuk atur";
            updateStatusText();
            return;
        }
        fetching = true;
        fetchStatus = "Mengambil katalog CCTV Bandung terbaru…";
        updateStatusText();
        new Thread(new Runnable() {
            public void run() {
                String result = null;
                try {
                    HttpURLConnection conn = (HttpURLConnection) new URL(Catalog.BANDUNG_API).openConnection();
                    conn.setConnectTimeout(15000);
                    conn.setReadTimeout(20000);
                    conn.setRequestProperty("User-Agent", "PantauCCTV Android");
                    BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
                    StringBuilder sb = new StringBuilder();
                    String line;
                    while ((line = br.readLine()) != null) sb.append(line);
                    br.close();
                    result = sb.toString();
                } catch (Exception ignored) { }
                final String json = result;
                ui.post(new Runnable() {
                    public void run() {
                        fetching = false;
                        if (json != null && json.length() > 100) {
                            List<Cam> parsed = Catalog.parseBandung(json);
                            if (parsed.size() > 0) {
                                bandung = parsed;
                                store.saveBandungCache(json);
                                store.saveBandungCacheTime(System.currentTimeMillis());
                                rebuildAll();
                                fetchStatus = "Bandung: " + bandung.size() + " kamera • diperbarui " + timeStr(System.currentTimeMillis());
                                if (tab == 1) showTab(1); else updateStatusText();
                                if (tab == 0) showTab(0);
                                return;
                            }
                        }
                        fetchStatus = bandung.size() > 0
                                ? "Bandung: " + bandung.size() + " kamera (cache — server sumber belum terjangkau)"
                                : "Katalog Bandung belum terjangkau — cek internet, contoh kamera tetap bisa diputar";
                        updateStatusText();
                    }
                });
            }
        }).start();
    }

    // ================= AMBIL KATALOG BALI (BALI SATU DATA) =================
    private void fetchBali(boolean force) {
        if (fetchingBali) return;
        long last = store.baliCacheTime();
        if (!force && bali.size() > 0 && System.currentTimeMillis() - last < 6 * 3600 * 1000L) {
            baliStatus = "Bali: " + bali.size() + " kamera provinsi (cache " + timeStr(last) + ") + Denpasar & Badung";
            updateStatusText();
            return;
        }
        fetchingBali = true;
        new Thread(new Runnable() {
            public void run() {
                String result = null;
                try {
                    HttpURLConnection conn = (HttpURLConnection) new URL(Catalog.BALI_API).openConnection();
                    conn.setConnectTimeout(15000);
                    conn.setReadTimeout(20000);
                    conn.setRequestProperty("User-Agent", "PantauCCTV Android");
                    BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
                    StringBuilder sb = new StringBuilder();
                    String line;
                    while ((line = br.readLine()) != null) sb.append(line);
                    br.close();
                    result = sb.toString();
                } catch (Exception ignored) { }
                final String json = result;
                ui.post(new Runnable() {
                    public void run() {
                        fetchingBali = false;
                        if (json != null && json.length() > 100) {
                            List<Cam> parsed = Catalog.parseBali(json);
                            if (parsed.size() > 0) {
                                bali = parsed;
                                store.saveBaliCache(json);
                                store.saveBaliCacheTime(System.currentTimeMillis());
                                rebuildAll();
                                baliStatus = "Bali: " + bali.size() + " kamera provinsi • diperbarui " + timeStr(System.currentTimeMillis());
                                if (tab == 1) showTab(1);
                                else if (tab == 0) showTab(0);
                                else updateStatusText();
                                return;
                            }
                        }
                        baliStatus = bali.size() > 0
                                ? "Bali: " + bali.size() + " kamera provinsi (cache — server Bali Satu Data belum terjangkau)"
                                : "Bali: katalog provinsi belum terjangkau — kamera Denpasar & Badung tetap ada";
                        updateStatusText();
                    }
                });
            }
        }).start();
    }

    /** Malang: API-nya menolak permintaan tanpa cookie sesi publik —
     *  ambil lewat MalangSession (sekaligus menanam cookie ke WebView
     *  pemutar), lalu POST daftar kamera. */
    private String fetchMalangJson() {
        try {
            String cookie = MalangSession.fetchCookieHeader();
            if (cookie == null) return null;
            HttpURLConnection conn = (HttpURLConnection) new URL(Catalog.MALANG_API).openConnection();
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(20000);
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setRequestProperty("User-Agent", MalangSession.UA);
            conn.setRequestProperty("Cookie", cookie);
            conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
            conn.getOutputStream().write("m_kecamatan_id=99".getBytes("UTF-8"));
            BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) sb.append(line);
            br.close();
            return sb.toString();
        } catch (Exception e) {
            return null;
        }
    }

    /** Banggai: stream MJPEG ZoneMinder wajib token JWT publik dari
     *  endpoint anonim portal itu sendiri (umur ±2 jam) — ambil token dulu,
     *  lalu daftar kamera; keduanya digabung jadi satu JSON untuk parser. */
    private String fetchBanggaiJson() {
        try {
            String ua = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Safari/537.36";
            HttpURLConnection tc = (HttpURLConnection) new URL(Catalog.BANGGAI_TOKEN_API).openConnection();
            tc.setConnectTimeout(15000);
            tc.setReadTimeout(20000);
            tc.setRequestProperty("User-Agent", ua);
            BufferedReader br = new BufferedReader(new InputStreamReader(tc.getInputStream(), "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) sb.append(line);
            br.close();
            String token = new org.json.JSONObject(sb.toString())
                    .optJSONObject("data").optString("zoneminder_token", "");
            if (token.length() == 0) return null;
            HttpURLConnection lc = (HttpURLConnection) new URL(Catalog.BANGGAI_API).openConnection();
            lc.setConnectTimeout(15000);
            lc.setReadTimeout(30000);
            lc.setRequestProperty("User-Agent", ua);
            br = new BufferedReader(new InputStreamReader(lc.getInputStream(), "UTF-8"));
            sb = new StringBuilder();
            while ((line = br.readLine()) != null) sb.append(line);
            br.close();
            return "{\"token\":\"" + token + "\",\"list\":" + sb.toString() + "}";
        } catch (Exception e) {
            return null;
        }
    }

    // ================= AMBIL KATALOG DINAMIS KOTA LAIN =================
    // Bekasi, Yogyakarta, Palembang, Samarinda, Malang — API publik resmi
    // pemkot (lihat Catalog.DYN_KEYS). Pola sama seperti Bandung/Bali: cache 6 jam.
    private void fetchDyn(final String key, boolean force) {
        if (dynFetching.contains(key)) return;
        List<Cam> cur = dyn.get(key);
        long last = store.dynCacheTime(key);
        // Banggai: URL stream-nya memuat token ZoneMinder berumur ±2 jam —
        // cache daftarnya hanya dipercaya 90 menit, bukan 6 jam.
        long ttl = "banggai".equals(key) ? 90 * 60 * 1000L : 6 * 3600 * 1000L;
        if (!force && cur != null && cur.size() > 0
                && System.currentTimeMillis() - last < ttl) return;
        dynFetching.add(key);
        new Thread(new Runnable() {
            public void run() {
                String result = null;
                if ("malang".equals(key)) result = fetchMalangJson();
                if ("banggai".equals(key)) result = fetchBanggaiJson();
                try {
                    if (result == null) {
                    HttpURLConnection conn = (HttpURLConnection) new URL(Catalog.dynApi(key)).openConnection();
                    conn.setConnectTimeout(15000);
                    conn.setReadTimeout(20000);
                    if ("samarinda".equals(key)) {
                        // API Samarinda menolak permintaan tanpa User-Agent browser.
                        conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Safari/537.36");
                    } else {
                        conn.setRequestProperty("User-Agent", "PantauCCTV Android");
                    }
                    // Header ajax standar yang dipakai halaman publik Jogja sendiri.
                    if ("jogja".equals(key)) conn.setRequestProperty("X-Requested-With", "XMLHttpRequest");
                    BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
                    StringBuilder sb = new StringBuilder();
                    String line;
                    while ((line = br.readLine()) != null) sb.append(line);
                    br.close();
                    result = sb.toString();
                    }
                } catch (Exception ignored) { }
                final String json = result;
                ui.post(new Runnable() {
                    public void run() {
                        dynFetching.remove(key);
                        if (json != null && json.length() > 50) {
                            List<Cam> parsed = Catalog.parseDyn(key, json);
                            if (parsed.size() > 0) {
                                dyn.put(key, parsed);
                                store.saveDynCache(key, json);
                                store.saveDynCacheTime(key, System.currentTimeMillis());
                                rebuildAll();
                                if (tab == 1) showTab(1);
                                else if (tab == 0) showTab(0);
                                else if (tab == 3) showTab(3);
                            }
                        }
                    }
                });
            }
        }).start();
    }

    private String timeStr(long t) {
        if (t == 0) return "-";
        return new SimpleDateFormat("dd MMM HH:mm", new Locale("id")).format(new Date(t));
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    @Override
    protected void onPause() {
        super.onPause();
        // LEPAS TOTAL semua pemutar pratinjau Beranda (stopPlayback, bukan pause):
        // pemutar yang hanya di-pause tetap memegang codec & koneksi stream,
        // sehingga pemutar layar penuh yang dibuka tepat setelahnya bisa gagal
        // menyiapkan diri — inilah akar bug "CCTV tidak bisa dibuka saat
        // aplikasi pertama kali dibuka, harus membuka aplikasi 2 kali" yang
        // dilaporkan pengguna. onResume membangun ulang Beranda, jadi pelepasan
        // total di sini aman. (v1.27)
        stopHomeMedia();
    }

    @Override
    protected void onDestroy() {
        stopHomeMedia();
        if (statusPool != null) statusPool.shutdownNow();
        super.onDestroy();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Beranda/Jelajah mungkin berubah setelah rename dari menu — segarkan ringan
        if (tab == 0) showTab(0);
    }
}
