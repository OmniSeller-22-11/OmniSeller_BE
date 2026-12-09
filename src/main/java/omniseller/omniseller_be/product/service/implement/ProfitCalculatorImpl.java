package omniseller.omniseller_be.product.service.implement;

import omniseller.omniseller_be.product.dto.FeeAmount;
import omniseller.omniseller_be.product.dto.FeeLine;
import omniseller.omniseller_be.product.dto.ProfitBreakdown;
import omniseller.omniseller_be.product.dto.ProfitInput;
import omniseller.omniseller_be.product.enums.FeeBase;
import omniseller.omniseller_be.product.service.ProfitCalculator;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.List;
import java.util.Optional;

@Service
public class ProfitCalculatorImpl implements ProfitCalculator {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final MathContext PRECISION = MathContext.DECIMAL64;
    private static final int PCT_SCALE = 2;
    private static final int ROAS_SCALE = 2;
    private static final long MAX_PRICE = 1_000_000_000_000L;
    private static final long SCAN_WINDOW = 64;

    @Override
    public ProfitBreakdown calculate(ProfitInput input) {
        long price = input.price();
        List<FeeAmount> fees = input.fees().stream()
            .map(line -> new FeeAmount(line.type(), line.ratePct(), feeAmount(line, price, input.shopVoucher()), line.sourceUrl()))
            .toList();
        long totalFees = fees.stream().mapToLong(FeeAmount::amount).sum();
        long margin = price - input.costOfGoods() - totalFees - input.shippingCost() - input.packagingCost() - input.shopVoucher();
        long profitAfterAds = margin - input.adCostPerOrder();
        BigDecimal deliveredRate = deliveredRate(input);
        return new ProfitBreakdown(
            price,
            input.costOfGoods(),
            fees,
            totalFees,
            input.shippingCost(),
            input.packagingCost(),
            input.shopVoucher(),
            margin,
            percent(margin, price),
            input.adCostPerOrder(),
            profitAfterAds,
            percent(profitAfterAds, price),
            deliveredRate,
            margin > 0 ? roas(BigDecimal.valueOf(price), BigDecimal.valueOf(margin)) : null,
            margin > 0 ? roas(BigDecimal.valueOf(price), BigDecimal.valueOf(margin).multiply(deliveredRate)) : null
        );
    }

    @Override
    public Optional<BigDecimal> targetRoas(ProfitBreakdown breakdown, BigDecimal targetMarginPct) {
        return targetRoas(breakdown, targetMarginPct, BigDecimal.ONE);
    }

    @Override
    public Optional<BigDecimal> targetRoasReported(ProfitBreakdown breakdown, BigDecimal targetMarginPct) {
        return targetRoas(breakdown, targetMarginPct, breakdown.deliveredRate());
    }

    @Override
    public Optional<Long> breakevenPrice(ProfitInput input) {
        return priceForMargin(input, BigDecimal.ZERO);
    }

    @Override
    public Optional<Long> priceForMargin(ProfitInput input, BigDecimal targetMarginPct) {
        BigDecimal target = targetMarginPct.divide(HUNDRED, PRECISION);
        long high = Math.max(input.price(), 1);
        while (!reachesMargin(input, high, target)) {
            if (high >= MAX_PRICE) {
                return Optional.empty();
            }
            high = Math.min(high * 2, MAX_PRICE);
        }
        long low = 0;
        while (high - low > 1) {
            long middle = low + (high - low) / 2;
            if (reachesMargin(input, middle, target)) {
                high = middle;
            } else {
                low = middle;
            }
        }
        for (long candidate = Math.max(1, high - SCAN_WINDOW); candidate < high; candidate++) {
            if (reachesMargin(input, candidate, target)) {
                return Optional.of(candidate);
            }
        }
        return Optional.of(high);
    }

    private Optional<BigDecimal> targetRoas(ProfitBreakdown breakdown, BigDecimal targetMarginPct, BigDecimal deliveredRate) {
        BigDecimal marginRatio = BigDecimal.valueOf(breakdown.contributionMargin())
            .divide(BigDecimal.valueOf(breakdown.price()), PRECISION);
        BigDecimal headroom = marginRatio.subtract(targetMarginPct.divide(HUNDRED, PRECISION));
        if (headroom.signum() <= 0) {
            return Optional.empty();
        }
        return Optional.of(roas(BigDecimal.ONE, headroom.multiply(deliveredRate)));
    }

    private boolean reachesMargin(ProfitInput input, long price, BigDecimal target) {
        long fees = input.fees().stream().mapToLong(line -> feeAmount(line, price, input.shopVoucher())).sum();
        long profit = price - input.costOfGoods() - fees - input.shippingCost() - input.packagingCost()
            - input.shopVoucher() - input.adCostPerOrder();
        return BigDecimal.valueOf(profit).compareTo(target.multiply(BigDecimal.valueOf(price))) >= 0;
    }

    private static long feeAmount(FeeLine line, long price, long shopVoucher) {
        long base = line.base() == FeeBase.PRICE_AFTER_SHOP_VOUCHER ? Math.max(0, price - shopVoucher) : price;
        long amount = BigDecimal.valueOf(base).multiply(line.ratePct())
            .divide(HUNDRED, 0, RoundingMode.HALF_UP)
            .longValueExact() + line.fixedAmount();
        return line.capAmount() == null ? amount : Math.min(amount, line.capAmount());
    }

    private static BigDecimal deliveredRate(ProfitInput input) {
        return input.deliveredRate() == null ? BigDecimal.ONE : input.deliveredRate();
    }

    private static BigDecimal percent(long value, long price) {
        return BigDecimal.valueOf(value).multiply(HUNDRED).divide(BigDecimal.valueOf(price), PCT_SCALE, RoundingMode.HALF_UP);
    }

    private static BigDecimal roas(BigDecimal numerator, BigDecimal denominator) {
        return numerator.divide(denominator, ROAS_SCALE, RoundingMode.HALF_UP);
    }
}
