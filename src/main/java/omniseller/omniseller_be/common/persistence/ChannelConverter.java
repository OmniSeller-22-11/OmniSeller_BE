package omniseller.omniseller_be.common.persistence;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import omniseller.omniseller_be.shop.enums.Channel;

@Converter(autoApply = true)
public class ChannelConverter implements AttributeConverter<Channel, String> {

    @Override
    public String convertToDatabaseColumn(Channel attribute) {
        return LowercaseEnumSupport.toDb(attribute);
    }

    @Override
    public Channel convertToEntityAttribute(String dbData) {
        return LowercaseEnumSupport.fromDb(Channel.class, dbData);
    }
}
