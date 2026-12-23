package caribahasa;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Layanan data saham: Google Finance (utama) + Nasdaq (deret historis). */
public final class Stocks {

    /** Nama perusahaan populer -> simbol Google Finance (SIMBOL:BURSA). */
    public static final Map<String, String> COMPANY_MAP = new LinkedHashMap<>();
    static {
        // Amerika Serikat
        COMPANY_MAP.put("apple", "AAPL:NASDAQ");
        COMPANY_MAP.put("microsoft", "MSFT:NASDAQ");
        COMPANY_MAP.put("google", "GOOGL:NASDAQ");
        COMPANY_MAP.put("alphabet", "GOOGL:NASDAQ");
        COMPANY_MAP.put("amazon", "AMZN:NASDAQ");
        COMPANY_MAP.put("tesla", "TSLA:NASDAQ");
        COMPANY_MAP.put("nvidia", "NVDA:NASDAQ");
        COMPANY_MAP.put("meta", "META:NASDAQ");
        COMPANY_MAP.put("facebook", "META:NASDAQ");
        COMPANY_MAP.put("netflix", "NFLX:NASDAQ");
        COMPANY_MAP.put("intel", "INTC:NASDAQ");
        COMPANY_MAP.put("amd", "AMD:NASDAQ");
        COMPANY_MAP.put("ibm", "IBM:NYSE");
        COMPANY_MAP.put("oracle", "ORCL:NYSE");
        COMPANY_MAP.put("cisco", "CSCO:NASDAQ");
        COMPANY_MAP.put("adobe", "ADBE:NASDAQ");
        COMPANY_MAP.put("salesforce", "CRM:NYSE");
        COMPANY_MAP.put("uber", "UBER:NYSE");
        COMPANY_MAP.put("airbnb", "ABNB:NASDAQ");
        COMPANY_MAP.put("spotify", "SPOT:NYSE");
        COMPANY_MAP.put("shopify", "SHOP:NYSE");
        COMPANY_MAP.put("paypal", "PYPL:NASDAQ");
        COMPANY_MAP.put("coinbase", "COIN:NASDAQ");
        COMPANY_MAP.put("broadcom", "AVGO:NASDAQ");
        COMPANY_MAP.put("qualcomm", "QCOM:NASDAQ");
        COMPANY_MAP.put("walmart", "WMT:NYSE");
        COMPANY_MAP.put("disney", "DIS:NYSE");
        COMPANY_MAP.put("jpmorgan", "JPM:NYSE");
        COMPANY_MAP.put("visa", "V:NYSE");
        COMPANY_MAP.put("mastercard", "MA:NYSE");
        COMPANY_MAP.put("twitter", "X");
        COMPANY_MAP.put("snap", "SNAP:NYSE");
        COMPANY_MAP.put("palantir", "PLTR:NASDAQ");
        // Indonesia (IDX)
        COMPANY_MAP.put("bca", "BBCA:IDX");
        COMPANY_MAP.put("bbca", "BBCA:IDX");
        COMPANY_MAP.put("bank central asia", "BBCA:IDX");
        COMPANY_MAP.put("mandiri", "BMRI:IDX");
        COMPANY_MAP.put("bmi", "BMRI:IDX");
        COMPANY_MAP.put("bank mandiri", "BMRI:IDX");
        COMPANY_MAP.put("bni", "BBNI:IDX");
        COMPANY_MAP.put("bank negara indonesia", "BBNI:IDX");
        COMPANY_MAP.put("bri", "BBRI:IDX");
        COMPANY_MAP.put("bank rakyat indonesia", "BBRI:IDX");
        COMPANY_MAP.put("btn", "BBTN:IDX");
        COMPANY_MAP.put("bank tabungan negara", "BBTN:IDX");
        COMPANY_MAP.put("telkom", "TLKM:IDX");
        COMPANY_MAP.put("telkomsel", "TLKM:IDX");
        COMPANY_MAP.put("goto", "GOTO:IDX");
        COMPANY_MAP.put("gojek", "GOTO:IDX");
        COMPANY_MAP.put("tokopedia", "GOTO:IDX");
        COMPANY_MAP.put("bukalapak", "BUKA:IDX");
        COMPANY_MAP.put("blibli", "BELI:IDX");
        COMPANY_MAP.put("indofood", "INDF:IDX");
        COMPANY_MAP.put("indomie", "INDF:IDX");
        COMPANY_MAP.put("unilever", "UNVR:IDX");
        COMPANY_MAP.put("astra", "ASII:IDX");
        COMPANY_MAP.put("astra international", "ASII:IDX");
        COMPANY_MAP.put("antam", "ANTM:IDX");
        COMPANY_MAP.put("aneka tambang", "ANTM:IDX");
        COMPANY_MAP.put("adaro", "ADRO:IDX");
        COMPANY_MAP.put("bank jago", "ARTO:IDX");
        COMPANY_MAP.put("jago", "ARTO:IDX");
        COMPANY_MAP.put("xl", "EXCL:IDX");
        COMPANY_MAP.put("indosat", "ISAT:IDX");
        COMPANY_MAP.put("smartfren", "FREN:IDX");
        COMPANY_MAP.put("gudanggaram", "GGRM:IDX");
        COMPANY_MAP.put("gudang garam", "GGRM:IDX");
        COMPANY_MAP.put("kalbe", "KLBF:IDX");
        COMPANY_MAP.put("kalbe farma", "KLBF:IDX");
        COMPANY_MAP.put("sido muncul", "SIDO:IDX");
        COMPANY_MAP.put("ace hardware", "ACES:IDX");
        COMPANY_MAP.put("aces", "ACES:IDX");
        COMPANY_MAP.put("mapi", "MAPI:IDX");
        COMPANY_MAP.put("cpin", "CPIN:IDX");
        COMPANY_MAP.put("charoen", "CPIN:IDX");
        COMPANY_MAP.put("inco", "INCO:IDX");
        COMPANY_MAP.put("vale", "INCO:IDX");
        COMPANY_MAP.put("emtk", "EMTK:IDX");
        COMPANY_MAP.put("elang mahkota", "EMTK:IDX");
        // Kripto & indeks
        COMPANY_MAP.put("bitcoin", "BTC-USD");
        COMPANY_MAP.put("btc", "BTC-USD");
        COMPANY_MAP.put("ethereum", "ETH-USD");
        COMPANY_MAP.put("eth", "ETH-USD");
        COMPANY_MAP.put("ihsg", "COMPOSITE:IDX");
        COMPANY_MAP.put("indeks harga saham gabungan", "COMPOSITE:IDX");
        COMPANY_MAP.put("idx", "COMPOSITE:IDX");
        COMPANY_MAP.put("idx composite", "COMPOSITE:IDX");
        COMPANY_MAP.put("sp500", ".INX:INDEXSP");
        COMPANY_MAP.put("s&p", ".INX:INDEXSP");
        COMPANY_MAP.put("nasdaq", ".IXIC:INDEXNASDAQ");
        COMPANY_MAP.put("dowjones", ".DJI:INDEXDJX");
    }

