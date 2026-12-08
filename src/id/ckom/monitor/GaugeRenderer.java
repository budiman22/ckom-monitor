package id.ckom.monitor;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;

import java.util.Random;

/**
 * Menggambar gauge lingkaran ala gambar referensi: latar gelap berbintang,
 * cincin 6 sektor warna (arc terisi sebanding persen), label persen di
 * sekeliling, tanggal + jam + uptime di tengah.
 *
 * Satu kode gambar dipakai aplikasi (CircularGaugeView) dan widget
 * (Bitmap lewat drawToBitmap, karena widget tidak bisa memakai View).
 * Widget: latar transparan (tanpa latar gelap/bintang) + bayangan teks
 * supaya terbaca di atas wallpaper.
 */
public final class GaugeRenderer {

    private static final int BG = 0xFF0A0E14;
    private static final int OUTER_RING = 0xFF29B6F6;
    private static final int TRACK = 0xFF263238;
    private static final int DOT = 0xFF4FC3F7;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int GRAY = 0xFF9E9E9E;
    private static final int OFFLINE = 0xFFFFB74D;

    /** Warna sektor, urutan searah jarum jam dari kanan-atas. */
    private static final int[] COLORS = {
            0xFF4DD0E1, // CPU (cyan)
            0xFFB39DDB, // RAM (lavender)
            0xFF7E57C2, // Swap (ungu)
            0xFF9CCC65, // Root (hijau limau)
            0xFFFFB74D, // Home (oranye)
            0xFF90CAF9  // Xternal (biru muda)
    };

    /** Warna sektor varian terang (palet dasbor, digelapkan agar kontras
     *  di wallpaper terang). Dipakai widget tema "Terang (Sebelumnya)". */
    private static final int[] COLORS_LIGHT = {
            0xFF00ACC1, // CPU (cyan)
            0xFF9575CD, // RAM (lavender)
            0xFF7E57C2, // Swap (ungu)
            0xFF7CB342, // Root (hijau limau)
            0xFFFF8F00, // Home (oranye)
            0xFF42A5F5  // Xternal (biru muda)
    };

    private static final int TRACK_LIGHT = 0xFFE0E0E0;
    private static final int DOT_LIGHT = 0xFF0288D1;
    private static final int TEXT_DARK = 0xFF212121;
    private static final int TEXT_GRAY_DARK = 0xFF616161;

    private static final String[] LABELS = {"CPU", "RAM", "Swap", "Root", "Home", "Xternal"};

    private static final float SECTOR = 60f;
    private static final float GAP = 3f;

    private GaugeRenderer() {
    }

    public static double[] values(GaugeData d) {
        return new double[]{d.cpu, d.ram, d.swap, d.diskRoot, d.diskHome, d.diskXternal};
    }

    /** Render gauge menjadi Bitmap persegi (dipakai widget). Latar TRANSPARAN
     *  (ARGB_8888, tanpa latar gelap/bintang) supaya widget melayang di atas
     *  wallpaper; teks diberi bayangan gelap agar terbaca di wallpaper apa pun. */
    public static Bitmap drawToBitmap(int size, GaugeData d, long nowMillis) {
        return drawToBitmap(size, size, d, nowMillis, true, false);
    }

    /** Render gauge TERANG menjadi Bitmap persegi (dipakai widget tema
     *  "Terang (Sebelumnya)", v1.4): teks gelap + bayangan putih, trek terang,
     *  warna sektor palet dasbor — tetap latar transparan. */
    public static Bitmap drawToBitmapLight(int size, GaugeData d, long nowMillis) {
        return drawToBitmap(size, size, d, nowMillis, true, true);
    }

    /** Render gauge TERANG menjadi Bitmap persegi panjang (v1.5). */
    public static Bitmap drawToBitmapLight(int w, int h, GaugeData d,
                                           long nowMillis) {
        return drawToBitmap(w, h, d, nowMillis, true, true);
    }

    // ---- Tata letak persegi panjang (v1.5, murni, bisa diuji offline) ----

    /** True bila kanvas cukup memanjang untuk tata letak gauge + daftar
     *  metrik berdampingan (aspek > 1.4). */
    public static boolean isWideLayout(float aspect) {
        return aspect > 1.4f;
    }

