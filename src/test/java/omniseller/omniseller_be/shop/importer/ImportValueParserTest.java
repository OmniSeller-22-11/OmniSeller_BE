package omniseller.omniseller_be.shop.importer;

import omniseller.omniseller_be.shop.SyncTestFixtures;
import omniseller.omniseller_be.shop.enums.ImportReportType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Instant;
import java.time.ZoneId;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class ImportValueParserTest {

    private final ImportValueParser parser = new ImportValueParser(ZoneId.of("Asia/Ho_Chi_Minh"),
        SyncTestFixtures.mappingProvider().config().datePatterns());

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "150000|150000",
        "150.000|150000",
        "1.250.000 ₫|1250000",
        "₫1.250.000|1250000",
        "1,250,000|1250000",
        "1.250.000,5|1250001",
        "1,250,000.4|1250000",
        "125.5|126",
        "1.25E6|1250000",
        "150000 VNĐ|150000",
        "150.000đ|150000"
    })
    void parsesVietnameseAndInternationalAmounts(String raw, long expected) {
        assertThat(parser.amount(ImportCell.text(raw))).contains(expected);
    }

    @Test
    void rejectsTextAmountsAndKeepsNumericCellsExact() {
        assertThat(parser.amount(ImportCell.text("abc"))).isEmpty();
        assertThat(parser.amount(ImportCell.empty())).isEmpty();
        assertThat(parser.amount(ImportCell.number("12.345"))).contains(12L);
        assertThat(parser.amount(ImportCell.number("150000.4999"))).contains(150000L);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "2024-12-01 10:22|2024-12-01T03:22:00Z",
        "2024-12-01 10:22:05|2024-12-01T03:22:05Z",
        "01/12/2024 10:22:33|2024-12-01T03:22:33Z",
        "1/12/2024 9:05 PM|2024-12-01T14:05:00Z",
        "2024-12-01T10:22:00+07:00|2024-12-01T03:22:00Z",
        "2024-12-01|2024-11-30T17:00:00Z",
        "45627.5|2024-12-01T05:00:00Z"
    })
    void parsesExportDateFormatsInVietnamTime(String raw, String expected) {
        assertThat(parser.instant(ImportCell.text(raw))).contains(Instant.parse(expected));
    }

    @Test
    void parsesExcelSerialFromNumericCellAndRejectsGarbage() {
        assertThat(parser.instant(ImportCell.number("45627"))).contains(Instant.parse("2024-11-30T17:00:00Z"));
        assertThat(parser.instant(ImportCell.text("ngày sai"))).isEmpty();
        assertThat(parser.instant(ImportCell.text("12"))).isEmpty();
    }

    @Test
    void parsesWholeNumbersAndDetectsScientificIds() {
        assertThat(parser.wholeNumber(ImportCell.text("3"))).contains(3);
        assertThat(parser.wholeNumber(ImportCell.number("3.0"))).contains(3);
        assertThat(parser.wholeNumber(ImportCell.text("2.5"))).isEqualTo(Optional.empty());
        assertThat(parser.wholeNumber(ImportCell.text("Quantity"))).isEmpty();
        assertThat(parser.looksLikeScientificId("2.41201E+17")).isTrue();
        assertThat(parser.looksLikeScientificId("2412010AAA")).isFalse();
        assertThat(parser.looksLikeScientificId("576000000000000001")).isFalse();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "Hoàn thành|completed",
        "Đã giao|completed",
        "Delivered|completed",
        "Đã hủy|cancelled",
        "Trả hàng/Hoàn tiền|cancelled",
        "Giao hàng thất bại|cancelled",
        "Cancelled|cancelled",
        "Đang vận chuyển|shipping",
        "Đang giao|shipping",
        "In transit|shipping",
        "Chờ lấy hàng|packing",
        "Chờ giao hàng|packing",
        "Awaiting shipment|packing",
        "Chờ xác nhận|pending",
        "Unpaid|pending"
    })
    void matchesOrderStatusesOnWordBoundaries(String raw, String expected) {
        StatusMatcher matcher = new StatusMatcher(SyncTestFixtures.mappingProvider()
            .report(ImportReportType.ORDERS).statuses());

        assertThat(matcher.match(raw)).contains(expected);
    }

    @Test
    void leavesUnknownStatusesUnmatched() {
        StatusMatcher matcher = new StatusMatcher(SyncTestFixtures.mappingProvider()
            .report(ImportReportType.ORDERS).statuses());

        assertThat(matcher.match("Trạng thái lạ")).isEmpty();
        assertThat(matcher.match("")).isEmpty();
    }
}
