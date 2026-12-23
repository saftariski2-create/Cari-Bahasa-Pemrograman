package caribahasa;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Dataset bahasa pemrograman + mesin pencari + deteksi salah ketik (typo).
 * Port dari src/lib/search.js dan src/lib/fuzzy.js.
 */
public final class Languages {

    /** Kata umum yang tidak usah dihitung saat mencari. */
    private static final Set<String> STOP_WORDS = new HashSet<>(Arrays.asList(
        "bahasa", "pemrograman", "pemograman", "programming", "program", "language", "languages",
        "untuk", "yang", "paling", "dan", "di", "ke", "dari", "dengan", "apa", "adalah", "itu", "ini",
        "saya", "mau", "cari", "mencari", "info", "tentang", "the", "a", "of", "for", "to", "in", "is",
        "best", "terbaik", "ter", "mana", "yg", "dgn", "buat", "bikin", "dong", "nih",
        "pengertian", "belajar", "contoh", "kegunaan", "fungsi"
    ));

    /** Kata perintah (cuaca/berita/saham) yang juga ikut diperiksa ejaannya. */
    private static final List<String> COMMAND_WORDS = Arrays.asList(
        "cuaca", "weather", "suhu", "udara", "ramalan", "hujan", "cerah",
        "berita", "news", "terbaru", "kabar", "headline", "artikel",
        "saham", "stock", "harga", "bursa", "ihsg", "indeks", "ticker"
    );

    /** Kata niat -> topik yang nilainya dinaikkan. */
    private static final Map<String, String[]> TAG_BOOST = new LinkedHashMap<>();
    static {
        TAG_BOOST.put("tercepat", new String[]{"performa", "sistem"});
        TAG_BOOST.put("cepat", new String[]{"performa"});
        TAG_BOOST.put("performance", new String[]{"performa"});
        TAG_BOOST.put("mudah", new String[]{"pemula", "pendidikan"});
        TAG_BOOST.put("pemula", new String[]{"pemula", "pendidikan"});
        TAG_BOOST.put("anak", new String[]{"pendidikan", "visual"});
        TAG_BOOST.put("ai", new String[]{"ai", "machine learning"});
        TAG_BOOST.put("ml", new String[]{"ai"});
        TAG_BOOST.put("machine", new String[]{"ai"});
        TAG_BOOST.put("learning", new String[]{"ai"});
        TAG_BOOST.put("neural", new String[]{"ai"});
        TAG_BOOST.put("web", new String[]{"web"});
        TAG_BOOST.put("website", new String[]{"web"});
        TAG_BOOST.put("frontend", new String[]{"frontend", "web"});
        TAG_BOOST.put("backend", new String[]{"backend", "server"});
        TAG_BOOST.put("mobile", new String[]{"mobile"});
        TAG_BOOST.put("android", new String[]{"android", "mobile"});
        TAG_BOOST.put("ios", new String[]{"ios", "mobile"});
        TAG_BOOST.put("app", new String[]{"mobile", "app"});
        TAG_BOOST.put("game", new String[]{"game"});
        TAG_BOOST.put("unity", new String[]{"game"});
        TAG_BOOST.put("data", new String[]{"data", "data science"});
        TAG_BOOST.put("analisis", new String[]{"data", "statistik"});
        TAG_BOOST.put("statistik", new String[]{"statistik"});
        TAG_BOOST.put("cloud", new String[]{"cloud", "devops"});
        TAG_BOOST.put("devops", new String[]{"devops"});
        TAG_BOOST.put("server", new String[]{"server", "backend"});
        TAG_BOOST.put("blockchain", new String[]{"blockchain", "web3"});
        TAG_BOOST.put("crypto", new String[]{"blockchain"});
        TAG_BOOST.put("web3", new String[]{"web3"});
        TAG_BOOST.put("embedded", new String[]{"embedded", "sistem"});
        TAG_BOOST.put("iot", new String[]{"embedded"});
        TAG_BOOST.put("mikrokontroler", new String[]{"embedded"});
        TAG_BOOST.put("sistem", new String[]{"sistem", "low level"});
        TAG_BOOST.put("os", new String[]{"sistem", "kernel"});
        TAG_BOOST.put("kernel", new String[]{"kernel", "sistem"});
        TAG_BOOST.put("fungsional", new String[]{"fungsional"});
        TAG_BOOST.put("oop", new String[]{"oop", "berorientasi objek"});
        TAG_BOOST.put("enterprise", new String[]{"enterprise"});
        TAG_BOOST.put("bank", new String[]{"perbankan", "enterprise"});
        TAG_BOOST.put("finansial", new String[]{"finansial"});
        TAG_BOOST.put("chip", new String[]{"hardware", "fpga"});
        TAG_BOOST.put("hardware", new String[]{"hardware"});
        TAG_BOOST.put("fpga", new String[]{"fpga"});
        TAG_BOOST.put("script", new String[]{"scripting"});
        TAG_BOOST.put("otomatisasi", new String[]{"automation", "scripting"});
        TAG_BOOST.put("automation", new String[]{"automation"});
    }

