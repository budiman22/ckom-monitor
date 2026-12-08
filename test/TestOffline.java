package id.ckom.monitor;

import org.json.JSONObject;

/**
 * Uji offline (tanpa jaringan): parsing JSON status + format tampilan.
 * Dijalankan di JVM biasa dengan android.jar di classpath.
 */
public class TestOffline {

    private static int passed = 0;
    private static int failed = 0;

    private static final String SAMPLE = "{"
        + "\"ok\": true,"
        + "\"cpu\": {\"pct\": 2.0, \"cores\": [1.5, 2.5, 3.9, 0.0], \"count\": 4,"
        + " \"load1\": 0.17, \"load5\": 0.22, \"load15\": 0.15},"
        + "\"mem\": {\"total\": 4000000000, \"used\": 2100000000, \"free\": 500000000,"
        + " \"available\": 1900000000, \"swap_total\": 7000000000, \"swap_used\": 700000000},"
        + "\"uptime\": 27454,"
        + "\"disks\": ["
        + " {\"device\": \"/dev/sda1\", \"mount\": \"/\", \"fstype\": \"ext4\","
        + "  \"total\": 46000000000, \"used\": 27000000000, \"free\": 17000000000, \"pct\": 58.7},"
        + " {\"device\": \"/dev/sda3\", \"mount\": \"/home\", \"fstype\": \"ext4\","
        + "  \"total\": 181000000000, \"used\": 150000000000, \"free\": 23000000000, \"pct\": 82.9},"
        + " {\"device\": \"/dev/sdb1\", \"mount\": \"/mnt/external\", \"fstype\": \"fuseblk\","
        + "  \"total\": 298000000000, \"used\": 284000000000, \"free\": 14000000000, \"pct\": 95.3}],"
        + "\"top_cpu\": [{\"pid\": 1234, \"name\": \"chrome\", \"cpu\": 12.5, \"mem\": 20.1}],"
        + "\"top_mem\": [{\"pid\": 3456, \"name\": \"hermes\", \"cpu\": 1.2, \"mem\": 6.0}]"
        + "}";