    /**
     * Sisi gauge persegi: pada kanvas memanjang = tinggi kanvas (gauge di
     * kiri, sisi = h); pada kanvas persegi/tegak = sisi terpendek.
     */
    public static int gaugeSideFor(int w, int h) {
        return isWideLayout((float) w / h) ? h : Math.min(w, h);
    }

    /** Jarak (px) antara gauge kiri dan panel metrik kanan (mode memanjang). */
    public static int panelPadFor(int h) {
        return Math.round(10f * h / 360f);
    }

    /** X awal panel metrik kanan = sisi kanan gauge + jarak. */
    public static int panelXFor(int w, int h) {
        return gaugeSideFor(w, h) + panelPadFor(h);
    }

    /** Jumlah kolom daftar metrik dari lebar panel: >= 300px -> 2 kolom. */
    public static int panelColsFor(int panelW) {
        return panelW >= 300 ? 2 : 1;
    }

    /** Jumlah baris daftar metrik: 2 kolom -> 3 baris, 1 kolom -> 6 baris. */
    public static int metricRowsFor(int panelCols) {
        return panelCols == 2 ? 3 : 6;
    }

    /** Tinggi satu baris daftar metrik (tinggi kanvas dibagi jumlah baris). */
    public static float metricRowH(int h, int rows) {
        return h / (float) rows;
    }

    /**
     * Render gauge menjadi Bitmap persegi panjang (v1.5), latar TRANSPARAN.
     * - Memanjang (aspek > 1.4): gauge persegi di KIRI (sisi = h, memakai
     *   draw persegi yang sudah ada), daftar ringkas 6 metrik di KANAN.
     * - Persegi/tegak: gauge persegi dipusatkan di kanvas (sisi = min(w,h)),
     *   sama seperti v1.4.
     */
    public static Bitmap drawToBitmap(int w, int h, GaugeData d, long nowMillis,
                                      boolean transparent, boolean light) {
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        float aspect = (float) w / h;
        if (isWideLayout(aspect)) {
            int side = gaugeSideFor(w, h);
            c.save();
            draw(c, side, d, nowMillis, transparent, light);
            c.restore();
            drawMetricList(c, w, h, d, transparent, light);
        } else {
            int side = gaugeSideFor(w, h);
            c.save();
            c.translate((w - side) / 2f, (h - side) / 2f);
            draw(c, side, d, nowMillis, transparent, light);
            c.restore();
        }
        return bmp;
    }

    /**
     * Daftar ringkas 6 metrik di kanan gauge (mode memanjang): tiap sel
     * berisi titik warna + label + persen + bar tipis. 2 kolom x 3 baris
     * bila panel cukup lebar, 1 kolom x 6 baris bila sempit.
     */
    private static void drawMetricList(Canvas c, int w, int h, GaugeData d,
                                       boolean transparent, boolean light) {
        float scale = h / 360f;
        int pad = panelPadFor(h);
        float x0 = panelXFor(w, h);
        float x1 = w - pad;
        float panelW = x1 - x0;
        if (panelW <= 0) {
            return;
        }
        int cols = panelColsFor((int) panelW);
        int rows = metricRowsFor(cols);
        float rowH = metricRowH(h, rows);
        float cellW = panelW / cols;

        final int[] sectorColors = light ? COLORS_LIGHT : COLORS;
        final int textColor = light ? TEXT_DARK : WHITE;
        final int trackColor = light ? TRACK_LIGHT : TRACK;
        final int shadowColor = light ? 0xB3FFFFFF : 0xCC000000;

        double[] vals = values(d);
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        for (int i = 0; i < 6; i++) {
            int col = i % cols;
            int row = i / cols;
            float cx = x0 + col * cellW;
            float cy = row * rowH;
            float ix = cx + 8f * scale;            // tepi kiri isi sel
            float rx = cx + cellW - 8f * scale;    // tepi kanan isi sel
            float textBase = cy + rowH * 0.40f;

            // Titik warna.
            p.setStyle(Paint.Style.FILL);
            p.setColor(sectorColors[i]);
            c.drawCircle(ix + 5f * scale, textBase - 5f * scale,
                    5f * scale, p);

            // Label (kiri) + persen (kanan).
            tp.setTextAlign(Paint.Align.LEFT);
            tp.setColor(textColor);
            tp.setTextSize(15f * scale);
            if (transparent) {
                tp.setShadowLayer(3f * scale, 0, 1.5f * scale, shadowColor);
            }
            c.drawText(LABELS[i], ix + 16f * scale, textBase, tp);
            tp.setTextAlign(Paint.Align.RIGHT);
            tp.setFakeBoldText(true);
            c.drawText(FormatUtil.pct(clamp(vals[i])), rx, textBase, tp);
            tp.setFakeBoldText(false);

            // Bar tipis di bawah teks.
            float barTop = cy + rowH * 0.58f;
            float barH = 6f * scale;
            float barX0 = ix + 16f * scale;
            p.setStyle(Paint.Style.FILL);
            p.setColor(trackColor);
            c.drawRoundRect(new android.graphics.RectF(barX0, barTop, rx,
                    barTop + barH), barH / 2f, barH / 2f, p);
            float frac = (float) (clamp(vals[i]) / 100.0);
            if (frac > 0) {
                p.setColor(sectorColors[i]);
                float fillW = Math.max((rx - barX0) * frac, barH);
                c.drawRoundRect(new android.graphics.RectF(barX0, barTop,
                        barX0 + fillW, barTop + barH), barH / 2f, barH / 2f, p);
            }
        }
    }