    /** Kamus untuk deteksi typo: semua nama/alias/topik bahasa + kata perintah. */
    private static class DictEntry {
        final String word;
        final String canonical;
        final String type;

        DictEntry(String word, String canonical, String type) {
            this.word = word;
            this.canonical = canonical;
            this.type = type;
        }
    }

    private static final List<DictEntry> DICTIONARY = new ArrayList<>();
    private static final List<String> DICT_WORDS = new ArrayList<>();

    /** Hasil sementara sebelum diurutkan. */
    public static class Result {
        public Map<String, Object> lang;
        public double score;
        public List<String> matched;
    }

    /** Aturan pengurutan khusus (gaji, termudah, terpopuler, terbaru, tertua). */
    private static class SortRule {
        final List<String> keys;
        final Comparator<Result> comparator;

        SortRule(List<String> keys, Comparator<Result> comparator) {
            this.keys = keys;
            this.comparator = comparator;
        }
    }

    private static final List<SortRule> SORT_RULES = Arrays.asList(
        new SortRule(Arrays.asList("gaji", "salary", "pendapatan", "cuan"),
            (a, b) -> Double.compare(salaryVal(b.lang), salaryVal(a.lang))),
        new SortRule(Arrays.asList("mudah", "pemula", "termudah", "belajar", "pertama"),
            (a, b) -> Integer.compare(intOf(a.lang, "level"), intOf(b.lang, "level"))),
        new SortRule(Arrays.asList("populer", "terpopuler", "terkenal", "rank", "ranking"),
            (a, b) -> Integer.compare(intOf(a.lang, "rank"), intOf(b.lang, "rank"))),
        new SortRule(Arrays.asList("baru", "terbaru", "modern", "termuda"),
            (a, b) -> Integer.compare(intOf(b.lang, "year"), intOf(a.lang, "year"))),
        new SortRule(Arrays.asList("tua", "tertua", "lawas", "klasik"),
            (a, b) -> Integer.compare(intOf(a.lang, "year"), intOf(b.lang, "year")))
    );

    public static final List<Map<String, Object>> LANGUAGES = load();

    /* --------------------------- muat data --------------------------- */

    private static List<Map<String, Object>> load() {
        String[] candidates = {
            "data/languages.json",
            "../data/languages.json",
            "languages.json",
            "/workspace/cari-bahasa-java/data/languages.json"
        };
        for (String c : candidates) {
            try {
                Path p = Path.of(c);
                if (Files.exists(p)) {
                    Object parsed = Json.parse(Files.readString(p, StandardCharsets.UTF_8));
                    List<Object> list = Json.asList(parsed);
                    if (list != null) {
                        List<Map<String, Object>> out = new ArrayList<>();
                        for (Object o : list) out.add(Json.asMap(o));
                        buildDictionary(out);
                        return out;
                    }
                }
            } catch (IOException ignored) {
                // coba lokasi berikutnya
            }
        }
        System.err.println("[Languages] data/languages.json tidak ditemukan");
        return new ArrayList<>();
    }

