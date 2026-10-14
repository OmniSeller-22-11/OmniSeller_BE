package omniseller.omniseller_be.common.util;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

public final class MoneyUtil {

    private MoneyUtil() {
    }

    private static final DecimalFormatSymbols SYMBOLS;
    static {
        SYMBOLS = new DecimalFormatSymbols(Locale.of("vi", "VN"));
        SYMBOLS.setGroupingSeparator('.');
        SYMBOLS.setDecimalSeparator(',');
    }

    public static String formatVND(Long amount) {
        if (amount == null) return null;
        DecimalFormat df = new DecimalFormat("#,##0", SYMBOLS);
        return df.format(amount) + "₫";
    }

    public static String formatCompactVND(Long amount) {
        if (amount == null) return null;
        if (Math.abs(amount) >= 1_000_000_000L) {
            double val = amount / 1_000_000_000.0;
            return formatDecimal(val) + "B₫";
        }
        if (Math.abs(amount) >= 1_000_000L) {
            double val = amount / 1_000_000.0;
            return formatDecimal(val) + "M₫";
        }
        if (Math.abs(amount) >= 1_000L) {
            double val = amount / 1_000.0;
            return formatDecimal(val) + "K₫";
        }
        return amount + "₫";
    }

    public static Long parseVND(String formatted) {
        if (formatted == null || formatted.isBlank()) return null;
        String cleaned = formatted.replace("₫", "").replace(".", "").trim();
        return Long.parseLong(cleaned);
    }

    private static String formatDecimal(double val) {
        DecimalFormat df = new DecimalFormat("#,##0.#", SYMBOLS);
        return df.format(val);
    }
}
