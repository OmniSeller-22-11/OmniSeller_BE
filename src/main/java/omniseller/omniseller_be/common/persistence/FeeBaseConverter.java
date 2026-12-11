package omniseller.omniseller_be.common.persistence;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import omniseller.omniseller_be.product.enums.FeeBase;

@Converter(autoApply = true)
public class FeeBaseConverter implements AttributeConverter<FeeBase, String> {

    @Override
    public String convertToDatabaseColumn(FeeBase attribute) {
        return LowercaseEnumSupport.toDb(attribute);
    }

    @Override
    public FeeBase convertToEntityAttribute(String dbData) {
        return LowercaseEnumSupport.fromDb(FeeBase.class, dbData);
    }
}