    private static void buildDictionary(List<Map<String, Object>> langs) {
        Map<String, DictEntry> words = new LinkedHashMap<>();
        for (Map<String, Object> lang : langs) {
            addWord(words, Json.str(lang, "name"), Json.str(lang, "name"));
            for (Object o : listOf(lang, "aka")) addWord(words, o, Json.str(lang, "name"));
            for (Object o : listOf(lang, "tags")) addWord(words, o, String.valueOf(o));
        }
        for (String c : COMMAND_WORDS) addWord(words, c, c);

        DICTIONARY.clear();
        DICT_WORDS.clear();
        for (DictEntry e : words.values()) {
            String type = COMMAND_WORDS.contains(e.word) ? "command" : "lang";
            DictEntry entry = new DictEntry(e.word, e.canonical, type);
            DICTIONARY.add(entry);
            DICT_WORDS.add(entry.word);
        }
    }

    private static void addWord(Map<String, DictEntry> words, Object raw, String canonical) {
        if (raw == null) return;
        String w = Fuzzy.normalize(String.valueOf(raw));
        if (w.isEmpty()) return;
        words.putIfAbsent(w, new DictEntry(w, canonical == null ? w : canonical, "lang"));
    }

    /* --------------------------- pembantu --------------------------- */

    private static List<Object> listOf(Map<String, Object> m, String key) {
        Object v = m == null ? null : m.get(key);
        if (v instanceof List) return (List<Object>) v;
        return new ArrayList<>();
    }

    private static String join(Map<String, Object> m, String key) {
        StringBuilder sb = new StringBuilder();
        for (Object o : listOf(m, key)) {
            if (sb.length() > 0) sb.append(' ');
            sb.append(o);
        }
        return sb.toString();
    }

    private static int intOf(Map<String, Object> m, String key) {
        return (int) Math.round(Json.num(m, key));
    }

    private static double salaryVal(Map<String, Object> lang) {
        String salary = String.valueOf(lang.getOrDefault("salary", ""));
        Matcher m = Pattern.compile("([\\d.]+)").matcher(salary);
        if (m.find()) {
            String digits = m.group(1).replace(".", "");
            try {
                return Double.parseDouble(digits);
            } catch (NumberFormatException ignored) {
                return 0;
            }
        }
        return 0;
    }

    private static List<String> tokensOf(String query) {
        List<String> out = new ArrayList<>();
        for (String t : Fuzzy.normalize(query).split(" ")) {
            if (!t.isEmpty() && t.length() > 1 && !STOP_WORDS.contains(t)) out.add(t);
        }
        return out;
    }

    private static List<String> normalizedList(Map<String, Object> lang, String key) {
        List<String> out = new ArrayList<>();
        for (Object o : listOf(lang, key)) {
            String n = Fuzzy.normalize(String.valueOf(o));
            if (!n.isEmpty()) out.add(n);
        }
        return out;
    }

    /* --------------------------- deteksi typo --------------------------- */

    private static class Match {
        DictEntry entry;
        double similarity;
        int distance;
    }

    private static Match bestMatch(String token, double minSimilarity) {
        Match best = null;
        for (DictEntry entry : DICTIONARY) {
            double sim = Fuzzy.weightedSimilarity(token, entry.word);
            if (best == null || sim > best.similarity) {
                Match m = new Match();
                m.entry = entry;
                m.similarity = sim;
                m.distance = Fuzzy.editDistance(token, entry.word);
                best = m;
            }
        }
        if (best != null
            && best.similarity >= minSimilarity
            && best.distance <= Math.max(1, token.length() / 3) + 1) {
            return best;
        }
        return null;
    }

    private static boolean isKnown(String token) {
        if (DICT_WORDS.contains(token)) return true;
        for (Map<String, Object> lang : LANGUAGES) {
            if (Arrays.asList(Fuzzy.normalize(Json.str(lang, "name")).split(" ")).contains(token)) return true;
            if (normalizedList(lang, "tags").contains(token)) return true;
        }
        return false;
    }

