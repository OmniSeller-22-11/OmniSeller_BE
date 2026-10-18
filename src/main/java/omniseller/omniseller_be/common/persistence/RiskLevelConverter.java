package omniseller.omniseller_be.common.persistence;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import omniseller.omniseller_be.ai.enums.RiskLevel;

@Converter(autoApply = true)
public class RiskLevelConverter implements AttributeConverter<RiskLevel, String> {

    @Override
    public String convertToDatabaseColumn(RiskLevel attribute) {
        return LowercaseEnumSupport.toDb(attribute);
    }

    @Override
    public RiskLevel convertToEntityAttribute(String dbData) {
        return LowercaseEnumSupport.fromDb(RiskLevel.class, dbData);
    }
}
