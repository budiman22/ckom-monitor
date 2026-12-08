package id.ckom.monitor;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

/**
 * Visual mini untuk kartu tema "Papan Dasbor" (v1.3):
 * - MODE_ARC: speedometer (busur 270 derajat, ala widget referensi Mbps).
 * - MODE_BAR: bar horizontal membulat.
 * - MODE_PIE: lingkaran dengan irisan terisi sebanding persen.
 *
 * Warna diisi dari MainActivity (palet sama dengan gauge lingkaran).
 * Matematika murni (sweepFor/fractionFor) tidak menyentuh android.graphics,
 * jadi bisa diuji offline di JVM.
 */
public class MiniVisualView extends View {

    public static final int MODE_ARC = 0;
    public static final int MODE_BAR = 1;
    public static final int MODE_PIE = 2;

    /** Busur penuh speedometer (derajat), mulai dari 135 derajat. */
    private static final float ARC_TOTAL = 270f;
    private static final float ARC_START = 135f;

    private static final int TRACK_COLOR = 0xFFE0E0E0;
    private static final int TRACK_COLOR_DARK = 0xFF3A4048;
    private static final int HOLE_COLOR = 0xFFFFFFFF;
    private static final int HOLE_COLOR_DARK = 0xFF23272E;

    private int mode = MODE_ARC;
    private double value = 0; // persen 0-100
    private int color = 0xFF4CAF50;
    private int trackColor = TRACK_COLOR;
    private int holeColor = HOLE_COLOR;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public MiniVisualView(Context context) {
        super(context);
    }

    public MiniVisualView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public void setMode(int mode) {
        this.mode = mode;
        invalidate();
    }

    public void setValue(double value) {
        this.value = clamp(value);
        invalidate();
    }

    public void setColor(int color) {
        this.color = color;
        invalidate();
    }

    /** Varian gelap (kartu abu gelap): trek lebih gelap + lubang donat gelap. */
    public void setDark(boolean dark) {
        trackColor = dark ? TRACK_COLOR_DARK : TRACK_COLOR;
        holeColor = dark ? HOLE_COLOR_DARK : HOLE_COLOR;
        invalidate();
    }

    /** Sudut sapuan speedometer (0-270) untuk persen tertentu. */
    public static float sweepFor(double pct) {
        return (float) (ARC_TOTAL * clamp(pct) / 100.0);
    }

    /** Sudut sapuan pie (0-360) untuk persen tertentu. */
    public static float pieSweepFor(double pct) {
        return (float) (360.0 * clamp(pct) / 100.0);
    }

    /** Fraksi 0-1 untuk bar, dari persen tertentu. */
    public static float fractionFor(double pct) {
        return (float) (clamp(pct) / 100.0);
    }

    private static double clamp(double v) {
        if (v < 0) {
            return 0;
        }
        if (v > 100) {
            return 100;
        }
        return v;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }
        switch (mode) {
            case MODE_BAR:
                drawBar(canvas, w, h);
                break;
            case MODE_PIE:
                drawPie(canvas, w, h);
                break;
            case MODE_ARC:
            default:
                drawArc(canvas, w, h);
                break;
        }
    }

    /** Speedometer: busur trek abu-abu + busur warna sebanding nilai. */
    private void drawArc(Canvas canvas, int w, int h) {
        float density = getResources().getDisplayMetrics().density;
        float stroke = Math.max(7f * density, h * 0.14f);
        float r = Math.min(w / 2f, h * 0.62f) - stroke / 2f - 2f * density;
        if (r <= 0) {
            return;
        }
        float cx = w / 2f;
        float cy = h * 0.58f;
        RectF oval = new RectF(cx - r, cy - r, cx + r, cy + r);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(stroke);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setColor(trackColor);
        canvas.drawArc(oval, ARC_START, ARC_TOTAL, false, paint);

        float sweep = sweepFor(value);
        if (sweep > 0) {
            paint.setColor(color);
            canvas.drawArc(oval, ARC_START, sweep, false, paint);
        }
    }

    /** Bar horizontal membulat: trek abu-abu + isi warna sebanding nilai. */
    private void drawBar(Canvas canvas, int w, int h) {
        float density = getResources().getDisplayMetrics().density;
        float barH = Math.min(h, 10f * density);
        float top = (h - barH) / 2f;
        float radius = barH / 2f;

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(trackColor);
        canvas.drawRoundRect(0, top, w, top + barH, radius, radius, paint);

        float frac = fractionFor(value);
        if (frac > 0) {
            paint.setColor(color);
            float fillW = Math.max(w * frac, barH);
            canvas.drawRoundRect(0, top, fillW, top + barH, radius, radius, paint);
        }
    }

    /** Pie: lingkaran trek abu-abu + irisan warna sebanding nilai. */
    private void drawPie(Canvas canvas, int w, int h) {
        float density = getResources().getDisplayMetrics().density;
        float r = Math.min(w, h) / 2f - 2f * density;
        if (r <= 0) {
            return;
        }
        float cx = w / 2f;
        float cy = h / 2f;
        RectF oval = new RectF(cx - r, cy - r, cx + r, cy + r);

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(trackColor);
        canvas.drawCircle(cx, cy, r, paint);

        float sweep = pieSweepFor(value);
        if (sweep > 0) {
            paint.setColor(color);
            canvas.drawArc(oval, -90f, sweep, true, paint);
            // Lubang tengah supaya pie terlihat seperti donat.
            paint.setColor(holeColor);
            canvas.drawCircle(cx, cy, r * 0.55f, paint);
        }
    }
}
