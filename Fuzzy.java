package caribahasa;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Map;

/** Utilitas string: normalisasi, jarak edit Levenshtein-Damerau, kemiripan. */
public final class Fuzzy {

    /** Peta tetangga tombol QWERTY — dipakai untuk mendeteksi "salah pencet keyboard". */
    private static final Map<Character, String> NEIGHBORS = Map.ofEntries(
        Map.entry('a', "qwsz"), Map.entry('b', "vgn"), Map.entry('c', "xdv"),
        Map.entry('d', "sfce"), Map.entry('e', "wrd"), Map.entry('f', "dgrv"),
        Map.entry('g', "fhtb"), Map.entry('h', "gjyn"), Map.entry('i', "uok"),
        Map.entry('j', "hkun"), Map.entry('k', "jlm"), Map.entry('l', "ko"),
        Map.entry('m', "nk"), Map.entry('n', "bhm"), Map.entry('o', "ipl"),
        Map.entry('p', "ol"), Map.entry('q', "wa"), Map.entry('r', "etf"),
        Map.entry('s', "adxw"), Map.entry('t', "ryg"), Map.entry('u', "yij"),
        Map.entry('v', "cbf"), Map.entry('w', "qes"), Map.entry('x', "zsdc"),
        Map.entry('y', "tuh"), Map.entry('z', "ax")
    );

    private Fuzzy() {
    }

    /** Huruf kecil, buang aksen & tanda baca, rapikan spasi. */
    public static String normalize(String input) {
        if (input == null) return "";
        String stripped = Normalizer.normalize(input, Normalizer.Form.NFD).replaceAll("\\p{InCombiningDiacriticalMarks}", "");
        return stripped
            .toLowerCase(Locale.ROOT)
            .replaceAll("[^\\p{L}\\p{N}\\s+#.]", " ")
            .replaceAll("\\s+", " ")
            .trim();
    }

    /** Jarak Levenshtein-Damerau: pergantian posisi dua huruf dihitung 1 langkah. */
    public static int editDistance(String a, String b) {
        if (a == null) a = "";
        if (b == null) b = "";
        if (a.equals(b)) return 0;
        int lenA = a.length();
        int lenB = b.length();
        if (lenA == 0) return lenB;
        if (lenB == 0) return lenA;

        int[] prev = new int[lenB + 1];
        int[] prev2 = null;
        for (int j = 0; j <= lenB; j++) prev[j] = j;

        for (int i = 1; i <= lenA; i++) {
            int[] curr = new int[lenB + 1];
            curr[0] = i;
            for (int j = 1; j <= lenB; j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                int best = Math.min(curr[j - 1] + 1, Math.min(prev[j] + 1, prev[j - 1] + cost));
                if (i > 1 && j > 1
                    && a.charAt(i - 1) == b.charAt(j - 2)
                    && a.charAt(i - 2) == b.charAt(j - 1)
                    && prev2 != null) {
                    best = Math.min(best, prev2[j - 2] + 1);
                }
                curr[j] = best;
            }
            prev2 = prev;
            prev = curr;
        }
        return prev[lenB];
    }

    /** Kemiripan 0..1 (1 = identik). */
    public static double similarity(String a, String b) {
        if (a == null || b == null || a.isEmpty() || b.isEmpty()) return 0;
        if (a.equals(b)) return 1;
        int longest = Math.max(a.length(), b.length());
        int dist = editDistance(a, b);
        return Math.max(0, 1 - (double) dist / longest);
    }

    /** Kemiripan dengan bonus: huruf depan sama dihargai lebih, awalan sama makin mirip. */
    public static double weightedSimilarity(String a, String b) {
        double base = similarity(a, b);
        if (a == null || b == null || a.isEmpty() || b.isEmpty()) return base;
        double bonus = 0;
        if (a.charAt(0) == b.charAt(0)) bonus += 0.04;
        if (a.length() >= 2 && b.length() >= 2 && a.substring(0, 2).equals(b.substring(0, 2))) bonus += 0.03;
        int cut = Math.max(2, a.length() / 2);
        if (cut <= a.length() && b.startsWith(a.substring(0, cut))) bonus += 0.05;
        return Math.min(1, base + bonus);
    }

    /** Benarkah ini sekadar salah pencet tombol yang bersebelahan? */
    public static boolean isKeyboardSlip(String a, String b) {
        if (a == null || b == null) return false;
        if (Math.abs(a.length() - b.length()) > 1) return false;
        if (editDistance(a, b) > 2) return false;
        int suspicious = 0;
        int n = Math.min(a.length(), b.length());
        for (int i = 0; i < n; i++) {
            char ca = a.charAt(i);
            char cb = b.charAt(i);
            if (ca != cb) {
                String near = NEIGHBORS.get(ca);
                if (near != null && near.indexOf(cb) >= 0) suspicious++;
            }
        }
        return suspicious > 0;
    }
}
