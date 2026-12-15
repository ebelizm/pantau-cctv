package id.pantau.cctv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/**
 * Ikon garis modern untuk navigasi bawah (v1.26) — digambar dengan Canvas
 * pada kisi 24×24 (gaya ikon outline): rumah, kompas, peta lipat, tambah,
 * dan slider pengaturan. Tanpa berkas gambar/emoji.
 */
public class NavIconView extends View {
    public static final int HOME = 0;
    public static final int EXPLORE = 1;
    public static final int MAP = 2;
    public static final int ADD = 3;
    public static final int SETTINGS = 4;

    private final int icon;
    private int color;
    private int knobFill;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();

    public NavIconView(Context c, int icon, int color) {
        super(c);
        this.icon = icon;
        this.color = color;
        this.knobFill = Ui.CARD;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
    }

    public void setColor(int color) {
        this.color = color;
        invalidate();
    }

    /** Warna isian kenop slider (mengikuti permukaan di belakang ikon). */
    public void setKnobFill(int color) {
        this.knobFill = color;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas cv) {
        super.onDraw(cv);
        float unit = Math.min(getWidth(), getHeight()) / 24f;
        float ox = (getWidth() - 24f * unit) / 2f;
        float oy = (getHeight() - 24f * unit) / 2f;
        cv.save();
        cv.translate(ox, oy);
        cv.scale(unit, unit);
        paint.setColor(color);
        paint.setStrokeWidth(1.7f);
        paint.setStyle(Paint.Style.STROKE);
        path.reset();
        switch (icon) {
            case HOME:
                path.moveTo(4.2f, 11.4f);
                path.lineTo(12f, 4.2f);
                path.lineTo(19.8f, 11.4f);
                path.moveTo(6.4f, 9.8f);
                path.lineTo(6.4f, 19.6f);
                path.lineTo(17.6f, 19.6f);
                path.lineTo(17.6f, 9.8f);
                path.moveTo(10.2f, 19.6f);
                path.lineTo(10.2f, 14.8f);
                path.lineTo(13.8f, 14.8f);
                path.lineTo(13.8f, 19.6f);
                cv.drawPath(path, paint);
                break;
            case EXPLORE:
                cv.drawCircle(12f, 12f, 8.6f, paint);
                path.moveTo(15.6f, 8.4f);
                path.lineTo(13.3f, 13.3f);
                path.lineTo(8.4f, 15.6f);
                path.lineTo(10.7f, 10.7f);
                path.close();
                cv.drawPath(path, paint);
                paint.setStyle(Paint.Style.FILL);
                cv.drawCircle(12f, 12f, 1.1f, paint);
                break;
            case MAP:
                path.moveTo(3.5f, 5.5f);
                path.lineTo(9f, 3f);
                path.lineTo(15f, 5.5f);
                path.lineTo(20.5f, 3f);
                path.lineTo(20.5f, 18.5f);
                path.lineTo(15f, 21f);
                path.lineTo(9f, 18.5f);
                path.lineTo(3.5f, 21f);
                path.close();
                path.moveTo(9f, 3f);
                path.lineTo(9f, 18.5f);
                path.moveTo(15f, 5.5f);
                path.lineTo(15f, 21f);
                cv.drawPath(path, paint);
                break;
            case ADD:
                path.moveTo(12f, 5f);
                path.lineTo(12f, 19f);
                path.moveTo(5f, 12f);
                path.lineTo(19f, 12f);
                cv.drawPath(path, paint);
                break;
            case SETTINGS:
                path.moveTo(4f, 7f);
                path.lineTo(20f, 7f);
                path.moveTo(4f, 12f);
                path.lineTo(20f, 12f);
                path.moveTo(4f, 17f);
                path.lineTo(20f, 17f);
                cv.drawPath(path, paint);
                float[][] knobs = {{9f, 7f}, {15f, 12f}, {7.5f, 17f}};
                for (float[] k : knobs) {
                    paint.setStyle(Paint.Style.FILL);
                    paint.setColor(knobFill);
                    cv.drawCircle(k[0], k[1], 2.3f, paint);
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setColor(color);
                    cv.drawCircle(k[0], k[1], 2.3f, paint);
                }
                break;
            default:
                break;
        }
        cv.restore();
    }
}
