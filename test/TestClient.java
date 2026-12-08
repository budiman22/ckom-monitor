package id.ckom.monitor;

/**
 * Harness uji ApiClient terhadap mock server lokal.
 * Jalankan: java -cp test-classes:classes:android.jar id.ckom.monitor.TestClient
 * Password uji ("test123") hanya ada di harness ini, TIDAK di APK.
 */
public class TestClient {

    private static int passed = 0;
    private static int failed = 0;

    public static void main(String[] args) throws Exception {
        String primary = "http://127.0.0.1:18080";
        String fallback = "http://127.0.0.1:18081";

        // Tes 1: login baru + status (tanpa token tersimpan)
        try {
            ApiClient.StatusResult r =
                    ApiClient.getStatus(primary, fallback, "test123", null);
            check("tes1 ok", r != null && r.data != null);
            check("tes1 cpu", Math.abs(r.data.cpuPct - 2.0) < 0.001);
            check("tes1 cores", r.data.cores.length == 4);
            check("tes1 load1", Math.abs(r.data.load1 - 0.17) < 0.001);
            check("tes1 mem", r.data.memTotal == 4000000000L
                    && Math.abs(r.data.memPct() - 52.5) < 0.01);
            check("tes1 uptime", r.data.uptimeSec == 27454);
            check("tes1 disks", r.data.disks.size() == 3);
            check("tes1 disk penuh", r.data.fullestDisk() != null
                    && r.data.fullestDisk().mount.equals("/mnt/external"));
            check("tes1 top cpu", r.data.topCpu.size() == 2
                    && r.data.topCpu.get(0).name.equals("chrome"));
            check("tes1 token", "mocktoken123".equals(r.token));
            check("tes1 base", primary.equals(r.usedBaseUrl));
            System.out.println("tes1 ringkasan: CPU " + FormatUtil.pct(r.data.cpuPct)
                    + ", RAM " + FormatUtil.pct(r.data.memPct())
                    + ", disk penuh " + FormatUtil.fullestDisk(r.data)
                    + ", uptime " + FormatUtil.uptime(r.data.uptimeSec));
        } catch (Exception e) {
            fail("tes1 exception: " + e);
        }

        // Tes 2: token kedaluwarsa -> login ulang otomatis
        try {
            ApiClient.StatusResult r =
                    ApiClient.getStatus(primary, fallback, "test123", "token-kadaluwarsa");
            check("tes2 relogin ok", r != null && r.data != null);
            check("tes2 token baru", "mocktoken123".equals(r.token));
        } catch (Exception e) {
            fail("tes2 exception: " + e);
        }

        // Tes 3: password salah -> ApiException kind 1
        try {
            ApiClient.getStatus(primary, fallback, "salah", null);
            fail("tes3 harusnya gagal login");
        } catch (ApiClient.ApiException e) {
            check("tes3 kind=1 (auth)", e.kind == 1);
        }

        // Tes 4: URL utama mati -> fallback dipakai
        try {
            ApiClient.StatusResult r = ApiClient.getStatus(
                    "http://127.0.0.1:19999", fallback, "test123", null);
            check("tes4 fallback ok", r != null && r.data != null);
            check("tes4 base fallback", fallback.equals(r.usedBaseUrl));
        } catch (Exception e) {
            fail("tes4 exception: " + e);
        }

        // Tes 5: URL utama mati + fallback mati -> ApiException kind 0
        try {
            ApiClient.getStatus("http://127.0.0.1:19999",
                    "http://127.0.0.1:19998", "test123", null);
            fail("tes5 harusnya gagal koneksi");
        } catch (ApiClient.ApiException e) {
            check("tes5 kind=0 (io)", e.kind == 0);
        }

        // Tes 6: normalisasi URL
        check("tes6 normalize", ApiClient.normalize("myserver.local/")
                .equals("http://myserver.local"));
        check("tes6 normalize2", ApiClient.normalize("http://myserver.local///")
                .equals("http://myserver.local"));

        System.out.println("HASIL: " + passed + " lolos, " + failed + " gagal");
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

    private static void fail(String name) {
        failed++;
        System.out.println("  GAGAL: " + name);
    }
}
