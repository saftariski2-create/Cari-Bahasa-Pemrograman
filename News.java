package caribahasa;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Layanan berita: Google News RSS (utama) + dev.to (cadangan/pelengkap). */
public final class News {

    private static final Pattern ITEM = Pattern.compile("<item[\\s>][\\s\\S]*?</item>", Pattern.CASE_INSENSITIVE);
    private static final DateTimeFormatter RFC822 = DateTimeFormatter.ofPattern("EEE, dd MMM yyyy HH:mm:ss zzz", java.util.Locale.US);

    private static final Pattern ILLEGAL_PATTERN = Pattern.compile(
        "(?i)\\b("
        + "slot|slots|slot88|gacor|gacor88|judol|judi|judionline|togel|jiwatogel|toto|totogelap|"
        + "kasino|casino|poker|dominoqq|ceme|capsa|pkv|taruhan|sbobet|parlay|sportsbook|"
        + "bandar|jackpot|maxwin|pragmatic|zeus|olympus|mahjong|bonanza|"
        + "depo|deposit\\s*pulsa|rtp\\s*slot|rtp\\s*live|baccarat|roulette|sabung\\s*ayam|"
        + "daftar\\s*member|claim\\s*bonus|bonus\\s*member|bajakteam|link\\s*gacor|agen\\s*slot|"
        + "hoki88|betting|taruhan\\s*bola"
        + ")\\b"
    );

    public static boolean isIllegal(String... texts) {
        if (texts == null) return false;
        for (String t : texts) {
            if (t == null || t.isEmpty()) continue;
            String lower = t.toLowerCase();
            if (ILLEGAL_PATTERN.matcher(lower).find()) return true;
            if (lower.contains("jiwatogel") || lower.contains("slot88") || lower.contains("gacor88")
                || lower.contains("bajakteam") || lower.contains("kasino digital") || lower.contains("judi online")
                || lower.contains("daftar member") || lower.contains("claim bonus") || lower.contains("rtp slot")) {
                return true;
            }
        }
        return false;
    }

    private static final Map<String, String> TOPIC_TAGS = new LinkedHashMap<>();
    static {
        TOPIC_TAGS.put("python", "python");
        TOPIC_TAGS.put("javascript", "javascript");
        TOPIC_TAGS.put("typescript", "typescript");
        TOPIC_TAGS.put("java", "java");
        TOPIC_TAGS.put("csharp", "csharp");
        TOPIC_TAGS.put("cpp", "cpp");
        TOPIC_TAGS.put("c", "c");
        TOPIC_TAGS.put("go", "go");
        TOPIC_TAGS.put("rust", "rust");
        TOPIC_TAGS.put("kotlin", "kotlin");
        TOPIC_TAGS.put("swift", "swift");
        TOPIC_TAGS.put("php", "php");
        TOPIC_TAGS.put("ruby", "ruby");
        TOPIC_TAGS.put("dart", "dart");
        TOPIC_TAGS.put("scala", "scala");
        TOPIC_TAGS.put("elixir", "elixir");
        TOPIC_TAGS.put("haskell", "haskell");
        TOPIC_TAGS.put("r", "r");
        TOPIC_TAGS.put("julia", "julia");
        TOPIC_TAGS.put("sql", "sql");
        TOPIC_TAGS.put("html", "html");
        TOPIC_TAGS.put("css", "css");
        TOPIC_TAGS.put("webassembly", "webassembly");
        TOPIC_TAGS.put("blockchain", "blockchain");
        TOPIC_TAGS.put("ai", "ai");
        TOPIC_TAGS.put("devops", "devops");
    }

    private News() {
    }

    private static String decodeEntities(String input) {
        if (input == null) return "";
        return input
            .replaceAll("<!\\[CDATA\\[([\\s\\S]*?)\\]\\]>", "$1")
            .replaceAll("<[^>]+>", "")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replaceAll("\\s+", " ")
            .trim();
    }

    private static String tag(String block, String name) {
        Matcher m = Pattern.compile("<" + name + "[^>]*>([\\s\\S]*?)</" + name + ">", Pattern.CASE_INSENSITIVE).matcher(block);
        return m.find() ? decodeEntities(m.group(1)) : "";
    }

    private static String timeAgo(String iso) {
        if (iso == null || iso.isEmpty()) return "";
        long then;
        try {
            then = ZonedDateTime.parse(iso, RFC822).toInstant().toEpochMilli();
        } catch (Exception e) {
            try {
                then = Instant.parse(iso).toEpochMilli();
            } catch (Exception e2) {
                return "";
            }
        }
        long diff = Math.max(0, System.currentTimeMillis() - then);
        long menit = diff / 60000;
        if (menit < 1) return "baru saja";
        if (menit < 60) return menit + " menit lalu";
        long jam = menit / 60;
        if (jam < 24) return jam + " jam lalu";
        long hari = jam / 24;
        if (hari < 7) return hari + " hari lalu";
        return iso.substring(0, Math.min(16, iso.length()));
    }

    private static String[] stripPublisher(String title) {
        int idx = title.lastIndexOf(" - ");
        if (idx > 20) return new String[]{title.substring(0, idx), title.substring(idx + 3)};
        return new String[]{title, ""};
    }

