package omniseller.omniseller_be.common.persistence;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import omniseller.omniseller_be.promotion.enums.DiscountMode;

@Converter(autoApply = true)
public class DiscountModeConverter implements AttributeConverter<DiscountMode, String> {

    @Override
    public String convertToDatabaseColumn(DiscountMode attribute) {
        return LowercaseEnumSupport.toDb(attribute);
    }

    @Override
    public DiscountMode convertToEntityAttribute(String dbData) {
        return LowercaseEnumSupport.fromDb(DiscountMode.class, dbData);
    }
}