    /** Deteksi salah ketik. Mengembalikan null bila tidak ada indikasi typo. */
    public static Map<String, Object> detectTypo(String query) {
        String raw = Fuzzy.normalize(query);
        if (raw.isEmpty() || raw.length() < 3) return null;

        // 1) Seluruh query dibandingkan dengan nama/alias bahasa ("javasript", "piton")
        double bestSim = -1;
        String bestSuggestion = null;
        String bestSource = null;
        int bestDistance = 99;
        for (Map<String, Object> lang : LANGUAGES) {
            List<String> candidates = new ArrayList<>();
            candidates.add(Fuzzy.normalize(Json.str(lang, "name")));
            for (Object o : listOf(lang, "aka")) candidates.add(Fuzzy.normalize(String.valueOf(o)));
            for (String c : candidates) {
                double sim = Fuzzy.weightedSimilarity(raw, c);
                if (sim > bestSim) {
                    bestSim = sim;
                    bestSuggestion = Json.str(lang, "name");
                    bestSource = c;
                    bestDistance = Fuzzy.editDistance(raw, c);
                }
            }
        }

        // 2) Per kata
        List<Map<String, Object>> corrections = new ArrayList<>();
        for (String token : tokensOf(query)) {
            if (token.length() < 3) continue;
            if (isKnown(token)) continue;
            Match match = bestMatch(token, 0.72);
            if (match != null && match.distance >= 1) {
                Map<String, Object> c = new LinkedHashMap<>();
                c.put("word", token);
                c.put("suggestion", match.entry.canonical);
                c.put("similarity", Math.round(match.similarity * 1000) / 1000.0);
                c.put("distance", match.distance);
                c.put("keyboardSlip", Fuzzy.isKeyboardSlip(token, match.entry.word));
                corrections.add(c);
            }
        }

        String suggestion = null;
        double similarity = 0;
        boolean shortQuery = raw.length() <= 24 && raw.split(" ").length <= 2;
        if (shortQuery && bestSuggestion != null && bestDistance >= 1 && bestDistance <= 4
            && bestSim >= 0.68 && bestSim <= 0.999) {
            suggestion = bestSuggestion;
            similarity = bestSim;
        } else if (!corrections.isEmpty()) {
            suggestion = Json.str(corrections.get(0), "suggestion");
            similarity = Json.num(corrections.get(0), "similarity");
        }
        if (suggestion == null && corrections.isEmpty()) return null;

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("hasTypo", true);
        out.put("original", query == null ? "" : query.trim());
        out.put("suggestion", suggestion);
        out.put("similarity", Math.round(similarity * 1000) / 1000.0);
        out.put("corrections", corrections);
        out.put("reason", describeReason(corrections.isEmpty() ? null : corrections.get(0), bestDistance));
        return out;
    }

    private static String describeReason(Map<String, Object> correction, int globalDistance) {
        if (correction != null && Boolean.TRUE.equals(correction.get("keyboardSlip"))) {
            return "huruf yang bersebelahan di keyboard";
        }
        if (correction != null && Json.num(correction, "distance") == 1) return "satu huruf salah ketik";
        if (globalDistance <= 2) return "beberapa huruf meleset";
        return "ejaan tidak ditemukan di kamus";
    }

    /* --------------------------- pencarian --------------------------- */

