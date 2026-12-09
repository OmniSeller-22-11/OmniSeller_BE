package omniseller.omniseller_be.shop.importer;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

public class ImportValueParser {

    private static final Pattern CURRENCY_NOISE = Pattern.compile("vnd|vnđ|₫|đ|\\s|\u00a0",
        Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern INTEGER = Pattern.compile("-?\\d+");
    private static final Pattern GROUPED_DOTS = Pattern.compile("-?\\d{1,3}(\\.\\d{3})+");
    private static final Pattern GROUPED_COMMAS = Pattern.compile("-?\\d{1,3}(,\\d{3})+");
    private static final Pattern DOTS_WITH_COMMA_DECIMAL = Pattern.compile("-?\\d{1,3}(\\.\\d{3})+,\\d+");
    private static final Pattern COMMAS_WITH_DOT_DECIMAL = Pattern.compile("-?\\d{1,3}(,\\d{3})+\\.\\d+");
    private static final Pattern DECIMAL = Pattern.compile("-?\\d+[.,]\\d+");
    private static final Pattern SCIENTIFIC = Pattern.compile("-?\\d+(\\.\\d+)?[eE][+-]?\\d+");
    private static final Pattern SCIENTIFIC_ID = Pattern.compile("\\d+([.,]\\d+)?[eE]\\+?\\d+");
    private static final LocalDate EXCEL_EPOCH = LocalDate.of(1899, 12, 30);
    private static final BigDecimal SECONDS_PER_DAY = BigDecimal.valueOf(86_400);
    private static final BigDecimal MIN_EXCEL_SERIAL = BigDecimal.valueOf(20_000);
    private static final BigDecimal MAX_EXCEL_SERIAL = BigDecimal.valueOf(80_000);
    private static final BigDecimal MAX_AMOUNT = BigDecimal.valueOf(1_000_000_000_000_000L);

    private final ZoneId zone;
    private final List<DateTimeFormatter> formatters;

    public ImportValueParser(ZoneId zone, List<String> datePatterns) {
        this.zone = zone;
        this.formatters = datePatterns.stream()
            .map(pattern -> new DateTimeFormatterBuilder()
                .parseCaseInsensitive()
                .appendPattern(pattern)
                .toFormatter(Locale.ENGLISH))
            .toList();
    }

    public Optional<BigDecimal> decimal(ImportCell cell) {
        if (cell.isBlank()) {
            return Optional.empty();
        }
        if (cell.numeric()) {
            return parseBigDecimal(cell.value());
        }
        String value = CURRENCY_NOISE.matcher(cell.value()).replaceAll("");
        if (INTEGER.matcher(value).matches() || SCIENTIFIC.matcher(value).matches()) {
            return parseBigDecimal(value);
        }
        if (GROUPED_DOTS.matcher(value).matches()) {
            return parseBigDecimal(value.replace(".", ""));
        }
        if (GROUPED_COMMAS.matcher(value).matches()) {
            return parseBigDecimal(value.replace(",", ""));
        }
        if (DOTS_WITH_COMMA_DECIMAL.matcher(value).matches()) {
            return parseBigDecimal(value.replace(".", "").replace(',', '.'));
        }
        if (COMMAS_WITH_DOT_DECIMAL.matcher(value).matches()) {
            return parseBigDecimal(value.replace(",", ""));
        }
        if (DECIMAL.matcher(value).matches()) {
            return parseBigDecimal(value.replace(',', '.'));
        }
        return Optional.empty();
    }

    public Optional<Long> amount(ImportCell cell) {
        return decimal(cell)
            .filter(value -> value.abs().compareTo(MAX_AMOUNT) <= 0)
            .map(value -> value.setScale(0, RoundingMode.HALF_UP).longValueExact());
    }

    public Optional<Integer> wholeNumber(ImportCell cell) {
        return decimal(cell)
            .filter(value -> value.stripTrailingZeros().scale() <= 0)
            .filter(value -> value.abs().compareTo(BigDecimal.valueOf(Integer.MAX_VALUE)) <= 0)
            .map(BigDecimal::intValueExact);
    }

    public Optional<Instant> instant(ImportCell cell) {
        if (cell.isBlank()) {
            return Optional.empty();
        }
        String value = cell.value().strip();
        Optional<Instant> serial = excelSerial(cell, value);
        if (serial.isPresent()) {
            return serial;
        }
        try {
            return Optional.of(OffsetDateTime.parse(value).toInstant());
        } catch (DateTimeParseException ignored) {
        }
        for (DateTimeFormatter formatter : formatters) {
            try {
                return Optional.of(LocalDateTime.parse(value, formatter).atZone(zone).toInstant());
            } catch (DateTimeParseException ignored) {
            }
            try {
                return Optional.of(LocalDate.parse(value, formatter).atStartOfDay(zone).toInstant());
            } catch (DateTimeParseException ignored) {
            }
        }
        return Optional.empty();
    }

    public boolean looksLikeScientificId(String value) {
        return value != null && SCIENTIFIC_ID.matcher(value.strip()).matches();
    }

    private Optional<Instant> excelSerial(ImportCell cell, String value) {
        if (!cell.numeric() && !DECIMAL.matcher(value).matches() && !INTEGER.matcher(value).matches()) {
            return Optional.empty();
        }
        Optional<BigDecimal> parsed = parseBigDecimal(value.replace(',', '.'));
        if (parsed.isEmpty()) {
            return Optional.empty();
        }
        BigDecimal days = parsed.get();
        if (days.compareTo(MIN_EXCEL_SERIAL) < 0 || days.compareTo(MAX_EXCEL_SERIAL) > 0) {
            return Optional.empty();
        }
        long wholeDays = days.longValue();
        long seconds = days.subtract(BigDecimal.valueOf(wholeDays))
            .multiply(SECONDS_PER_DAY)
            .setScale(0, RoundingMode.HALF_UP)
            .longValue();
        LocalDateTime local = EXCEL_EPOCH.plusDays(wholeDays).atStartOfDay().plus(seconds, ChronoUnit.SECONDS);
        return Optional.of(local.atZone(zone).toInstant());
    }

    private static Optional<BigDecimal> parseBigDecimal(String value) {
        try {
            return Optional.of(new BigDecimal(value.strip()));
        } catch (NumberFormatException ex) {
            return Optional.empty();
        }
    }
}
