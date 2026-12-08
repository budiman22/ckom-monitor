package id.ckom.monitor;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

/**
 * Menggambar widget gaya "Papan Dasbor" (v1.4) ke Bitmap: grid kartu-kartu
 * membulat (CPU, RAM, Swap, Root, Home, Xternal + kartu jam/uptime) seperti
 * layout dasbor aplikasi. Latar Bitmap TRANSPARAN (ARGB_8888); kartu sendiri
 * digambar berisi (putih di varian terang, abu gelap di varian gelap).
 *
 * Varian gelap/terang mengikuti mode malam HP (night) — sama seperti tema
 * dasbor di aplikasi. Matematika tata letak (pad/gap/cardW/...) murni
 * (tanpa android.graphics) sehingga bisa diuji offline di JVM.
 */
public final class DashboardWidgetRenderer {

    // Warna kartu — sama dengan layout dasbor aplikasi (v1.3).
    private static final int CARD_LIGHT = 0xFFFFFFFF;
    private static final int CARD_DARK = 0xFF23272E;
    private static final int LABEL_LIGHT = 0xFF757575;
    private static final int LABEL_DARK = 0xFF9E9E9E;
    private static final int VALUE_LIGHT = 0xFF212121;
    private static final int VALUE_DARK = 0xFFECECEC;
    private static final int SUB_LIGHT = 0xFF757575;
    private static final int SUB_DARK = 0xFF9E9E9E;
    private static final int TRACK_LIGHT = 0xFFE0E0E0;
    private static final int TRACK_DARK = 0xFF3A4048;
    private static final int HOLE_LIGHT = 0xFFFFFFFF;
    private static final int HOLE_DARK = 0xFF23272E;
    private static final int OFFLINE = 0xFFFFB74D;

    /** Warna metrik — palet sama dengan kartu dasbor aplikasi. */
    private static final int[] COLORS = {
            0xFF00ACC1, // CPU (cyan)
            0xFF9575CD, // RAM (lavender)
            0xFF7E57C2, // Swap (ungu)
            0xFF7CB342, // Root (hijau limau)
            0xFFFF8F00, // Home (oranye)
            0xFF42A5F5  // Xternal (biru muda)
    };

    private static final String[] LABELS = {"CPU", "RAM", "Swap", "Root", "Home", "Xternal"};

    /** Mode visual mini per kartu, sama seperti MiniVisualView. */
    private static final int[] MODES = {
            MiniVisualView.MODE_ARC,  // CPU: speedometer
            MiniVisualView.MODE_BAR,  // RAM: bar
            MiniVisualView.MODE_BAR,  // Swap: bar
            MiniVisualView.MODE_PIE,  // Root: pie donat
            MiniVisualView.MODE_PIE,  // Home: pie donat
            MiniVisualView.MODE_PIE   // Xternal: pie donat
    };

    /** Acuan ukuran: semua geometri diskalakan dari kanvas 640px. */
    private static final float REF = 640f;

    private DashboardWidgetRenderer() {
    }

    // ---- Tata letak murni (bisa diuji offline) ----

    public static int pad(int size) {
        return Math.round(16f * size / REF);
    }

    public static int gap(int size) {
        return Math.round(12f * size / REF);
    }

    public static int clockH(int size) {
        return Math.round(92f * size / REF);
    }

    public static int cardW(int size) {
        return (size - 2 * pad(size) - gap(size)) / 2;
    }

    public static int cardH(int size) {
        return (size - 2 * pad(size) - clockH(size) - 3 * gap(size)) / 3;
    }

    public static int cardX(int col, int size) {
        return pad(size) + col * (cardW(size) + gap(size));
    }

    public static int cardY(int row, int size) {
        return pad(size) + row * (cardH(size) + gap(size));
    }

    public static int clockY(int size) {
        return pad(size) + 3 * (cardH(size) + gap(size));
    }