    private static Result scoreLanguage(Map<String, Object> lang, String query, List<String> tokens, String raw) {
        String name = Fuzzy.normalize(Json.str(lang, "name"));
        List<String> akas = normalizedList(lang, "aka");
        List<String> tags = normalizedList(lang, "tags");
        List<String> haystacks = Arrays.asList(
            Fuzzy.normalize(Json.str(lang, "desc")),
            Fuzzy.normalize(join(lang, "pros")),
            Fuzzy.normalize(join(lang, "frameworks")),
            Fuzzy.normalize(join(lang, "usedBy")),
            Fuzzy.normalize(join(lang, "paradigm"))
        );

        double score = 0;
        Set<String> matched = new LinkedHashSet<>();

        // Kemiripan seluruh query dengan nama bahasa (menangani salah ketik)
        double nameSim = Fuzzy.weightedSimilarity(raw, name);
        if (raw.length() >= 3 && nameSim >= 0.6) {
            score += Math.round(520 * nameSim);
            matched.add("ejaan mirip: " + Json.str(lang, "name"));
        } else {
            for (String aka : akas) {
                double akaSim = Fuzzy.weightedSimilarity(raw, aka);
                if (raw.length() >= 3 && akaSim >= 0.62) {
                    score += Math.round(380 * akaSim);
                    matched.add("alias mirip: " + aka);
                    break;
                }
            }
        }

        if (raw.equals(name)) {
            score += 1000;
            matched.add("nama persis");
        } else if (akas.contains(raw)) {
            score += 700;
            matched.add("alias");
        } else if (raw.length() >= 2 && name.startsWith(raw)) {
            score += 420;
            matched.add("awalan nama");
        } else if (name.length() >= 3 && raw.contains(name)) {
            score += 300;
            matched.add("disebut di kalimat");
        }

        for (String token : tokens) {
            if (token.equals(name)) { score += 500; matched.add("nama"); continue; }
            if (akas.contains(token)) { score += 380; matched.add("alias"); continue; }
            if (Arrays.asList(name.split(" ")).contains(token)) { score += 260; matched.add("bagian nama"); continue; }
            if (token.length() >= 3 && name.contains(token)) { score += 200; matched.add("mirip nama"); continue; }
            int tagIndex = tags.indexOf(token);
            if (tagIndex >= 0) {
                score += tagIndex < 3 ? 240 : 180;
                matched.add("topik: " + token);
                continue;
            }
            boolean tagHit = false;
            for (String tag : tags) {
                if (token.length() >= 4 && tag.contains(token)) {
                    score += 120;
                    matched.add("topik: " + tag);
                    tagHit = true;
                    break;
                }
            }
            if (tagHit) continue;

            double sim = Fuzzy.weightedSimilarity(token, name);
            if (sim >= 0.72) { score += 220 * sim; matched.add("mirip: " + Json.str(lang, "name")); continue; }

            for (String h : haystacks) {
                if (token.length() >= 4 && h.contains(token)) {
                    score += 45;
                    matched.add("disebut di deskripsi");
                    break;
                }
            }
        }

        // Boost kata niat: "bahasa untuk AI", "bahasa tercepat", dst.
        for (String token : tokens) {
            String[] boostTags = TAG_BOOST.get(token);
            if (boostTags != null) {
                for (String bt : boostTags) {
                    if (tags.contains(bt)) { score += 150; matched.add("cocok untuk: " + token); break; }
                }
                if (token.equals("mudah") || token.equals("pemula")) score += (6 - intOf(lang, "level")) * 18;
                if (token.equals("tercepat") || token.equals("cepat")) score += (6 - intOf(lang, "level")) * 4;
            }
        }

        // Bonus popularitas ringan supaya hasil tidak acak
        score += Math.max(0, 40 - intOf(lang, "rank") * 0.6);

        Result r = new Result();
        r.lang = lang;
        r.score = score;
        r.matched = new ArrayList<>(matched);
        return r;
    }

    private static List<Result> applySort(List<Result> results, List<String> tokens) {
        for (String token : tokens) {
            for (SortRule rule : SORT_RULES) {
                if (rule.keys.contains(token)) {
                    Comparator<Result> c = (a, b) ->
                        Double.compare((b.score - a.score) * 0.001 + rule.comparator.compare(a, b), 0);
                    results.sort(c);
                    return results;
                }
            }
        }
        results.sort(Comparator.comparingDouble((Result r) -> r.score).reversed());
        return results;
    }

    /** Jalankan pencarian. */
    public static Map<String, Object> search(String query) {
        return search(query, 12);
    }

