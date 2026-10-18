package omniseller.omniseller_be.common.persistence;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import omniseller.omniseller_be.audit.enums.ActionType;

@Converter(autoApply = true)
public class ActionTypeConverter implements AttributeConverter<ActionType, String> {

    @Override
    public String convertToDatabaseColumn(ActionType attribute) {
        return LowercaseEnumSupport.toDb(attribute);
    }

    @Override
    public ActionType convertToEntityAttribute(String dbData) {
        return LowercaseEnumSupport.fromDb(ActionType.class, dbData);
    }
}
