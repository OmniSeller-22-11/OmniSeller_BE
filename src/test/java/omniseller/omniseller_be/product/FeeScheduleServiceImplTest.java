package omniseller.omniseller_be.product;

import omniseller.omniseller_be.product.dto.FeeLine;
import omniseller.omniseller_be.product.dto.FeeResolution;
import omniseller.omniseller_be.product.entity.FeeSchedule;
import omniseller.omniseller_be.product.enums.FeeBase;
import omniseller.omniseller_be.product.enums.FeeType;
import omniseller.omniseller_be.product.repository.FeeScheduleRepository;
import omniseller.omniseller_be.product.service.implement.FeeScheduleServiceImpl;
import omniseller.omniseller_be.shop.enums.BusinessEntity;
import omniseller.omniseller_be.shop.enums.Channel;
import omniseller.omniseller_be.shop.enums.ShopType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FeeScheduleServiceImplTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 10);

    @Mock
    private FeeScheduleRepository repository;

    @Test
    void mostSpecificRowWinsAndTaxesApplyToHouseholds() {
        when(repository.findEffective(Channel.TIKTOK_SHOP, TODAY)).thenReturn(List.of(
            row(FeeType.COMMISSION, null, null, "10", "2026-01-01"),
            row(FeeType.COMMISSION, "Thời trang", null, "14.6", "2026-01-01"),
            row(FeeType.COMMISSION, "Thời trang", null, "16.1", "2026-05-09"),
            row(FeeType.COMMISSION, "Thời trang > Nữ", ShopType.MALL, "18", "2026-05-09"),
            row(FeeType.PAYMENT, null, null, "5", "2026-01-01"),
            row(FeeType.TAX_VAT, null, null, "1", "2025-07-01"),
            row(FeeType.TAX_PIT, null, null, "0.5", "2025-07-01")));

        FeeResolution resolution = service().resolve(Channel.TIKTOK_SHOP, "Thời trang > Nữ > Váy", ShopType.NORMAL,
            BusinessEntity.HOUSEHOLD, TODAY);

        assertEquals(new BigDecimal("16.1"), rate(resolution, FeeType.COMMISSION));
        assertEquals(new BigDecimal("1"), rate(resolution, FeeType.TAX_VAT));
        assertTrue(resolution.missingFeeTypes().isEmpty());
    }

    @Test
    void enterprisesSkipWithholdingAndMissingMarketplaceFeesAreReported() {
        when(repository.findEffective(Channel.SHOPEE, TODAY)).thenReturn(List.of(
            row(FeeType.TAX_VAT, null, null, "1", "2025-07-01")));

        FeeResolution resolution = service().resolve(Channel.SHOPEE, null, ShopType.NORMAL, BusinessEntity.ENTERPRISE, TODAY);

        assertTrue(resolution.fees().isEmpty());
        assertEquals(List.of(FeeType.COMMISSION, FeeType.PAYMENT), resolution.missingFeeTypes());
    }

    private FeeScheduleServiceImpl service() {
        return new FeeScheduleServiceImpl(repository);
    }

    private static BigDecimal rate(FeeResolution resolution, FeeType type) {
        return resolution.fees().stream().filter(line -> line.type() == type).map(FeeLine::ratePct).findFirst().orElseThrow();
    }

    private static FeeSchedule row(FeeType type, String category, ShopType shopType, String rate, String from) {
        FeeSchedule row = new FeeSchedule();
        row.setFeeType(type);
        row.setCategoryCode(category);
        row.setShopType(shopType);
        row.setRatePct(new BigDecimal(rate));
        row.setFixedAmount(0L);
        row.setFeeBase(FeeBase.PRICE);
        row.setEffectiveFrom(LocalDate.parse(from));
        return row;
    }
}