    public static Map<String, Object> search(String query, int limit) {
        String raw = Fuzzy.normalize(query);
        List<String> tokens = tokensOf(query);
        Map<String, Object> typo = detectTypo(query);

        List<Result> scored = new ArrayList<>();
        for (Map<String, Object> lang : LANGUAGES) {
            Result r = scoreLanguage(lang, query, tokens, raw);
            if (!r.matched.isEmpty() && r.score >= 60) scored.add(r);
        }

        List<Result> results = applySort(scored, tokens);
        if (results.size() > limit) results = new ArrayList<>(results.subList(0, limit));

        List<Map<String, Object>> shaped = new ArrayList<>();
        for (Result r : results) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("lang", r.lang);
            item.put("score", Math.round(r.score));
            item.put("matched", r.matched);
            shaped.add(item);
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("query", query == null ? "" : query.trim());
        out.put("normalized", raw);
        out.put("tokens", tokens);
        out.put("total", scored.size());
        out.put("results", shaped);
        out.put("typo", typo);
        out.put("correctedQuery", typo == null ? null : typo.get("suggestion"));
        return out;
    }

    /** Saran untuk autocomplete. */
    public static List<Map<String, Object>> suggest(String query, int limit) {
        String raw = Fuzzy.normalize(query);
        List<Map<String, Object>> out = new ArrayList<>();
        if (raw.isEmpty()) return out;

        for (Map<String, Object> lang : LANGUAGES) {
            String name = Fuzzy.normalize(Json.str(lang, "name"));
            double score = 0;
            if (name.equals(raw)) score = 1000;
            else if (name.startsWith(raw)) score = 600 - (name.length() - raw.length());
            else if (name.contains(raw)) score = 300;
            else {
                double sim = Fuzzy.weightedSimilarity(raw, name);
                if (sim >= 0.74) score = 200 * sim;
            }
            if (score == 0) {
                for (String aka : normalizedList(lang, "aka")) {
                    if (aka.startsWith(raw)) { score = 250; break; }
                }
                for (String tag : normalizedList(lang, "tags")) {
                    if (tag.startsWith(raw)) { score = 120; break; }
                }
            }
            if (score > 0) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("id", lang.get("id"));
                item.put("name", lang.get("name"));
                item.put("score", Math.round(score));
                item.put("accent", lang.get("accent"));
                item.put("kind", "Bahasa");
                out.add(item);
            }
        }
        out.sort(Comparator.comparingDouble((Map<String, Object> m) -> Json.num(m, "score")).reversed());

        Map<String, String> commands = new LinkedHashMap<>();
        commands.put("Cuaca Jakarta", "Cuaca");
        commands.put("Berita teknologi terbaru", "Berita");
        commands.put("Saham BBCA", "Saham");
        commands.put("Saham Apple", "Saham");
        for (Map.Entry<String, String> e : commands.entrySet()) {
            if (Fuzzy.normalize(e.getKey()).contains(raw) || Fuzzy.normalize(e.getValue()).contains(raw)) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("name", e.getKey());
                item.put("kind", e.getValue());
                out.add(item);
            }
        }
        if (out.size() > limit) out = new ArrayList<>(out.subList(0, limit));
        return out;
    }

    public static Map<String, Object> byId(String id) {
        for (Map<String, Object> lang : LANGUAGES) {
            if (String.valueOf(lang.get("id")).equals(id)) return lang;
        }
        return null;
    }

    /** 12 bahasa terpopuler untuk halaman tren. */
    public static List<Map<String, Object>> trending() {
        List<Map<String, Object>> sorted = new ArrayList<>(LANGUAGES);
        sorted.sort(Comparator.comparingInt(l -> intOf(l, "rank")));
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> l : sorted.subList(0, Math.min(12, sorted.size()))) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", l.get("id"));
            item.put("name", l.get("name"));
            item.put("rank", l.get("rank"));
            item.put("accent", l.get("accent"));
            List<Object> tags = listOf(l, "tags");
            item.put("tags", tags.subList(0, Math.min(3, tags.size())));
            item.put("desc", l.get("desc"));
            out.add(item);
        }
        return out;
    }

    public static List<String> dictionaryWords() {
        return DICT_WORDS;
    }
}
