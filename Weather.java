package caribahasa;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/** Layanan cuaca memakai Open-Meteo (gratis, tanpa API key). */
public final class Weather {

    private static final Map<Integer, String[]> CODES = new LinkedHashMap<>();
    static {
        CODES.put(0, new String[]{"Cerah", "\u2600"});
        CODES.put(1, new String[]{"Cerah berawan", "\uD83C\uDF24"});
        CODES.put(2, new String[]{"Berawan", "\u26C5"});
        CODES.put(3, new String[]{"Mendung", "\u2601"});
        CODES.put(45, new String[]{"Berkabut", "\uD83C\uDF2B"});
        CODES.put(48, new String[]{"Kabut tebal", "\uD83C\uDF2B"});
        CODES.put(51, new String[]{"Gerimis ringan", "\uD83C\uDF26"});
        CODES.put(53, new String[]{"Gerimis", "\uD83C\uDF26"});
        CODES.put(55, new String[]{"Gerimis lebat", "\uD83C\uDF27"});
        CODES.put(56, new String[]{"Gerimis beku", "\uD83C\uDF28"});
        CODES.put(57, new String[]{"Gerimis beku lebat", "\uD83C\uDF28"});
        CODES.put(61, new String[]{"Hujan ringan", "\uD83C\uDF26"});
        CODES.put(63, new String[]{"Hujan sedang", "\uD83C\uDF27"});
        CODES.put(65, new String[]{"Hujan lebat", "\uD83C\uDF27"});
        CODES.put(66, new String[]{"Hujan beku", "\uD83C\uDF28"});
        CODES.put(67, new String[]{"Hujan beku lebat", "\uD83C\uDF28"});
        CODES.put(71, new String[]{"Salju ringan", "\uD83C\uDF28"});
        CODES.put(73, new String[]{"Salju sedang", "\u2744"});
        CODES.put(75, new String[]{"Salju lebat", "\u2744"});
        CODES.put(77, new String[]{"Butiran salju", "\u2744"});
        CODES.put(80, new String[]{"Hujan rintik", "\uD83C\uDF26"});
        CODES.put(81, new String[]{"Hujan rintik lebat", "\uD83C\uDF27"});
        CODES.put(82, new String[]{"Hujan sangat lebat", "\u26C8"});
        CODES.put(85, new String[]{"Salju rintik", "\uD83C\uDF28"});
        CODES.put(86, new String[]{"Salju rintik lebat", "\u2744"});
        CODES.put(95, new String[]{"Badai petir", "\u26C8"});
        CODES.put(96, new String[]{"Badai petir + hujan es", "\u26C8"});
        CODES.put(99, new String[]{"Badai petir hebat", "\u26C8"});
    }

    private static final Pattern NOISE = Pattern.compile(
        "\\b(cuaca|weather|prakiraan|ramalan|forecast|hari ini|besok|hari|di|kota|kabupaten|untuk|suhu|udara|sekarang|saat ini|gimana|bagaimana|berapa)\\b");

    private static final String[] HARI = {"Minggu", "Senin", "Selasa", "Rabu", "Kamis", "Jumat", "Sabtu"};

    private Weather() {
    }

    /** Buang kata-kata pengantar supaya tersisa nama kota. */
    public static String extractCity(String query) {
        String s = String.valueOf(query == null ? "" : query).toLowerCase();
        return NOISE.matcher(s).replaceAll(" ")
            .replaceAll("[^\\p{L}\\p{N}\\s]", " ")
            .replaceAll("\\s+", " ")
            .trim();
    }

    private static String[] codeInfo(Integer code) {
        String[] found = code == null ? null : CODES.get(code);
        if (found == null) return new String[]{"Tidak diketahui", "\uD83C\uDF21"};
        return found;
    }

    private static int hourOf(String iso) {
        try {
            return LocalDateTime.parse(iso, DateTimeFormatter.ISO_LOCAL_DATE_TIME).getHour();
        } catch (Exception e) {
            return LocalDateTime.now().getHour();
        }
    }

