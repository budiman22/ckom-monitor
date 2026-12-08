package id.ckom.monitor;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * Klien HTTP untuk ckom-status-server (server status mandiri, Python stdlib).
 * Murni Java (java.net + org.json), tanpa dependensi Android,
 * supaya bisa diuji di JVM biasa.
 *
 * Alur: GET /api/status dengan cookie fm_session.
 * Bila 401 -> POST /api/login -> ulangi status.
 * Bila URL utama gagal terhubung -> coba URL cadangan (bila diisi).
 * v2.0: tidak ada lagi URL bawaan — alamat server diisi pengguna di Pengaturan.
 */
public class ApiClient {

    public static final int TIMEOUT_MS = 6000;

    /** Jenis kegagalan: 0 = tidak terhubung, 1 = login/password, 2 = jawaban server aneh. */
    public static class ApiException extends Exception {
        public final int kind;

        public ApiException(int kind, String msg) {
            super(msg);
            this.kind = kind;
        }

        public ApiException(int kind, String msg, Throwable cause) {
            super(msg, cause);
            this.kind = kind;
        }
    }

    public static class StatusResult {
        public StatusData data;
        public String usedBaseUrl;
        /** Token sesi terbaru (sama dengan token lama bila masih berlaku). */
        public String token;
    }

    /**
     * Ambil status server. Mencoba URL utama dulu, lalu URL cadangan.
     * Kegagalan login (password salah) tidak dicoba ke URL lain
     * karena kedua URL menunjuk server yang sama.
     * Bila URL utama kosong -> ApiException kind 0 "Alamat server belum diisi"
     * (tanpa mencoba jaringan sama sekali).
     */
    public static StatusResult getStatus(String primaryUrl, String password, String savedToken)
            throws ApiException {
        return getStatus(primaryUrl, "", password, savedToken);
    }

    /** Overload dengan URL cadangan eksplisit (dipakai unit test). */
    public static StatusResult getStatus(String primaryUrl, String fallbackUrl,
            String password, String savedToken) throws ApiException {
        String primary = normalize(primaryUrl);
        if (primary.isEmpty()) {
            throw new ApiException(0, "Alamat server belum diisi");
        }
        String[] bases = basesFor(primary, fallbackUrl);
        ApiException lastErr = null;
        for (String base : bases) {
            try {
                return getStatusOneBase(base, password, savedToken);
            } catch (ApiException e) {
                lastErr = e;
                if (e.kind == 1) {
                    throw e; // password salah -> percuma coba URL lain
                }
                // io / server error -> coba URL berikutnya
            }
        }
        if (lastErr != null) {
            throw lastErr;
        }
        throw new ApiException(0, "Tidak dapat terhubung");
    }

    /**
     * Murni (bisa diuji offline): daftar URL yang akan dicoba, sudah
     * dinormalisasi dan tanpa yang kosong. URL utama dulu, lalu cadangan
     * (bila diisi dan berbeda dari utama).
     */
    public static String[] basesFor(String primaryUrl, String fallbackUrl) {
        String primary = normalize(primaryUrl);
        String fallback = normalize(fallbackUrl);
        if (primary.isEmpty()) {
            return new String[0];
        }
        if (fallback.isEmpty() || fallback.equals(primary)) {
            return new String[]{primary};
        }
        return new String[]{primary, fallback};
    }

    private static StatusResult getStatusOneBase(String base, String password, String token)
            throws ApiException {
        JSONObject json = fetchStatus(base, token);
        String usedToken = token;
        if (json == null) { // 401 -> sesi habis / belum login
            if (password == null || password.isEmpty()) {
                throw new ApiException(1, "Password belum diisi");
            }
            usedToken = login(base, password);
            json = fetchStatus(base, usedToken);
            if (json == null) {
                throw new ApiException(1, "Login gagal");
            }
        }
        StatusResult r = new StatusResult();
        r.data = StatusData.parse(json);
        r.usedBaseUrl = base;
        r.token = usedToken;
        return r;
    }