    // ---- Tata letak persegi panjang (v1.5, murni, bisa diuji offline) ----
    // Widget yang ditarik memanjang/tegak: jumlah kolom mengikuti rasio
    // aspek kanvas (w/h). Skala teks/visual mengikuti sisi terpendek
    // kanvas, supaya proporsi sama seperti tata letak persegi 640px.

    /** Jumlah kolom dari rasio aspek: >=1.6 -> 4, >=1.15 -> 3, lainnya 2. */
    public static int colsFor(float aspect) {
        if (aspect >= 1.6f) {
            return 4;
        }
        if (aspect >= 1.15f) {
            return 3;
        }
        return 2;
    }

    /** Skala acuan dari sisi terpendek kanvas (1.0 pada kanvas 640px). */
    public static float scaleFor(int w, int h) {
        return Math.min(w, h) / REF;
    }

    public static int padRect(int w, int h) {
        return Math.round(16f * scaleFor(w, h));
    }

    public static int gapRect(int w, int h) {
        return Math.round(12f * scaleFor(w, h));
    }

    public static int clockHRect(int w, int h) {
        return Math.round(92f * scaleFor(w, h));
    }

    /** Lebar kartu: kanvas dibagi cols kolom dengan pad tepi + gap antar kolom. */
    public static int cardWRect(int w, int cols, int pad, int gap) {
        return (w - 2 * pad - (cols - 1) * gap) / cols;
    }

    /**
     * Tinggi kartu: kanvas dibagi rows baris metrik dengan pad tepi +
     * gap antar baris + kartu jam (clockH, 0 bila tidak ada).
     * Jumlah gap: rows-1 antar baris metrik, ditambah 1 gap sebelum kartu
     * jam bila ada (clockH > 0). Pembagian bulat ke bawah menjaga kartu
     * terakhir tetap di dalam kanvas.
     */
    public static int cardHRect(int h, int rows, int pad, int gap, int clockH) {
        int gaps = clockH > 0 ? rows : rows - 1;
        return (h - 2 * pad - gaps * gap - clockH) / rows;
    }

    public static int cardXRect(int col, int pad, int cardW, int gap) {
        return pad + col * (cardW + gap);
    }

    public static int cardYRect(int row, int pad, int cardH, int gap) {
        return pad + row * (cardH + gap);
    }

    public static int clockYRect(int rows, int pad, int cardH, int gap) {
        return pad + rows * (cardH + gap);
    }

    /**
     * Skala isi kartu dari ukuran sel, relatif terhadap kartu acuan
     * 298x160px (kartu persegi 640px, skala 1.0). Isi kartu (label 17,
     * angka 42, visual 40, sub 15 + jarak) setinggi ~147*skala, jadi
     * selalu muat bila skala <= cardH/160 dan selebar kartu acuan.
     */
    public static float cellScale(float cardW, float cardH) {
        return Math.min(cardW / 298f, cardH / 160f);
    }

    /** True bila sub-label masih muat di sel setinggi cardH (skala sel). */
    public static boolean subFits(float cardH, float scale) {
        return 147f * scale <= cardH;
    }

    // ---- Render ----

    /** Render widget dasbor menjadi Bitmap persegi transparan. */
    public static Bitmap drawToBitmap(int size, GaugeData d, long nowMillis,
                                      boolean night) {
        return drawToBitmap(size, size, d, nowMillis, night);
    }

    /**
     * Render widget dasbor menjadi Bitmap persegi panjang transparan (v1.5).
     * Kanvas persegi (w == h) memakai tata letak LAMA persis (draw);
     * kanvas memanjang/tegak memakai drawRect dengan jumlah kolom
     * mengikuti rasio aspek.
     */
    public static Bitmap drawToBitmap(int w, int h, GaugeData d, long nowMillis,
                                      boolean night) {
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        if (w == h) {
            draw(c, w, d, nowMillis, night);
        } else {
            drawRect(c, w, h, d, nowMillis, night);
        }
        return bmp;
    }

