package id.ckom.monitor;

/**
 * Data untuk gauge lingkaran: 6 nilai 0-100 + uptime + status offline.
 * Nilai dijepit ke 0-100 supaya arc tidak pernah keluar dari sektornya.
 */
public final class GaugeData {

    public double cpu, ram, swap, diskRoot, diskHome, diskXternal;
    public long uptimeSec;
    public boolean offline;

    // Detail untuk sub-label widget dasbor (v1.4); 0 bila tidak diketahui.
    public double load1, load5, load15;
    public long memUsed, memTotal, swapUsed, swapTotal;
    public long diskRootUsed, diskRootTotal;
    public long diskHomeUsed, diskHomeTotal;
    public long diskXUsed, diskXTotal;

    public static GaugeData empty() {
        return new GaugeData();
    }

    /**
     * Bangun dari StatusData. Disk dicari berdasarkan mount
     * (bukan urutan), jadi urutan disks dari server tidak masalah.
     */
    public static GaugeData from(StatusData d) {
        GaugeData g = new GaugeData();
        if (d == null) {
            return g;
        }
        g.cpu = clamp(d.cpuPct);
        g.ram = clamp(d.memPct());
        g.swap = clamp(d.swapPct());
        g.diskRoot = clamp(pctOf(d.diskByMount("/")));
        g.diskHome = clamp(pctOf(d.diskByMount("/home")));
        g.diskXternal = clamp(pctOf(d.thirdDisk()));
        g.uptimeSec = d.uptimeSec;
        // Detail untuk sub-label widget dasbor (v1.4).
        g.load1 = d.load1;
        g.load5 = d.load5;
        g.load15 = d.load15;
        g.memUsed = d.memUsed;
        g.memTotal = d.memTotal;
        g.swapUsed = d.swapUsed;
        g.swapTotal = d.swapTotal;
        StatusData.Disk r = d.diskByMount("/");
        if (r != null) {
            g.diskRootUsed = r.used;
            g.diskRootTotal = r.total;
        }
        StatusData.Disk h = d.diskByMount("/home");
        if (h != null) {
            g.diskHomeUsed = h.used;
            g.diskHomeTotal = h.total;
        }
        StatusData.Disk x = d.thirdDisk();
        if (x != null) {
            g.diskXUsed = x.used;
            g.diskXTotal = x.total;
        }
        return g;
    }

    private static double pctOf(StatusData.Disk dk) {
        return dk == null ? 0 : dk.pct;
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
