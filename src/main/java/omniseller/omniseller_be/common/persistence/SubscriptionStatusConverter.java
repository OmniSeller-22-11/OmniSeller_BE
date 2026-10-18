package omniseller.omniseller_be.common.persistence;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import omniseller.omniseller_be.billing.enums.SubscriptionStatus;

@Converter(autoApply = true)
public class SubscriptionStatusConverter implements AttributeConverter<SubscriptionStatus, String> {

    @Override
    public String convertToDatabaseColumn(SubscriptionStatus attribute) {
        return LowercaseEnumSupport.toDb(attribute);
    }

    @Override
    public SubscriptionStatus convertToEntityAttribute(String dbData) {
        return LowercaseEnumSupport.fromDb(SubscriptionStatus.class, dbData);
    }
}
