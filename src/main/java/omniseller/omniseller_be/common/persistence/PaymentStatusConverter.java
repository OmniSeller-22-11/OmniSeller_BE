package omniseller.omniseller_be.common.persistence;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import omniseller.omniseller_be.billing.enums.PaymentStatus;

@Converter(autoApply = true)
public class PaymentStatusConverter implements AttributeConverter<PaymentStatus, String> {

    @Override
    public String convertToDatabaseColumn(PaymentStatus attribute) {
        return LowercaseEnumSupport.toDb(attribute);
    }

    @Override
    public PaymentStatus convertToEntityAttribute(String dbData) {
        return LowercaseEnumSupport.fromDb(PaymentStatus.class, dbData);
    }
}