    private static final Pattern NOISE = Pattern.compile(
        "\\b(saham|stock|harga|harga saham|bursa|ticker|chart|grafik|hari ini|hari|berapa|nilai|price)\\b");

    private static final Map<String, String[]> LABELS = new LinkedHashMap<>();
    static {
        LABELS.put("open", new String[]{"Open", "Pembukaan"});
        LABELS.put("high", new String[]{"High", "Tinggi"});
        LABELS.put("low", new String[]{"Low", "Rendah"});
        LABELS.put("mktCap", new String[]{"Mkt. cap", "Market cap", "Kapitalisasi pasar"});
        LABELS.put("volume", new String[]{"Volume"});
        LABELS.put("avgVol", new String[]{"Avg. vol.", "Volume rata-rata"});
        LABELS.put("dividend", new String[]{"Dividend", "Dividen"});
        LABELS.put("pe", new String[]{"P/E ratio", "P/E", "Rasio P/E"});
        LABELS.put("high52", new String[]{"52-wk high", "Harga tinggi dalam 52 minggu terakhir"});
        LABELS.put("low52", new String[]{"52-wk low", "Harga rendah dalam 52 minggu terakhir"});
        LABELS.put("eps", new String[]{"EPS"});
        LABELS.put("prevClose", new String[]{"Previous close", "Penutupan sebelumnya"});
        LABELS.put("employees", new String[]{"No. of employees", "Jumlah karyawan"});
    }

