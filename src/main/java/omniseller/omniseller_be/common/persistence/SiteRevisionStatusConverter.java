package omniseller.omniseller_be.common.persistence;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import omniseller.omniseller_be.site.enums.SiteRevisionStatus;

@Converter(autoApply = true)
public class SiteRevisionStatusConverter implements AttributeConverter<SiteRevisionStatus, String> {

    @Override
    public String convertToDatabaseColumn(SiteRevisionStatus attribute) {
        return LowercaseEnumSupport.toDb(attribute);
    }

    @Override
    public SiteRevisionStatus convertToEntityAttribute(String dbData) {
        return LowercaseEnumSupport.fromDb(SiteRevisionStatus.class, dbData);
    }
}
