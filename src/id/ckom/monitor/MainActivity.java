package id.ckom.monitor;

import android.app.Activity;
import android.content.Intent;
import android.content.res.Configuration;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

/**
 * Layar utama. Tiga tema (dipilih di Pengaturan, tersimpan di SharedPreferences):
 * - Gelap (Gauge, v1.1): gauge lingkaran + proses teratas; jam tengah gauge
 *   berjalan tiap detik.
 * - Terang (Sebelumnya, v1.0): layout teks latar putih, header hijau.
 * - Papan Dasbor (v1.3): grid kartu putih membulat ala widget referensi,
 *   angka besar + visual mini; jam di kartu jam berjalan tiap detik.
 * Widget MENGIKUTI tema sejak v1.4 (dulu selalu gauge gelap):
 * Gelap -> gauge bundar gelap; Terang -> gauge bundar terang;
 * Papan Dasbor -> grid kartu dasbor (varian gelap/terang ikut mode HP).
 */
public class MainActivity extends Activity {

    private static final long AUTO_REFRESH_MS = 30 * 1000L;
    private static final long CLOCK_TICK_MS = 1000L;

    // Warna kartu dasbor — palet sama dengan sektor gauge lingkaran.
    private static final int COLOR_CPU = 0xFF00ACC1;      // cyan (digelapkan agar kontras di putih)
    private static final int COLOR_RAM = 0xFF9575CD;      // lavender (digelapkan)
    private static final int COLOR_SWAP = 0xFF7E57C2;     // ungu
    private static final int COLOR_ROOT = 0xFF7CB342;      // hijau limau (digelapkan)
    private static final int COLOR_HOME = 0xFFFF8F00;      // oranye (digelapkan)
    private static final int COLOR_X = 0xFF42A5F5;        // biru muda (digelapkan)

    private boolean isLight;
    private boolean isDashboard;
    private int loadedTheme;

    private CircularGaugeView gaugeView;
    private TextView tvDetail, tvTopCpu, tvTopMem, tvUpdated, tvError;
    // Hanya ada di layout terang:
    private TextView tvCpuBig, tvCpuDetail, tvRam, tvSwap, tvDisks, tvUptime;
    // Hanya ada di layout dasbor:
    private MiniVisualView visCpu, visRam, visSwap, visRoot, visHome, visX;
    private TextView tvDashCpu, tvDashCpuSub, tvDashRam, tvDashRamSub;
    private TextView tvDashSwap, tvDashSwapSub, tvDashRoot, tvDashRootSub;
    private TextView tvDashHome, tvDashHomeSub, tvDashX, tvDashXSub;
    private TextView tvDashDate, tvDashClock, tvDashUptime;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean fetching = false;

    private final Runnable autoRefresh = new Runnable() {
        @Override
        public void run() {
            fetchStatus();
            handler.postDelayed(this, AUTO_REFRESH_MS);
        }
    };

