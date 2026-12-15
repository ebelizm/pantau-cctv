package id.pantau.cctv;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** Helper UI kecil: warna & komponen programmatic yang konsisten. */
public class Ui {
    public static final int BG = Color.rgb(15, 20, 25);
    public static final int CARD = Color.rgb(27, 36, 48);
    public static final int CARD2 = Color.rgb(34, 46, 61);
    public static final int TEXT = Color.rgb(232, 238, 242);
    public static final int MUTED = Color.rgb(147, 165, 177);
    public static final int ACCENT = Color.rgb(46, 230, 168);
    public static final int RED = Color.rgb(255, 82, 82);
    public static final int DARK_ON_ACCENT = Color.rgb(6, 32, 22);

    public static int dp(Context c, int v) {
        return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f);
    }

    public static LinearLayout col(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    public static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(android.view.Gravity.CENTER_VERTICAL);
        return l;
    }

    public static TextView text(Context c, String s, int sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return t;
    }

    public static GradientDrawable round(int color, int radiusDp, Context c) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(c, radiusDp));
        return g;
    }

    /** Tombol minimalis: ramping, radius kecil, tanpa huruf tebal kecuali primer. */
    public static Button button(Context c, String label, boolean primary) {
        Button b = new Button(c);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(12.5f);
        if (primary) {
            b.setTextColor(DARK_ON_ACCENT);
            b.setBackground(round(ACCENT, 10, c));
            b.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        } else {
            b.setTextColor(TEXT);
            b.setBackground(round(CARD2, 10, c));
        }
        b.setPadding(dp(c, 10), dp(c, 5), dp(c, 10), dp(c, 5));
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        return b;
    }

    // ===== Komponen bersama antar-tab (v1.22: tampilan seragam) =====

    /** Padding halaman baku untuk semua tab: sisi 14, atas 10, bawah 16. */
    public static void pagePad(Context c, LinearLayout wrap) {
        wrap.setPadding(dp(c, 14), dp(c, 10), dp(c, 14), dp(c, 16));
    }

    /** Judul bagian baku: 16sp tebal. */
    public static TextView sectionTitle(Context c, String s) {
        return text(c, s, 16, TEXT, true);
    }

    /** Kolom isian baku (cari & formulir): kartu membulat, teks 14sp. */
    public static EditText input(Context c, String hint) {
        EditText e = new EditText(c);
        e.setHint(hint);
        e.setSingleLine(true);
        e.setTextSize(14);
        e.setTextColor(TEXT);
        e.setHintTextColor(MUTED);
        e.setBackground(round(CARD, 10, c));
        e.setPadding(dp(c, 12), dp(c, 11), dp(c, 12), dp(c, 11));
        return e;
    }

    /** Garis pemisah tipis 1dp. */
    public static View divider(Context c) {
        View v = new View(c);
        v.setBackgroundColor(CARD2);
        v.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Math.max(1, dp(c, 1) / 2)));
        return v;
    }

    public interface OnChipPick { void pick(String area); }

    /** Baris chip daerah baku (geser horizontal) untuk Beranda/Jelajah/Peta.
     *  items: pasangan {kunci daerah, label tampil} yang sudah diurutkan oleh
     *  pemanggil (lihat MainActivity.areaChips). */
    public static HorizontalScrollView chipRow(Context c, List<String[]> items,
                                               final String selected, final OnChipPick cb) {
        HorizontalScrollView hsv = new HorizontalScrollView(c);
        hsv.setHorizontalScrollBarEnabled(false);
        LinearLayout chips = row(c);
        chips.setPadding(0, dp(c, 10), 0, dp(c, 10));
        for (final String[] it : items) {
            Button chip = button(c, it[1], it[0].equals(selected));
            if (!it[0].equals(selected)) chip.setTextColor(TEXT);
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            cp.rightMargin = dp(c, 8);
            chip.setLayoutParams(cp);
            chip.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { cb.pick(it[0]); }
            });
            chips.addView(chip);
        }
        hsv.addView(chips);
        return hsv;
    }

    /** LayoutParams dengan jarak atas kecil — untuk baris teks bertumpuk. */
    public static LinearLayout.LayoutParams gapTop(Context c, int dpv) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        p.topMargin = dp(c, dpv);
        return p;
    }
}
