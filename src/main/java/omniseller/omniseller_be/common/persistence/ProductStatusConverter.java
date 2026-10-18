package omniseller.omniseller_be.common.persistence;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import omniseller.omniseller_be.product.enums.ProductStatus;

@Converter(autoApply = true)
public class ProductStatusConverter implements AttributeConverter<ProductStatus, String> {

    @Override
    public String convertToDatabaseColumn(ProductStatus attribute) {
        return LowercaseEnumSupport.toDb(attribute);
    }

    @Override
    public ProductStatus convertToEntityAttribute(String dbData) {
        return LowercaseEnumSupport.fromDb(ProductStatus.class, dbData);
    }
}
