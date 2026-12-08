package id.ckom.monitor;

/**
 * Pemilih layout layar utama dari tema + mode malam sistem.
 * Logika murni (tanpa android.*), jadi bisa diuji offline di JVM.
 *
 * Tema "Papan Dasbor" punya dua varian yang OTOMATIS mengikuti mode
 * gelap/terang HP (Configuration.uiMode & UI_MODE_NIGHT_MASK):
 * HP mode gelap -> LAYOUT_DASH_DARK, HP mode terang -> LAYOUT_DASH_LIGHT.
 * Pilihan di Pengaturan tetap satu: "Papan Dasbor".
 */
public final class ThemePicker {

    public static final int LAYOUT_DARK = 0;       // Gelap (Gauge)
    public static final int LAYOUT_LIGHT = 1;      // Terang (Sebelumnya)
    public static final int LAYOUT_DASH_LIGHT = 2; // Papan Dasbor, HP mode terang
    public static final int LAYOUT_DASH_DARK = 3;  // Papan Dasbor, HP mode gelap

    // Gaya widget (v1.4): widget MENGIKUTI tema aplikasi.
    public static final int WIDGET_GAUGE_DARK = 0;  // Gauge bundar gelap (v1.1-v1.3)
    public static final int WIDGET_GAUGE_LIGHT = 1; // Gauge bundar terang
    public static final int WIDGET_DASH_LIGHT = 2;  // Kartu dasbor, HP mode terang
    public static final int WIDGET_DASH_DARK = 3;   // Kartu dasbor, HP mode gelap

    private ThemePicker() {
    }

    public static int layoutFor(int theme, boolean night) {
        if (theme == Prefs.THEME_LIGHT) {
            return LAYOUT_LIGHT;
        }
        if (theme == Prefs.THEME_DASHBOARD) {
            return night ? LAYOUT_DASH_DARK : LAYOUT_DASH_LIGHT;
        }
        return LAYOUT_DARK;
    }

    /** True bila layout yang dipilih adalah salah satu varian dasbor. */
    public static boolean isDashboard(int layout) {
        return layout == LAYOUT_DASH_LIGHT || layout == LAYOUT_DASH_DARK;
    }

    /**
     * Gaya widget dari tema + mode malam sistem (v1.4).
     * - Gelap (Gauge) -> gauge bundar gelap transparan (tidak berubah).
     * - Terang (Sebelumnya) -> gauge bundar terang (teks gelap).
     * - Papan Dasbor -> kartu dasbor; varian gelap/terang mengikuti mode HP,
     *   sama seperti tema dasbor di aplikasi.
     */
    public static int widgetStyleFor(int theme, boolean night) {
        if (theme == Prefs.THEME_LIGHT) {
            return WIDGET_GAUGE_LIGHT;
        }
        if (theme == Prefs.THEME_DASHBOARD) {
            return night ? WIDGET_DASH_DARK : WIDGET_DASH_LIGHT;
        }
        return WIDGET_GAUGE_DARK;
    }

    /** True bila gaya widget adalah salah satu varian kartu dasbor. */
    public static boolean isWidgetDashboard(int style) {
        return style == WIDGET_DASH_LIGHT || style == WIDGET_DASH_DARK;
    }
}