    private final Runnable clockTick = new Runnable() {
        @Override
        public void run() {
            if (gaugeView != null) {
                gaugeView.tick();
            }
            if (isDashboard && tvDashClock != null) {
                long now = System.currentTimeMillis();
                tvDashClock.setText(FormatUtil.timeHMS(now));
                tvDashDate.setText(FormatUtil.dateId(now));
            }
            handler.postDelayed(this, CLOCK_TICK_MS);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        loadedTheme = Prefs.getTheme(this);
        // "Papan Dasbor" otomatis gelap/terang mengikuti mode malam sistem HP.
        boolean night = isNightMode();
        int layout = ThemePicker.layoutFor(loadedTheme, night);
        isLight = (layout == ThemePicker.LAYOUT_LIGHT);
        isDashboard = ThemePicker.isDashboard(layout);
        int layoutRes;
        switch (layout) {
            case ThemePicker.LAYOUT_LIGHT:
                layoutRes = R.layout.activity_main_light;
                break;
            case ThemePicker.LAYOUT_DASH_LIGHT:
                layoutRes = R.layout.activity_main_dashboard;
                break;
            case ThemePicker.LAYOUT_DASH_DARK:
                layoutRes = R.layout.activity_main_dashboard_dark;
                break;
            default:
                layoutRes = R.layout.activity_main;
                break;
        }
        setContentView(layoutRes);

        gaugeView = findViewById(R.id.gauge);
        tvDetail = findViewById(R.id.tvDetail);
        tvTopCpu = findViewById(R.id.tvTopCpu);
        tvTopMem = findViewById(R.id.tvTopMem);
        tvUpdated = findViewById(R.id.tvUpdated);
        tvError = findViewById(R.id.tvError);
        tvCpuBig = findViewById(R.id.tvCpuBig);
        tvCpuDetail = findViewById(R.id.tvCpuDetail);
        tvRam = findViewById(R.id.tvRam);
        tvSwap = findViewById(R.id.tvSwap);
        tvDisks = findViewById(R.id.tvDisks);
        tvUptime = findViewById(R.id.tvUptime);

        // Kartu dasbor: atur mode + warna visual mini sekali saja.
        visCpu = findViewById(R.id.visCpu);
        visRam = findViewById(R.id.visRam);
        visSwap = findViewById(R.id.visSwap);
        visRoot = findViewById(R.id.visRoot);
        visHome = findViewById(R.id.visHome);
        visX = findViewById(R.id.visX);
        tvDashCpu = findViewById(R.id.tvDashCpu);
        tvDashCpuSub = findViewById(R.id.tvDashCpuSub);
        tvDashRam = findViewById(R.id.tvDashRam);
        tvDashRamSub = findViewById(R.id.tvDashRamSub);
        tvDashSwap = findViewById(R.id.tvDashSwap);
        tvDashSwapSub = findViewById(R.id.tvDashSwapSub);
        tvDashRoot = findViewById(R.id.tvDashRoot);
        tvDashRootSub = findViewById(R.id.tvDashRootSub);
        tvDashHome = findViewById(R.id.tvDashHome);
        tvDashHomeSub = findViewById(R.id.tvDashHomeSub);
        tvDashX = findViewById(R.id.tvDashX);
        tvDashXSub = findViewById(R.id.tvDashXSub);
        tvDashDate = findViewById(R.id.tvDashDate);
        tvDashClock = findViewById(R.id.tvDashClock);
        tvDashUptime = findViewById(R.id.tvDashUptime);
        if (isDashboard) {
            visCpu.setMode(MiniVisualView.MODE_ARC);
            visCpu.setColor(COLOR_CPU);
            visRam.setMode(MiniVisualView.MODE_BAR);
            visRam.setColor(COLOR_RAM);
            visSwap.setMode(MiniVisualView.MODE_BAR);
            visSwap.setColor(COLOR_SWAP);
            visRoot.setMode(MiniVisualView.MODE_PIE);
            visRoot.setColor(COLOR_ROOT);
            visHome.setMode(MiniVisualView.MODE_PIE);
            visHome.setColor(COLOR_HOME);
            visX.setMode(MiniVisualView.MODE_PIE);
            visX.setColor(COLOR_X);
            // Varian gelap: trek + lubang donat visual ikut gelap.
            visCpu.setDark(night);
            visRam.setDark(night);
            visSwap.setDark(night);
            visRoot.setDark(night);
            visHome.setDark(night);
            visX.setDark(night);
            long now = System.currentTimeMillis();
            tvDashDate.setText(FormatUtil.dateId(now));
            tvDashClock.setText(FormatUtil.timeHMS(now));
        }

        Button btnRefresh = findViewById(R.id.btnRefresh);
        btnRefresh.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                fetchStatus();
            }
        });

        Button btnSettings = findViewById(R.id.btnSettings);
        btnSettings.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, SettingsActivity.class));
            }
        });

        fetchStatus();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Tema diganti di Pengaturan -> muat ulang activity dengan layout baru.
        if (Prefs.getTheme(this) != loadedTheme) {
            recreate();
            return;
        }
        handler.postDelayed(autoRefresh, AUTO_REFRESH_MS);
        handler.postDelayed(clockTick, CLOCK_TICK_MS);
        fetchStatus(); // segarkan juga saat kembali dari Pengaturan
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(autoRefresh);
        handler.removeCallbacks(clockTick);
    }

    /** Mode malam sistem HP (Configuration.uiMode & UI_MODE_NIGHT_MASK).
     *  Dipakai tema "Papan Dasbor" untuk memilih varian gelap/terang.
     *  Bila pengguna mengganti mode gelap sistem saat aplikasi berjalan,
     *  Android me-recreate activity ini secara otomatis (tanpa configChanges). */
    private boolean isNightMode() {
        return (getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
    }

    private void fetchStatus() {
        if (fetching) {
            return;
        }
        // v2.0 (universal): pengguna baru belum mengisi alamat server.
        // Tampilkan pesan setup yang jelas + jangan panggil jaringan.
        final String url = Prefs.getUrl(this);
        if (url == null || url.isEmpty()) {
            tvError.setText(R.string.err_nourl);
            tvError.setVisibility(View.VISIBLE);
            tvUpdated.setText(R.string.msg_updated_fail);
            return;
        }
        fetching = true;
        tvError.setVisibility(View.GONE);
        final String fallback = Prefs.getFallbackUrl(this);
        final String pass = Prefs.getPassword(this);
        final String token = Prefs.getToken(this);
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    final ApiClient.StatusResult r =
                            ApiClient.getStatus(url, fallback, pass, token);
                    if (r.token != null && !r.token.equals(token)) {
                        Prefs.saveToken(MainActivity.this, r.token);
                    }
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            fetching = false;
                            showData(r.data);
                        }
                    });
                } catch (final ApiClient.ApiException e) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            fetching = false;
                            showError(e);
                        }
                    });
                }
            }
        }).start();
    }

    private void showData(StatusData d) {
        if (isLight) {
            showLight(d);
        } else if (isDashboard) {
            showDashboard(d);
        } else {
            showDark(d);
        }
    }

    /** Tampilan dasbor (v1.3): kartu putih — angka besar + visual mini. */
    private void showDashboard(StatusData d) {
        // CPU — speedometer + beban.
        tvDashCpu.setText(FormatUtil.pct(d.cpuPct));
        tvDashCpuSub.setText(String.format(java.util.Locale.getDefault(),
                "Beban: %.2f / %.2f / %.2f", d.load1, d.load5, d.load15));
        visCpu.setValue(d.cpuPct);

        // RAM — bar + terpakai dari total.
        tvDashRam.setText(FormatUtil.pct(d.memPct()));
        tvDashRamSub.setText("Terpakai " + FormatUtil.bytes(d.memUsed)
                + " dari " + FormatUtil.bytes(d.memTotal));
        visRam.setValue(d.memPct());

        // Swap — bar + terpakai dari total (atau "tidak ada").
        tvDashSwap.setText(FormatUtil.pct(d.swapPct()));
        if (d.swapTotal <= 0) {
            tvDashSwapSub.setText(getString(R.string.msg_no_swap));
        } else {
            tvDashSwapSub.setText("Terpakai " + FormatUtil.bytes(d.swapUsed)
                    + " dari " + FormatUtil.bytes(d.swapTotal));
        }
        visSwap.setValue(d.swapPct());

        // Disk — pie + terpakai dari total; dicari berdasarkan mount.
        // Kartu ketiga = disk paling penuh selain "/" dan "/home" (v2.0).
        setDiskCard(tvDashRoot, tvDashRootSub, visRoot, d.diskByMount("/"));
        setDiskCard(tvDashHome, tvDashHomeSub, visHome, d.diskByMount("/home"));
        setDiskCard(tvDashX, tvDashXSub, visX, d.thirdDisk());

        // Jam/tanggal + uptime.
        long now = System.currentTimeMillis();
        tvDashDate.setText(FormatUtil.dateId(now));
        tvDashClock.setText(FormatUtil.timeHMS(now));
        tvDashUptime.setText("Nyala " + FormatUtil.uptime(d.uptimeSec));

        String noCores = getString(R.string.msg_no_cores, d.cpuCount);
        tvDetail.setText(FormatUtil.cpuDetail(d, noCores));

        tvTopCpu.setText(formatProcs(d.topCpu));
        tvTopMem.setText(formatProcs(d.topMem));

        tvUpdated.setText(getString(R.string.msg_updated,
                FormatUtil.timeHM(System.currentTimeMillis())));
    }

    /** Isi satu kartu disk; bila disk tidak ditemukan, tampilkan "--". */
    private void setDiskCard(TextView tvBig, TextView tvSub,
                             MiniVisualView vis, StatusData.Disk dk) {
        if (dk == null) {
            tvBig.setText("--");
            tvSub.setText("--");
            vis.setValue(0);
            return;
        }
        tvBig.setText(FormatUtil.pct(dk.pct));
        tvSub.setText(FormatUtil.bytes(dk.used) + " / " + FormatUtil.bytes(dk.total));
        vis.setValue(dk.pct);
    }

    /** Tampilan gelap (v1.1): gauge lingkaran + detail + proses teratas. */
    private void showDark(StatusData d) {
        gaugeView.setData(GaugeData.from(d));

        String noCores = getString(R.string.msg_no_cores, d.cpuCount);
        tvDetail.setText(FormatUtil.cpuDetail(d, noCores));

        tvTopCpu.setText(formatProcs(d.topCpu));
        tvTopMem.setText(formatProcs(d.topMem));

        tvUpdated.setText(getString(R.string.msg_updated,
                FormatUtil.timeHM(System.currentTimeMillis())));
    }

    /** Tampilan terang (v1.0): teks — CPU besar, RAM, swap, disk, uptime, proses. */
    private void showLight(StatusData d) {
        tvCpuBig.setText(FormatUtil.pct(d.cpuPct));

        String noCores = getString(R.string.msg_no_cores, d.cpuCount);
        tvCpuDetail.setText(FormatUtil.cpuDetail(d, noCores));

        tvRam.setText(FormatUtil.ramSummary(d));
        tvSwap.setText(FormatUtil.swapSummary(d));
        tvDisks.setText(FormatUtil.disksSummary(d));
        tvUptime.setText(FormatUtil.uptime(d.uptimeSec));

        tvTopCpu.setText(formatProcs(d.topCpu));
        tvTopMem.setText(formatProcs(d.topMem));

        tvUpdated.setText(getString(R.string.msg_updated,
                FormatUtil.timeHM(System.currentTimeMillis())));
    }

    private String formatProcs(java.util.List<StatusData.Proc> procs) {
        if (procs == null || procs.isEmpty()) {
            return "--";
        }
        StringBuilder sb = new StringBuilder();
        for (StatusData.Proc p : procs) {
            if (sb.length() > 0) {
                sb.append("\n");
            }
            sb.append("#").append(p.pid).append(" ").append(p.name)
                    .append(" — ").append(FormatUtil.pct(p.cpu)).append(" CPU, ")
                    .append(FormatUtil.pct(p.mem)).append(" RAM");
        }
        return sb.toString();
    }

    private void showError(ApiClient.ApiException e) {
        String msg;
        if (e.kind == 0 && e.getMessage() != null
                && e.getMessage().contains("belum diisi")) {
            // v2.0: alamat server belum diisi (pengguna baru).
            msg = getString(R.string.err_nourl);
        } else if (e.kind == 1) {
            if (e.getMessage() != null && e.getMessage().contains("belum diisi")) {
                msg = getString(R.string.err_nopass);
            } else {
                msg = getString(R.string.err_auth);
            }
        } else if (e.kind == 2) {
            msg = getString(R.string.err_server, e.getMessage());
        } else {
            msg = getString(R.string.err_offline);
        }
        tvError.setText(msg);
        tvError.setVisibility(View.VISIBLE);
        tvUpdated.setText(R.string.msg_updated_fail);
    }
}