    /**
     * Gambar grid kartu dasbor ke canvas persegi panjang (v1.5).
     * - cols=4 (memanjang, aspek >= 1.6): 2 baris x 4 kolom = 8 sel.
     *   Baris 1: CPU, RAM, Swap, Jam. Baris 2: Root, Home, Xternal, Uptime.
     * - cols=3 (sedang, aspek >= 1.15): 6 kartu metrik 2x3 + kartu jam
     *   lebar penuh di bawah.
     * - cols=2 (tegak): struktur LAMA (3 baris x 2 kolom + kartu jam
     *   lebar penuh), hanya geometrinya mengikuti tinggi kanvas.
     */
    public static void drawRect(Canvas c, int w, int h, GaugeData d,
                                long nowMillis, boolean night) {
        float aspect = (float) w / h;
        int cols = colsFor(aspect);
        int rows = cols == 2 ? 3 : 2;
        int pad = padRect(w, h);
        int gap = gapRect(w, h);
        int clockH = cols == 4 ? 0 : clockHRect(w, h);
        int cardW = cardWRect(w, cols, pad, gap);
        int cardH = cardHRect(h, rows, pad, gap, clockH);

        final int cardColor = night ? CARD_DARK : CARD_LIGHT;
        final int labelColor = night ? LABEL_DARK : LABEL_LIGHT;
        final int valueColor = night ? VALUE_DARK : VALUE_LIGHT;
        final int subColor = night ? SUB_DARK : SUB_LIGHT;
        final int trackColor = night ? TRACK_DARK : TRACK_LIGHT;
        final int holeColor = night ? HOLE_DARK : HOLE_LIGHT;

        double[] vals = GaugeRenderer.values(d);
        String[] subs = subLabels(d);
        float cellS = cellScale(cardW, cardH);
        boolean showSub = subFits(cardH, cellS);

        if (cols == 4) {
            // 8 sel: metrik 0-2 + jam di baris 1, metrik 3-5 + uptime di baris 2.
            for (int cell = 0; cell < 8; cell++) {
                int col = cell % 4;
                int row = cell / 4;
                float x = cardXRect(col, pad, cardW, gap);
                float y = cardYRect(row, pad, cardH, gap);
                drawCard(c, x, y, cardW, cardH, cardColor, cellS);
                if (cell == 3) {
                    drawClockCell(c, x, y, cardW, cardH, nowMillis,
                            labelColor, valueColor, subColor, cellS);
                } else if (cell == 7) {
                    drawUptimeCell(c, x, y, cardW, cardH, d,
                            labelColor, valueColor, subColor, cellS);
                } else {
                    int i = cell < 3 ? cell : cell - 1;
                    drawMetric(c, x, y, cardW, cardH, LABELS[i], vals[i],
                            subs[i], COLORS[i], MODES[i], labelColor, valueColor,
                            subColor, trackColor, holeColor, cellS, showSub);
                }
            }
            return;
        }

        // cols 2 atau 3: 6 kartu metrik + kartu jam lebar penuh di bawah.
        for (int i = 0; i < 6; i++) {
            int col = i % cols;
            int row = i / cols;
            float x = cardXRect(col, pad, cardW, gap);
            float y = cardYRect(row, pad, cardH, gap);
            drawCard(c, x, y, cardW, cardH, cardColor, cellS);
            drawMetric(c, x, y, cardW, cardH, LABELS[i], vals[i], subs[i],
                    COLORS[i], MODES[i], labelColor, valueColor, subColor,
                    trackColor, holeColor, cellS, showSub);
        }
        float cx = pad;
        float cy = clockYRect(rows, pad, cardH, gap);
        float cw = w - 2 * pad;
        float ch = clockH;
        drawCard(c, cx, cy, cw, ch, cardColor, cellS);
        float clockS = Math.min(cw / 608f, ch / 92f);
        drawClock(c, cx, cy, cw, ch, d, nowMillis,
                labelColor, valueColor, subColor, clockS);
    }

