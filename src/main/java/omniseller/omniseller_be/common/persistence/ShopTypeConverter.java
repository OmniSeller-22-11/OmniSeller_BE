package omniseller.omniseller_be.common.persistence;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import omniseller.omniseller_be.shop.enums.ShopType;

@Converter(autoApply = true)
public class ShopTypeConverter implements AttributeConverter<ShopType, String> {

    @Override
    public String convertToDatabaseColumn(ShopType attribute) {
        return LowercaseEnumSupport.toDb(attribute);
    }

    @Override
    public ShopType convertToEntityAttribute(String dbData) {
        return LowercaseEnumSupport.fromDb(ShopType.class, dbData);
    }
}
