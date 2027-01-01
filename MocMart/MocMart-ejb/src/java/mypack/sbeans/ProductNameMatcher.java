package mypack.sbeans;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

public final class ProductNameMatcher {
    private static final java.util.regex.Pattern QUANTITY_SUFFIX = java.util.regex.Pattern.compile(
            "(?iu)(?:\\s+(?:túi|gói|chai|hộp|lon|bag|pack|bottle|box))?\\s*"
            + "(\\d+(?:[.,]\\d+)?\\s*(?:kg|mg|ml|g|lít|litre|liter|l|"
            + "viên|cái|cay|tờ|miếng|gói|chai|hộp))\\s*(?:[x×*]\\s*(\\d+))?\\s*$");

    private ProductNameMatcher() {}

    public static String stripQuantitySuffix(String value) {
        if (value == null) return null;
        return QUANTITY_SUFFIX.matcher(value.trim()).replaceFirst("").trim();
    }

    public static String extractQuantitySuffix(String value) {
        if (value == null) return null;
        java.util.regex.Matcher matcher = QUANTITY_SUFFIX.matcher(value.trim());
        if (!matcher.find()) return null;
        String quantity = matcher.group(1).replaceAll("\\s+", " ")
                .replaceFirst("(?i)(\\d)(kg|mg|ml|g|lít|litre|liter|l)$", "$1 $2");
        return matcher.group(2) == null ? quantity : quantity + " x " + matcher.group(2);
    }

    public static double similarity(String left, String right) {
        String normalizedLeft = normalize(stripQuantitySuffix(left));
        String normalizedRight = normalize(stripQuantitySuffix(right));
        if (normalizedLeft.isEmpty() || normalizedRight.isEmpty()) return 0;
        if (normalizedLeft.replace(" ", "").equals(normalizedRight.replace(" ", ""))) return 1;

        Set<String> leftTokens = tokens(normalizedLeft);
        Set<String> rightTokens = tokens(normalizedRight);
        long shared = leftTokens.stream().filter(rightTokens::contains).count();
        return (double) shared / Math.max(leftTokens.size(), rightTokens.size());
    }

    public static String normalize(String value) {
        if (value == null) return "";
        String normalized = Normalizer.normalize(value, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .replace('đ', 'd')
                .replace('Đ', 'D')
                .toLowerCase(Locale.ROOT);
        return normalized.replaceAll("[^\\p{L}\\p{N}]+", " ").trim();
    }

    private static Set<String> tokens(String value) {
        return Arrays.stream(value.split("\\s+"))
                .filter(token -> token.length() > 1)
                .collect(Collectors.toSet());
    }
}
