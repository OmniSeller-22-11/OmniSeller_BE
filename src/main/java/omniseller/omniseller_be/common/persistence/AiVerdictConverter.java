package omniseller.omniseller_be.common.persistence;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import omniseller.omniseller_be.ai.enums.AiVerdict;

@Converter(autoApply = true)
public class AiVerdictConverter implements AttributeConverter<AiVerdict, String> {

    @Override
    public String convertToDatabaseColumn(AiVerdict attribute) {
        return LowercaseEnumSupport.toDb(attribute);
    }

    @Override
    public AiVerdict convertToEntityAttribute(String dbData) {
        return LowercaseEnumSupport.fromDb(AiVerdict.class, dbData);
    }
}
