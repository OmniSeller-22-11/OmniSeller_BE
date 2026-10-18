package omniseller.omniseller_be.common.persistence;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import omniseller.omniseller_be.promotion.enums.PromotionStatus;

@Converter(autoApply = true)
public class PromotionStatusConverter implements AttributeConverter<PromotionStatus, String> {

    @Override
    public String convertToDatabaseColumn(PromotionStatus attribute) {
        return LowercaseEnumSupport.toDb(attribute);
    }

    @Override
    public PromotionStatus convertToEntityAttribute(String dbData) {
        return LowercaseEnumSupport.fromDb(PromotionStatus.class, dbData);
    }
}
