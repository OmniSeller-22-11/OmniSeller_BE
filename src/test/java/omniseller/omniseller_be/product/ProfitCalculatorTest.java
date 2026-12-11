package omniseller.omniseller_be.product;

import omniseller.omniseller_be.product.dto.FeeLine;
import omniseller.omniseller_be.product.dto.ProfitBreakdown;
import omniseller.omniseller_be.product.dto.ProfitInput;
import omniseller.omniseller_be.product.enums.FeeBase;
import omniseller.omniseller_be.product.enums.FeeType;
import omniseller.omniseller_be.product.service.implement.ProfitCalculatorImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.aggregator.ArgumentsAccessor;
import org.junit.jupiter.params.provider.CsvFileSource;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProfitCalculatorTest {

    private final ProfitCalculatorImpl calculator = new ProfitCalculatorImpl();

    @ParameterizedTest(name = "{0}")
    @CsvFileSource(resources = "/pricing/profit-cases.csv", numLinesToSkip = 1, nullValues = "")
    void matchesIndependentlyComputedCases(ArgumentsAccessor row) {
        String name = row.getString(0);
        ProfitInput input = new ProfitInput(
            row.getLong(1), row.getLong(2), row.getLong(3), row.getLong(4), row.getLong(5), row.getLong(6),
            fees(row.getString(8)),
            row.getString(7) == null ? null : new BigDecimal(row.getString(7)).movePointLeft(2));
        BigDecimal target = decimal(row.getString(9));

        ProfitBreakdown result = calculator.calculate(input);

        assertEquals(row.getLong(10), result.totalFees(), name + " totalFees");
        assertEquals(row.getLong(11), result.contributionMargin(), name + " contributionMargin");
        assertEquals(decimal(row.getString(12)), result.contributionMarginPct(), name + " contributionMarginPct");
        assertEquals(row.getLong(13), result.profitAfterAds(), name + " profitAfterAds");
        assertEquals(decimal(row.getString(14)), result.profitAfterAdsPct(), name + " profitAfterAdsPct");
        assertEquals(decimal(row.getString(15)), result.breakevenRoas(), name + " breakevenRoas");
        assertEquals(decimal(row.getString(16)), result.breakevenRoasReported(), name + " breakevenRoasReported");
        assertEquals(decimal(row.getString(19)), calculator.breakevenPrice(input).map(BigDecimal::valueOf).orElse(null),
            name + " breakevenPrice");
        if (target != null) {
            assertEquals(decimal(row.getString(17)), calculator.targetRoas(result, target).orElse(null), name + " targetRoas");
            assertEquals(decimal(row.getString(18)), calculator.targetRoasReported(result, target).orElse(null),
                name + " targetRoasReported");
            assertEquals(decimal(row.getString(20)),
                calculator.priceForMargin(input, target).map(BigDecimal::valueOf).orElse(null), name + " priceForTarget");
        }
    }

    @Test
    void planWorkedExampleMatchesTheDocument() {
        ProfitInput input = new ProfitInput(200_000, 90_000, 10_000, 0, 0, 0, List.of(
            line(FeeType.COMMISSION, "20"), line(FeeType.TAX_VAT, "1"), line(FeeType.TAX_PIT, "0.5")), null);

        ProfitBreakdown result = calculator.calculate(input);

        assertEquals(57_000, result.contributionMargin());
        assertEquals(new BigDecimal("28.50"), result.contributionMarginPct());
        assertEquals(new BigDecimal("3.51"), result.breakevenRoas());
        assertEquals(Optional.of(new BigDecimal("5.41")), calculator.targetRoas(result, BigDecimal.TEN));
    }

    @Test
    void lossMakingProductHasNoBreakevenRoas() {
        ProfitInput input = new ProfitInput(59_000, 60_000, 0, 0, 0, 0, List.of(line(FeeType.COMMISSION, "10")), null);

        ProfitBreakdown result = calculator.calculate(input);

        assertTrue(result.contributionMargin() < 0);
        assertNull(result.breakevenRoas());
        assertTrue(calculator.targetRoas(result, BigDecimal.ONE).isEmpty());
    }

    @Test
    void feesAtOrAboveHundredPercentHaveNoBreakevenPrice() {
        ProfitInput input = new ProfitInput(100_000, 10_000, 0, 0, 0, 0, List.of(
            line(FeeType.COMMISSION, "60"), line(FeeType.PAYMENT, "40")), null);

        assertTrue(calculator.breakevenPrice(input).isEmpty());
    }

    private static List<FeeLine> fees(String spec) {
        if (spec == null) {
            return List.of();
        }
        return Arrays.stream(spec.split("\\|"))
            .map(part -> part.split(":", -1))
            .map(p -> new FeeLine(
                FeeType.valueOf(p[0].toUpperCase(Locale.ROOT)),
                new BigDecimal(p[1]),
                Long.parseLong(p[2]),
                p[3].isEmpty() ? null : Long.valueOf(p[3]),
                FeeBase.valueOf(p[4].toUpperCase(Locale.ROOT)),
                null))
            .toList();
    }

    private static FeeLine line(FeeType type, String rate) {
        return new FeeLine(type, new BigDecimal(rate), 0, null, FeeBase.PRICE, null);
    }

    private static BigDecimal decimal(String value) {
        return value == null ? null : new BigDecimal(value);
    }
}
