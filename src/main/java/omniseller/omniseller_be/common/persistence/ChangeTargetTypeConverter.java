package omniseller.omniseller_be.common.persistence;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import omniseller.omniseller_be.audit.enums.ChangeTargetType;

@Converter(autoApply = true)
public class ChangeTargetTypeConverter implements AttributeConverter<ChangeTargetType, String> {

    @Override
    public String convertToDatabaseColumn(ChangeTargetType attribute) {
        return LowercaseEnumSupport.toDb(attribute);
    }

    @Override
    public ChangeTargetType convertToEntityAttribute(String dbData) {
        return LowercaseEnumSupport.fromDb(ChangeTargetType.class, dbData);
    }
}