    /** Gambar gauge ke canvas persegi (lebar = tinggi = size), latar gelap. */
    public static void draw(Canvas c, int size, GaugeData d, long nowMillis) {
        draw(c, size, d, nowMillis, false, false);
    }

    /**
     * Gambar gauge ke canvas persegi (lebar = tinggi = size).
     * @param transparent true untuk widget: tanpa latar gelap/bintang,
     *                    teks diberi bayangan gelap.
     */
    public static void draw(Canvas c, int size, GaugeData d, long nowMillis,
                            boolean transparent) {
        draw(c, size, d, nowMillis, transparent, false);
    }

    /**
     * Gambar gauge ke canvas persegi (lebar = tinggi = size).
     * @param transparent true untuk widget: tanpa latar gelap/bintang.
     * @param light true untuk varian terang: teks gelap + bayangan putih,
     *              trek terang, warna sektor palet dasbor.
     */
    public static void draw(Canvas c, int size, GaugeData d, long nowMillis,
                            boolean transparent, boolean light) {
        float scale = size / 360f;
        float cx = size / 2f;
        float cy = size / 2f;

        // Palet varian terang (widget tema "Terang"): sektor palet dasbor,
        // trek terang, titik biru tua, teks gelap + bayangan putih.
        final int[] sectorColors = light ? COLORS_LIGHT : COLORS;
        final int trackColor = light ? TRACK_LIGHT : TRACK;
        final int dotColor = light ? DOT_LIGHT : DOT;
        final int centerColor = light ? TEXT_DARK : WHITE;
        final int centerGray = light ? TEXT_GRAY_DARK : GRAY;
        final int shadowColor = light ? 0xB3FFFFFF : 0xCC000000;

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        // Latar gelap + bintang (aplikasi saja; widget transparan)
        if (!transparent) {
            c.drawColor(BG);
            drawStars(c, size, scale);
        }

        float pad = 6f * scale;
        float R = size / 2f - pad;

        // Cincin luar tipis (biru)
        p.setStyle(Paint.Style.STROKE);
        p.setColor(OUTER_RING);
        p.setStrokeWidth(2f * scale);
        p.setAlpha(180);
        c.drawCircle(cx, cy, R, p);
        p.setAlpha(255);

        // Geometri cincin tebal
        float ringStroke = 30f * scale;
        float ringR = R - ringStroke / 2f - 4f * scale;
        android.graphics.RectF oval =
                new android.graphics.RectF(cx - ringR, cy - ringR, cx + ringR, cy + ringR);

        double[] vals = values(d);

        // Trek sektor (latar tiap sektor, warna gelap)
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(ringStroke);
        p.setStrokeCap(Paint.Cap.BUTT);
        p.setColor(trackColor);
        for (int i = 0; i < 6; i++) {
            float start = -90f + i * SECTOR + GAP / 2f;
            c.drawArc(oval, start, SECTOR - GAP, false, p);
        }

        // Arc terisi sebanding persen (0-100% dari sektor itu)
        for (int i = 0; i < 6; i++) {
            double pct = clamp(vals[i]);
            if (pct <= 0) {
                continue;
            }
            float start = -90f + i * SECTOR + GAP / 2f;
            float sweep = (float) ((SECTOR - GAP) * pct / 100.0);
            p.setColor(sectorColors[i]);
            c.drawArc(oval, start, sweep, false, p);
        }

        // Lingkaran titik-titik di dalam cincin
        float dotR = ringR - ringStroke / 2f - 12f * scale;
        p.setStyle(Paint.Style.FILL);
        p.setColor(dotColor);
        for (int a = 0; a < 360; a += 5) {
            double rad = Math.toRadians(a);
            float x = cx + (float) (dotR * Math.cos(rad));
            float y = cy + (float) (dotR * Math.sin(rad));
            p.setAlpha(110);
            c.drawCircle(x, y, 1.6f * scale, p);
        }
        p.setAlpha(255);

        // Label tiap sektor + garis bawah (warna sama dengan sektornya)
        float labelR = dotR - 34f * scale;
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setTextAlign(Paint.Align.CENTER);
        tp.setFakeBoldText(true);
        tp.setTextSize(12.5f * scale);
        if (transparent) {
            // Bayangan supaya label terbaca di atas wallpaper apa pun
            // (gelap untuk varian gelap, putih untuk varian terang).
            tp.setShadowLayer(3f * scale, 0, 1.5f * scale, shadowColor);
        }
        Paint up = new Paint(Paint.ANTI_ALIAS_FLAG);
        up.setStyle(Paint.Style.STROKE);
        up.setStrokeWidth(2f * scale);
        for (int i = 0; i < 6; i++) {
            float mid = (float) Math.toRadians(-60 + i * 60);
            float x = cx + labelR * (float) Math.cos(mid);
            float y = cy + labelR * (float) Math.sin(mid);
            String text = LABELS[i] + " " + FormatUtil.pct(clamp(vals[i]));
            tp.setColor(sectorColors[i]);
            c.drawText(text, x, y, tp);
            float w = tp.measureText(text);
            up.setColor(sectorColors[i]);
            c.drawLine(x - w / 2f, y + 5f * scale, x + w / 2f, y + 5f * scale, up);
        }

        // Tengah: tanggal, titik biru, jam, uptime, (offline)
        Paint cp = new Paint(Paint.ANTI_ALIAS_FLAG);
        cp.setTextAlign(Paint.Align.CENTER);
        cp.setColor(centerColor);
        cp.setTextSize(15f * scale);
        if (transparent) {
            cp.setShadowLayer(3f * scale, 0, 1.5f * scale, shadowColor);
        }
        c.drawText(FormatUtil.dateId(nowMillis), cx, cy - 26f * scale, cp);

        p.setStyle(Paint.Style.FILL);
        p.setColor(OUTER_RING);
        c.drawCircle(cx, cy - 8f * scale, 4f * scale, p);

        cp.setFakeBoldText(true);
        cp.setTextSize(22f * scale);
        c.drawText(FormatUtil.timeHMS(nowMillis), cx, cy + 16f * scale, cp);

        cp.setFakeBoldText(false);
        cp.setColor(centerGray);
        cp.setTextSize(12f * scale);
        String uptime = d.uptimeSec > 0
                ? "Nyala " + FormatUtil.uptime(d.uptimeSec) : "Nyala --";
        c.drawText(uptime, cx, cy + 36f * scale, cp);

        if (d.offline) {
            cp.setColor(OFFLINE);
            cp.setTextSize(11f * scale);
            c.drawText("offline", cx, cy + 54f * scale, cp);
        }
    }

    /** Titik-titik bintang halus; seed tetap supaya tidak berkedip tiap gambar ulang. */
    private static void drawStars(Canvas c, int size, float scale) {
        Random rnd = new Random(1234L);
        Paint sp = new Paint(Paint.ANTI_ALIAS_FLAG);
        sp.setStyle(Paint.Style.FILL);
        sp.setColor(WHITE);
        for (int i = 0; i < 90; i++) {
            float x = rnd.nextFloat() * size;
            float y = rnd.nextFloat() * size;
            float r = (0.6f + rnd.nextFloat() * 1.2f) * scale;
            sp.setAlpha(60 + rnd.nextInt(140));
            c.drawCircle(x, y, r, sp);
        }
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
}
