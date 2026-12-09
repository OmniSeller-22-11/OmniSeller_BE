package omniseller.omniseller_be.ai.support;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class NumberGroundingTest {

    private static final List<BigDecimal> FACTS = List.of(
        new BigDecimal("200000"), new BigDecimal("57000"), new BigDecimal("28.50"), new BigDecimal("3.5088"),
        new BigDecimal("1234000"), new BigDecimal("-12000"));

    @ParameterizedTest
    @ValueSource(strings = {
        "Giá 200.000đ", "lãi 57.000 đồng", "biên 28,5%", "ROAS hoà vốn 3,51", "khoảng 1,2 triệu",
        "lỗ 12.000đ mỗi đơn", "57k mỗi đơn", "200,000 VND", "Trong 7 ngày", "ngày 18/12/2026 lúc 10:30",
        "năm 2026 doanh thu"
    })
    void acceptsNumbersBackedByFactsOrFormatting(String text) {
        assertThat(NumberGrounding.ungrounded(text, FACTS, 12)).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"Mỗi đơn lãi 80.000đ", "biên 30%", "ROAS 4,2", "tăng 25 đơn", "khoảng 2 triệu"})
    void rejectsNumbersThatAreNotInTheFacts(String text) {
        assertThat(NumberGrounding.ungrounded(text, FACTS, 12)).isNotEmpty();
    }

    @Test
    void ignoresDigitsGluedToWordsAndReadsValuesFromInput() {
        assertThat(NumberGrounding.ungrounded("Mã SKU AO01 và inox304", FACTS, 12)).isEmpty();
        assertThat(NumberGrounding.values("Bình 900ml giá 1.250.000đ")).contains(new BigDecimal("900"),
            new BigDecimal("1250000"));
    }
}
