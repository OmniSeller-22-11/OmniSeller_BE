package omniseller.omniseller_be.common.persistence;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import omniseller.omniseller_be.ai.enums.ReminderStatus;

@Converter(autoApply = true)
public class ReminderStatusConverter implements AttributeConverter<ReminderStatus, String> {

    @Override
    public String convertToDatabaseColumn(ReminderStatus attribute) {
        return LowercaseEnumSupport.toDb(attribute);
    }

    @Override
    public ReminderStatus convertToEntityAttribute(String dbData) {
        return LowercaseEnumSupport.fromDb(ReminderStatus.class, dbData);
    }
}