    private Stocks() {
    }

    /** Hasil pemetaan query ke simbol. */
    public static class Symbol {
        public String symbol;
        public String matched;
        public String guess;
        public List<String> fallbacks = new ArrayList<>();
    }

    /** Ubah "saham BBCA" / "Apple" / "TLKM.JK" menjadi simbol Google Finance. */
    public static Symbol extractSymbol(String query) {
        Symbol out = new Symbol();
        String raw = String.valueOf(query == null ? "" : query).toLowerCase().trim();
        String cleaned = NOISE.matcher(raw).replaceAll(" ")
            .replaceAll("[^\\p{L}\\p{N}.\\-]", " ")
            .replaceAll("\\s+", " ")
            .trim();

        if (COMPANY_MAP.containsKey(cleaned)) {
            out.symbol = COMPANY_MAP.get(cleaned);
            out.matched = cleaned;
            return out;
        }
        if (COMPANY_MAP.containsKey(raw)) {
            out.symbol = COMPANY_MAP.get(raw);
            out.matched = raw;
            return out;
        }

        String ticker = cleaned.toUpperCase().replaceAll("\\s+", "");
        if (ticker.matches("[A-Z0-9.\\-]{2,12}")) {
            if (ticker.contains(".")) {
                String[] parts = ticker.split("\\.");
                String base = parts[0];
                String suffix = parts.length > 1 ? parts[1] : "";
                String exchange = switch (suffix) {
                    case "JK", "IDX" -> "IDX";
                    case "US" -> "NASDAQ";
                    default -> suffix;
                };
                out.symbol = base + ":" + exchange;
                out.matched = ticker;
                out.fallbacks = Arrays.asList(base + ":NASDAQ", base + ":NYSE");
                return out;
            }
            if (ticker.contains("-")) {
                out.symbol = ticker;
                out.matched = ticker;
                return out;
            }
            out.symbol = ticker + ":IDX";
            out.matched = ticker;
            out.guess = "IDX";
            out.fallbacks = Arrays.asList(ticker + ":NASDAQ", ticker + ":NYSE");
            return out;
        }
        out.matched = cleaned;
        return out;
    }

