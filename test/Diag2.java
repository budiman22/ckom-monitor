import java.io.*;
import java.net.*;

public class Diag2 {
    public static void main(String[] a) throws Exception {
        System.out.println("== raw Socket ke 127.0.0.1:18090 ==");
        try {
            Socket s = new Socket();
            s.connect(new InetSocketAddress("127.0.0.1", 18090), 3000);
            s.setSoTimeout(3000);
            System.out.println("socket terhubung: " + s.isConnected());
            OutputStream out = s.getOutputStream();
            out.write(("GET /api/status HTTP/1.1\r\n"
                    + "Host: 127.0.0.1:18090\r\n"
                    + "Cookie: fm_session=mocktoken123\r\n"
                    + "Connection: close\r\n\r\n").getBytes("UTF-8"));
            out.flush();
            InputStream in = s.getInputStream();
            byte[] buf = new byte[8192];
            int n = in.read(buf);
            System.out.println("byte dibaca: " + n);
            if (n > 0) {
                System.out.println(new String(buf, 0, Math.min(n, 500), "UTF-8"));
            }
            s.close();
        } catch (Exception e) {
            System.out.println("SOCKET GAGAL: " + e);
        }

        System.out.println("== HttpURLConnection ke http://localhost:18090 ==");
        try {
            HttpURLConnection c = (HttpURLConnection)
                    new URL("http://localhost:18090/api/status").openConnection();
            c.setConnectTimeout(3000);
            c.setReadTimeout(3000);
            c.setRequestProperty("Cookie", "fm_session=mocktoken123");
            System.out.println("response code: " + c.getResponseCode());
        } catch (Exception e) {
            System.out.println("HTTP GAGAL: " + e);
        }
    }
}