    /** Sel jam ringkas (mode memanjang): tanggal kecil + jam besar. */
    private static void drawClockCell(Canvas c, float x, float y, float w, float h,
                                      long nowMillis,
                                      int labelColor, int valueColor, int subColor,
                                      float scale) {
        float ip = 14f * scale;
        float tx = x + ip;
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setTextAlign(Paint.Align.LEFT);
        tp.setColor(labelColor);
        tp.setTextSize(15f * scale);
        float dateBase = y + ip + 15f * scale;
        c.drawText(FormatUtil.dateId(nowMillis), tx, dateBase, tp);
        tp.setColor(valueColor);
        tp.setFakeBoldText(true);
        tp.setTextSize(36f * scale);
        c.drawText(FormatUtil.timeHMS(nowMillis), tx,
                dateBase + 6f * scale + 36f * scale, tp);
        tp.setFakeBoldText(false);
    }

    /** Sel uptime ringkas (mode memanjang): label + "Nyala X" (+ offline). */
    private static void drawUptimeCell(Canvas c, float x, float y, float w, float h,
                                       GaugeData d,
                                       int labelColor, int valueColor, int subColor,
                                       float scale) {
        float ip = 14f * scale;
        float tx = x + ip;
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setTextAlign(Paint.Align.LEFT);
        tp.setColor(labelColor);
        tp.setTextSize(15f * scale);
        float labelBase = y + ip + 15f * scale;
        c.drawText("Uptime", tx, labelBase, tp);
        tp.setColor(valueColor);
        tp.setFakeBoldText(true);
        tp.setTextSize(30f * scale);
        String uptime = d.uptimeSec > 0
                ? FormatUtil.uptime(d.uptimeSec) : "--";
        c.drawText(uptime, tx, labelBase + 6f * scale + 30f * scale, tp);
        tp.setFakeBoldText(false);
        if (d.offline) {
            tp.setColor(OFFLINE);
            tp.setTextSize(15f * scale);
            c.drawText("offline", tx,
                    labelBase + 6f * scale + 30f * scale + 22f * scale, tp);
        }
    }

    /** Gambar grid kartu dasbor ke canvas persegi (lebar = tinggi = size). */
    public static void draw(Canvas c, int size, GaugeData d, long nowMillis,
                            boolean night) {
        float scale = size / REF;
        final int cardColor = night ? CARD_DARK : CARD_LIGHT;
        final int labelColor = night ? LABEL_DARK : LABEL_LIGHT;
        final int valueColor = night ? VALUE_DARK : VALUE_LIGHT;
        final int subColor = night ? SUB_DARK : SUB_LIGHT;
        final int trackColor = night ? TRACK_DARK : TRACK_LIGHT;
        final int holeColor = night ? HOLE_DARK : HOLE_LIGHT;

        double[] vals = GaugeRenderer.values(d);
        String[] subs = subLabels(d);

        // 3 baris x 2 kolom kartu metrik.
        for (int i = 0; i < 6; i++) {
            int col = i % 2;
            int row = i / 2;
            float x = cardX(col, size);
            float y = cardY(row, size);
            float w = cardW(size);
            float h = cardH(size);
            drawCard(c, x, y, w, h, cardColor, scale);
            drawMetric(c, x, y, w, h, LABELS[i], vals[i], subs[i], COLORS[i],
                    MODES[i], labelColor, valueColor, subColor, trackColor,
                    holeColor, scale);
        }

        // Kartu jam/tanggal + uptime (lebar penuh).
        float cx = pad(size);
        float cy = clockY(size);
        float cw = size - 2 * pad(size);
        float ch = clockH(size);
        drawCard(c, cx, cy, cw, ch, cardColor, scale);
        drawClock(c, cx, cy, cw, ch, d, nowMillis,
                labelColor, valueColor, subColor, scale);
    }