    public static void main(String[] args) throws Exception {
        // Parsing JSON (membuktikan org.json dari android.jar berfungsi di JVM)
        StatusData d = StatusData.parse(new JSONObject(SAMPLE));
        check("cpu pct", Math.abs(d.cpuPct - 2.0) < 0.001);
        check("cores", d.cores.length == 4 && Math.abs(d.cores[2] - 3.9) < 0.001);
        check("cpu count", d.cpuCount == 4);
        check("load", Math.abs(d.load1 - 0.17) < 0.001
                && Math.abs(d.load5 - 0.22) < 0.001
                && Math.abs(d.load15 - 0.15) < 0.001);
        check("mem total", d.memTotal == 4000000000L);
        check("mem pct", Math.abs(d.memPct() - 52.5) < 0.01);
        check("swap", d.swapTotal == 7000000000L && d.swapUsed == 700000000L);
        check("uptime", d.uptimeSec == 27454);
        check("disks", d.disks.size() == 3);
        check("disk penuh", d.fullestDisk() != null
                && d.fullestDisk().mount.equals("/mnt/external")
                && Math.abs(d.fullestDisk().pct - 95.3) < 0.001);
        check("top cpu", d.topCpu.size() == 1
                && d.topCpu.get(0).pid == 1234
                && d.topCpu.get(0).name.equals("chrome"));
        check("top mem", d.topMem.size() == 1
                && d.topMem.get(0).name.equals("hermes"));

        // JSON tidak lengkap -> tidak boleh lempar, pakai default
        StatusData kosong = StatusData.parse(new JSONObject("{\"ok\": true}"));
        check("json kosong aman", kosong.cpuPct == 0 && kosong.disks.isEmpty()
                && kosong.fullestDisk() == null);
        StatusData nol = StatusData.parse(null);
        check("json null aman", nol != null && nol.memTotal == 0);

        // Format
        check("fmt bytes GB", FormatUtil.bytes(284000000000L).contains("GB"));
        check("fmt bytes MB", FormatUtil.bytes(1500000L).startsWith("1.4"));
        check("fmt bytes B", FormatUtil.bytes(512L).equals("512 B"));
        check("fmt pct", FormatUtil.pct(95.3).startsWith("95.3"));
        check("fmt uptime", FormatUtil.uptime(27454).equals("7 jam 37 mnt"));
        check("fmt uptime hari", FormatUtil.uptime(90061).equals("1 hari 1 jam 1 mnt"));
        check("fmt disk penuh", FormatUtil.fullestDisk(d)
                .startsWith("/mnt/external"));
        check("fmt jam", FormatUtil.timeHM(0L).length() == 5);

        // GaugeData dari StatusData (disk dicari berdasarkan mount)
        GaugeData g = GaugeData.from(d);
        check("gauge cpu", Math.abs(g.cpu - 2.0) < 0.001);
        check("gauge ram", Math.abs(g.ram - 52.5) < 0.01);
        check("gauge swap", Math.abs(g.swap - 10.0) < 0.01);
        check("gauge root", Math.abs(g.diskRoot - 58.7) < 0.001);
        check("gauge home", Math.abs(g.diskHome - 82.9) < 0.001);
        check("gauge xternal", Math.abs(g.diskXternal - 95.3) < 0.001);
        check("gauge uptime", g.uptimeSec == 27454);
        check("disk by mount", d.diskByMount("/home") != null
                && Math.abs(d.diskByMount("/home").pct - 82.9) < 0.001);
        check("disk by mount hilang", d.diskByMount("/tidak-ada") == null);
        check("swap pct", Math.abs(d.swapPct() - 10.0) < 0.01);

        // Jepit 0-100: persen di atas 100 dan negatif
        StatusData aneh = StatusData.parse(new JSONObject(
                "{\"ok\":true,\"cpu\":{\"pct\":150},"
                + "\"mem\":{\"total\":100,\"used\":-50,\"swap_total\":0,\"swap_used\":0},"
                + "\"disks\":[{\"mount\":\"/\",\"pct\":250}]}"));
        GaugeData gc = GaugeData.from(aneh);
        check("gauge clamp atas", gc.cpu == 100.0 && gc.diskRoot == 100.0);
        check("gauge clamp bawah", gc.ram == 0.0 && gc.swap == 0.0);
        check("gauge kosong aman", GaugeData.from(null) != null
                && GaugeData.from(null).cpu == 0);

        // Format tanggal/jam untuk tengah gauge
        check("fmt tanggal", FormatUtil.dateId(1796697600000L).contains(","));
        check("fmt jam detik", FormatUtil.timeHMS(0L).length() == 8);

        // Normalisasi URL
        check("norm 1", ApiClient.normalize("myserver.local/")
                .equals("http://myserver.local"));
        check("norm 2", ApiClient.normalize("http://myserver.local///")
                .equals("http://myserver.local"));
        check("norm 3", ApiClient.normalize("https://x.local:8080/")
                .equals("https://x.local:8080"));
        check("norm kosong", ApiClient.normalize("").equals(""));

        // Teks layout terang (v1.0) — helper murni di FormatUtil
        check("fmt cpu detail", FormatUtil.cpuDetail(d, "Jumlah inti: 4")
                .contains("Inti 1: 1.5%")
                && FormatUtil.cpuDetail(d, "Jumlah inti: 4").contains("Beban (1/5/15 mnt):"));
        check("fmt cpu detail tanpa inti",
                FormatUtil.cpuDetail(kosong, "Jumlah inti: 0")
                        .startsWith("Jumlah inti: 0"));
        check("fmt ram summary", FormatUtil.ramSummary(d).contains("Terpakai")
                && FormatUtil.ramSummary(d).contains("Tersedia")
                && FormatUtil.ramSummary(d).contains("52.5%"));
        check("fmt swap summary", FormatUtil.swapSummary(d).contains("Swap terpakai")
                && FormatUtil.swapSummary(d).contains("667.6 MB")
                && FormatUtil.swapSummary(d).contains("6.5 GB"));
        check("fmt swap kosong",
                FormatUtil.swapSummary(kosong).equals("Swap: tidak ada"));
        check("fmt disks summary", FormatUtil.disksSummary(d).contains("/ (ext4):")
                && FormatUtil.disksSummary(d).contains("58.7%")
                && FormatUtil.disksSummary(d).contains("/mnt/external (fuseblk):"));
        check("fmt disks kosong", FormatUtil.disksSummary(kosong).equals("--"));

        // Konstanta tema (compile-time constant, tidak butuh Context)
        check("tema konstanta", Prefs.THEME_DARK == 0 && Prefs.THEME_LIGHT == 1
                && Prefs.THEME_DASHBOARD == 2
                && Prefs.THEME_DARK != Prefs.THEME_LIGHT
                && Prefs.THEME_LIGHT != Prefs.THEME_DASHBOARD);

        // Matematika visual mini tema dasbor (murni, tanpa android.graphics)
        check("mini arc 0", MiniVisualView.sweepFor(0) == 0f);
        check("mini arc 100", Math.abs(MiniVisualView.sweepFor(100) - 270f) < 0.001);
        check("mini arc 50", Math.abs(MiniVisualView.sweepFor(50) - 135f) < 0.001);
        check("mini arc clamp", MiniVisualView.sweepFor(150) == 270f
                && MiniVisualView.sweepFor(-20) == 0f);
        check("mini pie 25", Math.abs(MiniVisualView.pieSweepFor(25) - 90f) < 0.001);
        check("mini pie 100", Math.abs(MiniVisualView.pieSweepFor(100) - 360f) < 0.001);
        check("mini bar 0", MiniVisualView.fractionFor(0) == 0f);
        check("mini bar 55", Math.abs(MiniVisualView.fractionFor(55.1) - 0.551f) < 0.001);
        check("mini bar clamp", MiniVisualView.fractionFor(200) == 1f
                && MiniVisualView.fractionFor(-5) == 0f);
        check("mini mode konstanta", MiniVisualView.MODE_ARC == 0
                && MiniVisualView.MODE_BAR == 1 && MiniVisualView.MODE_PIE == 2);

        // ThemePicker: tema + mode malam sistem -> layout (murni, tanpa android.*)
        check("picker gelap", ThemePicker.layoutFor(Prefs.THEME_DARK, false)
                == ThemePicker.LAYOUT_DARK);
        check("picker gelap malam", ThemePicker.layoutFor(Prefs.THEME_DARK, true)
                == ThemePicker.LAYOUT_DARK);
        check("picker terang", ThemePicker.layoutFor(Prefs.THEME_LIGHT, false)
                == ThemePicker.LAYOUT_LIGHT);
        check("picker terang malam", ThemePicker.layoutFor(Prefs.THEME_LIGHT, true)
                == ThemePicker.LAYOUT_LIGHT);
        check("picker dasbor terang", ThemePicker.layoutFor(Prefs.THEME_DASHBOARD, false)
                == ThemePicker.LAYOUT_DASH_LIGHT);
        check("picker dasbor gelap", ThemePicker.layoutFor(Prefs.THEME_DASHBOARD, true)
                == ThemePicker.LAYOUT_DASH_DARK);
        check("picker dasbor beda",
                ThemePicker.LAYOUT_DASH_LIGHT != ThemePicker.LAYOUT_DASH_DARK);
        check("picker isDashboard", ThemePicker.isDashboard(ThemePicker.LAYOUT_DASH_LIGHT)
                && ThemePicker.isDashboard(ThemePicker.LAYOUT_DASH_DARK)
                && !ThemePicker.isDashboard(ThemePicker.LAYOUT_DARK)
                && !ThemePicker.isDashboard(ThemePicker.LAYOUT_LIGHT));

        // ---- v2.0: universal — URL kosong, fallback, disk ketiga generik ----
        // Prefs: tidak ada lagi alamat default
        check("default url kosong", Prefs.DEFAULT_URL.equals(""));
        check("key fallback", Prefs.KEY_FALLBACK_URL.equals("server_url_fallback"));

        // ApiClient.basesFor: daftar URL yang dicoba (murni, tanpa jaringan)
        check("bases utama saja", ApiClient.basesFor("http://192.168.1.10:8080", "").length == 1
                && ApiClient.basesFor("http://192.168.1.10:8080", "")[0]
                        .equals("http://192.168.1.10:8080"));
        check("bases dua", ApiClient.basesFor("http://a:8080", "http://b:8080").length == 2
                && ApiClient.basesFor("http://a:8080", "http://b:8080")[1]
                        .equals("http://b:8080"));
        check("bases kosong", ApiClient.basesFor("", "").length == 0
                && ApiClient.basesFor(null, null).length == 0);
        check("bases sama didedupe",
                ApiClient.basesFor("http://a:8080", "http://a:8080/").length == 1);
        check("bases normalisasi",
                ApiClient.basesFor("192.168.1.10:8080/", null)[0]
                        .equals("http://192.168.1.10:8080"));

        // ApiClient.getStatus: URL utama kosong -> lempar sebelum jaringan
        boolean emptyUrlThrew = false;
        int emptyUrlKind = -1;
        String emptyUrlMsg = "";
        try {
            ApiClient.getStatus("", "", "pass", null);
        } catch (ApiClient.ApiException e) {
            emptyUrlThrew = true;
            emptyUrlKind = e.kind;
            emptyUrlMsg = e.getMessage();
        }
        check("url kosong lempar", emptyUrlThrew && emptyUrlKind == 0
                && emptyUrlMsg != null && emptyUrlMsg.contains("belum diisi"));
        boolean blankUrlThrew = false;
        try {
            ApiClient.getStatus("   ", "", "pass", null);
        } catch (ApiClient.ApiException e) {
            blankUrlThrew = e.kind == 0;
        }
        check("url spasi lempar", blankUrlThrew);

        // StatusData.thirdDisk: disk paling penuh selain "/" dan "/home"
        check("disk ketiga", d.thirdDisk() != null
                && Math.abs(d.thirdDisk().pct - 95.3) < 0.001);
        check("disk ketiga bukan root/home", d.thirdDisk() != null
                && !"/".equals(d.thirdDisk().mount)
                && !"/home".equals(d.thirdDisk().mount));
        check("gauge xternal generik", Math.abs(g.diskXternal - 95.3) < 0.001
                && g.diskXUsed == 284000000000L);
        StatusData dua = StatusData.parse(new JSONObject(
                "{\"ok\": true, \"disks\": ["
                + "{\"device\": \"/dev/sda1\", \"mount\": \"/\", \"fstype\": \"ext4\","
                + " \"total\": 100, \"used\": 50, \"free\": 50, \"pct\": 50},"
                + "{\"device\": \"/dev/sda2\", \"mount\": \"/home\", \"fstype\": \"ext4\","
                + " \"total\": 100, \"used\": 80, \"free\": 20, \"pct\": 80}]}"));
        check("disk ketiga null", dua.thirdDisk() == null);
        check("gauge xternal null", GaugeData.from(dua).diskXternal == 0.0);
        StatusData tiga = StatusData.parse(new JSONObject(
                "{\"ok\": true, \"disks\": ["
                + "{\"device\": \"/dev/sda1\", \"mount\": \"/\", \"fstype\": \"ext4\","
                + " \"total\": 100, \"used\": 50, \"free\": 50, \"pct\": 50},"
                + "{\"device\": \"/dev/sda2\", \"mount\": \"/home\", \"fstype\": \"ext4\","
                + " \"total\": 100, \"used\": 80, \"free\": 20, \"pct\": 80},"
                + "{\"device\": \"/dev/sdb1\", \"mount\": \"/data\", \"fstype\": \"ext4\","
                + " \"total\": 100, \"used\": 30, \"free\": 70, \"pct\": 30},"
                + "{\"device\": \"/dev/sdc1\", \"mount\": \"/mnt/backup\", \"fstype\": \"ext4\","
                + " \"total\": 100, \"used\": 90, \"free\": 10, \"pct\": 90}]}"));
        check("disk ketiga data", tiga.thirdDisk() != null
                && "/mnt/backup".equals(tiga.thirdDisk().mount));
        check("gauge xternal data",
                Math.abs(GaugeData.from(tiga).diskXternal - 90.0) < 0.001);

        // ---- v1.4: widget mengikuti tema ----
        // ThemePicker.widgetStyleFor: tema x mode malam -> gaya widget
        check("widget gelap siang", ThemePicker.widgetStyleFor(Prefs.THEME_DARK, false)
                == ThemePicker.WIDGET_GAUGE_DARK);
        check("widget gelap malam", ThemePicker.widgetStyleFor(Prefs.THEME_DARK, true)
                == ThemePicker.WIDGET_GAUGE_DARK);
        check("widget terang siang", ThemePicker.widgetStyleFor(Prefs.THEME_LIGHT, false)
                == ThemePicker.WIDGET_GAUGE_LIGHT);
        check("widget terang malam", ThemePicker.widgetStyleFor(Prefs.THEME_LIGHT, true)
                == ThemePicker.WIDGET_GAUGE_LIGHT);
        check("widget dasbor siang", ThemePicker.widgetStyleFor(Prefs.THEME_DASHBOARD, false)
                == ThemePicker.WIDGET_DASH_LIGHT);
        check("widget dasbor malam", ThemePicker.widgetStyleFor(Prefs.THEME_DASHBOARD, true)
                == ThemePicker.WIDGET_DASH_DARK);
        check("widget dasbor beda",
                ThemePicker.WIDGET_DASH_LIGHT != ThemePicker.WIDGET_DASH_DARK);
        check("widget isDashboard", ThemePicker.isWidgetDashboard(ThemePicker.WIDGET_DASH_LIGHT)
                && ThemePicker.isWidgetDashboard(ThemePicker.WIDGET_DASH_DARK)
                && !ThemePicker.isWidgetDashboard(ThemePicker.WIDGET_GAUGE_DARK)
                && !ThemePicker.isWidgetDashboard(ThemePicker.WIDGET_GAUGE_LIGHT));

        // GaugeData: detail untuk sub-label widget dasbor (beban + byte)
        check("gauge beban", Math.abs(g.load1 - 0.17) < 0.001
                && Math.abs(g.load5 - 0.22) < 0.001
                && Math.abs(g.load15 - 0.15) < 0.001);
        check("gauge byte ram", g.memUsed == 2100000000L && g.memTotal == 4000000000L);
        check("gauge byte swap", g.swapUsed == 700000000L && g.swapTotal == 7000000000L);
        check("gauge byte root", g.diskRootUsed == 27000000000L
                && g.diskRootTotal == 46000000000L);
        check("gauge byte home", g.diskHomeUsed == 150000000000L
                && g.diskHomeTotal == 181000000000L);
        check("gauge byte xternal", g.diskXUsed == 284000000000L
                && g.diskXTotal == 298000000000L);

        // DashboardWidgetRenderer: tata letak kartu (murni, tanpa android.graphics)
        check("dash pad 640", DashboardWidgetRenderer.pad(640) == 16);
        check("dash gap 640", DashboardWidgetRenderer.gap(640) == 12);
        check("dash clockH 640", DashboardWidgetRenderer.clockH(640) == 92);
        check("dash cardW 640", DashboardWidgetRenderer.cardW(640) == 298);
        check("dash cardH 640", DashboardWidgetRenderer.cardH(640) == 160);
        check("dash cardX 640", DashboardWidgetRenderer.cardX(0, 640) == 16
                && DashboardWidgetRenderer.cardX(1, 640) == 326);
        check("dash cardY 640", DashboardWidgetRenderer.cardY(0, 640) == 16
                && DashboardWidgetRenderer.cardY(1, 640) == 188
                && DashboardWidgetRenderer.cardY(2, 640) == 360);
        check("dash clockY 640", DashboardWidgetRenderer.clockY(640) == 532);
        check("dash dalam batas 640",
                DashboardWidgetRenderer.cardX(1, 640)
                        + DashboardWidgetRenderer.cardW(640) == 640 - 16
                && DashboardWidgetRenderer.clockY(640)
                        + DashboardWidgetRenderer.clockH(640) == 640 - 16);
        check("dash dalam batas 512",
                DashboardWidgetRenderer.cardX(1, 512)
                        + DashboardWidgetRenderer.cardW(512) <= 512 - 8
                && DashboardWidgetRenderer.clockY(512)
                        + DashboardWidgetRenderer.clockH(512) <= 512 - 8
                && DashboardWidgetRenderer.cardW(512) > 0
                && DashboardWidgetRenderer.cardH(512) > 0);
        check("dash baris tidak tumpang",
                DashboardWidgetRenderer.cardY(1, 640)
                        > DashboardWidgetRenderer.cardY(0, 640)
                                + DashboardWidgetRenderer.cardH(640)
                && DashboardWidgetRenderer.clockY(640)
                        > DashboardWidgetRenderer.cardY(2, 640)
                                + DashboardWidgetRenderer.cardH(640));

        // ---- v1.5: widget fleksibel mengikuti ukuran panel ----
        // WidgetUpdater.clampSize: jepit ukuran bitmap widget
        check("clamp normal", WidgetUpdater.clampSize(640, 640)[0] == 640
                && WidgetUpdater.clampSize(640, 640)[1] == 640);
        check("clamp aspek lebar", WidgetUpdater.clampSize(1200, 300)[0] == 900
                && WidgetUpdater.clampSize(1200, 300)[1] == 300);
        check("clamp aspek tegak", WidgetUpdater.clampSize(300, 1200)[0] == 300
                && WidgetUpdater.clampSize(300, 1200)[1] == 600);
        check("clamp sisi panjang", WidgetUpdater.clampSize(2000, 1000)[0] == 1024
                && WidgetUpdater.clampSize(2000, 1000)[1] == 512);
        check("clamp sisi pendek", WidgetUpdater.clampSize(100, 80)[0] == 200
                && WidgetUpdater.clampSize(100, 80)[1] == 160);
        check("clamp invalid", WidgetUpdater.clampSize(0, 0)[0] == 640
                && WidgetUpdater.clampSize(0, 0)[1] == 640
                && WidgetUpdater.clampSize(-5, 100)[0] == 640);

        // DashboardWidgetRenderer.colsFor: jumlah kolom dari rasio aspek
        check("cols 0.8", DashboardWidgetRenderer.colsFor(0.8f) == 2);
        check("cols 1.0", DashboardWidgetRenderer.colsFor(1.0f) == 2);
        check("cols 1.14", DashboardWidgetRenderer.colsFor(1.14f) == 2);
        check("cols 1.15", DashboardWidgetRenderer.colsFor(1.15f) == 3);
        check("cols 1.3", DashboardWidgetRenderer.colsFor(1.3f) == 3);
        check("cols 1.59", DashboardWidgetRenderer.colsFor(1.59f) == 3);
        check("cols 1.6", DashboardWidgetRenderer.colsFor(1.6f) == 4);
        check("cols 2.5", DashboardWidgetRenderer.colsFor(2.5f) == 4);

        // Geometri persegi panjang: kanvas persegi 640 sama dengan yang lama
        check("rect pad 640", DashboardWidgetRenderer.padRect(640, 640) == 16);
        check("rect gap 640", DashboardWidgetRenderer.gapRect(640, 640) == 12);
        check("rect clockH 640", DashboardWidgetRenderer.clockHRect(640, 640) == 92);
        check("rect cardW 640", DashboardWidgetRenderer.cardWRect(640, 2, 16, 12) == 298);
        check("rect cardH 640", DashboardWidgetRenderer.cardHRect(640, 3, 16, 12, 92) == 160);
        check("rect cardX 640", DashboardWidgetRenderer.cardXRect(1, 16, 298, 12) == 326);
        check("rect cardY 640", DashboardWidgetRenderer.cardYRect(2, 16, 160, 12) == 360);
        check("rect clockY 640", DashboardWidgetRenderer.clockYRect(3, 16, 160, 12) == 532);

        // Geometri memanjang 1000x300 (cols=4): sel terakhir di dalam kanvas
        check("rect lebar cols", DashboardWidgetRenderer.colsFor(1000f / 300f) == 4);
        check("rect lebar cardW", DashboardWidgetRenderer.cardWRect(1000, 4, 8, 6) == 241);
        check("rect lebar cardH", DashboardWidgetRenderer.cardHRect(300, 2, 8, 6, 0) == 139);
        check("rect lebar batas kanan",
                DashboardWidgetRenderer.cardXRect(3, 8, 241, 6) + 241 <= 1000 - 8);
        check("rect lebar batas bawah",
                DashboardWidgetRenderer.cardYRect(1, 8, 139, 6) + 139 <= 300 - 8);

        // Geometri sedang 750x500 (cols=3): kartu + jam di dalam kanvas
        check("rect sedang cols", DashboardWidgetRenderer.colsFor(750f / 500f) == 3);
        check("rect sedang cardW", DashboardWidgetRenderer.cardWRect(750, 3, 13, 9) == 235);
        check("rect sedang cardH", DashboardWidgetRenderer.cardHRect(500, 2, 13, 9, 72) == 192);
        check("rect sedang batas kanan",
                DashboardWidgetRenderer.cardXRect(2, 13, 235, 9) + 235 <= 750 - 13);
        check("rect sedang batas bawah",
                DashboardWidgetRenderer.clockYRect(2, 13, 192, 9) + 72 <= 500 - 13);

        // Geometri tegak 400x700 (cols=2): struktur lama, kartu + jam muat
        check("rect tegak cols", DashboardWidgetRenderer.colsFor(400f / 700f) == 2);
        check("rect tegak cardW", DashboardWidgetRenderer.cardWRect(400, 2, 10, 8) == 186);
        check("rect tegak cardH", DashboardWidgetRenderer.cardHRect(700, 3, 10, 8, 58) == 199);
        check("rect tegak batas kanan",
                DashboardWidgetRenderer.cardXRect(1, 10, 186, 8) + 186 <= 400 - 10);
        check("rect tegak batas bawah",
                DashboardWidgetRenderer.clockYRect(3, 10, 199, 8) + 58 <= 700 - 10);

        // Skala isi kartu + sub-label muat
        check("cellScale persegi",
                Math.abs(DashboardWidgetRenderer.cellScale(298f, 160f) - 1.0f) < 0.001);
        check("cellScale lebar",
                Math.abs(DashboardWidgetRenderer.cellScale(241f, 139f) - 0.809f) < 0.001);
        check("subFits muat",
                DashboardWidgetRenderer.subFits(139f, 0.809f));
        check("subFits tidak muat",
                !DashboardWidgetRenderer.subFits(100f, 1.0f));

        // GaugeRenderer: tata letak gauge memanjang
        check("gauge wide 1.5", GaugeRenderer.isWideLayout(1.5f));
        check("gauge wide 1.4", !GaugeRenderer.isWideLayout(1.4f));
        check("gauge wide 1.0", !GaugeRenderer.isWideLayout(1.0f));
        check("gauge wide 0.6", !GaugeRenderer.isWideLayout(0.6f));
        check("gauge side lebar", GaugeRenderer.gaugeSideFor(1000, 300) == 300);
        check("gauge side persegi", GaugeRenderer.gaugeSideFor(640, 640) == 640);
        check("gauge side tegak", GaugeRenderer.gaugeSideFor(400, 700) == 400);
        check("gauge panelX", GaugeRenderer.panelXFor(1000, 300) == 308);
        check("gauge panel cols lebar", GaugeRenderer.panelColsFor(684) == 2);
        check("gauge panel cols batas", GaugeRenderer.panelColsFor(300) == 2
                && GaugeRenderer.panelColsFor(299) == 1);
        check("gauge panel cols sempit", GaugeRenderer.panelColsFor(200) == 1);
        check("gauge rows 2kol", GaugeRenderer.metricRowsFor(2) == 3);
        check("gauge rows 1kol", GaugeRenderer.metricRowsFor(1) == 6);
        check("gauge rowH", Math.abs(GaugeRenderer.metricRowH(300, 6) - 50f) < 0.001
                && Math.abs(GaugeRenderer.metricRowH(300, 3) - 100f) < 0.001);

        System.out.println("HASIL OFFLINE: " + passed + " lolos, " + failed + " gagal");
        if (failed > 0) {
            System.exit(1);
        }
    }

    private static void check(String name, boolean ok) {
        if (ok) {
            passed++;
            System.out.println("  Lolos: " + name);
        } else {
            failed++;
            System.out.println("  GAGAL: " + name);
        }
    }
}
