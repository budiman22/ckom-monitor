package id.ckom.monitor;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.widget.RemoteViews;

/**
 * Logika widget: jadwal AlarmManager, ambil status, simpan cache,
 * dan render semua widget. Dipakai oleh MonitorWidgetProvider.
 */
public final class WidgetUpdater {

    public static final String ACTION_WIDGET_UPDATE =
            "id.ckom.monitor.ACTION_WIDGET_UPDATE";
    public static final String ACTION_WIDGET_REFRESH =
            "id.ckom.monitor.ACTION_WIDGET_REFRESH";

    /** Interval pembaruan widget: 30 menit. */
    public static final long INTERVAL_MS = 30 * 60 * 1000L;

    private WidgetUpdater() {
    }

    /** Jadwalkan alarm berulang (tidak exact) untuk pembaruan widget. */
    public static void schedule(Context ctx) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) {
            return;
        }
        PendingIntent pi = getUpdatePendingIntent(ctx);
        am.cancel(pi);
        am.setInexactRepeating(AlarmManager.RTC_WAKEUP,
                System.currentTimeMillis() + INTERVAL_MS, INTERVAL_MS, pi);
    }

    /** Batalkan jadwal alarm (dipakai saat widget terakhir dihapus). */
    public static void cancel(Context ctx) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) {
            return;
        }
        am.cancel(getUpdatePendingIntent(ctx));
    }

    public static PendingIntent getUpdatePendingIntent(Context ctx) {
        Intent i = new Intent(ctx, MonitorWidgetProvider.class);
        i.setAction(ACTION_WIDGET_UPDATE);
        return PendingIntent.getBroadcast(ctx, 0, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    public static PendingIntent getRefreshPendingIntent(Context ctx) {
        Intent i = new Intent(ctx, MonitorWidgetProvider.class);
        i.setAction(ACTION_WIDGET_REFRESH);
        return PendingIntent.getBroadcast(ctx, 1, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    /** Ambil status di thread latar lalu render (untuk onUpdate). */
    public static void refreshAll(final Context ctx) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                fetchAndRender(ctx);
            }
        }).start();
    }

    /**
     * Ambil status secara sinkron (panggil dari thread latar),
     * simpan cache, lalu render semua widget.
     * Bila gagal: tampilkan data terakhir + label "offline".
     */
    public static void fetchAndRender(Context ctx) {
        String url = Prefs.getUrl(ctx);
        String fallback = Prefs.getFallbackUrl(ctx);
        String pass = Prefs.getPassword(ctx);
        String token = Prefs.getToken(ctx);
        try {
            ApiClient.StatusResult r = ApiClient.getStatus(url, fallback, pass, token);
            if (r.token != null && !r.token.equals(token)) {
                Prefs.saveToken(ctx, r.token);
            }
            saveCache(ctx, r.data, false);
        } catch (ApiClient.ApiException e) {
            // Gagal: biarkan cache lama, tandai offline (tanpa log password).
            Prefs.prefs(ctx).edit().putBoolean(Prefs.KEY_W_OFFLINE, true).apply();
        }
        renderAll(ctx);
    }

    /** Render ulang widget dari cache (tanpa ambil data baru) — dipakai saat
     *  tema diganti di Pengaturan supaya widget langsung ikut berubah (v1.4). */
    public static void applyThemeNow(final Context ctx) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                renderAll(ctx.getApplicationContext());
            }
        }).start();
    }

    /** Mode malam sistem HP (Configuration.uiMode & UI_MODE_NIGHT_MASK).
     *  Dipakai tema "Papan Dasbor" untuk memilih varian gelap/terang widget. */
    public static boolean isNightMode(Context ctx) {
        return (ctx.getResources().getConfiguration().uiMode
                & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES;
    }

    /** Render semua widget dari cache terakhir. */
    public static void renderAll(Context ctx) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        ComponentName cn = new ComponentName(ctx, MonitorWidgetProvider.class);
        int[] ids = mgr.getAppWidgetIds(cn);
        for (int id : ids) {
            RemoteViews views = buildViews(ctx, id);
            mgr.updateAppWidget(id, views);
        }
    }

    /**
     * Ukuran widget (px) dari AppWidgetOptions (v1.5): pakai
     * MAX_WIDTH/MAX_HEIGHT (dp) sebagai ukuran saat ini, lalu konversi
     * dp -> px dengan density layar. Null bila options tidak tersedia
     * (mis. widget baru dipasang) — pemanggil memakai fallback persegi.
     */
    public static int[] widgetSizePx(Context ctx, int appWidgetId) {
        try {
            AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
            android.os.Bundle opts = mgr.getAppWidgetOptions(appWidgetId);
            if (opts == null) {
                return null;
            }
            int maxWdp = opts.getInt(
                    AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 0);
            int maxHdp = opts.getInt(
                    AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0);
            if (maxWdp <= 0 || maxHdp <= 0) {
                return null;
            }
            float density = ctx.getResources().getDisplayMetrics().density;
            if (density <= 0) {
                density = 1f;
            }
            int w = Math.round(maxWdp * density);
            int h = Math.round(maxHdp * density);
            return clampSize(w, h);
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * Murni (bisa diuji offline): jepit ukuran bitmap widget.
     * - Rasio aspek dijepit ke [0.5, 3.0].
     * - Sisi panjang maks 1024px, sisi pendek min 160px.
     * - Masukan tidak valid -> fallback persegi 640x640.
     */
    public static int[] clampSize(int w, int h) {
        if (w <= 0 || h <= 0) {
            return new int[]{640, 640};
        }
        float aspect = (float) w / h;
        if (aspect > 3.0f) {
            w = Math.round(h * 3.0f);
        } else if (aspect < 0.5f) {
            h = Math.round(w / 0.5f);
        }
        int longSide = Math.max(w, h);
        if (longSide > 1024) {
            float s = 1024f / longSide;
            w = Math.round(w * s);
            h = Math.round(h * s);
        }
        int shortSide = Math.min(w, h);
        if (shortSide < 160) {
            float s = 160f / shortSide;
            w = Math.round(w * s);
            h = Math.round(h * s);
        }
        return new int[]{w, h};
    }

    /** Bangun tampilan widget dari cache + tema yang dipilih (v1.4).
     *  - Gelap (Gauge): gauge bundar gelap transparan (seperti v1.1-v1.3).
     *  - Terang (Sebelumnya): gauge bundar terang.
     *  - Papan Dasbor: grid kartu dasbor; varian gelap/terang ikut mode HP.
     *  Sejak v1.5: bitmap mengikuti ukuran widget sebenarnya (bila
     *  options tersedia); bila tidak, fallback persegi seperti v1.4. */
    private static RemoteViews buildViews(Context ctx, int appWidgetId) {
        SharedPreferences p = Prefs.prefs(ctx);
        RemoteViews v = new RemoteViews(ctx.getPackageName(), R.layout.widget_monitor);
        GaugeData d = readCache(p);
        int style = ThemePicker.widgetStyleFor(Prefs.getTheme(ctx), isNightMode(ctx));
        long now = System.currentTimeMillis();
        int[] size = widgetSizePx(ctx, appWidgetId);
        android.graphics.Bitmap bmp = renderWidget(d, style, isNightMode(ctx), now, size);
        if (bmp != null) {
            v.setImageViewBitmap(R.id.ivWidgetGauge, bmp);
        }
        v.setOnClickPendingIntent(R.id.widgetRoot, getRefreshPendingIntent(ctx));
        return v;
    }

    /**
     * Render Bitmap widget sesuai gaya + ukuran (v1.5).
     * Bila size tersedia: gambar persegi panjang sesuai ukuran, fallback
     * ke persegi bila gagal. Bila size null: persegi seperti v1.4
     * (dasbor 640/512, gauge 512/320).
     */
    private static android.graphics.Bitmap renderWidget(GaugeData d, int style,
                                                         boolean night, long now,
                                                         int[] size) {
        boolean dash = ThemePicker.isWidgetDashboard(style);
        if (size != null && size[0] > 0 && size[1] > 0) {
            int w = size[0];
            int h = size[1];
            try {
                if (dash) {
                    return DashboardWidgetRenderer.drawToBitmap(w, h, d, now, night);
                }
                return GaugeRenderer.drawToBitmap(w, h, d, now, true,
                        style == ThemePicker.WIDGET_GAUGE_LIGHT);
            } catch (Exception e) {
                // jatuh ke fallback persegi di bawah
            }
        }
        if (dash) {
            int[] sizes = {640, 512};
            for (int s : sizes) {
                try {
                    return DashboardWidgetRenderer.drawToBitmap(s, d, now, night);
                } catch (Exception e) {
                    // coba ukuran lebih kecil
                }
            }
            return null;
        }
        int[] sizes = {512, 320};
        for (int s : sizes) {
            try {
                return style == ThemePicker.WIDGET_GAUGE_LIGHT
                        ? GaugeRenderer.drawToBitmapLight(s, d, now)
                        : GaugeRenderer.drawToBitmap(s, d, now);
            } catch (Exception e) {
                // coba ukuran lebih kecil
            }
        }
        return null;
    }

    /** Baca cache terakhir (termasuk detail sub-label, v1.4). */
    private static GaugeData readCache(SharedPreferences p) {
        GaugeData d = new GaugeData();
        d.cpu = p.getFloat(Prefs.KEY_W_CPU, 0);
        d.ram = p.getFloat(Prefs.KEY_W_RAM, 0);
        d.swap = p.getFloat(Prefs.KEY_W_SWAP, 0);
        d.diskRoot = p.getFloat(Prefs.KEY_W_ROOT, 0);
        d.diskHome = p.getFloat(Prefs.KEY_W_HOME, 0);
        d.diskXternal = p.getFloat(Prefs.KEY_W_X, 0);
        d.uptimeSec = p.getLong(Prefs.KEY_W_UPTIME, 0);
        d.offline = p.getBoolean(Prefs.KEY_W_OFFLINE, false);
        d.load1 = p.getFloat(Prefs.KEY_W_LOAD1, 0);
        d.load5 = p.getFloat(Prefs.KEY_W_LOAD5, 0);
        d.load15 = p.getFloat(Prefs.KEY_W_LOAD15, 0);
        d.memUsed = p.getLong(Prefs.KEY_W_MEM_USED, 0);
        d.memTotal = p.getLong(Prefs.KEY_W_MEM_TOTAL, 0);
        d.swapUsed = p.getLong(Prefs.KEY_W_SWAP_USED, 0);
        d.swapTotal = p.getLong(Prefs.KEY_W_SWAP_TOTAL, 0);
        d.diskRootUsed = p.getLong(Prefs.KEY_W_ROOT_USED, 0);
        d.diskRootTotal = p.getLong(Prefs.KEY_W_ROOT_TOTAL, 0);
        d.diskHomeUsed = p.getLong(Prefs.KEY_W_HOME_USED, 0);
        d.diskHomeTotal = p.getLong(Prefs.KEY_W_HOME_TOTAL, 0);
        d.diskXUsed = p.getLong(Prefs.KEY_W_X_USED, 0);
        d.diskXTotal = p.getLong(Prefs.KEY_W_X_TOTAL, 0);
        return d;
    }

    private static void saveCache(Context ctx, StatusData d, boolean offline) {
        GaugeData g = GaugeData.from(d);
        Prefs.prefs(ctx).edit()
                .putFloat(Prefs.KEY_W_CPU, (float) g.cpu)
                .putFloat(Prefs.KEY_W_RAM, (float) g.ram)
                .putFloat(Prefs.KEY_W_SWAP, (float) g.swap)
                .putFloat(Prefs.KEY_W_ROOT, (float) g.diskRoot)
                .putFloat(Prefs.KEY_W_HOME, (float) g.diskHome)
                .putFloat(Prefs.KEY_W_X, (float) g.diskXternal)
                .putLong(Prefs.KEY_W_UPTIME, g.uptimeSec)
                .putLong(Prefs.KEY_W_UPDATED, System.currentTimeMillis())
                .putBoolean(Prefs.KEY_W_OFFLINE, offline)
                .putFloat(Prefs.KEY_W_LOAD1, (float) g.load1)
                .putFloat(Prefs.KEY_W_LOAD5, (float) g.load5)
                .putFloat(Prefs.KEY_W_LOAD15, (float) g.load15)
                .putLong(Prefs.KEY_W_MEM_USED, g.memUsed)
                .putLong(Prefs.KEY_W_MEM_TOTAL, g.memTotal)
                .putLong(Prefs.KEY_W_SWAP_USED, g.swapUsed)
                .putLong(Prefs.KEY_W_SWAP_TOTAL, g.swapTotal)
                .putLong(Prefs.KEY_W_ROOT_USED, g.diskRootUsed)
                .putLong(Prefs.KEY_W_ROOT_TOTAL, g.diskRootTotal)
                .putLong(Prefs.KEY_W_HOME_USED, g.diskHomeUsed)
                .putLong(Prefs.KEY_W_HOME_TOTAL, g.diskHomeTotal)
                .putLong(Prefs.KEY_W_X_USED, g.diskXUsed)
                .putLong(Prefs.KEY_W_X_TOTAL, g.diskXTotal)
                .apply();
    }
}
