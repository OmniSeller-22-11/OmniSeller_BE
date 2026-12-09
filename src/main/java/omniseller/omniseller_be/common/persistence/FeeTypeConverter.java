package omniseller.omniseller_be.common.persistence;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import omniseller.omniseller_be.product.enums.FeeType;

@Converter(autoApply = true)
public class FeeTypeConverter implements AttributeConverter<FeeType, String> {

    @Override
    public String convertToDatabaseColumn(FeeType attribute) {
        return LowercaseEnumSupport.toDb(attribute);
    }

    @Override
    public FeeType convertToEntityAttribute(String dbData) {
        return LowercaseEnumSupport.fromDb(FeeType.class, dbData);
    }
}