    /** Kartu membulat berisi + bayangan halus (supaya terpisah dari wallpaper). */
    private static void drawCard(Canvas c, float x, float y, float w, float h,
                                 int color, float scale) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        p.setShadowLayer(6f * scale, 0, 2f * scale, 0x22000000);
        RectF r = new RectF(x, y, x + w, y + h);
        c.drawRoundRect(r, 20f * scale, 20f * scale, p);
    }

    /** Isi satu kartu metrik: label, angka besar, visual mini, sub-label. */
    private static void drawMetric(Canvas c, float x, float y, float w, float h,
                                   String label, double pct, String sub, int color,
                                   int mode, int labelColor, int valueColor,
                                   int subColor, int trackColor, int holeColor,
                                   float scale) {
        drawMetric(c, x, y, w, h, label, pct, sub, color, mode, labelColor,
                valueColor, subColor, trackColor, holeColor, scale, true);
    }

    /** Isi satu kartu metrik; sub-label disembunyikan bila showSub false
     *  (sel terlalu pendek, v1.5). */
    private static void drawMetric(Canvas c, float x, float y, float w, float h,
                                   String label, double pct, String sub, int color,
                                   int mode, int labelColor, int valueColor,
                                   int subColor, int trackColor, int holeColor,
                                   float scale, boolean showSub) {
        float ip = 14f * scale; // padding dalam kartu
        float tx = x + ip;

        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setTextAlign(Paint.Align.LEFT);

        // Label kecil.
        tp.setColor(labelColor);
        tp.setTextSize(17f * scale);
        float labelBase = y + ip + 17f * scale;
        c.drawText(label, tx, labelBase, tp);

        // Angka besar.
        tp.setColor(valueColor);
        tp.setFakeBoldText(true);
        tp.setTextSize(42f * scale);
        float valueBase = labelBase + 6f * scale + 42f * scale;
        c.drawText(FormatUtil.pct(clamp(pct)), tx, valueBase, tp);
        tp.setFakeBoldText(false);

        // Visual mini (arc / bar / pie) di bawah angka.
        float vx = tx;
        float vy = valueBase + 7f * scale;
        float vw = w - 2 * ip;
        float vh = 40f * scale;
        drawVisual(c, vx, vy, vw, vh, mode, clamp(pct), color, trackColor,
                holeColor, scale);

        // Sub-label (bila muat).
        if (showSub) {
            tp.setColor(subColor);
            tp.setTextSize(15f * scale);
            c.drawText(sub, tx, vy + vh + 6f * scale + 15f * scale, tp);
        }
    }

    /** Visual mini (arc / bar / pie) — matematika sama seperti MiniVisualView. */
    private static void drawVisual(Canvas c, float x, float y, float w, float h,
                                   int mode, double pct, int color,
                                   int trackColor, int holeColor, float scale) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        if (mode == MiniVisualView.MODE_BAR) {
            float barH = Math.min(h, 10f * scale);
            float top = y + (h - barH) / 2f;
            float radius = barH / 2f;
            p.setStyle(Paint.Style.FILL);
            p.setColor(trackColor);
            c.drawRoundRect(new RectF(x, top, x + w, top + barH),
                    radius, radius, p);
            float frac = MiniVisualView.fractionFor(pct);
            if (frac > 0) {
                p.setColor(color);
                float fillW = Math.max(w * frac, barH);
                c.drawRoundRect(new RectF(x, top, x + fillW, top + barH),
                        radius, radius, p);
            }
            return;
        }
        if (mode == MiniVisualView.MODE_PIE) {
            float r = Math.min(w, h) / 2f - 2f * scale;
            if (r <= 0) {
                return;
            }
            float cx = x + w / 2f;
            float cy = y + h / 2f;
            p.setStyle(Paint.Style.FILL);
            p.setColor(trackColor);
            c.drawCircle(cx, cy, r, p);
            float sweep = MiniVisualView.pieSweepFor(pct);
            if (sweep > 0) {
                p.setColor(color);
                c.drawArc(new RectF(cx - r, cy - r, cx + r, cy + r),
                        -90f, sweep, true, p);
                p.setColor(holeColor);
                c.drawCircle(cx, cy, r * 0.55f, p);
            }
            return;
        }
        // MODE_ARC (speedometer): busur 270 derajat mulai 135 derajat.
        float stroke = Math.max(7f * scale, h * 0.14f);
        float r = Math.min(w / 2f, h * 0.62f) - stroke / 2f - 2f * scale;
        if (r <= 0) {
            return;
        }
        float cx = x + w / 2f;
        float cy = y + h * 0.58f;
        RectF oval = new RectF(cx - r, cy - r, cx + r, cy + r);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(stroke);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(trackColor);
        c.drawArc(oval, 135f, 270f, false, p);
        float sweep = MiniVisualView.sweepFor(pct);
        if (sweep > 0) {
            p.setColor(color);
            c.drawArc(oval, 135f, sweep, false, p);
        }
    }

    /** Kartu jam: tanggal + jam besar di kiri, uptime (+offline) di kanan. */
    private static void drawClock(Canvas c, float x, float y, float w, float h,
                                  GaugeData d, long nowMillis,
                                  int labelColor, int valueColor, int subColor,
                                  float scale) {
        float ip = 14f * scale;
        float tx = x + ip;
        float rx = x + w - ip;

        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);

        // Tanggal kecil + jam besar (kiri).
        tp.setTextAlign(Paint.Align.LEFT);
        tp.setColor(labelColor);
        tp.setTextSize(15f * scale);
        float dateBase = y + ip + 15f * scale;
        c.drawText(FormatUtil.dateId(nowMillis), tx, dateBase, tp);

        tp.setColor(valueColor);
        tp.setFakeBoldText(true);
        tp.setTextSize(36f * scale);
        c.drawText(FormatUtil.timeHMS(nowMillis), tx,
                dateBase + 6f * scale + 36f * scale, tp);
        tp.setFakeBoldText(false);

        // Uptime (kanan atas) + "offline" bila gagal (kanan bawah).
        tp.setTextAlign(Paint.Align.RIGHT);
        tp.setColor(subColor);
        tp.setTextSize(15f * scale);
        String uptime = d.uptimeSec > 0
                ? "Nyala " + FormatUtil.uptime(d.uptimeSec) : "Nyala --";
        c.drawText(uptime, rx, dateBase, tp);
        if (d.offline) {
            tp.setColor(OFFLINE);
            c.drawText("offline", rx, dateBase + 22f * scale, tp);
        }
    }

    /** Sub-label tiap kartu, sama seperti kartu dasbor aplikasi. */
    private static String[] subLabels(GaugeData d) {
        String cpu = String.format(java.util.Locale.getDefault(),
                "Beban: %.2f / %.2f / %.2f", d.load1, d.load5, d.load15);
        String ram = "Terpakai " + FormatUtil.bytes(d.memUsed)
                + " dari " + FormatUtil.bytes(d.memTotal);
        String swap = d.swapTotal <= 0 ? "Swap: tidak ada"
                : "Terpakai " + FormatUtil.bytes(d.swapUsed)
                + " dari " + FormatUtil.bytes(d.swapTotal);
        String root = FormatUtil.bytes(d.diskRootUsed)
                + " / " + FormatUtil.bytes(d.diskRootTotal);
        String home = FormatUtil.bytes(d.diskHomeUsed)
                + " / " + FormatUtil.bytes(d.diskHomeTotal);
        String x = FormatUtil.bytes(d.diskXUsed)
                + " / " + FormatUtil.bytes(d.diskXTotal);
        return new String[]{cpu, ram, swap, root, home, x};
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
