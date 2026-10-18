package omniseller.omniseller_be.common.persistence;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import omniseller.omniseller_be.content.enums.CheckResult;

@Converter(autoApply = true)
public class CheckResultConverter implements AttributeConverter<CheckResult, String> {

    @Override
    public String convertToDatabaseColumn(CheckResult attribute) {
        return LowercaseEnumSupport.toDb(attribute);
    }

    @Override
    public CheckResult convertToEntityAttribute(String dbData) {
        return LowercaseEnumSupport.fromDb(CheckResult.class, dbData);
    }
}
