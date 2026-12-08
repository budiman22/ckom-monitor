package id.ckom.monitor;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Penyimpanan pengaturan di SharedPreferences (privat untuk aplikasi ini).
 * Password login file manager disimpan di sini, diisi pengguna sendiri
 * lewat layar Pengaturan — tidak pernah di-hardcode di kode/APK.
 */
public final class Prefs {

    private static final String NAME = "ckom_prefs";

    public static final String KEY_URL = "server_url";
    public static final String KEY_FALLBACK_URL = "server_url_fallback";
    public static final String KEY_PASSWORD = "password";
    public static final String KEY_TOKEN = "session_token";

    // Tema tampilan aplikasi — widget MENGIKUTI tema sejak v1.4
    // (gauge gelap / gauge terang / dasbor, lihat ThemePicker.widgetStyleFor).
    public static final String KEY_THEME = "theme";
    public static final int THEME_DARK = 0;   // Gelap (Gauge) — default, v1.1
    public static final int THEME_LIGHT = 1;  // Terang (Sebelumnya) — v1.0
    public static final int THEME_DASHBOARD = 2; // Papan Dasbor — kartu terang, v1.3

    // Cache terakhir untuk widget (nilai numerik gauge 0-100)
    public static final String KEY_W_CPU = "w_cpu_v";
    public static final String KEY_W_RAM = "w_ram_v";
    public static final String KEY_W_SWAP = "w_swap_v";
    public static final String KEY_W_ROOT = "w_root_v";
    public static final String KEY_W_HOME = "w_home_v";
    public static final String KEY_W_X = "w_x_v";
    public static final String KEY_W_UPTIME = "w_uptime";
    public static final String KEY_W_UPDATED = "w_updated";
    public static final String KEY_W_OFFLINE = "w_offline";

    // Detail untuk sub-label widget dasbor (v1.4): beban + byte terpakai/total.
    public static final String KEY_W_LOAD1 = "w_load1";
    public static final String KEY_W_LOAD5 = "w_load5";
    public static final String KEY_W_LOAD15 = "w_load15";
    public static final String KEY_W_MEM_USED = "w_mem_used";
    public static final String KEY_W_MEM_TOTAL = "w_mem_total";
    public static final String KEY_W_SWAP_USED = "w_swap_used";
    public static final String KEY_W_SWAP_TOTAL = "w_swap_total";
    public static final String KEY_W_ROOT_USED = "w_root_used";
    public static final String KEY_W_ROOT_TOTAL = "w_root_total";
    public static final String KEY_W_HOME_USED = "w_home_used";
    public static final String KEY_W_HOME_TOTAL = "w_home_total";
    public static final String KEY_W_X_USED = "w_x_used";
    public static final String KEY_W_X_TOTAL = "w_x_total";

    /** v2.0 (universal): tidak ada lagi alamat default — pengguna baru
     *  mengisi alamat servernya sendiri di Pengaturan. */
    public static final String DEFAULT_URL = "";

    private Prefs() {
    }

    public static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }

    public static String getUrl(Context c) {
        return prefs(c).getString(KEY_URL, DEFAULT_URL);
    }

    /** URL cadangan (opsional, boleh kosong): dicoba bila URL utama gagal. */
    public static String getFallbackUrl(Context c) {
        return prefs(c).getString(KEY_FALLBACK_URL, "");
    }

    public static String getPassword(Context c) {
        return prefs(c).getString(KEY_PASSWORD, "");
    }

    public static String getToken(Context c) {
        return prefs(c).getString(KEY_TOKEN, null);
    }

    public static void saveToken(Context c, String token) {
        prefs(c).edit().putString(KEY_TOKEN, token).apply();
    }

    public static void saveSettings(Context c, String url, String fallbackUrl,
                                    String password) {
        prefs(c).edit()
                .putString(KEY_URL, ApiClient.normalize(url))
                .putString(KEY_FALLBACK_URL, ApiClient.normalize(fallbackUrl))
                .putString(KEY_PASSWORD, password)
                .apply();
    }

    public static int getTheme(Context c) {
        return prefs(c).getInt(KEY_THEME, THEME_DARK);
    }

    public static void saveTheme(Context c, int theme) {
        prefs(c).edit().putInt(KEY_THEME, theme).apply();
    }
}
