package omniseller.omniseller_be.common.persistence;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import omniseller.omniseller_be.product.enums.StockStatus;

@Converter(autoApply = true)
public class StockStatusConverter implements AttributeConverter<StockStatus, String> {

    @Override
    public String convertToDatabaseColumn(StockStatus attribute) {
        return LowercaseEnumSupport.toDb(attribute);
    }

    @Override
    public StockStatus convertToEntityAttribute(String dbData) {
        return LowercaseEnumSupport.fromDb(StockStatus.class, dbData);
    }
}
