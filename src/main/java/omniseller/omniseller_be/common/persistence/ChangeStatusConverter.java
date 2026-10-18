package omniseller.omniseller_be.common.persistence;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import omniseller.omniseller_be.audit.enums.ChangeStatus;

@Converter(autoApply = true)
public class ChangeStatusConverter implements AttributeConverter<ChangeStatus, String> {

    @Override
    public String convertToDatabaseColumn(ChangeStatus attribute) {
        return LowercaseEnumSupport.toDb(attribute);
    }

    @Override
    public ChangeStatus convertToEntityAttribute(String dbData) {
        return LowercaseEnumSupport.fromDb(ChangeStatus.class, dbData);
    }
}