    private static List<Map<String, Object>> googleNews(String query) {
        List<Map<String, Object>> items = new ArrayList<>();
        try {
            String safeQuery = query + " -slot -judi -togel -kasino -casino -gacor -jackpot -maxwin -pragmatic -zeus";
            String url = "https://news.google.com/rss/search?q="
                + URLEncoder.encode(safeQuery, StandardCharsets.UTF_8)
                + "&hl=id&gl=ID&ceid=ID:id";
            String xml = Http.text(url, 10000);
            Matcher m = ITEM.matcher(xml);
            while (m.find()) {
                String block = m.group();
                String raw = tag(block, "title");
                String[] split = stripPublisher(raw);
                String title = split[0];
                String link = tag(block, "link");
                String summary = tag(block, "description");
                String sourceUrl = "";
                Matcher sm = Pattern.compile("<source[^>]*url=\"([^\"]+)\"", Pattern.CASE_INSENSITIVE).matcher(block);
                if (sm.find()) sourceUrl = sm.group(1);
                String publisher = split[1].isEmpty() ? tag(block, "source") : split[1];
                if (publisher == null || publisher.isEmpty()) {
                    try {
                        publisher = URI.create(sourceUrl.isEmpty() ? "https://news.google.com" : sourceUrl).getHost();
                    } catch (Exception e) {
                        publisher = "Google News";
                    }
                }
                if (isIllegal(title, link, publisher, summary, sourceUrl)) {
                    continue;
                }
                String pubDate = tag(block, "pubDate");
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("title", title);
                item.put("url", link);
                item.put("publisher", publisher);
                item.put("publishedAt", pubDate);
                item.put("publishedText", timeAgo(pubDate));
                item.put("summary", summary);
                item.put("image", null);
                item.put("source", "Google News");
                if (!title.isEmpty() && !link.isEmpty()) {
                    items.add(item);
                }
            }
        } catch (Exception e) {
            return items;
        }
        return items;
    }

    private static List<Map<String, Object>> devTo(String query, String tagName) {
        List<Map<String, Object>> out = new ArrayList<>();
        try {
            String url = tagName != null
                ? "https://dev.to/api/articles?tag=" + URLEncoder.encode(tagName, StandardCharsets.UTF_8) + "&per_page=8"
                : "https://dev.to/api/articles?per_page=8";
            Object parsed = Http.json(url, 9000);
            List<Object> arr = Json.asList(parsed);
            if (arr == null) return out;
            for (Object o : arr.subList(0, Math.min(8, arr.size()))) {
                Map<String, Object> a = Json.asMap(o);
                if (a == null) continue;
                String title = Json.str(a, "title");
                String link = Json.str(a, "url");
                String summary = Json.str(a, "description");
                if (isIllegal(title, link, summary)) continue;
                Map<String, Object> user = Json.asMap(a.get("user"));
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("title", title);
                item.put("url", link);
                item.put("publisher", "dev.to");
                item.put("publishedAt", a.get("published_at"));
                item.put("publishedText", timeAgo(Json.str(a, "published_at")));
                item.put("summary", summary);
                item.put("image", a.get("cover_image") != null ? a.get("cover_image") : a.get("social_image"));
                item.put("source", "dev.to");
                item.put("reactions", a.getOrDefault("public_reactions_count", 0));
                item.put("author", user == null ? "" : String.valueOf(user.getOrDefault("name", user.get("username"))));
                out.add(item);
            }
        } catch (Exception e) {
            return out;
        }
        return out;
    }

    /** Ambil berita untuk sebuah query. */
    public static Map<String, Object> getNews(String query, String languageId) throws Exception {
        String q = (query == null || query.trim().isEmpty()) ? "teknologi" : query.trim();
        String tagName = languageId == null ? null : TOPIC_TAGS.get(languageId);
        if (isIllegal(q)) {
            Map<String, Object> empty = new LinkedHashMap<>();
            empty.put("query", q);
            empty.put("tag", null);
            empty.put("source", null);
            empty.put("total", 0);
            empty.put("headlines", new ArrayList<>());
            empty.put("developer", new ArrayList<>());
            empty.put("updatedAt", Instant.now().toString());
            return empty;
        }
        String key = "news:" + q.toLowerCase() + ":" + (tagName == null ? "-" : tagName);

        Object cached = Cache.get(key);
        if (cached != null) return Json.asMap(cached);

        List<Map<String, Object>> gNews = googleNews(q);
        List<Map<String, Object>> devArticles = devTo(q, tagName);

        List<Map<String, Object>> items = new ArrayList<>();
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (Map<String, Object> item : gNews) {
            String k = String.valueOf(item.get("title")).toLowerCase();
            k = k.substring(0, Math.min(60, k.length()));
            if (seen.add(k)) items.add(item);
        }
        for (Map<String, Object> item : devArticles) {
            String k = String.valueOf(item.get("title")).toLowerCase();
            k = k.substring(0, Math.min(60, k.length()));
            if (seen.add(k)) items.add(item);
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("query", q);
        out.put("tag", tagName);
        out.put("source", !gNews.isEmpty() ? "Google News" : (!devArticles.isEmpty() ? "dev.to" : null));
        out.put("total", items.size());
        out.put("headlines", items.subList(0, Math.min(10, items.size())));
        out.put("developer", devArticles.subList(0, Math.min(6, devArticles.size())));
        out.put("updatedAt", Instant.now().toString());

        Cache.set(key, out, 240);
        return out;
    }

    public static void main(String[] args) {
        assert isIllegal("Kasino Digital dalam Teknologi Mobile") : "Should block kasino";
        assert isIllegal("JIWATOGEL Situs Terpercaya") : "Should block jiwatogel";
        assert isIllegal("Daftar Member dan Claim Bonus 100%") : "Should block judol bonus";
        assert isIllegal("https://slot88gacor.com/play") : "Should block slot url";
        assert !isIllegal("Apple perkenalkan chip M4 untuk laptop") : "Should allow tech news";
        System.out.println("News self-check: PASS");
    }
}
