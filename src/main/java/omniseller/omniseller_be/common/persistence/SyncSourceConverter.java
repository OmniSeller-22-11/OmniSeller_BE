package omniseller.omniseller_be.common.persistence;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import omniseller.omniseller_be.shop.enums.SyncSource;

@Converter(autoApply = true)
public class SyncSourceConverter implements AttributeConverter<SyncSource, String> {

    @Override
    public String convertToDatabaseColumn(SyncSource attribute) {
        return LowercaseEnumSupport.toDb(attribute);
    }

    @Override
    public SyncSource convertToEntityAttribute(String dbData) {
        return LowercaseEnumSupport.fromDb(SyncSource.class, dbData);
    }
}
