package omniseller.omniseller_be.common.persistence;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import omniseller.omniseller_be.shop.enums.ConnectionStatus;

@Converter(autoApply = true)
public class ConnectionStatusConverter implements AttributeConverter<ConnectionStatus, String> {

    @Override
    public String convertToDatabaseColumn(ConnectionStatus attribute) {
        return LowercaseEnumSupport.toDb(attribute);
    }

    @Override
    public ConnectionStatus convertToEntityAttribute(String dbData) {
        return LowercaseEnumSupport.fromDb(ConnectionStatus.class, dbData);
    }
}
