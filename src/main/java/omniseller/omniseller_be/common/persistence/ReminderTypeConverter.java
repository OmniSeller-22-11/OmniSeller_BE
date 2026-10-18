package omniseller.omniseller_be.common.persistence;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import omniseller.omniseller_be.ai.enums.ReminderType;

@Converter(autoApply = true)
public class ReminderTypeConverter implements AttributeConverter<ReminderType, String> {

    @Override
    public String convertToDatabaseColumn(ReminderType attribute) {
        return LowercaseEnumSupport.toDb(attribute);
    }

    @Override
    public ReminderType convertToEntityAttribute(String dbData) {
        return LowercaseEnumSupport.fromDb(ReminderType.class, dbData);
    }
}
