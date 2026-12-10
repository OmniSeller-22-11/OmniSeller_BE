package omniseller.omniseller_be.ai.radar;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public final class RadarFormat {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM");

    private RadarFormat() {
    }

    public static String vnd(long value) {
        return number(value) + "đ";
    }

    public static String number(long value) {
        return format("#,##0").format(value);
    }

    public static String decimal(double value) {
        return format("#,##0.#").format(value);
    }

    public static String decimal(BigDecimal value) {
        return value == null ? "" : decimal(value.setScale(2, RoundingMode.HALF_UP).doubleValue());
    }

    public static String date(LocalDate value) {
        return value == null ? "" : value.format(DATE);
    }

    private static DecimalFormat format(String pattern) {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.ROOT);
        symbols.setGroupingSeparator('.');
        symbols.setDecimalSeparator(',');
        return new DecimalFormat(pattern, symbols);
    }
}
