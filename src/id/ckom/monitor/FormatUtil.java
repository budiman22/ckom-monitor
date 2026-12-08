package id.ckom.monitor;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Format tampilan angka (byte, persen, uptime, jam). */
public final class FormatUtil {

    private FormatUtil() {
    }

    public static String bytes(long b) {
        if (b < 1024) {
            return b + " B";
        }
        double v = b;
        String[] units = { "KB", "MB", "GB", "TB" };
        int i = -1;
        while (v >= 1024 && i < units.length - 1) {
            v /= 1024;
            i++;
        }
        return String.format(Locale.getDefault(), "%.1f %s", v, units[i]);
    }

    public static String pct(double p) {
        return String.format(Locale.getDefault(), "%.1f%%", p);
    }

    public static String uptime(long sec) {
        long days = sec / 86400;
        long h = (sec % 86400) / 3600;
        long m = (sec % 3600) / 60;
        if (days > 0) {
            return days + " hari " + h + " jam " + m + " mnt";
        }
        if (h > 0) {
            return h + " jam " + m + " mnt";
        }
        return m + " mnt";
    }

    /** Jam "HH:mm" dari epoch millis. */
    public static String timeHM(long millis) {
        SimpleDateFormat f = new SimpleDateFormat("HH:mm", Locale.getDefault());
        return f.format(new Date(millis));
    }

    /** Jam "HH:mm:ss" dari epoch millis. */
    public static String timeHMS(long millis) {
        SimpleDateFormat f = new SimpleDateFormat("HH:mm:ss", Locale.getDefault());
        return f.format(new Date(millis));
    }

    /** Tanggal "Selasa, 8 Desember" (Bahasa Indonesia). */
    public static String dateId(long millis) {
        SimpleDateFormat f = new SimpleDateFormat("EEEE, d MMMM", new Locale("id", "ID"));
        return f.format(new Date(millis));
    }

    /** "mount pct%" untuk disk paling penuh, atau "-" bila tidak ada data. */
    public static String fullestDisk(StatusData d) {
        StatusData.Disk best = d.fullestDisk();
        if (best == null) {
            return "-";
        }
        return best.mount + " " + pct(best.pct);
    }

    // ---- Teks untuk layout terang (v1.0) ----

    /** "Inti 1: 2,0% • Inti 2: 1,3% …\nBeban (1/5/15 mnt): 0,22 / 0,07 / 0,07".
     *  Bila tidak ada data inti, pakai teks cadangan noCores (mis. "Jumlah inti: 4"). */
    public static String cpuDetail(StatusData d, String noCores) {
        StringBuilder sb = new StringBuilder();
        if (d.cores != null && d.cores.length > 0) {
            for (int i = 0; i < d.cores.length; i++) {
                if (i > 0) {
                    sb.append("  •  ");
                }
                sb.append("Inti ").append(i + 1).append(": ").append(pct(d.cores[i]));
            }
        } else {
            sb.append(noCores);
        }
        sb.append("\nBeban (1/5/15 mnt): ")
                .append(String.format(Locale.getDefault(), "%.2f / %.2f / %.2f",
                        d.load1, d.load5, d.load15));
        return sb.toString();
    }

    /** "Terpakai 2,1 GB dari 3,7 GB (55,4%)\nTersedia: 1,7 GB". */
    public static String ramSummary(StatusData d) {
        return "Terpakai " + bytes(d.memUsed) + " dari " + bytes(d.memTotal)
                + " (" + pct(d.memPct()) + ")\nTersedia: " + bytes(d.memAvailable);
    }

    /** "Swap terpakai 679,3 MB dari 7,5 GB", atau "Swap: tidak ada". */
    public static String swapSummary(StatusData d) {
        if (d.swapTotal <= 0) {
            return "Swap: tidak ada";
        }
        return "Swap terpakai " + bytes(d.swapUsed) + " dari " + bytes(d.swapTotal);
    }

    /** Satu baris per disk: "/ (ext4): 26,7 GB / 45,5 GB (58,7%)". */
    public static String disksSummary(StatusData d) {
        if (d.disks == null || d.disks.isEmpty()) {
            return "--";
        }
        StringBuilder sb = new StringBuilder();
        for (StatusData.Disk dk : d.disks) {
            if (sb.length() > 0) {
                sb.append("\n");
            }
            sb.append(dk.mount).append(" (").append(dk.fstype).append("): ")
                    .append(bytes(dk.used)).append(" / ").append(bytes(dk.total))
                    .append(" (").append(pct(dk.pct)).append(")");
        }
        return sb.toString();
    }
}
