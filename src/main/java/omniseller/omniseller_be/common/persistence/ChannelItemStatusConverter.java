package omniseller.omniseller_be.common.persistence;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import omniseller.omniseller_be.product.enums.ChannelItemStatus;

@Converter(autoApply = true)
public class ChannelItemStatusConverter implements AttributeConverter<ChannelItemStatus, String> {

    @Override
    public String convertToDatabaseColumn(ChannelItemStatus attribute) {
        return LowercaseEnumSupport.toDb(attribute);
    }

    @Override
    public ChannelItemStatus convertToEntityAttribute(String dbData) {
        return LowercaseEnumSupport.fromDb(ChannelItemStatus.class, dbData);
    }
}