    /** Angka dengan pemisah ribuan/desimal ala Indonesia & Inggris. */
    private static Double parseNumber(String text) {
        if (text == null) return null;
        String cleaned = text.replaceAll("[^\\d.,\\-]", "");
        if (cleaned.isEmpty()) return null;
        String num = cleaned;
        boolean hasDot = cleaned.contains(".");
        boolean hasComma = cleaned.contains(",");
        if (hasDot && hasComma) {
            num = cleaned.lastIndexOf('.') > cleaned.lastIndexOf(',')
                ? cleaned.replace(",", "")
                : cleaned.replace(".", "").replace(",", ".");
        } else if (hasComma) {
            num = cleaned.matches(".*[.,]\\d{3}.*") ? cleaned.replace(",", "") : cleaned.replace(",", ".");
        }
        try {
            double v = Double.parseDouble(num);
            return Double.isFinite(v) ? v : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static Double parseLocalNumber(String text) {
        if (text == null) return null;
        String t = text.replace('−', '-').replaceAll("[\\s%]", "");
        boolean hasDot = t.contains(".");
        boolean hasComma = t.contains(",");
        String out = t;
        if (hasDot && hasComma) {
            out = t.lastIndexOf(',') > t.lastIndexOf('.') ? t.replace(".", "").replace(",", ".") : t.replace(",", "");
        } else if (hasComma) {
            out = t.matches(".*,\\d{1,2}$") ? t.replace(',', '.') : t.replace(",", "");
        }
        try {
            double v = Double.parseDouble(out);
            return Double.isFinite(v) ? v : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String detectCurrency(String text) {
        String t = String.valueOf(text == null ? "" : text);
        if (t.contains("IDR") || t.contains("Rp")) return "IDR";
        if (t.contains("$")) return "USD";
        if (t.contains("€")) return "EUR";
        return null;
    }

    private static String decodeBasic(String text) {
        return String.valueOf(text == null ? "" : text)
            .replace("&amp;", "&")
            .replace("&middot;", "·")
            .replace("&nbsp;", " ")
            .replace("&ndash;", "–")
            .replaceAll("\\s+", " ")
            .trim();
    }

    /** Parsing halaman Google Finance. */
    private static Map<String, Object> parseGoogleFinance(String html) {
        Matcher nameM = Pattern.compile("class=\"gO24Ff\">([^<]+)<").matcher(html);
        Matcher priceM = Pattern.compile("class=\"N6SYTe\"><span[^>]*><span>([^<]+)</span>").matcher(html);
        if (!nameM.find() || !priceM.find()) return null;

        String name = nameM.group(1);
        String priceRaw = priceM.group(1);
        int start = priceM.start();
        String window = html.substring(start, Math.min(html.length(), start + 2500));

        String pctRaw = null;
        Matcher pctM = Pattern.compile("class=\"(?:ougHge|ymyBi)\">([+\\-−]?[\\d.,]+\\s*%)</span>").matcher(window);
        if (pctM.find()) pctRaw = pctM.group(1);

        String absRaw = null;
        Matcher absM = Pattern.compile("jsname=\"xnruHf\"[^>]*><span>([^<]+)</span>").matcher(window);
        if (absM.find()) absRaw = absM.group(1);

        String direction;
        if (window.contains("arrow_downward")) direction = "down";
        else if (window.contains("arrow_upward")) direction = "up";
        else if (pctRaw != null && pctRaw.matches(".*[-−].*")) direction = "down";
        else direction = "up";

        String marketNote = "";
        int jIdx = html.indexOf("class=\"jZZ2de\"");
        if (jIdx >= 0) {
            String block = html.substring(jIdx, Math.min(html.length(), jIdx + 400));
            block = block.replaceFirst("^[^>]*>", "").replaceAll("<[^>]*$", "");
            marketNote = decodeBasic(block.replaceAll("<[^>]+>", " "))
                .replaceAll("\\b(arrow_upward|arrow_downward)\\b", "")
                .replaceAll("\\s+", " ");
            if (marketNote.length() > 90) marketNote = marketNote.substring(0, 90);
        }
        String marketState = null;
        if (marketNote.matches("(?i)^(Tutup|Ditutup|Closed)\\b.*")) marketState = "closed";
        else if (marketNote.matches("(?i)^(Buka|Dibuka|Open)\\b.*")) marketState = "open";

        Map<String, String> stats = new LinkedHashMap<>();
        Matcher statM = Pattern.compile("<div class=\"SwQK7\">([^<]+)</div><div class=\"dO6ijd\">([^<]*)</div>").matcher(html);
        while (statM.find()) {
            stats.put(statM.group(1).trim(), statM.group(2).replace(' ', ' ').trim());
        }

        String currency = detectCurrency(priceRaw);
        if (currency == null) currency = detectCurrency(stats.get("Open"));
        if (currency == null) currency = "IDR";

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("name", decodeBasic(name.trim()));
        out.put("priceText", priceRaw.trim());
        out.put("price", parseNumber(priceRaw));
        out.put("currency", currency);
        out.put("changePercent", parseLocalNumber(pctRaw));
        out.put("changeText", absRaw == null ? null : absRaw.trim());
        out.put("change", parseNumber(absRaw));
        out.put("direction", direction);
        out.put("marketState", marketState);
        out.put("marketNote", marketNote.isEmpty() ? null : marketNote);
        out.put("stats", stats.isEmpty() ? null : stats);
        return out;
    }

    /** Coba beberapa kandidat simbol sampai dapat harganya. */
    private static Map<String, Object> fromGoogleFinance(String symbol, List<String> fallbacks) {
        List<String> candidates = new ArrayList<>();
        candidates.add(symbol);
        if (fallbacks != null) for (String f : fallbacks) if (!candidates.contains(f)) candidates.add(f);

        for (String candidate : candidates) {
            try {
                String url = "https://www.google.com/finance/quote/"
                    + URLEncoder.encode(candidate, StandardCharsets.UTF_8).replace("+", "%20");
                String html = Http.text(url, 12000);
                Map<String, Object> parsed = parseGoogleFinance(html);
                if (parsed != null) {
                    parsed.put("symbol", candidate);
                    parsed.put("source", "Google Finance");
                    parsed.put("url", url);
                    return parsed;
                }
            } catch (Exception ignored) {
                // coba kandidat berikutnya
            }
        }
        return null;
    }

    /** Deret penutupan 60 hari terakhir (khusus emiten AS). */
    private static List<Map<String, Object>> nasdaqSeries(String ticker) throws Exception {
        LocalDate end = LocalDate.now();
        LocalDate start = end.minusDays(120);
        String url = "https://api.nasdaq.com/api/quote/" + URLEncoder.encode(ticker, StandardCharsets.UTF_8)
            + "/historical?assetclass=stocks&fromdate=" + start + "&todate=" + end + "&limit=60";
        Object parsed = Http.json(url, 10000);
        Object rowsObj = Json.path(parsed, "data.tradesTable.rows");
        List<Object> rows = Json.asList(rowsObj);
        List<Map<String, Object>> out = new ArrayList<>();
        if (rows == null) return out;
        for (Object o : rows) {
            Map<String, Object> r = Json.asMap(o);
            if (r == null) continue;
            Double close = parseNumber(Json.str(r, "close"));
            if (close == null) continue;
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("date", r.get("date"));
            item.put("close", close);
            item.put("volume", r.get("volume"));
            out.add(item);
        }
        java.util.Collections.reverse(out);
        return out;
    }

    /** Ambil data saham lengkap. */
    public static Map<String, Object> getStock(String query) throws Exception {
        Symbol sym = extractSymbol(query);
        if (sym.symbol == null) {
            Map<String, Object> err = new LinkedHashMap<>();
            err.put("error", "Simbol saham tidak dikenali. Contoh: \"saham BBCA\", \"saham Apple\", \"AAPL\", \"TLKM.JK\".");
            err.put("query", query);
            return err;
        }
        String key = "stock:" + sym.symbol;
        Object cached = Cache.get(key);
        if (cached != null) return Json.asMap(cached);

        Map<String, Object> gf = fromGoogleFinance(sym.symbol, sym.fallbacks);
        if (gf == null) {
            Map<String, Object> err = new LinkedHashMap<>();
            err.put("error", "Data untuk \"" + sym.symbol + "\" tidak tersedia saat ini. "
                + "Coba simbol lain, misalnya BBCA, TLKM, AAPL, atau NVDA.");
            err.put("symbol", sym.symbol);
            err.put("query", query);
            return err;
        }

        String symbol = Json.str(gf, "symbol");
        String symPart = symbol;
        String exchange = null;
        int colon = symbol.indexOf(':');
        if (colon > 0) {
            symPart = symbol.substring(0, colon);
            exchange = symbol.substring(colon + 1);
        }

        List<Map<String, Object>> series = new ArrayList<>();
        Map<String, Object> nasdaqInfo = null;
        if ("NASDAQ".equals(exchange) || "NYSE".equals(exchange)) {
            try {
                series = nasdaqSeries(symPart);
            } catch (Exception ignored) {
                series = new ArrayList<>();
            }
            try {
                String infoUrl = "https://api.nasdaq.com/api/quote/" + URLEncoder.encode(symPart, StandardCharsets.UTF_8)
                    + "/info?assetclass=stocks";
                Object info = Http.json(infoUrl, 8000);
                Map<String, Object> d = Json.asMap(Json.path(info, "data"));
                if (d != null) {
                    Map<String, Object> primary = Json.asMap(d.get("primaryData"));
                    nasdaqInfo = new LinkedHashMap<>();
                    nasdaqInfo.put("companyName", d.get("companyName"));
                    nasdaqInfo.put("exchange", d.get("exchange"));
                    if (primary != null) {
                        nasdaqInfo.put("lastSalePrice", primary.get("lastSalePrice"));
                        nasdaqInfo.put("netChange", primary.get("netChange"));
                        nasdaqInfo.put("percentageChange", primary.get("percentageChange"));
                        nasdaqInfo.put("lastTradeTimestamp", primary.get("lastTradeTimestamp"));
                        nasdaqInfo.put("isRealTime", primary.get("isRealTime"));
                    }
                }
            } catch (Exception ignored) {
                nasdaqInfo = null;
            }
        }

        Map<String, String> stats = new LinkedHashMap<>();
        Object statsObj = gf.get("stats");
        if (statsObj instanceof Map) {
            for (Map.Entry<?, ?> e : ((Map<?, ?>) statsObj).entrySet()) {
                stats.put(String.valueOf(e.getKey()), String.valueOf(e.getValue()));
            }
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("symbol", symbol);
        out.put("ticker", symPart);
        out.put("exchange", exchange);
        out.put("name", gf.get("name"));
        out.put("price", gf.get("price"));
        out.put("priceText", gf.get("priceText"));
        out.put("currency", gf.get("currency"));
        out.put("change", gf.get("change"));
        out.put("changeText", gf.get("changeText"));
        out.put("changePercent", gf.get("changePercent"));
        out.put("direction", gf.get("direction"));
        out.put("marketState", gf.get("marketState"));
        out.put("marketNote", gf.get("marketNote"));
        out.put("stats", gf.get("stats"));
        out.put("open", pick(stats, "open"));
        out.put("prevClose", pick(stats, "prevClose"));
        out.put("dayRange", range(pick(stats, "low"), pick(stats, "high")));
        out.put("yearRange", range(pick(stats, "low52"), pick(stats, "high52")));
        out.put("marketCap", pick(stats, "mktCap"));
        out.put("peRatio", pick(stats, "pe"));
        out.put("eps", pick(stats, "eps"));
        out.put("dividend", pick(stats, "dividend"));
        out.put("volume", pick(stats, "volume", "avgVol"));
        out.put("employees", pick(stats, "employees"));
        out.put("series", series);
        out.put("nasdaqInfo", nasdaqInfo);
        out.put("source", gf.get("source"));
        out.put("url", gf.get("url"));
        out.put("matchedInput", sym.matched);
        out.put("guess", sym.guess);
        out.put("updatedAt", Instant.now().toString());

        Cache.set(key, out, 120);
        return out;
    }

    private static String pick(Map<String, String> stats, String... groups) {
        for (String group : groups) {
            String[] keys = LABELS.getOrDefault(group, new String[]{group});
            for (String k : keys) {
                String v = stats.get(k);
                if (v != null && !v.isEmpty()) return v;
            }
        }
        return null;
    }

    private static String range(String low, String high) {
        if (low == null || high == null) return null;
        return low + " – " + high;
    }
}
