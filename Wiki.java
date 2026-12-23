package caribahasa;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Ringkasan Wikipedia (bahasa Indonesia dulu, lalu Inggris sebagai cadangan). */
public final class Wiki {

    private static final Map<String, String> HEADERS = Map.of(
        "User-Agent", "CariBahasa/1.0 (https://github.com/caribahasa; kontak@example.org)"
    );

    private Wiki() {
    }

    private static Map<String, Object> shape(Map<String, Object> page, String lang) {
        Map<String, Object> out = new LinkedHashMap<>();
        String title = Json.str(page, "title");
        String extract = Json.str(page, "extract");
        out.put("title", title);
        out.put("extract", extract == null ? "" : extract.substring(0, Math.min(700, extract.length())));
        out.put("url", "https://" + lang + ".wikipedia.org/wiki/"
            + URLEncoder.encode(title.replace(" ", "_"), StandardCharsets.UTF_8).replace("+", "%20"));
        Map<String, Object> thumb = Json.asMap(page.get("thumbnail"));
        out.put("thumb", thumb == null ? null : thumb.get("source"));
        out.put("lang", lang);
        return out;
    }

    private static List<Map<String, Object>> pages(Object parsed) {
        List<Map<String, Object>> out = new ArrayList<>();
        Map<String, Object> query = Json.asMap(Json.path(parsed, "query.pages"));
        if (query == null) return out;
        for (Object o : query.values()) {
            Map<String, Object> p = Json.asMap(o);
            if (p == null) continue;
            if (p.get("missing") != null) continue;
            String extract = Json.str(p, "extract");
            if (extract == null || extract.isEmpty()) continue;
            out.add(p);
        }
        return out;
    }

    private static Map<String, Object> exact(String lang, String title) throws Exception {
        String url = "https://" + lang + ".wikipedia.org/w/api.php?action=query&format=json&origin=*"
            + "&titles=" + URLEncoder.encode(title, StandardCharsets.UTF_8)
            + "&redirects=1&prop=extracts|pageimages&exintro=1&explaintext=1&pithumbsize=400";
        Object parsed = Http.json(url, 9000, HEADERS);
        List<Map<String, Object>> list = pages(parsed);
        return list.isEmpty() ? null : shape(list.get(0), lang);
    }

    private static Map<String, Object> search(String lang, String title, String base) throws Exception {
        String url = "https://" + lang + ".wikipedia.org/w/api.php?action=query&format=json&origin=*"
            + "&generator=search&gsrsearch=" + URLEncoder.encode(title, StandardCharsets.UTF_8)
            + "&gsrlimit=3&gsrnamespace=0&prop=extracts|pageimages&exintro=1&explaintext=1&pithumbsize=400";
        Object parsed = Http.json(url, 9000, HEADERS);
        List<Map<String, Object>> list = pages(parsed);
        if (list.isEmpty()) return null;
        String wanted = String.valueOf(base == null ? "" : base).toLowerCase();
        Map<String, Object> chosen = null;
        for (Map<String, Object> p : list) {
            if (Json.str(p, "title").toLowerCase().contains(wanted)) { chosen = p; break; }
        }
        if (chosen == null) chosen = list.get(0);
        return shape(chosen, lang);
    }

    /** Ambil ringkasan: judul persis dulu, lalu pencarian (ID -> EN). */
    public static Map<String, Object> getSummary(String title) throws Exception {
        String key = "wiki:" + title;
        Object cached = Cache.get(key);
        if (cached != null) return Json.asMap(cached);

        String base = String.valueOf(title == null ? "" : title).split("\\(")[0].trim();
        List<String[]> attempts = new ArrayList<>();
        attempts.add(new String[]{"id", "exact"});
        attempts.add(new String[]{"en", "exact"});
        attempts.add(new String[]{"id", "search"});
        attempts.add(new String[]{"en", "search"});

        Map<String, Object> result = null;
        for (String[] a : attempts) {
            try {
                Map<String, Object> page = "exact".equals(a[1]) ? exact(a[0], title) : search(a[0], title, base);
                if (page != null && Json.str(page, "extract").length() > 80) {
                    result = page;
                    break;
                }
            } catch (Exception ignored) {
                // coba percobaan berikutnya
            }
        }
        if (result != null) Cache.set(key, result, 60 * 60 * 12L);
        return result;
    }
}
