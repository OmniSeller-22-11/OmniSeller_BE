package omniseller.omniseller_be.common.persistence;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import omniseller.omniseller_be.ai.enums.UserAction;

@Converter(autoApply = true)
public class UserActionConverter implements AttributeConverter<UserAction, String> {

    @Override
    public String convertToDatabaseColumn(UserAction attribute) {
        return LowercaseEnumSupport.toDb(attribute);
    }

    @Override
    public UserAction convertToEntityAttribute(String dbData) {
        return LowercaseEnumSupport.fromDb(UserAction.class, dbData);
    }
}
