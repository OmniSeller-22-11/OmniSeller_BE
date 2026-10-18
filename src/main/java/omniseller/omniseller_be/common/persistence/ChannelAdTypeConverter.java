package omniseller.omniseller_be.common.persistence;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import omniseller.omniseller_be.ads.enums.ChannelAdType;

@Converter(autoApply = true)
public class ChannelAdTypeConverter implements AttributeConverter<ChannelAdType, String> {

    @Override
    public String convertToDatabaseColumn(ChannelAdType attribute) {
        return LowercaseEnumSupport.toDb(attribute);
    }

    @Override
    public ChannelAdType convertToEntityAttribute(String dbData) {
        return LowercaseEnumSupport.fromDb(ChannelAdType.class, dbData);
    }
}
