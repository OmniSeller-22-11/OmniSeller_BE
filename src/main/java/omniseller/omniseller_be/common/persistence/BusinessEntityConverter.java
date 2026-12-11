package omniseller.omniseller_be.common.persistence;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import omniseller.omniseller_be.shop.enums.BusinessEntity;

@Converter(autoApply = true)
public class BusinessEntityConverter implements AttributeConverter<BusinessEntity, String> {

    @Override
    public String convertToDatabaseColumn(BusinessEntity attribute) {
        return LowercaseEnumSupport.toDb(attribute);
    }

    @Override
    public BusinessEntity convertToEntityAttribute(String dbData) {
        return LowercaseEnumSupport.fromDb(BusinessEntity.class, dbData);
    }
}
