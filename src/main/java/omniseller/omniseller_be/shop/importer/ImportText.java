package omniseller.omniseller_be.shop.importer;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

public final class ImportText {

    private static final Pattern MARKS = Pattern.compile("\\p{M}+");
    private static final Pattern NON_ALPHANUMERIC = Pattern.compile("[^a-z0-9]");
    private static final Pattern SPACES = Pattern.compile("\\s+");

    private ImportText() {
    }

    public static String fold(String value) {
        if (value == null) {
            return "";
        }
        String lower = value.toLowerCase(Locale.ROOT).replace('đ', 'd');
        String decomposed = Normalizer.normalize(lower, Normalizer.Form.NFD);
        return SPACES.matcher(MARKS.matcher(decomposed).replaceAll("")).replaceAll(" ").strip();
    }

    public static String words(String value) {
        return SPACES.matcher(NON_ALPHANUMERIC.matcher(fold(value)).replaceAll(" ")).replaceAll(" ").strip();
    }

    public static String key(String value) {
        return NON_ALPHANUMERIC.matcher(fold(value)).replaceAll("");
    }

    public static String truncate(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
    }

    public static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
