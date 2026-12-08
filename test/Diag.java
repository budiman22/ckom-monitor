import java.net.*;
import java.util.*;

public class Diag {
    public static void main(String[] a) throws Exception {
        System.out.println("http.proxyHost=" + System.getProperty("http.proxyHost"));
        System.out.println("http.proxyPort=" + System.getProperty("http.proxyPort"));
        System.out.println("http.nonProxyHosts=" + System.getProperty("http.nonProxyHosts"));
        System.out.println("useSystemProxies=" + System.getProperty("java.net.useSystemProxies"));
        List<Proxy> ps = ProxySelector.getDefault()
                .select(new URI("http://127.0.0.1:18080/api/status"));
        System.out.println("proxy terpilih: " + ps);
        HttpURLConnection c = (HttpURLConnection)
                new URL("http://127.0.0.1:18080/api/status").openConnection();
        c.setConnectTimeout(3000);
        c.setReadTimeout(3000);
        c.setRequestProperty("Cookie", "fm_session=mocktoken123");
        System.out.println("response code: " + c.getResponseCode());
    }
}
