package omniseller.omniseller_be.common.persistence;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import omniseller.omniseller_be.shop.enums.SyncJobStatus;

@Converter(autoApply = true)
public class SyncJobStatusConverter implements AttributeConverter<SyncJobStatus, String> {

    @Override
    public String convertToDatabaseColumn(SyncJobStatus attribute) {
        return LowercaseEnumSupport.toDb(attribute);
    }

    @Override
    public SyncJobStatus convertToEntityAttribute(String dbData) {
        return LowercaseEnumSupport.fromDb(SyncJobStatus.class, dbData);
    }
}