    private static String hariIndonesia(String isoDate) {
        try {
            int idx = LocalDateTime.parse(isoDate + "T00:00:00").getDayOfWeek().getValue() % 7;
            return HARI[idx];
        } catch (Exception e) {
            return isoDate;
        }
    }

    /** Cari koordinat kota lewat geocoding Open-Meteo. */
    private static List<Map<String, Object>> geocode(String name) throws Exception {
        String url = "https://geocoding-api.open-meteo.com/v1/search?name="
            + java.net.URLEncoder.encode(name, java.nio.charset.StandardCharsets.UTF_8)
            + "&count=5&language=id&format=json";
        Object parsed = Http.json(url, 8000);
        List<Object> raw = Json.asList(Json.path(parsed, "results"));
        List<Map<String, Object>> out = new ArrayList<>();
        if (raw == null) return out;
        for (Object o : raw) {
            Map<String, Object> r = Json.asMap(o);
            if (r == null) continue;
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", r.get("id"));
            item.put("name", r.get("name"));
            item.put("country", r.get("country"));
            item.put("countryCode", r.get("country_code"));
            item.put("admin1", r.get("admin1"));
            item.put("latitude", r.get("latitude"));
            item.put("longitude", r.get("longitude"));
            item.put("timezone", r.get("timezone"));
            item.put("population", r.get("population"));
            out.add(item);
        }
        return out;
    }

