package omniseller.omniseller_be.common.persistence;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import omniseller.omniseller_be.ai.enums.AiTemplate;

@Converter(autoApply = true)
public class AiTemplateConverter implements AttributeConverter<AiTemplate, String> {

    @Override
    public String convertToDatabaseColumn(AiTemplate attribute) {
        return LowercaseEnumSupport.toDb(attribute);
    }

    @Override
    public AiTemplate convertToEntityAttribute(String dbData) {
        return LowercaseEnumSupport.fromDb(AiTemplate.class, dbData);
    }
}
