package omniseller.omniseller_be.ai.support;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class NumberGrounding {

    private static final int FLAGS = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE | Pattern.UNICODE_CHARACTER_CLASS;
    private static final Pattern DATE = Pattern.compile("\\b\\d{1,2}/\\d{1,2}(?:/\\d{2,4})?\\b", FLAGS);
    private static final Pattern TIME = Pattern.compile("\\b\\d{1,2}:\\d{2}(?::\\d{2})?\\b", FLAGS);
    private static final Pattern YEAR = Pattern.compile("năm\\s+\\d{4}", FLAGS);
    private static final Pattern NUMBER = Pattern.compile(
        "(?<![\\p{L}\\d.,])(\\d{1,3}(?:[.,]\\d{3})+(?:[.,]\\d+)?|\\d+(?:[.,]\\d+)?)(?!\\d)\\s*(%|k\\b|nghìn|ngàn|tr\\b|triệu|tỷ)?",
        FLAGS);
    private static final BigDecimal HALF = new BigDecimal("0.5");
    private static final BigDecimal EPSILON = new BigDecimal("0.000001");
    private static final int GROUP_SIZE = 3;

    private NumberGrounding() {
    }

    public record Token(String text, List<BigDecimal> values, List<Integer> decimals, BigDecimal multiplier) {
    }

    public static List<Token> extract(String text) {
        List<Token> tokens = new ArrayList<>();
        if (text == null || text.isBlank()) {
            return tokens;
        }
        String cleaned = YEAR.matcher(TIME.matcher(DATE.matcher(text).replaceAll(" ")).replaceAll(" ")).replaceAll(" ");
        Matcher matcher = NUMBER.matcher(cleaned);
        while (matcher.find()) {
            List<BigDecimal> values = new ArrayList<>();
            List<Integer> decimals = new ArrayList<>();
            interpret(matcher.group(1), values, decimals);
            tokens.add(new Token(matcher.group(0).strip(), values, decimals, multiplier(matcher.group(2))));
        }
        return tokens;
    }

    public static List<BigDecimal> values(String text) {
        List<BigDecimal> values = new ArrayList<>();
        for (Token token : extract(text)) {
            for (BigDecimal value : token.values()) {
                values.add(value.multiply(token.multiplier()).abs());
            }
        }
        return values;
    }

    public static List<String> ungrounded(String text, Collection<BigDecimal> allowed, int smallIntegerLimit) {
        List<String> missing = new ArrayList<>();
        for (Token token : extract(text)) {
            if (!grounded(token, allowed, smallIntegerLimit)) {
                missing.add(token.text());
            }
        }
        return missing;
    }

    static boolean grounded(Token token, Collection<BigDecimal> allowed, int smallIntegerLimit) {
        for (int index = 0; index < token.values().size(); index++) {
            BigDecimal value = token.values().get(index);
            int decimals = token.decimals().get(index);
            boolean plain = token.multiplier().compareTo(BigDecimal.ONE) == 0;
            if (plain && decimals == 0 && value.compareTo(BigDecimal.valueOf(smallIntegerLimit)) <= 0) {
                return true;
            }
            BigDecimal scaled = value.multiply(token.multiplier());
            BigDecimal tolerance = HALF.multiply(token.multiplier()).multiply(BigDecimal.ONE.movePointLeft(decimals))
                .add(EPSILON);
            for (BigDecimal candidate : allowed) {
                if (scaled.subtract(candidate.abs()).abs().compareTo(tolerance) <= 0) {
                    return true;
                }
            }
        }
        return false;
    }

    private static void interpret(String raw, List<BigDecimal> values, List<Integer> decimals) {
        int dots = count(raw, '.');
        int commas = count(raw, ',');
        if (dots == 0 && commas == 0) {
            add(values, decimals, raw, 0);
            return;
        }
        if (dots > 0 && commas > 0) {
            int last = Math.max(raw.lastIndexOf('.'), raw.lastIndexOf(','));
            String integer = raw.substring(0, last).replace(".", "").replace(",", "");
            String fraction = raw.substring(last + 1);
            add(values, decimals, integer + "." + fraction, fraction.length());
            return;
        }
        char separator = dots > 0 ? '.' : ',';
        String[] parts = raw.split(Pattern.quote(String.valueOf(separator)));
        if (parts.length > 2) {
            add(values, decimals, String.join("", parts), 0);
            return;
        }
        add(values, decimals, parts[0] + "." + parts[1], parts[1].length());
        if (parts[1].length() == GROUP_SIZE) {
            add(values, decimals, parts[0] + parts[1], 0);
        }
    }

    private static void add(List<BigDecimal> values, List<Integer> decimals, String number, int scale) {
        try {
            values.add(new BigDecimal(number));
            decimals.add(scale);
        } catch (NumberFormatException ignored) {
        }
    }

    private static BigDecimal multiplier(String suffix) {
        if (suffix == null) {
            return BigDecimal.ONE;
        }
        return switch (suffix.toLowerCase(Locale.ROOT)) {
            case "k", "nghìn", "ngàn" -> BigDecimal.valueOf(1_000);
            case "tr", "triệu" -> BigDecimal.valueOf(1_000_000);
            case "tỷ" -> BigDecimal.valueOf(1_000_000_000);
            default -> BigDecimal.ONE;
        };
    }

    private static int count(String value, char character) {
        int total = 0;
        for (int index = 0; index < value.length(); index++) {
            if (value.charAt(index) == character) {
                total++;
            }
        }
        return total;
    }
}
