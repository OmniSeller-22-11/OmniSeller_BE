package omniseller.omniseller_be.common.persistence;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import omniseller.omniseller_be.ads.enums.CampaignHealth;

@Converter(autoApply = true)
public class CampaignHealthConverter implements AttributeConverter<CampaignHealth, String> {

    @Override
    public String convertToDatabaseColumn(CampaignHealth attribute) {
        return LowercaseEnumSupport.toDb(attribute);
    }

    @Override
    public CampaignHealth convertToEntityAttribute(String dbData) {
        return LowercaseEnumSupport.fromDb(CampaignHealth.class, dbData);
    }
}
