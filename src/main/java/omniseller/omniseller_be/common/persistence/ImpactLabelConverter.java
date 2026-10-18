package omniseller.omniseller_be.common.persistence;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import omniseller.omniseller_be.promotion.enums.ImpactLabel;

@Converter(autoApply = true)
public class ImpactLabelConverter implements AttributeConverter<ImpactLabel, String> {

    @Override
    public String convertToDatabaseColumn(ImpactLabel attribute) {
        return LowercaseEnumSupport.toDb(attribute);
    }

    @Override
    public ImpactLabel convertToEntityAttribute(String dbData) {
        return LowercaseEnumSupport.fromDb(ImpactLabel.class, dbData);
    }
}
