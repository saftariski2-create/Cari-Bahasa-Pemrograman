package caribahasa;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;

/** Pengambil data HTTP (GET) memakai java.net.http.HttpClient bawaan JDK. */
public final class Http {

    public static final String UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Safari/537.36";

    private static final HttpClient CLIENT = HttpClient.newBuilder()
        .followRedirects(HttpClient.Redirect.NORMAL)
        .connectTimeout(Duration.ofSeconds(10))
        .build();

    private Http() {
    }

    /** Ambil isi halaman/berkas teks. */
    public static String text(String url) throws Exception {
        return text(url, 9000, null);
    }

    public static String text(String url, int timeoutMs) throws Exception {
        return text(url, timeoutMs, null);
    }

    public static String text(String url, int timeoutMs, Map<String, String> headers) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(url))
            .timeout(Duration.ofMillis(timeoutMs))
            .header("User-Agent", UA)
            .header("Accept-Language", "id-ID,id;q=0.9,en;q=0.8")
            .GET();
        if (headers != null) headers.forEach(builder::header);

        HttpResponse<String> res = CLIENT.send(builder.build(), HttpResponse.BodyHandlers.ofString());
        int status = res.statusCode();
        if (status < 200 || status >= 300) {
            throw new IllegalStateException("HTTP " + status + " untuk " + url);
        }
        return res.body();
    }

    /** Ambil JSON lalu langsung di-parse. */
    public static Object json(String url) throws Exception {
        return Json.parse(text(url, 9000, null));
    }

    public static Object json(String url, int timeoutMs) throws Exception {
        return Json.parse(text(url, timeoutMs, null));
    }

    public static Object json(String url, int timeoutMs, Map<String, String> headers) throws Exception {
        return Json.parse(text(url, timeoutMs, headers));
    }
}
