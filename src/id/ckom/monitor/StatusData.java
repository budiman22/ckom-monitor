package id.ckom.monitor;

import java.util.ArrayList;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;

/** Model data dari GET /api/status. Parsing defensif (opt*), tanpa lempar. */
public class StatusData {

    public double cpuPct;
    public double[] cores = new double[0];
    public int cpuCount;
    public double load1, load5, load15;

    public long memTotal, memUsed, memFree, memAvailable;
    public long swapTotal, swapUsed;

    public long uptimeSec;

    public List<Disk> disks = new ArrayList<Disk>();
    public List<Proc> topCpu = new ArrayList<Proc>();
    public List<Proc> topMem = new ArrayList<Proc>();

    public static class Disk {
        public String device, mount, fstype;
        public long total, used, free;
        public double pct;
    }

    public static class Proc {
        public int pid;
        public String name;
        public double cpu, mem;
    }

    public static StatusData parse(JSONObject root) {
        StatusData d = new StatusData();
        if (root == null) {
            return d;
        }
        JSONObject cpu = root.optJSONObject("cpu");
        if (cpu != null) {
            d.cpuPct = cpu.optDouble("pct", 0);
            d.cpuCount = cpu.optInt("count", 0);
            d.load1 = cpu.optDouble("load1", 0);
            d.load5 = cpu.optDouble("load5", 0);
            d.load15 = cpu.optDouble("load15", 0);
            JSONArray arr = cpu.optJSONArray("cores");
            if (arr != null) {
                d.cores = new double[arr.length()];
                for (int i = 0; i < arr.length(); i++) {
                    d.cores[i] = arr.optDouble(i, 0);
                }
            }
        }
        JSONObject mem = root.optJSONObject("mem");
        if (mem != null) {
            d.memTotal = mem.optLong("total", 0);
            d.memUsed = mem.optLong("used", 0);
            d.memFree = mem.optLong("free", 0);
            d.memAvailable = mem.optLong("available", 0);
            d.swapTotal = mem.optLong("swap_total", 0);
            d.swapUsed = mem.optLong("swap_used", 0);
        }
        d.uptimeSec = root.optLong("uptime", 0);
        JSONArray disks = root.optJSONArray("disks");
        if (disks != null) {
            for (int i = 0; i < disks.length(); i++) {
                JSONObject o = disks.optJSONObject(i);
                if (o == null) {
                    continue;
                }
                Disk dk = new Disk();
                dk.device = o.optString("device", "");
                dk.mount = o.optString("mount", "");
                dk.fstype = o.optString("fstype", "");
                dk.total = o.optLong("total", 0);
                dk.used = o.optLong("used", 0);
                dk.free = o.optLong("free", 0);
                dk.pct = o.optDouble("pct", 0);
                d.disks.add(dk);
            }
        }
        d.topCpu = parseProcs(root.optJSONArray("top_cpu"));
        d.topMem = parseProcs(root.optJSONArray("top_mem"));
        return d;
    }

    private static List<Proc> parseProcs(JSONArray arr) {
        List<Proc> out = new ArrayList<Proc>();
        if (arr == null) {
            return out;
        }
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) {
                continue;
            }
            Proc p = new Proc();
            p.pid = o.optInt("pid", 0);
            p.name = o.optString("name", "?");
            p.cpu = o.optDouble("cpu", 0);
            p.mem = o.optDouble("mem", 0);
            out.add(p);
        }
        return out;
    }

    /** Persen RAM terpakai, 0 bila total tidak diketahui. */
    public double memPct() {
        if (memTotal <= 0) {
            return 0;
        }
        return 100.0 * memUsed / memTotal;
    }

    /** Cari disk berdasarkan mount, atau null bila tidak ada. */
    public Disk diskByMount(String mount) {
        if (mount == null) {
            return null;
        }
        for (Disk dk : disks) {
            if (mount.equals(dk.mount)) {
                return dk;
            }
        }
        return null;
    }

    /**
     * Disk ketiga untuk kartu/gauge "Xternal" (v2.0, universal): disk
     * paling penuh SELAIN "/" dan "/home" — mis. disk data/eksternal
     * di server mana pun. Null bila server hanya punya "/" dan "/home".
     */
    public Disk thirdDisk() {
        Disk best = null;
        for (Disk dk : disks) {
            if (dk == null || dk.mount == null) {
                continue;
            }
            if ("/".equals(dk.mount) || "/home".equals(dk.mount)) {
                continue;
            }
            if (best == null || dk.pct > best.pct) {
                best = dk;
            }
        }
        return best;
    }

    /** Persen swap terpakai, 0 bila tidak ada swap. */
    public double swapPct() {
        if (swapTotal <= 0) {
            return 0;
        }
        return 100.0 * swapUsed / swapTotal;
    }

    /** Disk paling penuh, atau null bila tidak ada data disk. */
    public Disk fullestDisk() {
        Disk best = null;
        for (Disk dk : disks) {
            if (best == null || dk.pct > best.pct) {
                best = dk;
            }
        }
        return best;
    }
}
