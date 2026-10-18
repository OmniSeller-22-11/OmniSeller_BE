package omniseller.omniseller_be.common.persistence;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import omniseller.omniseller_be.promotion.enums.PromoType;

@Converter(autoApply = true)
public class PromoTypeConverter implements AttributeConverter<PromoType, String> {

    @Override
    public String convertToDatabaseColumn(PromoType attribute) {
        return LowercaseEnumSupport.toDb(attribute);
    }

    @Override
    public PromoType convertToEntityAttribute(String dbData) {
        return LowercaseEnumSupport.fromDb(PromoType.class, dbData);
    }
}
