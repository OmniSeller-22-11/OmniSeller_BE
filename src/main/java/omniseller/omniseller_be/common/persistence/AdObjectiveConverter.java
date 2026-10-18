package omniseller.omniseller_be.common.persistence;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import omniseller.omniseller_be.ads.enums.AdObjective;

@Converter(autoApply = true)
public class AdObjectiveConverter implements AttributeConverter<AdObjective, String> {

    @Override
    public String convertToDatabaseColumn(AdObjective attribute) {
        return LowercaseEnumSupport.toDb(attribute);
    }

    @Override
    public AdObjective convertToEntityAttribute(String dbData) {
        return LowercaseEnumSupport.fromDb(AdObjective.class, dbData);
    }
}