    /** Ambil data cuaca untuk sebuah query (misal "cuaca Jakarta"). */
    public static Map<String, Object> getWeather(String query) throws Exception {
        String city = extractCity(query);
        String target = city.isEmpty() ? "Jakarta" : city;
        String key = "weather:" + target.toLowerCase();

        Object cached = Cache.get(key);
        if (cached != null) return Json.asMap(cached);

        List<Map<String, Object>> places = geocode(target);
        if (places.isEmpty()) {
            Map<String, Object> err = new LinkedHashMap<>();
            err.put("error", "Kota \"" + target + "\" tidak ditemukan. Coba nama kota lain, misalnya: Jakarta, Bandung, Tokyo.");
            err.put("query", target);
            return err;
        }
        places.sort((a, b) -> Double.compare(Json.num(b, "population"), Json.num(a, "population")));
        Map<String, Object> place = places.get(0);

        String url = "https://api.open-meteo.com/v1/forecast"
            + "?latitude=" + place.get("latitude")
            + "&longitude=" + place.get("longitude")
            + "&current=temperature_2m,relative_humidity_2m,apparent_temperature,is_day,precipitation,weather_code,cloud_cover,wind_speed_10m,surface_pressure"
            + "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_sum,uv_index_max"
            + "&hourly=temperature_2m,weather_code&forecast_days=5&timezone=auto";

        Object parsed = Http.json(url, 9000);
        Map<String, Object> current = Json.asMap(Json.path(parsed, "current"));
        if (current == null) current = new LinkedHashMap<>();
        Map<String, Object> daily = Json.asMap(Json.path(parsed, "daily"));
        if (daily == null) daily = new LinkedHashMap<>();

        Integer code = current.get("weather_code") == null ? null : (int) Math.round(Json.num(current, "weather_code"));
        String[] info = codeInfo(code);

        // 12 jam ke depan, mulai jam sekarang
        int nowHour = hourOf(Json.str(current, "time"));
        List<Object> allTimes = Json.asList(Json.path(parsed, "hourly.time"));
        List<Object> temps = Json.asList(Json.path(parsed, "hourly.temperature_2m"));
        List<Object> codes = Json.asList(Json.path(parsed, "hourly.weather_code"));
        List<Map<String, Object>> hourly = new ArrayList<>();
        if (allTimes != null && temps != null && codes != null) {
            for (int i = 0; i < allTimes.size() && hourly.size() < 12; i++) {
                if (hourOf(Json.str(allTimes.get(i))) == nowHour) {
                    for (int j = i; j < allTimes.size() && hourly.size() < 12; j++) {
                        String t = Json.str(allTimes.get(j));
                        Map<String, Object> h = new LinkedHashMap<>();
                        h.put("time", t.length() >= 16 ? t.substring(11, 16) : t);
                        h.put("temperature", temps.get(j));
                        Integer hc = codes.get(j) == null ? null : (int) Math.round(Json.num(codes.get(j)));
                        h.put("code", hc);
                        h.put("icon", codeInfo(hc)[1]);
                        hourly.add(h);
                    }
                    break;
                }
            }
        }

        List<Object> dTimes = Json.asList(daily.get("time"));
        List<Object> dCodes = Json.asList(daily.get("weather_code"));
        List<Object> dMax = Json.asList(daily.get("temperature_2m_max"));
        List<Object> dMin = Json.asList(daily.get("temperature_2m_min"));
        List<Object> dPrec = Json.asList(daily.get("precipitation_sum"));
        List<Object> dUv = Json.asList(daily.get("uv_index_max"));
        List<Map<String, Object>> forecast = new ArrayList<>();
        if (dTimes != null) {
            for (int i = 0; i < dTimes.size(); i++) {
                String date = Json.str(dTimes.get(i));
                Integer dc = dCodes != null && i < dCodes.size() && dCodes.get(i) != null
                    ? (int) Math.round(Json.num(dCodes.get(i))) : null;
                Map<String, Object> f = new LinkedHashMap<>();
                f.put("date", date);
                f.put("day", hariIndonesia(date));
                f.put("code", dc);
                f.put("label", codeInfo(dc)[0]);
                f.put("icon", codeInfo(dc)[1]);
                f.put("max", dMax != null && i < dMax.size() ? dMax.get(i) : null);
                f.put("min", dMin != null && i < dMin.size() ? dMin.get(i) : null);
                f.put("precipitation", dPrec != null && i < dPrec.size() ? dPrec.get(i) : null);
                f.put("uv", dUv != null && i < dUv.size() ? dUv.get(i) : null);
                forecast.add(f);
            }
        }

        List<String> alternatives = new ArrayList<>();
        for (Map<String, Object> p : places.subList(1, Math.min(4, places.size()))) {
            String region = Json.str(p, "admin1");
            alternatives.add(Json.str(p, "name") + (region == null || region.isEmpty() ? "" : ", " + region)
                + ", " + Json.str(p, "country"));
        }

        Map<String, Object> placeOut = new LinkedHashMap<>();
        placeOut.put("name", place.get("name"));
        placeOut.put("region", place.get("admin1"));
        placeOut.put("country", place.get("country"));
        placeOut.put("countryCode", place.get("countryCode"));
        placeOut.put("timezone", place.get("timezone"));
        placeOut.put("latitude", place.get("latitude"));
        placeOut.put("longitude", place.get("longitude"));

        Map<String, Object> currentOut = new LinkedHashMap<>();
        currentOut.put("temperature", current.get("temperature_2m"));
        currentOut.put("feelsLike", current.get("apparent_temperature"));
        currentOut.put("humidity", current.get("relative_humidity_2m"));
        currentOut.put("windSpeed", current.get("wind_speed_10m"));
        currentOut.put("precipitation", current.get("precipitation"));
        currentOut.put("cloudCover", current.get("cloud_cover"));
        currentOut.put("pressure", current.get("surface_pressure"));
        currentOut.put("isDay", Json.num(current, "is_day") == 1);
        currentOut.put("code", code);
        currentOut.put("condition", info[0]);
        currentOut.put("icon", info[1]);
        currentOut.put("time", current.get("time"));

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("source", "Open-Meteo");
        out.put("query", target);
        out.put("place", placeOut);
        out.put("alternatives", alternatives);
        out.put("current", currentOut);
        out.put("hourly", hourly);
        out.put("forecast", forecast);
        out.put("updatedAt", java.time.Instant.now().toString());

        Cache.set(key, out, 300);
        return out;
    }
}
