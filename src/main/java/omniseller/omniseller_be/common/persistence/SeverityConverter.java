package omniseller.omniseller_be.common.persistence;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import omniseller.omniseller_be.ai.enums.Severity;

@Converter(autoApply = true)
public class SeverityConverter implements AttributeConverter<Severity, String> {

    @Override
    public String convertToDatabaseColumn(Severity attribute) {
        return LowercaseEnumSupport.toDb(attribute);
    }

    @Override
    public Severity convertToEntityAttribute(String dbData) {
        return LowercaseEnumSupport.fromDb(Severity.class, dbData);
    }
}
