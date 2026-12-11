package omniseller.omniseller_be.common.persistence;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import omniseller.omniseller_be.ai.enums.AiConfidence;

@Converter(autoApply = true)
public class AiConfidenceConverter implements AttributeConverter<AiConfidence, String> {

    @Override
    public String convertToDatabaseColumn(AiConfidence attribute) {
        return LowercaseEnumSupport.toDb(attribute);
    }

    @Override
    public AiConfidence convertToEntityAttribute(String dbData) {
        return LowercaseEnumSupport.fromDb(AiConfidence.class, dbData);
    }
}
