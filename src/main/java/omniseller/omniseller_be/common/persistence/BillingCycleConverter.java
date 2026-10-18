package omniseller.omniseller_be.common.persistence;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import omniseller.omniseller_be.billing.enums.BillingCycle;

@Converter(autoApply = true)
public class BillingCycleConverter implements AttributeConverter<BillingCycle, String> {

    @Override
    public String convertToDatabaseColumn(BillingCycle attribute) {
        return LowercaseEnumSupport.toDb(attribute);
    }

    @Override
    public BillingCycle convertToEntityAttribute(String dbData) {
        return LowercaseEnumSupport.fromDb(BillingCycle.class, dbData);
    }
}