    /** GET /api/status. Kembalikan JSONObject, atau null bila 401. */
    private static JSONObject fetchStatus(String base, String token) throws ApiException {
        HttpURLConnection conn = null;
        try {
            URL url = new URL(join(base, "/api/status"));
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(TIMEOUT_MS);
            conn.setReadTimeout(TIMEOUT_MS);
            if (token != null && !token.isEmpty()) {
                conn.setRequestProperty("Cookie", "fm_session=" + token);
            }
            int code = conn.getResponseCode();
            if (code == 401) {
                return null;
            }
            String resp = readAll(code >= 200 && code < 300
                    ? conn.getInputStream() : conn.getErrorStream());
            if (code < 200 || code >= 300) {
                throw new ApiException(2, "HTTP " + code);
            }
            return new JSONObject(resp);
        } catch (JSONException e) {
            throw new ApiException(2, "Jawaban server tidak dapat dibaca", e);
        } catch (IOException e) {
            throw new ApiException(0, "Tidak dapat terhubung: " + e.getMessage(), e);
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    /** POST /api/login. Kembalikan token sesi fm_session. */
    public static String login(String baseUrl, String password) throws ApiException {
        HttpURLConnection conn = null;
        try {
            URL url = new URL(join(baseUrl, "/api/login"));
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(TIMEOUT_MS);
            conn.setReadTimeout(TIMEOUT_MS);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json");
            JSONObject body = new JSONObject();
            body.put("password", password);
            byte[] bytes = body.toString().getBytes(StandardCharsets.UTF_8);
            conn.setRequestProperty("Content-Length", Integer.toString(bytes.length));
            OutputStream os = conn.getOutputStream();
            os.write(bytes);
            os.flush();
            os.close();
            int code = conn.getResponseCode();
            String resp = readAll(code >= 200 && code < 300
                    ? conn.getInputStream() : conn.getErrorStream());
            if (code == 401 || code == 403) {
                throw new ApiException(1, "Login ditolak");
            }
            if (code < 200 || code >= 300) {
                throw new ApiException(2, "HTTP " + code);
            }
            JSONObject json = new JSONObject(resp);
            if (!json.optBoolean("ok", false)) {
                throw new ApiException(1, "Login gagal");
            }
            String token = extractSession(conn);
            if (token == null || token.isEmpty()) {
                throw new ApiException(2, "Server tidak mengirim sesi");
            }
            return token;
        } catch (JSONException e) {
            throw new ApiException(2, "Jawaban server tidak dapat dibaca", e);
        } catch (IOException e) {
            throw new ApiException(0, "Tidak dapat terhubung: " + e.getMessage(), e);
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    /** Ambil nilai fm_session dari header Set-Cookie. */
    private static String extractSession(HttpURLConnection conn) {
        Map<String, List<String>> headers = conn.getHeaderFields();
        if (headers == null) {
            return null;
        }
        for (Map.Entry<String, List<String>> e : headers.entrySet()) {
            if (e.getKey() != null && e.getKey().equalsIgnoreCase("Set-Cookie")) {
                for (String v : e.getValue()) {
                    if (v == null) {
                        continue;
                    }
                    for (String part : v.split(";")) {
                        String p = part.trim();
                        if (p.startsWith("fm_session=")) {
                            return p.substring("fm_session=".length());
                        }
                    }
                }
            }
        }
        return null;
    }

    /** Normalisasi URL: buang spasi & garis miring akhir, tambahkan http:// bila perlu. */
    public static String normalize(String url) {
        if (url == null) {
            return "";
        }
        String u = url.trim();
        while (u.endsWith("/")) {
            u = u.substring(0, u.length() - 1);
        }
        if (!u.isEmpty() && !u.contains("://")) {
            u = "http://" + u;
        }
        return u;
    }

    private static String join(String base, String path) {
        String b = normalize(base);
        return b + path;
    }

    private static String readAll(InputStream in) throws IOException {
        if (in == null) {
            return "";
        }
        BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder();
        char[] buf = new char[4096];
        int n;
        while ((n = r.read(buf)) != -1) {
            sb.append(buf, 0, n);
        }
        return sb.toString();
    }
}
