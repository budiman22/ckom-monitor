package id.ckom.monitor;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;

/**
 * Widget layar HP — MENGIKUTI tema aplikasi sejak v1.4 (dulu selalu gauge gelap):
 * Gelap (Gauge) -> gauge bundar gelap; Terang -> gauge bundar terang;
 * Papan Dasbor -> grid kartu dasbor (varian gelap/terang ikut mode HP).
 * - Pembaruan berkala tiap 30 menit lewat AlarmManager (tidak exact).
 * - Ketuk widget -> segarkan sekarang.
 * - Setelah reboot (BOOT_COMPLETED) jadwal alarm dipasang ulang.
 * - Ganti tema di Pengaturan -> widget langsung render ulang dari cache.
 * - Ganti mode gelap sistem -> widget dasbor ikut berubah (CONFIGURATION_CHANGED).
 * - Bila offline: tampilkan data terakhir + "offline".
 */
public class MonitorWidgetProvider extends AppWidgetProvider {

    @Override
    public void onUpdate(final Context context, AppWidgetManager appWidgetManager,
                         int[] appWidgetIds) {
        WidgetUpdater.schedule(context);
        final Context appCtx = context.getApplicationContext();
        final BroadcastReceiver.PendingResult pr = goAsync();
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    WidgetUpdater.fetchAndRender(appCtx);
                } finally {
                    pr.finish();
                }
            }
        }).start();
    }

    @Override
    public void onReceive(final Context context, final Intent intent) {
        String action = intent == null ? null : intent.getAction();
        if (Intent.ACTION_CONFIGURATION_CHANGED.equals(action)) {
            // Mode gelap/terang sistem berubah -> render ulang widget dari cache
            // (tema dasbor ikut mode HP). Tanpa ambil data baru.
            final Context appCtx = context.getApplicationContext();
            final BroadcastReceiver.PendingResult pr = goAsync();
            new Thread(new Runnable() {
                @Override
                public void run() {
                    try {
                        WidgetUpdater.renderAll(appCtx);
                    } finally {
                        pr.finish();
                    }
                }
            }).start();
            return;
        }
        if (WidgetUpdater.ACTION_WIDGET_UPDATE.equals(action)
                || WidgetUpdater.ACTION_WIDGET_REFRESH.equals(action)
                || Intent.ACTION_BOOT_COMPLETED.equals(action)) {
            final Context appCtx = context.getApplicationContext();
            final BroadcastReceiver.PendingResult pr = goAsync();
            new Thread(new Runnable() {
                @Override
                public void run() {
                    try {
                        if (Intent.ACTION_BOOT_COMPLETED.equals(action)) {
                            WidgetUpdater.schedule(appCtx);
                        } else {
                            WidgetUpdater.fetchAndRender(appCtx);
                        }
                    } finally {
                        pr.finish();
                    }
                }
            }).start();
            return;
        }
        super.onReceive(context, intent);
    }

    /**
     * Ukuran widget diubah pengguna (ditarik memanjang/tegak) -> render ulang
     * dari cache di ukuran baru (v1.5), tanpa menunggu update 30 menit.
     */
    @Override
    public void onAppWidgetOptionsChanged(final Context context,
                                          AppWidgetManager appWidgetManager,
                                          int appWidgetId, Bundle newOptions) {
        final Context appCtx = context.getApplicationContext();
        final BroadcastReceiver.PendingResult pr = goAsync();
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    WidgetUpdater.renderAll(appCtx);
                } finally {
                    pr.finish();
                }
            }
        }).start();
    }

    @Override
    public void onDisabled(Context context) {
        // Widget terakhir dihapus -> hentikan alarm berkala.
        WidgetUpdater.cancel(context);
        super.onDisabled(context);
    }
}
