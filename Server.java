package caribahasa;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Pattern;

/**
 * Server web CariBahasa — murni Java (HttpServer bawaan JDK), tanpa framework & tanpa dependensi.
 * Menyajikan berkas statis di folder public/ dan API JSON.
 */
public final class Server {

    private static final Pattern WEATHER_RE =
        Pattern.compile("\\b(cuaca|weather|suhu|udara|hujan|ramalan|prakiraan|panas|dingin)\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern NEWS_RE =
        Pattern.compile("\\b(berita|news|kabar|headline|artikel|terbaru|update|trend)\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern STOCK_RE =
        Pattern.compile("\\b(saham|stock|bursa|ihsg|indeks|harga saham|ticker|ipo)\\b", Pattern.CASE_INSENSITIVE);

    // Filter kata-kata tidak pantas / tidak senonoh (Indonesia & Inggris)
    private static final Pattern PROFANITY_RE = Pattern.compile(
        "\\b(" +
        // Bahasa Indonesia
        "kontol|memek|ngentot|jancok|jancuk|asu|bajingan|bangsat|brengsek|keparat|" +
        "anjing|anjg|anjir|anying|tolol|goblok|goblog|bodoh|idiot|bego|" +
        "babi|setan|iblis|laknat|sialan|kampret|kampr3t|monyet|" +
        "ngewe|peler|itil|tempik|pepek|titit|bugil|bokep|pornografi|porno|" +
        "lonte|pelacur|sundal|lacur|jablay|perek|coli|colmek|" +
        "tai|taik|t4i|tahi|bangke|mampus|bacot|bacod|bac0t|" +
        "fuck|shit|bitch|asshole|dick|pussy|porn|sex|xxx|nude|naked|hentai|" +
        "damn|bastard|slut|whore|cock|penis|vagina|boobs|tits|" +
        "k[o0]nt[o0]l|m[e3]m[e3]k|ng[e3]nt[o0]t|g[o0]bl[o0]k|t[o0]l[o0]l|b[o0]k[e3]p|" +
        // Judol / Situs Ilegal
        "slot|slots|slot88|judol|judi|judionline|togel|jiwatogel|kasino|casino|gacor|gacor88|" +
        "maxwin|pragmatic|zeus|sbobet|poker|dominoqq|taruhan|baccarat|roulette|" +
        "daftar\\s*member|claim\\s*bonus|bajakteam" +
        ")\\b", Pattern.CASE_INSENSITIVE);

    private static boolean containsProfanity(String text) {
        if (text == null || text.isEmpty()) return false;
        // Normalisasi: ganti angka pengganti huruf
        String normalized = text.toLowerCase()
            .replace('0', 'o').replace('3', 'e').replace('1', 'i')
            .replace('4', 'a').replace('5', 's').replace('7', 't')
            .replace('@', 'a').replace('$', 's');
        return PROFANITY_RE.matcher(normalized).find();
    }

    private static final ExecutorService POOL = Executors.newFixedThreadPool(16);
    private static final long START = System.currentTimeMillis();

    private static final Path PUBLIC = resolvePublic();

    private static final Map<String, String> MIME = new LinkedHashMap<>();
    static {
        MIME.put(".html", "text/html; charset=UTF-8");
        MIME.put(".css", "text/css; charset=UTF-8");
        MIME.put(".js", "application/javascript; charset=UTF-8");
        MIME.put(".json", "application/json; charset=UTF-8");
        MIME.put(".svg", "image/svg+xml");
        MIME.put(".png", "image/png");
        MIME.put(".jpg", "image/jpeg");
        MIME.put(".ico", "image/x-icon");
        MIME.put(".txt", "text/plain; charset=UTF-8");
    }

    /* ------------------------------ utilitas ------------------------------ */

    private static Path resolvePublic() {
        for (String c : new String[]{"public", "../public", "/workspace/cari-bahasa-java/public"}) {
            Path p = Path.of(c);
            if (Files.isDirectory(p)) return p;
        }
        return Path.of("public");
    }

    private interface Producer<T> {
        T get() throws Exception;
    }

    private static <T> T safe(Producer<T> p, T fallback) {
        try {
            return p.get();
        } catch (Exception e) {
            System.err.println("[api] " + e.getMessage());
            return fallback;
        }
    }

    private static Map<String, String> queryParams(HttpExchange ex) {
        Map<String, String> out = new LinkedHashMap<>();
        String raw = ex.getRequestURI().getRawQuery();
        if (raw == null || raw.isEmpty()) return out;
        for (String pair : raw.split("&")) {
            int eq = pair.indexOf('=');
            if (eq < 0) continue;
            out.put(
                URLDecoder.decode(pair.substring(0, eq), StandardCharsets.UTF_8),
                URLDecoder.decode(pair.substring(eq + 1), StandardCharsets.UTF_8)
            );
        }
        return out;
    }

    private static void sendJson(HttpExchange ex, int code, Object payload) throws IOException {
        byte[] bytes = Json.write(payload).getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        ex.getResponseHeaders().set("Cache-Control", "no-store");
        ex.sendResponseHeaders(code, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static boolean sendStatic(HttpExchange ex, String urlPath) throws IOException {
        String rel = urlPath.equals("/") ? "/index.html" : urlPath;
        if (rel.contains("..")) return false;
        Path file = PUBLIC.resolve(rel.replaceFirst("^/", "")).normalize();
        if (!Files.isRegularFile(file) || !file.startsWith(PUBLIC.normalize())) return false;
        String type = MIME.getOrDefault(extension(file.toString()), "application/octet-stream");
        byte[] bytes = Files.readAllBytes(file);
        ex.getResponseHeaders().set("Content-Type", type);
        ex.sendResponseHeaders(200, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
        return true;
    }

    private static String extension(String name) {
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(dot).toLowerCase();
    }

    /* -------------------------------- API -------------------------------- */

    private static String detectIntent(String q) {
        String text = String.valueOf(q == null ? "" : q).toLowerCase();
        if (STOCK_RE.matcher(text).find()) return "stock";
        if (WEATHER_RE.matcher(text).find()) return "weather";
        if (NEWS_RE.matcher(text).find()) return "news";

        String trimmed = text.trim();
        if (q != null && q.trim().matches("[A-Z]{2,6}(\\.[A-Z]{2})?")) return "stock";
        if (Stocks.COMPANY_MAP.containsKey(trimmed)) return "stock";
        return "language";
    }

    private static String stripIntentWords(String q) {
        String s = STOCK_RE.matcher(q).replaceAll(" ");
        s = WEATHER_RE.matcher(s).replaceAll(" ");
        s = NEWS_RE.matcher(s).replaceAll(" ");
        return s.replaceAll("\\s+", " ").trim();
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> mapListOf(Object value) {
        if (value == null) return new ArrayList<>();
        return (List<Map<String, Object>>) value;
    }

    private static void apiSearch(HttpExchange ex, Map<String, String> params) throws IOException {
        long started = System.currentTimeMillis();
        String q = params.getOrDefault("q", "").trim();

        // Blokir kata tidak pantas
        if (containsProfanity(q)) {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("blocked", true);
            payload.put("query", q);
            payload.put("message", "Pencarian ditolak karena mengandung kata yang tidak pantas. Silakan gunakan kata kunci yang sopan.");
            payload.put("results", new ArrayList<>());
            payload.put("total", 0);
            payload.put("took", System.currentTimeMillis() - started);
            sendJson(ex, 200, payload);
            return;
        }

        if (q.isEmpty()) {
            // Mode jelajah: kotak pencarian kosong → tampilkan semua bahasa
            List<Map<String, Object>> all = new ArrayList<>();
            for (Map<String, Object> l : Languages.LANGUAGES) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.putAll(l);
                item.put("_score", 0);
                item.put("_matched", new ArrayList<>());
                all.add(item);
            }
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("query", "Semua bahasa pemrograman");
            payload.put("intent", "directory");
            payload.put("autoCorrected", false);
            payload.put("correctedQuery", null);
            payload.put("typo", null);
            payload.put("tokens", new ArrayList<>());
            payload.put("total", all.size());
            payload.put("results", all);
            payload.put("weather", null);
            payload.put("news", null);
            payload.put("stock", null);
            payload.put("wiki", null);
            payload.put("took", System.currentTimeMillis() - started);
            sendJson(ex, 200, payload);
            return;
        }

        String intent = detectIntent(q);
        Map<String, Object> result = Languages.search(q, 10);

        List<Map<String, Object>> results = mapListOf(result.get("results"));
        Map<String, Object> typo = Json.asMap(result.get("typo"));
        String suggestion = typo == null ? null : Json.str(typo, "suggestion");

        boolean autoCorrected = false;
        if ((results.isEmpty() || "stock".equals(intent)) && suggestion != null) {
            Map<String, Object> fixed = Languages.search(suggestion, 10);
            List<Object> fixedResults = Json.asList(fixed.get("results"));
            int fixedSize = fixedResults == null ? 0 : fixedResults.size();
            if (fixedSize > results.size()) {
                result.put("results", fixed.get("results"));
                result.put("total", fixed.get("total"));
                autoCorrected = true;
            }
        }
        if ("stock".equals(intent) && suggestion != null && Stocks.extractSymbol(q).symbol == null) {
            autoCorrected = true;
        }
        if ("weather".equals(intent) && suggestion != null) {
            autoCorrected = false;
        }

        results = mapListOf(result.get("results"));

        Map<String, Object> topLang = null;
        if (!results.isEmpty()) topLang = Json.asMap(results.get(0).get("lang"));

        String newsQuery;
        if ("news".equals(intent)) {
            String stripped = stripIntentWords(q);
            newsQuery = stripped.isEmpty() ? "teknologi" : stripped;
        } else if (topLang != null) {
            newsQuery = Json.str(topLang, "name");
        } else {
            newsQuery = q;
        }

        // Jalankan pengambilan data eksternal secara paralel
        CompletableFuture<Object> fWeather = CompletableFuture.completedFuture(null);
        CompletableFuture<Object> fStock = CompletableFuture.completedFuture(null);
        CompletableFuture<Object> fNews = CompletableFuture.completedFuture(null);
        CompletableFuture<Object> fWiki = CompletableFuture.completedFuture(null);

        if ("weather".equals(intent)) {
            fWeather = CompletableFuture.supplyAsync(() -> safe(() -> Weather.getWeather(q), null), POOL);
        }
        if ("stock".equals(intent)) {
            fStock = CompletableFuture.supplyAsync(() -> safe(() -> Stocks.getStock(q), null), POOL);
        }
        if ("news".equals(intent) || topLang != null || "language".equals(intent)) {
            final String nq = newsQuery;
            final String langId = topLang == null ? null : Json.str(topLang, "id");
            fNews = CompletableFuture.supplyAsync(() -> safe(() -> News.getNews(nq, langId), null), POOL);
        }
        if (topLang != null) {
            String wikiTitle = Json.str(topLang, "wiki");
            if (wikiTitle == null || wikiTitle.isEmpty()) wikiTitle = Json.str(topLang, "name");
            final String wt = wikiTitle;
            fWiki = CompletableFuture.supplyAsync(() -> safe(() -> Wiki.getSummary(wt), null), POOL);
        }

        Object weather = fWeather.join();
        Object stock = fStock.join();
        Object news = fNews.join();
        Object wiki = fWiki.join();

        List<Map<String, Object>> shaped = new ArrayList<>();
        for (Map<String, Object> r : results) {
            Map<String, Object> lang = Json.asMap(r.get("lang"));
            Map<String, Object> item = new LinkedHashMap<>();
            if (lang != null) item.putAll(lang);
            item.put("_score", r.get("score"));
            List<Object> matched = Json.asList(r.get("matched"));
            item.put("_matched", matched == null ? new ArrayList<>() : matched.subList(0, Math.min(3, matched.size())));
            shaped.add(item);
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("query", q);
        payload.put("intent", intent);
        payload.put("autoCorrected", autoCorrected);
        payload.put("correctedQuery", result.get("correctedQuery"));
        payload.put("typo", typo);
        payload.put("tokens", result.get("tokens"));
        payload.put("total", result.get("total"));
        payload.put("results", shaped);
        payload.put("weather", weather);
        payload.put("news", news);
        payload.put("stock", stock);
        payload.put("wiki", wiki);
        payload.put("took", System.currentTimeMillis() - started);
        sendJson(ex, 200, payload);
    }

    private static void apiLanguage(HttpExchange ex, String id) throws IOException {
        Map<String, Object> lang = Languages.byId(id);
        if (lang == null) {
            sendJson(ex, 404, Map.of("error", "Bahasa tidak ditemukan"));
            return;
        }
        String wikiTitle = Json.str(lang, "wiki");
        if (wikiTitle == null || wikiTitle.isEmpty()) wikiTitle = Json.str(lang, "name");
        final String wt = wikiTitle;
        final String langId = Json.str(lang, "id");
        final String name = Json.str(lang, "name");

        CompletableFuture<Object> fWiki =
            CompletableFuture.supplyAsync(() -> safe(() -> Wiki.getSummary(wt), null), POOL);
        CompletableFuture<Object> fNews =
            CompletableFuture.supplyAsync(() -> safe(() -> News.getNews(name, langId), null), POOL);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("language", lang);
        payload.put("wiki", fWiki.join());
        payload.put("news", fNews.join());
        sendJson(ex, 200, payload);
    }

    /* ------------------------------- routing ------------------------------- */

    private static void router(HttpExchange ex) throws IOException {
        try {
            String path = ex.getRequestURI().getPath();
            if (path.length() > 1 && path.endsWith("/")) path = path.substring(0, path.length() - 1);
            Map<String, String> params = queryParams(ex);

            if (path.equals("/api/search")) { apiSearch(ex, params); return; }

            if (path.equals("/api/suggest")) {
                String q = params.getOrDefault("q", "");
                Map<String, Object> out = new LinkedHashMap<>();
                out.put("query", q);
                if (containsProfanity(q)) {
                    out.put("suggestions", new ArrayList<>());
                } else {
                    out.put("suggestions", Languages.suggest(q, 8));
                }
                sendJson(ex, 200, out);
                return;
            }

            if (path.equals("/api/weather")) {
                String q = params.getOrDefault("q", "Jakarta");
                Object data = safe(() -> Weather.getWeather(q), null);
                if (data == null) data = Map.of("error", "Gagal mengambil data cuaca");
                sendJson(ex, 200, data);
                return;
            }

            if (path.equals("/api/news")) {
                String q = params.getOrDefault("q", "teknologi");
                Object data = safe(() -> News.getNews(q, null), null);
                if (data == null) {
                    data = Map.of("error", "Gagal mengambil berita", "headlines", new ArrayList<>(), "developer", new ArrayList<>());
                }
                sendJson(ex, 200, data);
                return;
            }

            if (path.equals("/api/stock")) {
                String q = params.getOrDefault("q", "BBCA");
                Object data = safe(() -> Stocks.getStock(q), null);
                if (data == null) data = Map.of("error", "Gagal mengambil data saham");
                sendJson(ex, 200, data);
                return;
            }

            if (path.startsWith("/api/language/")) {
                apiLanguage(ex, path.substring("/api/language/".length()));
                return;
            }

            if (path.equals("/api/trending")) {
                Map<String, Object> out = new LinkedHashMap<>();
                out.put("languages", Languages.trending());
                sendJson(ex, 200, out);
                return;
            }

            if (path.equals("/api/spellcheck")) {
                String q = params.getOrDefault("q", "");
                Map<String, Object> out = new LinkedHashMap<>();
                out.put("query", q);
                out.put("typo", Languages.detectTypo(q));
                sendJson(ex, 200, out);
                return;
            }

            if (path.equals("/api/health")) {
                Map<String, Object> out = new LinkedHashMap<>();
                out.put("ok", true);
                out.put("cache", Cache.size());
                out.put("uptime", (System.currentTimeMillis() - START) / 1000.0);
                out.put("engine", "Java " + System.getProperty("java.version"));
                sendJson(ex, 200, out);
                return;
            }

            if (!sendStatic(ex, path)) {
                String body = "404 — halaman tidak ditemukan";
                byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
                ex.getResponseHeaders().set("Content-Type", "text/plain; charset=UTF-8");
                ex.sendResponseHeaders(404, bytes.length);
                try (OutputStream os = ex.getResponseBody()) {
                    os.write(bytes);
                }
            }
        } catch (Exception e) {
            System.err.println("[server] " + e.getMessage());
            try {
                sendJson(ex, 500, Map.of("error", "Terjadi kesalahan pada server"));
            } catch (IOException ignored) {
                // koneksi sudah putus
            }
        } finally {
            ex.close();
        }
    }

    /* -------------------------------- main -------------------------------- */

    public static void main(String[] args) throws Exception {
        int port = 3000;
        String envPort = System.getenv("PORT");
        if (envPort != null && !envPort.isBlank()) {
            try {
                port = Integer.parseInt(envPort.trim());
            } catch (NumberFormatException ignored) {
                // pakai port bawaan
            }
        }
        if (args.length > 0) {
            try {
                port = Integer.parseInt(args[0]);
            } catch (NumberFormatException ignored) {
                // pakai port bawaan
            }
        }

        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.setExecutor(POOL);
        server.createContext("/", Server::router);
        server.start();

        System.out.println("CariBahasa (Java) jalan di http://localhost:" + port);
        System.out.println("  Bahasa pemrograman : Java " + System.getProperty("java.version"));
        System.out.println("  Jumlah bahasa      : " + Languages.LANGUAGES.size());
        System.out.println("  Folder statis      : " + PUBLIC.toAbsolutePath());
        System.out.println("  Tekan Ctrl+C untuk berhenti.");
    }
}
