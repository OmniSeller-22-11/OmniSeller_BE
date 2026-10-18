package omniseller.omniseller_be.common.persistence;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import omniseller.omniseller_be.shop.enums.SyncJobType;

@Converter(autoApply = true)
public class SyncJobTypeConverter implements AttributeConverter<SyncJobType, String> {

    @Override
    public String convertToDatabaseColumn(SyncJobType attribute) {
        return LowercaseEnumSupport.toDb(attribute);
    }

    @Override
    public SyncJobType convertToEntityAttribute(String dbData) {
        return LowercaseEnumSupport.fromDb(SyncJobType.class, dbData);
    }
}
